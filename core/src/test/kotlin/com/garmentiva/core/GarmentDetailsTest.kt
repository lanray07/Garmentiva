package com.garmentiva.core

import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal as D

class GarmentDetailsTest {
    @Test fun incompleteCompositionDoesNotInventRemainder() {
        val shares = listOf(FibreShare(Fibre.COTTON, D("60")), FibreShare(Fibre.POLYESTER))
        Composition.validate(shares); assertEquals(D("60"), Composition.knownTotal(shares)); assertTrue(Composition.signature(shares)!!.contains("POLYESTER:?"))
    }
    @Test fun percentagesCannotExceedOneHundred() { assertThrows(IllegalArgumentException::class.java) { Composition.validate(listOf(FibreShare(Fibre.COTTON, D("80")), FibreShare(Fibre.WOOL, D("30")))) } }
    @Test fun invalidAndDuplicateSharesReject() {
        listOf("0", "-1", "101", "0.001").forEach { value -> assertThrows(IllegalArgumentException::class.java) { Composition.validate(listOf(FibreShare(Fibre.COTTON, D(value)))) } }
        assertThrows(IllegalArgumentException::class.java) { Composition.validate(listOf(FibreShare(Fibre.COTTON), FibreShare(Fibre.COTTON))) }
    }
    @Test fun signatureIsOrderAndScaleIndependent() { assertEquals(Composition.signature(listOf(FibreShare(Fibre.COTTON, D("80.0")), FibreShare(Fibre.POLYESTER, D("20")))), Composition.signature(listOf(FibreShare(Fibre.POLYESTER, D("20.00")), FibreShare(Fibre.COTTON, D("80"))))) }
    @Test fun differentKnownCompositionRequiresLoadReview() {
        val care = Care(Wash.MACHINE, 30, Cycle.GENTLE, confirmed = true)
        val first = Candidate("a", care, "dark", "mixed", false, "COTTON:80|POLYESTER:20")
        assertFalse(LaundrySafety.machineLoad(listOf(first, first.copy(id = "b", compositionKey = "COTTON:60|POLYESTER:40"))).allowed)
        assertFalse(LaundrySafety.machineLoad(listOf(first, first.copy(id = "b", compositionKey = null))).allowed)
    }
    @Test fun costsUseOnlyRecordedWearDays() {
        val result = GarmentCosts.overview(Money(D("60"), "GBP"), listOf(Expense("repair", Money(D("15"), "GBP"))), 30)
        assertEquals(D("2.00"), result.purchasePerWear); assertEquals(D("2.50"), result.totalPerWear)
    }
    @Test fun zeroWearsAndUnknownPurchaseStayUnavailable() {
        assertNull(GarmentCosts.overview(Money(D("60"), "GBP"), emptyList(), 0).totalPerWear)
        assertNull(GarmentCosts.overview(null, emptyList(), 30).purchasePerWear)
    }
    @Test fun mixedCurrenciesAreNeverCombined() {
        val result = GarmentCosts.overview(Money(D("60"), "GBP"), listOf(Expense("r", Money(D("15"), "EUR"))), 30)
        assertTrue(result.mixedCurrencies); assertNull(result.totalPerWear); assertEquals(D("15"), result.repairTotals["EUR"])
    }
    @Test fun duplicateRepairDoesNotInflateTotals() { val e = Expense("same", Money(D("15"), "GBP")); assertEquals(D("15"), GarmentCosts.overview(null, listOf(e,e), 0).repairTotals["GBP"]) }
}
