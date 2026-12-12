package com.garmentiva.app

import android.content.Context
import android.os.SystemClock
import com.garmentiva.billing.amazon.*
import org.json.JSONObject

/** Durable delivery of the LAT CSV capability. A stored row alone never authorizes access.
 * The short process-local lease is created only after fresh authenticated verification.
 * Restart, logout, account switch, clock reversal or expiry require re-verification.
 */
internal class PremiumDeliveryStore(context: Context, namespace: String = "premium_delivery") {
    private val encrypted = QaEncryptedStore(context, namespace)
    fun deliver(value: VerifiedDelivery, allowed: () -> Boolean): Boolean = ReceiptJournal.atomic {
        if (!allowed() || value.environment != "lat" || value.sku != QaBillingTransport.SKU) return@atomic false
        val record = JSONObject().put("account", value.account).put("customer", value.customer)
            .put("receipt", value.receipt).put("sku", value.sku).put("environment", value.environment)
            .put("capability", "csv-reports-v1")
        encrypted.write(record)
        allowed() && read() == value
    }
    fun read(): VerifiedDelivery? = ReceiptJournal.atomic {
        val row = encrypted.read() ?: return@atomic null
        check(row.getString("capability") == "csv-reports-v1")
        VerifiedDelivery(row.getString("receipt"), row.getString("sku"), row.getString("account"),
            row.getString("customer"), row.getString("environment"))
    }
    fun clear() = ReceiptJournal.atomic { encrypted.clear() }
}

internal class PremiumAccessLease {
    private var proof: VerifiedDelivery? = null
    private var start = 0L
    @Synchronized fun deliver(value: VerifiedDelivery, verifiedSince: Long) {
        proof = value; start = verifiedSince
    }
    @Synchronized fun active(account: String?, customer: String?, now: Long = SystemClock.elapsedRealtime()): Boolean =
        proof?.let { it.environment == "lat" && it.sku == QaBillingTransport.SKU && it.account == account &&
            it.customer == customer && now >= start && now - start < 180_000 } == true
    @Synchronized fun clear() { proof = null; start = 0 }
}
