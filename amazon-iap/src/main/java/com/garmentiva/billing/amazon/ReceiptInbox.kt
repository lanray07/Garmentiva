package com.garmentiva.billing.amazon

/** Raw store receipts awaiting authenticated server verification; never entitlements. */
data class UnverifiedReceipt(val customer: String, val receiptId: String, val sku: String, val cancelled: Boolean)

class ReceiptInbox(private val sku: String) {
    var customer: String? = null
        private set
    private val receipts = mutableMapOf<String, UnverifiedReceipt>()
    @Synchronized fun switchCustomer(value: String?) {
        if (value != customer) receipts.clear()
        customer = value?.takeIf { it.isNotBlank() }
    }
    @Synchronized fun accept(value: UnverifiedReceipt): Boolean {
        if (value.customer != customer || value.customer.isBlank() || value.sku != sku || value.receiptId.isBlank()) return false
        val previous = receipts[value.receiptId]
        if (previous?.cancelled == true && !value.cancelled) return false
        if (previous == value) return false
        receipts[value.receiptId] = value
        return true
    }
    @Synchronized fun pending(): List<UnverifiedReceipt> = receipts.values.toList()
    @Synchronized fun containsCurrent(value: UnverifiedReceipt): Boolean =
        value.customer == customer && receipts[value.receiptId] == value
}

/** One explicit restore attempt, shared across its pages. Replays current raw
 * receipts once per attempt, while preserving the shared cancellation tombstone.
 * Correlation identifies the caller's preflight; it is never ownership proof. */
class ReceiptRestoreBatch(val customer: String, val correlation: String?, sku: String) {
    private val observed = ReceiptInbox(sku).apply { switchCustomer(this@ReceiptRestoreBatch.customer) }
    init {
        require(customer.isNotBlank())
        require(correlation == null || correlation.matches(Regex("[A-Za-z0-9_-]{1,64}")))
    }
    fun accept(value: UnverifiedReceipt, shared: ReceiptInbox): Boolean {
        if (shared.customer != customer || value.customer != customer) return false
        shared.accept(value)
        return shared.containsCurrent(value) && observed.accept(value)
    }
}
