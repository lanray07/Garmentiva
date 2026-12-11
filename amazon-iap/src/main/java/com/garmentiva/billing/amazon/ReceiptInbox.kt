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
}
