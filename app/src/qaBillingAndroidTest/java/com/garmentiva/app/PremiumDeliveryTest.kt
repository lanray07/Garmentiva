package com.garmentiva.app

import androidx.test.platform.app.InstrumentationRegistry
import com.garmentiva.billing.amazon.*
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject

/** Actual Android encryption and delivery protocol with synthetic verifier/notifier.
 * Never calls the Amazon purchase, RVS or FULFILLED services; never unlocks the app.
 */
class PremiumDeliveryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val proof = VerifiedDelivery("synthetic-not-a-store-receipt", QaBillingTransport.SKU,
        "a".repeat(64), "synthetic-customer", "lat")
    @Test fun testDeletionRequiresExactAuthenticatedProtocolReply() {
        val transport = QaBillingTransport()
        fun reply(status: Int = 200, state: Any = "DELETED", environment: Any = "lat") =
            QaBillingTransport.Reply(status, JSONObject().put("state", state).put("environment", environment))
        assertTrue(transport.deletionConfirmed(reply()))
        for (status in listOf(202, 204, 302, 401, 403, 429, 503)) assertFalse(transport.deletionConfirmed(reply(status)))
        for (state in listOf("PENDING", "deleted", true)) assertFalse(transport.deletionConfirmed(reply(state = state)))
        for (environment in listOf("production", "sandbox", true)) assertFalse(transport.deletionConfirmed(reply(environment = environment)))
        assertFalse(transport.deletionConfirmed(QaBillingTransport.Reply(200, JSONObject().put("state", "DELETED"))))
        assertFalse(transport.deletionConfirmed(reply().also { it.body.put("account", "unexpected") }))
    }
    private fun <T> store(action: (PremiumDeliveryStore, String) -> T): T {
        check(context.packageName == "com.garmentiva.app.qa")
        val namespace = "premium_delivery_test"
        val store = PremiumDeliveryStore(context, namespace)
        return try { action(store, namespace) } finally { store.clear() }
    }
    @Test fun deliveryPersistsEncryptedAndIsIdempotent() = store { store, namespace ->
        assertNull(store.read())
        assertTrue(store.deliver(proof) { true }); assertTrue(store.deliver(proof) { true })
        assertEquals(proof, PremiumDeliveryStore(context, namespace).read())
        val raw = context.getSharedPreferences("qa_${namespace}_encrypted", 0).getString("session", null)!!
        assertFalse(raw.contains(proof.receipt)); assertFalse(raw.contains(proof.customer)); assertFalse(raw.contains(proof.account))
        store.clear(); assertNull(store.read())
    }
    @Test fun wrongEnvironmentSkuAndSignedOutOwnerNeverDeliver() = store { store, _ ->
        assertFalse(store.deliver(proof) { false })
        assertFalse(store.deliver(proof.copy(environment = "sandbox")) { true })
        assertFalse(store.deliver(proof.copy(sku = "foreign")) { true })
        assertNull(store.read())
    }
    @Test fun logoutDuringCommitCannotCreateAnAccessLease() = store { store, _ ->
        var calls = 0
        assertFalse(store.deliver(proof) { ++calls == 1 })
        // A committed row is a recovery hint, never permission to export.
        assertEquals(proof, store.read())
        assertFalse(PremiumAccessLease().active(proof.account, proof.customer, 1000))
    }
    @Test fun leaseExpiresAndCannotCrossAccountsCustomersOrClockReversal() {
        val lease = PremiumAccessLease()
        assertFalse(lease.active(proof.account, proof.customer, 1000))
        lease.deliver(proof, 1000)
        assertTrue(lease.active(proof.account, proof.customer, 1000))
        assertFalse(lease.active("b".repeat(64), proof.customer, 1001))
        assertFalse(lease.active(proof.account, "foreign", 1001))
        assertFalse(lease.active(proof.account, proof.customer, 999))
        assertFalse(lease.active(proof.account, proof.customer, 181000))
        lease.clear(); assertFalse(lease.active(proof.account, proof.customer, 1001))
    }
    @Test fun durableDeliveryPrecedesNotifierAndFailedAckRetriesIdempotently() = store { store, _ ->
        val events = mutableListOf<String>(); var failAck = true
        val runner = VerifiedFulfilment(proof.sku, "lat", { proof.account to proof.customer }, { proof },
            { events += "deliver"; store.deliver(it) { true } },
            { assertEquals(proof, store.read()); events += "notify" },
            { events += "ack"; if (failAck) error("synthetic interruption") })
        val raw = UnverifiedReceipt(proof.customer, proof.receipt, proof.sku, false)
        assertEquals(VerifiedFulfilment.Result.RETRY, runner.process(raw))
        assertEquals(listOf("deliver", "notify", "ack"), events)
        failAck = false; events.clear()
        assertEquals(VerifiedFulfilment.Result.CLIENT_REPORTED, runner.process(raw))
        assertEquals(listOf("deliver", "notify", "ack"), events)
        assertEquals(proof, store.read())
    }
    @Test fun failedDeliveryAndChangedOwnerNeverNotify() = store { store, _ ->
        var owner: Pair<String,String>? = proof.account to proof.customer
        var notified = false
        val runner = VerifiedFulfilment(proof.sku, "lat", { owner }, { proof },
            { store.deliver(it) { owner = null; false } }, { notified = true }, { fail("must not acknowledge") })
        assertEquals(VerifiedFulfilment.Result.RETRY,
            runner.process(UnverifiedReceipt(proof.customer, proof.receipt, proof.sku, false)))
        assertFalse(notified); assertNull(store.read())
    }
    @Test fun reportedReceiptRecoveryRequiresFreshMatchingProofAndStrictPendingFlag() {
        val transport = QaBillingTransport()
        val session = QaBillingSession(proof.account, proof.customer)
        val raw = UnverifiedReceipt(proof.customer, proof.receipt, proof.sku, false)
        fun body(pending: Any = false) = JSONObject().put("state", "ACTIVE").put("environment", "lat")
            .put("account", proof.account).put("customer", proof.customer).put("receipt", proof.receipt)
            .put("sku", proof.sku).put("fulfilment_pending", pending)
        fun parse(value: JSONObject) = transport.parseVerification(QaBillingTransport.Reply(200, value), session, raw)
        val reported = parse(body())
        assertEquals(QaBillingTransport.Decision.DELIVERY_REQUIRED, reported.decision)
        assertEquals(proof, reported.delivery); assertFalse(reported.fulfilmentPending)
        assertTrue(parse(body(true)).fulfilmentPending)
        assertEquals(QaBillingTransport.Decision.RETRY, parse(body("false")).decision)
        val missing = body().apply { remove("fulfilment_pending") }
        assertEquals(QaBillingTransport.Decision.RETRY, parse(missing).decision)
        for ((key, value) in listOf("account" to "foreign", "customer" to "foreign", "receipt" to "foreign",
            "sku" to "foreign", "environment" to "production"))
            assertEquals(QaBillingTransport.Decision.RETRY, parse(body().put(key, value)).decision)
    }
}
