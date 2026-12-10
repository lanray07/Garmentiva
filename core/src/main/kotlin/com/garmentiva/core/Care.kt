package com.garmentiva.core

import java.math.BigDecimal
import java.math.RoundingMode

enum class Wash { UNKNOWN, MACHINE, HAND, DO_NOT_WASH, PROFESSIONAL_ONLY }
enum class Cycle { NORMAL, GENTLE, VERY_GENTLE }
enum class Restriction { UNKNOWN, ALLOWED, FORBIDDEN }
enum class Review { UNREADABLE, UNSUPPORTED, LOW_CONFIDENCE, AMBIGUOUS, CONFLICTING, AWAITING_CONFIRMATION, USER_CONFIRMED }

/** Stable language-independent values. Unknown never implies permission. */
data class Care(
    val wash: Wash = Wash.UNKNOWN,
    val maxCelsius: Int? = null,
    val cycle: Cycle? = null,
    val bleach: Restriction = Restriction.UNKNOWN,
    val tumble: Restriction = Restriction.UNKNOWN,
    val iron: Restriction = Restriction.UNKNOWN,
    val confirmed: Boolean = false,
    val conflict: Boolean = false,
    val specialInstructions: String = "",
    val version: Int = 1
) {
    fun problems(): Set<String> = buildSet {
        if (!confirmed) add("UNCONFIRMED")
        if (conflict) add("CONFLICTING")
        if (wash == Wash.UNKNOWN) add("UNKNOWN_WASH")
        if (wash in setOf(Wash.MACHINE, Wash.HAND) && maxCelsius == null) add("UNKNOWN_TEMPERATURE")
        if (maxCelsius != null && maxCelsius !in 1..95) add("INVALID_TEMPERATURE")
        if (wash == Wash.MACHINE && cycle == null) add("UNKNOWN_CYCLE")
        if (specialInstructions.isNotBlank()) add("SPECIAL_INSTRUCTIONS_REVIEW")
    }
}
data class Candidate(val id: String, val care: Care, val colour: String, val fabric: String, val separate: Boolean, val compositionKey: String? = null)
data class LoadDecision(val maxCelsius: Int?, val cycle: Cycle?, val issues: Set<String>) { val allowed get() = issues.isEmpty() }
object LaundrySafety {
    /** Conservative candidate, not a machine programme or a guarantee of compatibility. */
    fun machineLoad(items: List<Candidate>): LoadDecision {
        val issues = buildSet {
            if (items.isEmpty()) add("EMPTY_LOAD")
            if (items.map { it.id }.distinct().size != items.size) add("DUPLICATE_GARMENT")
            items.forEach { item ->
                addAll(item.care.problems())
                if (item.care.wash != Wash.MACHINE) add("NOT_MACHINE_WASHABLE")
                if (item.colour.isBlank() || item.fabric.isBlank()) add("UNKNOWN_COLOUR_OR_FABRIC")
                if (item.separate && items.size > 1) add("WASH_SEPARATELY")
            }
            if (items.map { it.colour }.distinct().size > 1) add("COLOUR_SEPARATION")
            if (items.map { it.fabric }.distinct().size > 1) add("FABRIC_REVIEW")
            if (items.map { it.compositionKey }.distinct().size > 1) add("FABRIC_REVIEW")
        }
        return LoadDecision(if (issues.isEmpty()) items.minOf { it.care.maxCelsius!! } else null,
            if (issues.isEmpty()) items.maxBy { it.care.cycle!!.ordinal }.care.cycle else null, issues)
    }
    fun canTumble(care: Care) = care.confirmed && !care.conflict && care.tumble == Restriction.ALLOWED && care.specialInstructions.isBlank()
    fun reviewPlan(items: List<Candidate>, temperature: Int, cycle: Cycle): LoadDecision {
        val current = machineLoad(items)
        val issues = current.issues.toMutableSet()
        if (temperature !in 1..95 || (current.maxCelsius != null && temperature > current.maxCelsius) ||
            (current.cycle != null && cycle.ordinal < current.cycle.ordinal)) issues.add("PLANNED_SETTINGS_CHANGED")
        return LoadDecision(if (issues.isEmpty()) temperature else null, if (issues.isEmpty()) cycle else null, issues)
    }
}
data class RecognitionResult(val state: Review, val suggestions: List<Care> = emptyList(), val modelId: String? = null)
interface LabelRecognizer { fun recognize(image: ByteArray): RecognitionResult }
/** No model has been validated. The adapter must fail closed for every image. */
class UnavailableRecognizer : LabelRecognizer {
    override fun recognize(image: ByteArray) = RecognitionResult(Review.UNSUPPORTED)
}
object RecognitionReview {
    fun confirm(result: RecognitionResult, selected: Care, userCheckedLabel: Boolean): Care {
        require(userCheckedLabel) { "EXPLICIT_CONFIRMATION_REQUIRED" }
        require(!selected.conflict) { "CONFLICTING" }
        require(selected.maxCelsius == null || selected.maxCelsius in 1..95)
        // Confirmation is a user attestation, never a claim of model or manufacturer validation.
        return selected.copy(confirmed = true)
    }
}
enum class Product { NONE, DETERGENT, BLEACH, AMMONIA, ACID, SOLVENT, UNKNOWN }
enum class StainDecision { CHECK_MANUFACTURER, DO_NOT_MIX, PREVIOUS_TREATMENT_REVIEW, PROFESSIONAL_HELP, CHECK_LABEL_AND_PRODUCT }
object StainSafety {
    fun assess(care: Care, knownFabric: Boolean, products: Set<Product>, previousTreatment: Boolean): StainDecision {
        if (products.count { it != Product.NONE } > 1) return StainDecision.DO_NOT_MIX
        if (previousTreatment) return StainDecision.PREVIOUS_TREATMENT_REVIEW
        if (!knownFabric || care.problems().isNotEmpty()) return StainDecision.CHECK_MANUFACTURER
        if (care.wash !in setOf(Wash.MACHINE, Wash.HAND)) return StainDecision.PROFESSIONAL_HELP
        // Detailed chemical treatment recipes are unavailable pending textile review.
        if (products.any { it in setOf(Product.BLEACH, Product.AMMONIA, Product.ACID, Product.SOLVENT, Product.UNKNOWN) }) return StainDecision.PROFESSIONAL_HELP
        return StainDecision.CHECK_LABEL_AND_PRODUCT
    }
}
data class Money(val amount: BigDecimal, val currency: String) {
    init {
        require(amount >= BigDecimal.ZERO && amount <= BigDecimal("999999999999"))
        require(currency.matches(Regex("[A-Z]{3}")))
        val digits = java.util.Currency.getInstance(currency).defaultFractionDigits
        require(digits >= 0 && amount.scale() <= digits)
    }
}
object Finances {
    fun potentialAvoided(replacement: Money, repair: Money): Money {
        require(replacement.currency == repair.currency)
        return Money((replacement.amount - repair.amount).max(BigDecimal.ZERO), replacement.currency)
    }
    fun perWear(purchase: Money, repair: Money, wears: Int): Money? {
        require(wears >= 0); require(purchase.currency == repair.currency)
        return if (wears == 0) null else Money((purchase.amount + repair.amount).divide(BigDecimal(wears), java.util.Currency.getInstance(purchase.currency).defaultFractionDigits, RoundingMode.HALF_UP), purchase.currency)
    }
    fun totals(expenses: List<Expense>): Map<String, BigDecimal> {
        require(expenses.groupBy { it.id }.values.all { duplicates -> duplicates.distinct().size == 1 }) { "CONFLICTING_EXPENSE_ID" }
        return expenses.distinctBy { it.id }.groupBy { it.money.currency }.mapValues { (_, entries) -> entries.fold(BigDecimal.ZERO) { total, e -> total + e.money.amount } }
    }
    fun electricity(kwh: BigDecimal, tariff: BigDecimal): BigDecimal { require(kwh >= BigDecimal.ZERO && tariff >= BigDecimal.ZERO); return (kwh * tariff).setScale(2, RoundingMode.HALF_UP) }
}
data class Expense(val id: String, val money: Money)
data class LaundryTimer(val endsAt: Long, val pausedRemaining: Long? = null) {
    fun remaining(now: Long) = (pausedRemaining ?: (endsAt - now)).coerceAtLeast(0)
    fun pause(now: Long) = copy(pausedRemaining = remaining(now))
    fun resume(now: Long) = LaundryTimer(now + remaining(now))
}
