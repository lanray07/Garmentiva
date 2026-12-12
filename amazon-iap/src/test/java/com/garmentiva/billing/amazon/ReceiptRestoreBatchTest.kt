package com.garmentiva.billing.amazon

import org.junit.Assert.*
import org.junit.Test

/** Synthetic SDK-input sequencing, not Amazon purchase or account ownership proof. */
class ReceiptRestoreBatchTest {
    private val receipt = UnverifiedReceipt("customer", "receipt", "sku", false)
    private fun inbox() = ReceiptInbox("sku").apply { switchCustomer("customer") }
    @Test fun newExplicitRestoreReplaysTheSameUnverifiedReceipt() {
        val shared = inbox()
        assertTrue(shared.accept(receipt))
        val first = ReceiptRestoreBatch("customer", "preflight-1", "sku")
        assertTrue(first.accept(receipt, shared))
        assertFalse(first.accept(receipt, shared))
        val next = ReceiptRestoreBatch("customer", "preflight-2", "sku")
        assertTrue(next.accept(receipt, shared))
        assertEquals("preflight-1", first.correlation)
        assertEquals("preflight-2", next.correlation)
        assertEquals(1, shared.pending().size)
    }
    @Test fun cancellationSurvivesNewRestoreAndCannotBecomeSuccess() {
        val shared = inbox()
        assertTrue(shared.accept(receipt.copy(cancelled = true)))
        val attempt = ReceiptRestoreBatch("customer", "later", "sku")
        assertFalse(attempt.accept(receipt, shared))
        assertTrue(attempt.accept(receipt.copy(cancelled = true), shared))
        assertFalse(attempt.accept(receipt.copy(cancelled = true), shared))
        assertTrue(shared.pending().single().cancelled)
    }
    @Test fun cancellationWithinPaginationSupersedesEarlierSuccess() {
        val shared = inbox(); val attempt = ReceiptRestoreBatch("customer", "pages", "sku")
        assertTrue(attempt.accept(receipt, shared))
        assertTrue(attempt.accept(receipt.copy(cancelled = true), shared))
        assertFalse(attempt.accept(receipt, shared))
    }
    @Test fun customerAndProductChangesCannotEnterThePriorAttempt() {
        val shared = inbox(); val attempt = ReceiptRestoreBatch("customer", "bound", "sku")
        assertFalse(attempt.accept(receipt.copy(sku = "foreign"), shared))
        assertFalse(attempt.accept(receipt.copy(customer = "other"), shared))
        shared.switchCustomer("other")
        assertFalse(attempt.accept(receipt, shared))
        assertTrue(shared.pending().isEmpty())
    }
    @Test fun malformedCorrelationCannotBeUsedAsCallbackContext() {
        for (bad in listOf("", "with spaces", "line\nbreak", "a".repeat(65)))
            assertThrows(IllegalArgumentException::class.java) { ReceiptRestoreBatch("customer", bad, "sku") }
        assertNull(ReceiptRestoreBatch("customer", null, "sku").correlation)
    }
}
