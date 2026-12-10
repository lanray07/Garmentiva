package com.garmentiva.core

import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class SafetyTest {
    private fun machine(temp: Int = 40) = Care(Wash.MACHINE, temp, Cycle.NORMAL, confirmed = true)
    private fun item(id: String, care: Care = machine(), colour: String = "dark", fabric: String = "cotton", separate: Boolean = false) = Candidate(id, care, colour, fabric, separate)
    private fun gbp(amount: String) = Money(BigDecimal(amount), "GBP")
    @Test fun lowerMaximumWins() { assertEquals(30, LaundrySafety.machineLoad(listOf(item("a", machine(30)), item("b"))).maxCelsius) }
    @Test fun handWashIsSeparate() { assertFalse(LaundrySafety.machineLoad(listOf(item("a", machine().copy(wash = Wash.HAND)), item("b"))).allowed) }
    @Test fun doNotWashNeverEntersMachineLoad() { assertFalse(LaundrySafety.machineLoad(listOf(item("a", machine().copy(wash = Wash.DO_NOT_WASH)))).allowed) }
    @Test fun professionalOnlyNeverEntersMachineLoad() { assertFalse(LaundrySafety.machineLoad(listOf(item("a", machine().copy(wash = Wash.PROFESSIONAL_ONLY)))).allowed) }
    @Test fun unknownDoesNotInventSettings() { val result = LaundrySafety.machineLoad(listOf(item("a", Care()))); assertFalse(result.allowed); assertNull(result.maxCelsius) }
    @Test fun conflictingLabelsBlock() { assertFalse(LaundrySafety.machineLoad(listOf(item("a", machine().copy(conflict = true)))).allowed) }
    @Test fun noTumbleRestrictionStaysEnforced() { assertFalse(LaundrySafety.canTumble(machine().copy(tumble = Restriction.FORBIDDEN))) }
    @Test fun unknownTumbleStaysUnknown() { assertFalse(LaundrySafety.canTumble(machine())) }
    @Test fun userMustConfirm() { assertThrows(IllegalArgumentException::class.java) { RecognitionReview.confirm(RecognitionResult(Review.AWAITING_CONFIRMATION), machine(), false) } }
    @Test fun unsupportedImagesProduceNoInstructions() { val recognizer = UnavailableRecognizer(); listOf(byteArrayOf(), byteArrayOf(1,2,3), ByteArray(4096)).forEach { val result = recognizer.recognize(it); assertEquals(Review.UNSUPPORTED, result.state); assertTrue(result.suggestions.isEmpty()) } }
    @Test fun unknownTemperatureBlocks() { assertFalse(LaundrySafety.machineLoad(listOf(item("a", machine().copy(maxCelsius = null)))).allowed) }
    @Test fun unknownCycleBlocks() { assertFalse(LaundrySafety.machineLoad(listOf(item("a", machine().copy(cycle = null)))).allowed) }
    @Test fun strictestCycleWins() { assertEquals(Cycle.VERY_GENTLE, LaundrySafety.machineLoad(listOf(item("a"), item("b", machine().copy(cycle = Cycle.VERY_GENTLE)))).cycle) }
    @Test fun colourBleedingSeparates() { assertFalse(LaundrySafety.machineLoad(listOf(item("a", separate = true), item("b"))).allowed) }
    @Test fun differentColoursSeparate() { assertFalse(LaundrySafety.machineLoad(listOf(item("a"), item("b", colour = "white"))).allowed) }
    @Test fun differentFabricsNeedReview() { assertFalse(LaundrySafety.machineLoad(listOf(item("a"), item("b", fabric = "wool"))).allowed) }
    @Test fun specialManufacturerNotesBlockGenericPlan() { assertFalse(LaundrySafety.machineLoad(listOf(item("a", machine().copy(specialInstructions = "wash inside out")))).allowed) }
    @Test fun duplicateGarmentsBlock() { assertFalse(LaundrySafety.machineLoad(listOf(item("a"), item("a"))).allowed) }
    @Test fun emptySelectionBlocks() { assertFalse(LaundrySafety.machineLoad(emptyList()).allowed) }
    @Test fun invalidTemperatureBlocks() { (listOf(-1, 0, 96, 100)).forEach { assertFalse(LaundrySafety.machineLoad(listOf(item("a", machine(it)))).allowed) } }
    @Test fun bleachAmmoniaRejected() { assertEquals(StainDecision.DO_NOT_MIX, StainSafety.assess(machine(), true, setOf(Product.BLEACH, Product.AMMONIA), false)) }
    @Test fun bleachAcidRejected() { assertEquals(StainDecision.DO_NOT_MIX, StainSafety.assess(machine(), true, setOf(Product.BLEACH, Product.ACID), false)) }
    @Test fun allMixturesRejected() { Product.entries.filter { it != Product.NONE }.forEach { a -> Product.entries.filter { it != Product.NONE && it != a }.forEach { b -> assertEquals(StainDecision.DO_NOT_MIX, StainSafety.assess(machine(), true, setOf(a,b), false)) } } }
    @Test fun unknownFabricDefersTreatment() { assertEquals(StainDecision.CHECK_MANUFACTURER, StainSafety.assess(machine(), false, emptySet(), false)) }
    @Test fun previousTreatmentBlocksAnotherProduct() { assertEquals(StainDecision.PREVIOUS_TREATMENT_REVIEW, StainSafety.assess(machine(), true, setOf(Product.DETERGENT), true)) }
    @Test fun forbiddenWashDefersToProfessional() { assertEquals(StainDecision.PROFESSIONAL_HELP, StainSafety.assess(machine().copy(wash = Wash.DO_NOT_WASH), true, emptySet(), false)) }
    @Test fun repairSavingsAreEstimate() { assertEquals(BigDecimal("65"), Finances.potentialAvoided(gbp("80"), gbp("15")).amount) }
    @Test fun noNegativeSavings() { assertEquals(0, Finances.potentialAvoided(gbp("10"), gbp("15")).amount.compareTo(BigDecimal.ZERO)) }
    @Test fun purchasePerWear() { assertEquals(BigDecimal("2.00"), Finances.perWear(gbp("60"), gbp("0"), 30)!!.amount) }
    @Test fun totalPerWear() { assertEquals(BigDecimal("2.50"), Finances.perWear(gbp("60"), gbp("15"), 30)!!.amount) }
    @Test fun zeroWearIsUnavailable() { assertNull(Finances.perWear(gbp("60"), gbp("0"), 0)) }
    @Test fun energyCost() { assertEquals(BigDecimal("0.20"), Finances.electricity(BigDecimal("0.8"), BigDecimal("0.25"))) }
    @Test fun linkedExpenseNotDoubleCounted() { val e = Expense("repair-1", gbp("12")); assertEquals(BigDecimal("12"), Finances.totals(listOf(e,e))["GBP"]) }
    @Test fun currenciesStaySeparate() { val total = Finances.totals(listOf(Expense("1", gbp("30")), Expense("2", Money(BigDecimal("45"), "EUR")))); assertEquals(2, total.size); assertEquals(BigDecimal("30"), total["GBP"]); assertEquals(BigDecimal("45"), total["EUR"]) }
    @Test fun mixedCurrencyComparisonRejected() { assertThrows(IllegalArgumentException::class.java) { Finances.potentialAvoided(gbp("80"), Money(BigDecimal("15"), "EUR")) } }
    @Test fun negativeMoneyRejected() { assertThrows(IllegalArgumentException::class.java) { gbp("-1") } }
    @Test fun oversizedExponentMoneyRejected() { assertThrows(IllegalArgumentException::class.java) { gbp("1E1000") } }
    @Test fun conflictingDuplicateExpensesRejected() { assertThrows(IllegalArgumentException::class.java) { Finances.totals(listOf(Expense("same", gbp("12")), Expense("same", gbp("13")))) } }
    @Test fun currencyPrecisionValidated() { assertThrows(IllegalArgumentException::class.java) { Money(BigDecimal("1.01"), "JPY") }; assertThrows(IllegalArgumentException::class.java) { gbp("1.001") } }
    @Test fun timerReconstructsFromTimestamp() { val end = 1000000L; assertEquals(400000L, LaundryTimer(end).remaining(600000)); assertEquals(0L, LaundryTimer(end).remaining(2000000)) }
    @Test fun timerPauseResume() { val paused = LaundryTimer(1000).pause(400); assertEquals(600L, paused.remaining(2000)); assertEquals(3600L, paused.resume(3000).endsAt) }
    @Test fun confirmedCareRetainsUnknownRestrictions() { val confirmed = RecognitionReview.confirm(RecognitionResult(Review.UNSUPPORTED), Care(wash = Wash.DO_NOT_WASH), true); assertEquals(Restriction.UNKNOWN, confirmed.bleach); assertEquals(Wash.DO_NOT_WASH, confirmed.wash) }
}
