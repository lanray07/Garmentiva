package com.garmentiva.app

import com.garmentiva.billing.amazon.UnverifiedReceipt
import org.json.JSONArray
import org.json.JSONObject

/** Authenticated recovery hints only. Parsing never produces a delivery proof. */
internal data class QaOutboxPage(val receipts: List<UnverifiedReceipt>, val next: String?) {
    companion object {
        fun parse(body: JSONObject, session: QaBillingSession, after: String?): QaOutboxPage? = runCatching {
            check(body.opt("environment") == "lat" && body.opt("account") == session.account &&
                body.has("customer") && body.opt("customer") == (session.customer ?: JSONObject.NULL) &&
                body.opt("requires_verification") == true && body.has("next"))
            val rows = body.opt("receipts") as? JSONArray ?: return null
            check(rows.length() <= 1)
            val receipts = (0 until rows.length()).map { index ->
                val row = rows.getJSONObject(index)
                check(row.length() == 2 && row.opt("sku") == QaBillingTransport.SKU)
                val receipt = row.opt("receipt") as? String ?: return null
                check(validId(receipt) && receipt != after)
                UnverifiedReceipt(checkNotNull(session.customer), receipt, QaBillingTransport.SKU, false)
            }
            val next = if (body.isNull("next")) null else body.opt("next") as? String ?: return null
            check(next == null || (receipts.size == 1 && next == receipts.single().receiptId))
            QaOutboxPage(receipts, next)
        }.getOrNull()

        fun validId(value: String) = value.length in 1..4096 && value.isNotBlank() &&
            value.none { it.code < 32 || it.code == 127 }
    }
}
