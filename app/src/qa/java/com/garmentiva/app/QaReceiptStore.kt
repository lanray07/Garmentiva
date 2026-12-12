package com.garmentiva.app

import android.content.Context
import com.garmentiva.billing.amazon.*
import org.json.JSONArray
import org.json.JSONObject

/** All read/modify/write operations share a lock, including logout and session refresh. */
internal class QaReceiptStore(context: Context, namespace: String = "billing") : ReceiptJournalStore {
    private val encrypted = QaEncryptedStore(context, namespace)
    override fun load(): List<ReceiptWork> = synchronized(lock) {
        val rows = encrypted.read()?.optJSONArray("work") ?: JSONArray()
        check(rows.length() <= 64)
        (0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index)
            ReceiptWork(row.getString("account"), UnverifiedReceipt(row.getString("customer"), row.getString("receipt"),
                row.getString("sku"), row.getBoolean("cancelled")), row.getInt("attempts"), row.getLong("next"), row.getBoolean("deliveryRequired"))
        }
    }
    override fun save(work: List<ReceiptWork>) = synchronized(lock) {
        check(work.size <= 64)
        val root = encrypted.read() ?: JSONObject()
        val rows = JSONArray()
        work.forEach { value -> rows.put(JSONObject().put("account", value.account).put("customer", value.receipt.customer)
            .put("receipt", value.receipt.receiptId).put("sku", value.receipt.sku).put("cancelled", value.receipt.cancelled)
            .put("attempts", value.attempts).put("next", value.nextAttemptAt).put("deliveryRequired", value.deliveryRequired)) }
        encrypted.write(root.put("work", rows))
    }
    fun clear() = ReceiptJournal.atomic { synchronized(lock) { encrypted.clear() } }
    companion object { private val lock = Any() }
}
