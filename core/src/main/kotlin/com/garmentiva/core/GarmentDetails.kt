package com.garmentiva.core

import java.math.BigDecimal
import java.math.RoundingMode

enum class Fibre { COTTON, POLYESTER, WOOL, SILK, LINEN, VISCOSE, NYLON, ACRYLIC, ELASTANE, CASHMERE, DENIM, LEATHER, SUEDE, OTHER, UNKNOWN }
enum class CompositionSource { USER_ENTERED, LABEL_TRANSCRIPTION, UNKNOWN }
enum class GarmentCategory { UNKNOWN, SHIRT, T_SHIRT, TROUSERS, JEANS, DRESS, SKIRT, JUMPER, CARDIGAN, JACKET, COAT, SPORTSWEAR, UNDERWEAR, SOCKS, CHILDREN, BEDDING, TOWEL, DELICATE, FORMAL, WORKWEAR, OTHER }
data class FibreShare(val fibre: Fibre, val percent: BigDecimal? = null)
object Composition {
    fun validate(parts: List<FibreShare>) {
        require(parts.map { it.fibre }.distinct().size == parts.size) { "DUPLICATE_FIBRE" }
        require(parts.all { it.percent == null || (it.percent > BigDecimal.ZERO && it.percent <= BigDecimal("100") && it.percent.scale() <= 2) }) { "INVALID_PERCENTAGE" }
        require(knownTotal(parts) <= BigDecimal("100")) { "COMPOSITION_EXCEEDS_100" }
    }
    fun knownTotal(parts: List<FibreShare>) = parts.fold(BigDecimal.ZERO) { total, part -> total + (part.percent ?: BigDecimal.ZERO) }
    fun signature(parts: List<FibreShare>): String? {
        validate(parts)
        if (parts.isEmpty()) return null
        return parts.sortedBy { it.fibre.name }.joinToString("|") { "${it.fibre.name}:${it.percent?.stripTrailingZeros()?.toPlainString() ?: "?"}" }
    }
}
enum class RepairStatus { PLANNED, IN_PROGRESS, COMPLETED, CANCELLED }
data class CostOverview(val purchasePerWear: BigDecimal?, val totalPerWear: BigDecimal?, val currency: String?, val repairTotals: Map<String, BigDecimal>, val mixedCurrencies: Boolean)
object GarmentCosts {
    /** No FX conversion, inferred wears, hypothetical savings or duplicated expenses. */
    fun overview(purchase: Money?, repairs: List<Expense>, recordedWearDays: Int): CostOverview {
        require(recordedWearDays >= 0)
        val totals = Finances.totals(repairs)
        val mixed = purchase != null && totals.keys.any { it != purchase.currency }
        fun perWear(amount: BigDecimal): BigDecimal? = if (purchase == null || recordedWearDays == 0) null else
            amount.divide(BigDecimal(recordedWearDays), java.util.Currency.getInstance(purchase.currency).defaultFractionDigits, RoundingMode.HALF_UP)
        return CostOverview(purchase?.let { perWear(it.amount) },
            if (purchase == null || mixed) null else perWear(purchase.amount + (totals[purchase.currency] ?: BigDecimal.ZERO)),
            purchase?.currency, totals, mixed)
    }
}
