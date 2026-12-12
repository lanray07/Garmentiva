package com.garmentiva.app

import androidx.test.platform.app.InstrumentationRegistry
import com.garmentiva.billing.amazon.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** Schema/queue fixtures are synthetic. The final case uses the real unbound QA owner. */
class QaOutboxRecoveryTest {
    private val owner = QaBillingSession("a".repeat(64), "synthetic-customer")
    private fun body(receipt: String? = "synthetic-receipt") = JSONObject()
        .put("environment", "lat").put("account", owner.account).put("customer", owner.customer)
        .put("requires_verification", true).put("next", JSONObject.NULL)
        .put("receipts", JSONArray().also { rows -> receipt?.let {
            rows.put(JSONObject().put("receipt", it).put("sku", QaBillingTransport.SKU))
        } })

    @Test fun recoveredHintsAreDurableRetryWorkWithoutDeliveryProof() {
        val page = checkNotNull(QaOutboxPage.parse(body().put("next", "synthetic-receipt"), owner, null))
        assertEquals("synthetic-receipt", page.next)
        val store = object : ReceiptJournalStore {
            var work = emptyList<ReceiptWork>()
            override fun load() = work
            override fun save(work: List<ReceiptWork>) { this.work = work }
        }
        val journal = ReceiptJournal(QaBillingTransport.SKU, store)
        page.receipts.forEach { journal.enqueue(owner.account, it) }
        val staged = store.load().single()
        assertFalse(staged.deliveryRequired)
        journal.defer(staged, 1000)
        page.receipts.forEach { journal.enqueue(owner.account, it) }
        assertEquals(1, store.load().single().attempts) // Restart/page replay cannot reset backoff.
        assertTrue(ReceiptJournal(QaBillingTransport.SKU, store).due(owner.account, owner.customer!!, 1001).isEmpty())
        assertTrue(journal.due("b".repeat(64), owner.customer!!, 999_999).isEmpty())
    }

    @Test fun foreignIdentityEnvironmentOrUnboundHintsAreRejected() {
        for (patch in listOf("account" to "b".repeat(64), "customer" to "other",
            "environment" to "production", "requires_verification" to false,
            "requires_verification" to "true")) {
            assertNull(QaOutboxPage.parse(body().put(patch.first, patch.second), owner, null))
        }
        assertNull(QaOutboxPage.parse(body().put("customer", JSONObject.NULL), owner.copy(customer = null), null))
        assertNotNull(QaOutboxPage.parse(body(null).put("customer", JSONObject.NULL), owner.copy(customer = null), null))
    }

    @Test fun malformedOversizedOrNonProgressingPagesCannotStageWork() {
        for (receipt in listOf("", " ", "r".repeat(4097), "r\nprivate"))
            assertNull(QaOutboxPage.parse(body(receipt), owner, null))
        assertNull(QaOutboxPage.parse(body().put("next", "foreign-cursor"), owner, null))
        assertNull(QaOutboxPage.parse(body(), owner, "synthetic-receipt"))
        assertNull(QaOutboxPage.parse(body().put("next", 1), owner, null))
        val missing = body(); missing.remove("next")
        assertNull(QaOutboxPage.parse(missing, owner, null))
        val large = body(); large.getJSONArray("receipts").put(large.getJSONArray("receipts").get(0))
        assertNull(QaOutboxPage.parse(large, owner, null))
        val wrongSku = body(); wrongSku.getJSONArray("receipts").getJSONObject(0).put("sku", "other")
        assertNull(QaOutboxPage.parse(wrongSku, owner, null))
    }

    @Test fun cancellationTombstoneAndLogoutFenceSurviveRecoveryReplay() {
        val page = checkNotNull(QaOutboxPage.parse(body(), owner, null))
        val store = object : ReceiptJournalStore {
            var work = emptyList<ReceiptWork>()
            override fun load() = work
            override fun save(work: List<ReceiptWork>) { this.work = work }
        }
        val journal = ReceiptJournal(QaBillingTransport.SKU, store)
        val receipt = page.receipts.single()
        journal.enqueue(owner.account, receipt.copy(cancelled = true))
        journal.enqueue(owner.account, receipt)
        assertTrue(store.load().single().receipt.cancelled)
        store.save(emptyList())
        journal.enqueue(owner.account, receipt) { false }
        assertTrue(store.load().isEmpty())
    }

    @Test fun liveAuthenticatedUnboundOutboxReturnsNoReceiptOrCursor() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName == "com.garmentiva.app.qa")
        check(context.getString(R.string.qa_lwa_client_id) == LiveAuthSetupTest.CLIENT)
        check(context.getString(R.string.qa_lat_base_uri).trimEnd('/') == LiveAuthSetupTest.ORIGIN)
        val credential = checkNotNull(QaBillingCredential.capture(context)) { "Real QA sign-in must be completed first" }
        val transport = QaBillingTransport()
        val session = checkNotNull(transport.session(credential))
        check(session.customer == null) { "Requires existing unbound QA account" }
        val page = checkNotNull(transport.outbox(credential, session))
        assertTrue(page.receipts.isEmpty()); assertNull(page.next)
        assertTrue(credential.current())
    }
}
