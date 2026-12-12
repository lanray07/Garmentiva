package com.garmentiva.billing.amazon

import org.junit.Assert.*
import org.junit.Test

class ReceiptJournalTest {
    private val account = "a".repeat(64)
    private val receipt = UnverifiedReceipt("customer", "receipt", "sku", false)
    private class Store : ReceiptJournalStore {
        var work = emptyList<ReceiptWork>()
        override fun load() = work.toList()
        override fun save(work: List<ReceiptWork>) { this.work = work.toList() }
    }
    @Test fun restartRecoversOnlyMatchingOwnerAndCustomer() {
        val store = Store(); ReceiptJournal("sku", store).enqueue(account, receipt)
        val restarted = ReceiptJournal("sku", store)
        assertEquals(1, restarted.due(account, "customer", 1000).size)
        assertTrue(restarted.due("b".repeat(64), "customer", 1000).isEmpty())
        assertTrue(restarted.due(account, "other", 1000).isEmpty())
    }
    @Test fun duplicatesCannotResetBackoff() {
        val store = Store(); val queue = ReceiptJournal("sku", store)
        queue.enqueue(account, receipt); queue.defer(queue.due(account, "customer", 1000).single(), 1000)
        queue.enqueue(account, receipt)
        assertTrue(queue.due(account, "customer", 30_999).isEmpty())
        assertEquals(1, queue.due(account, "customer", 31_000).size)
    }
    @Test fun staleAttemptCannotOverwriteNewCancellation() {
        val store = Store(); val queue = ReceiptJournal("sku", store)
        queue.enqueue(account, receipt); val old = queue.due(account, "customer", 1000).single()
        queue.enqueue(account, receipt.copy(cancelled = true)); queue.defer(old, 2000); queue.removeRevoked(old)
        queue.enqueue(account, receipt)
        assertTrue(queue.due(account, "customer", 2000).single().receipt.cancelled)
    }
    @Test fun verifiedButUndeliveredWorkSurvivesWithoutAcknowledgement() {
        val store = Store(); val queue = ReceiptJournal("sku", store)
        queue.enqueue(account, receipt); queue.defer(queue.due(account, "customer", 1000).single(), 1000, true)
        assertTrue(ReceiptJournal("sku", store).due(account, "customer", 31_000).single().deliveryRequired)
        assertEquals(1, store.work.size)
    }
    @Test fun storageFailureCannotAppearAsDurableWork() {
        val store = object : ReceiptJournalStore {
            override fun load() = emptyList<ReceiptWork>()
            override fun save(work: List<ReceiptWork>) { throw IllegalStateException("storage unavailable") }
        }
        assertThrows(IllegalStateException::class.java) { ReceiptJournal("sku", store).enqueue(account, receipt) }
    }
    @Test fun rejectsOverflowCorruptionAndForeignProduct() {
        val store = Store(); val queue = ReceiptJournal("sku", store)
        assertThrows(IllegalArgumentException::class.java) { queue.enqueue(account, receipt.copy(sku = "foreign")) }
        assertThrows(IllegalArgumentException::class.java) { queue.enqueue("invalid", receipt) }
        repeat(64) { queue.enqueue(account, receipt.copy(receiptId = "r$it")) }
        assertThrows(IllegalStateException::class.java) { queue.enqueue(account, receipt) }
        store.work = listOf(ReceiptWork(account, receipt, attempts = -1))
        assertThrows(IllegalStateException::class.java) { queue.due(account, "customer", 1000) }
    }
}
