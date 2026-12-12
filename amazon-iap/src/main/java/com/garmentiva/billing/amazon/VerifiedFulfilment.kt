package com.garmentiva.billing.amazon

/** Identity-matched proof from an authenticated HTTPS verifier.
 * The QA adapter constructs this only after matching server account/customer,
 * receipt, SKU and environment. Raw SDK JSON is never a delivery proof.
 */
data class VerifiedDelivery(val receipt: String, val sku: String, val account: String,
    val customer: String, val environment: String)

/** Coordinates delivery BEFORE acknowledgement. The server outbox is the durable
 * source of pending work. A missing ack retries delivery idempotently after restart.
 * Call off the UI thread; an SDK notifier implementation must marshal to main.
 * No production implementation is installed until authenticated transport, actual
 * Premium delivery and customer identity binding have been independently tested.
 */
class VerifiedFulfilment(
    private val sku: String,
    private val environment: String,
    private val identity: () -> Pair<String, String>?, // authenticated account / SDK customer
    private val verify: (String) -> VerifiedDelivery?,
    private val deliverDurably: (VerifiedDelivery) -> Boolean,
    private val notifyFulfilled: (String) -> Unit,
    private val acknowledge: (String) -> Unit,
) {
    enum class Result { BLOCKED, RETRY, CLIENT_REPORTED }

    init { require(environment in setOf("sandbox", "lat", "production")) }

    @Synchronized fun process(receipt: UnverifiedReceipt): Result {
        val owner = identity() ?: return Result.BLOCKED
        if (receipt.cancelled || receipt.sku != sku || receipt.customer != owner.second || receipt.receiptId.isBlank())
            return Result.BLOCKED
        return try {
            val verified = verify(receipt.receiptId) ?: return Result.RETRY
            fun stillBound() = identity() == owner
            if (!stillBound() || verified.account != owner.first || verified.customer != owner.second ||
                verified.receipt != receipt.receiptId || verified.sku != sku || verified.environment != environment)
                return Result.BLOCKED
            if (!deliverDurably(verified)) return Result.RETRY
            if (!stillBound()) return Result.BLOCKED
            // A void SDK call is NOT confirmation of receipt by Amazon.
            notifyFulfilled(receipt.receiptId)
            if (!stillBound()) return Result.BLOCKED
            acknowledge(receipt.receiptId)
            Result.CLIENT_REPORTED
        } catch (_: Exception) {
            // Server outbox remains pending when delivery, notify or ack fails.
            Result.RETRY
        }
    }
}
