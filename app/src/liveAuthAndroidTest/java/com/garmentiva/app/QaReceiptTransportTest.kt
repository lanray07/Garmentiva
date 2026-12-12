package com.garmentiva.app

import android.content.Context
import android.util.Base64
import androidx.test.platform.app.InstrumentationRegistry
import com.garmentiva.billing.amazon.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.security.GeneralSecurityException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import android.net.Uri
import net.openid.appauth.*

/** Real Keystore/persistence and HTTPS checks; no synthetic receipt becomes a benefit. */
class QaReceiptTransportTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext.also {
        check(it.packageName == "com.garmentiva.app.qa")
    }
    private fun fixture(action: (QaReceiptStore) -> Unit) {
        val prefs = context.getSharedPreferences("qa_billing_test_encrypted", Context.MODE_PRIVATE)
        val saved = prefs.getString("session", null)
        try {
            check(prefs.edit().remove("session").commit())
            action(QaReceiptStore(context, "billing_test"))
        } finally {
            val edit = prefs.edit()
            if (saved == null) edit.remove("session") else edit.putString("session", saved)
            check(edit.commit())
        }
    }
    @Test fun encryptedReceiptWorkSurvivesReconstructionWithoutPlaintext() = fixture { store ->
        val receipt = UnverifiedReceipt("synthetic-customer", "synthetic-receipt-private", QaBillingTransport.SKU, false)
        ReceiptJournal(QaBillingTransport.SKU, store).enqueue("a".repeat(64), receipt)
        val ciphertext = context.getSharedPreferences("qa_billing_test_encrypted", Context.MODE_PRIVATE).getString("session", "")!!
        assertFalse(ciphertext.contains(receipt.customer)); assertFalse(ciphertext.contains(receipt.receiptId))
        val restarted = ReceiptJournal(QaBillingTransport.SKU, QaReceiptStore(context, "billing_test"))
        assertEquals(receipt, restarted.due("a".repeat(64), receipt.customer, 1000).single().receipt)
        assertTrue(restarted.due("b".repeat(64), receipt.customer, 1000).isEmpty())
        assertTrue(restarted.due("a".repeat(64), "different-customer", 1000).isEmpty())
    }
    @Test fun ciphertextTamperingCannotProduceReceiptWork() = fixture { store ->
        ReceiptJournal(QaBillingTransport.SKU, store).enqueue("a".repeat(64),
            UnverifiedReceipt("synthetic", "synthetic", QaBillingTransport.SKU, false))
        val prefs = context.getSharedPreferences("qa_billing_test_encrypted", Context.MODE_PRIVATE)
        val envelope = JSONObject(prefs.getString("session", null)!!)
        val bytes = Base64.decode(envelope.getString("data"), Base64.NO_WRAP)
        bytes[0] = (bytes[0].toInt() xor 1).toByte()
        envelope.put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
        check(prefs.edit().putString("session", envelope.toString()).commit())
        assertThrows(GeneralSecurityException::class.java) { store.load() }
    }
    @Test fun logoutFenceAndClearCannotLeaveReplayableLocalWork() = fixture { store ->
        val queue = ReceiptJournal(QaBillingTransport.SKU, store)
        val receipt = UnverifiedReceipt("synthetic", "synthetic", QaBillingTransport.SKU, false)
        queue.enqueue("a".repeat(64), receipt) { false }
        assertTrue(store.load().isEmpty())
        queue.enqueue("a".repeat(64), receipt); store.clear()
        assertTrue(QaReceiptStore(context, "billing_test").load().isEmpty())
    }
    @Test fun liveAuthenticatedSessionCannotVerifyAnUnboundStoreCustomer() {
        check(context.getString(R.string.qa_lwa_client_id) == LiveAuthSetupTest.CLIENT)
        check(context.getString(R.string.qa_lat_base_uri).trimEnd('/') == LiveAuthSetupTest.ORIGIN)
        val credential = checkNotNull(QaBillingCredential.capture(context)) { "Real QA sign-in must be completed first" }
        val transport = QaBillingTransport()
        val session = checkNotNull(transport.session(credential)) { "Authenticated hosted billing session was unavailable" }
        assertTrue(session.account.matches(Regex("[a-f0-9]{64}")))
        check(session.customer == null) { "This check requires the existing unbound QA account" }
        val result = transport.verify(credential, session,
            UnverifiedReceipt("synthetic-unbound-customer", "synthetic-not-a-real-receipt", QaBillingTransport.SKU, false))
        assertEquals(QaBillingTransport.Decision.BLOCKED, result.decision)
        assertNull(result.delivery)
        assertTrue(credential.current())
    }
    @Test fun realAuthenticatedOwnerStagesRetryWorkWithoutGrantOrFulfilment() = fixture { store ->
        checkNotNull(QaBillingCredential.capture(context)) { "Real QA sign-in must be completed first" }
        val pump = QaReceiptPump(context, store)
        try {
            pump.customerChanged("synthetic-unbound-customer"); pump.resume("synthetic-unbound-customer")
            val ready = CountDownLatch(1)
            var owner: QaReceiptPump.RestoreOwner? = null
            pump.prepareRestore { owner = it; ready.countDown() }
            check(ready.await(15, TimeUnit.SECONDS)) { "Authenticated restore preflight did not complete" }
            val receipt = UnverifiedReceipt("synthetic-unbound-customer", "synthetic-retry-work", QaBillingTransport.SKU, false)
            pump.accept(receipt, checkNotNull(owner))
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            while (store.load().isEmpty() && System.nanoTime() < deadline) Thread.sleep(20)
            val work = store.load().single()
            assertEquals(receipt, work.receipt); assertFalse(work.deliveryRequired)
            pump.close()
            assertEquals(receipt, QaReceiptStore(context, "billing_test").load().single().receipt)
        } finally { pump.close() }
    }
    @Test fun credentialExpiryRetainsDurableWorkForSameOwnerRecovery() {
        val app = context
        val prefs = listOf("qa_oauth_encrypted", "qa_billing_encrypted").map { app.getSharedPreferences(it, Context.MODE_PRIVATE) }
        val originals = prefs.map { it.getString("session", null) }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var controller: TesterSignInController? = null
        try {
            prefs.forEach { check(it.edit().remove("session").commit()) }
            val policy = com.garmentiva.core.AmazonOAuthPolicy(app.getString(R.string.qa_lat_base_uri), app.getString(R.string.qa_lwa_client_id))
            val config = AuthorizationServiceConfiguration(Uri.parse(policy.authorization), Uri.parse(policy.token))
            val request = TokenRequest.Builder(config, policy.client).setGrantType(GrantTypeValues.AUTHORIZATION_CODE)
                .setAuthorizationCode("synthetic-not-a-real-code").setRedirectUri(Uri.parse(policy.redirect))
                .setCodeVerifier("v".repeat(64)).build()
            val auth = AuthState(config)
            auth.update(TokenResponse.Builder(request).setAccessToken("Atza|synthetic-expired-not-real")
                .setTokenType("bearer").setAccessTokenExpirationTime(System.currentTimeMillis() - 60_000).build(), null)
            check(auth.needsTokenRefresh)
            OAuthVault(app).write(JSONObject().put("resource", policy.resource).put("client", policy.client)
                .put("provider", "amazon-lwa-pkce-v1").put("auth", auth.jsonSerializeString()))
            val receipt = UnverifiedReceipt("synthetic-customer", "synthetic-durable-recovery", QaBillingTransport.SKU, false)
            ReceiptJournal(QaBillingTransport.SKU, QaReceiptStore(app)).enqueue("a".repeat(64), receipt)
            instrumentation.runOnMainSync {
                controller = TesterSignInController(app)
                controller!!.resumeStoredSession()
                assertEquals(TesterSession.SIGNED_OUT, controller!!.state.value)
            }
            assertNull(OAuthVault(app).read())
            assertEquals(receipt, QaReceiptStore(app).load().single().receipt)
        } finally {
            instrumentation.runOnMainSync { controller?.close() }
            prefs.zip(originals).forEach { (preferences, saved) ->
                val edit = preferences.edit()
                if (saved == null) edit.remove("session") else edit.putString("session", saved)
                check(edit.commit())
            }
        }
    }
}
