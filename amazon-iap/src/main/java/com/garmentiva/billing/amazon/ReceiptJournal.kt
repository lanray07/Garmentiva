package com.garmentiva.billing.amazon

/** Retry work only. No journal state is a purchased entitlement or fulfilment proof. */
data class ReceiptWork(val account: String, val receipt: UnverifiedReceipt,
    val attempts: Int = 0, val nextAttemptAt: Long = 0, val deliveryRequired: Boolean = false)

interface ReceiptJournalStore {
    fun load(): List<ReceiptWork>
    fun save(work: List<ReceiptWork>)
}

class ReceiptJournal(private val sku: String, private val store: ReceiptJournalStore) {
    private fun valid(work: ReceiptWork) = work.account.matches(Regex("[a-f0-9]{64}")) &&
        work.receipt.sku == sku && listOf(work.receipt.customer, work.receipt.receiptId).all {
            it.length in 1..4096 && it.none { c -> c.code < 32 || c.code == 127 }
        } && work.attempts in 0..16 && work.nextAttemptAt >= 0
    private fun key(work: ReceiptWork) = Triple(work.account, work.receipt.customer, work.receipt.receiptId)
    private fun read(): MutableList<ReceiptWork> = store.load().also {
        check(it.size <= 64 && it.all(::valid) && it.map(::key).distinct().size == it.size)
    }.toMutableList()

    fun enqueue(account: String, receipt: UnverifiedReceipt, allowed: () -> Boolean = { true }): Unit = synchronized(gate) {
        if (!allowed()) return@synchronized
        val candidate = ReceiptWork(account, receipt); require(valid(candidate))
        val work = read(); val index = work.indexOfFirst { key(it) == key(candidate) }
        if (index >= 0) {
            val previous = work[index]
            // A delayed successful callback cannot resurrect a cancelled receipt.
            if (previous.receipt.cancelled || previous.receipt == receipt) return@synchronized
            work[index] = candidate
        } else { check(work.size < 64) { "Receipt journal full; restore is still available from Amazon" }; work += candidate }
        store.save(work)
    }
    fun due(account: String, customer: String, now: Long): List<ReceiptWork> = synchronized(gate) {
        require(now > 0)
        read().filter { it.account == account && it.receipt.customer == customer && it.nextAttemptAt <= now }.take(2)
    }
    fun defer(value: ReceiptWork, now: Long, deliveryRequired: Boolean = false): Unit = synchronized(gate) {
        require(now > 0 && now <= Long.MAX_VALUE - 3_600_000)
        val work = read(); val index = work.indexOfFirst { key(it) == key(value) }
        if (index < 0 || work[index] != value) return@synchronized // A newer cancellation supersedes this attempt.
        val attempts = (value.attempts + 1).coerceAtMost(16)
        val delay = (30_000L * (1L shl (attempts - 1).coerceAtMost(7))).coerceAtMost(3_600_000L)
        work[index] = value.copy(attempts = attempts, nextAttemptAt = now + delay,
            deliveryRequired = deliveryRequired)
        store.save(work)
    }
    fun removeRevoked(value: ReceiptWork): Unit = synchronized(gate) {
        val work = read()
        if (work.remove(value)) store.save(work)
    }
    /** Remove only the exact completed snapshot; a newer cancellation wins. */
    fun removeDelivered(value: ReceiptWork) = removeRevoked(value)
    companion object {
        private val gate = Any()
        /** Storage deletion uses the same gate as queue read/modify/write operations. */
        fun <T> atomic(action: () -> T): T = synchronized(gate, action)
    }
}
