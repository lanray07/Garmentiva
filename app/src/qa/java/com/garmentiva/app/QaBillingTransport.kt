package com.garmentiva.app

import android.content.Context
import com.garmentiva.billing.amazon.UnverifiedReceipt
import com.garmentiva.billing.amazon.VerifiedDelivery
import com.garmentiva.core.AmazonOAuthPolicy
import net.openid.appauth.AuthState
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal data class QaBillingSession(val account: String, val customer: String?)

/** Opaque, short-lived in-process credential. Never serialize or log this object. */
internal class QaBillingCredential private constructor(private val context: Context,
    private val serialized: String, private val token: String, val policy: AmazonOAuthPolicy) {
    fun current(): Boolean = runCatching {
        val saved = OAuthVault(context).read() ?: return false
        saved.optString("auth") == serialized && saved.optString("resource") == policy.resource &&
            saved.optString("client") == policy.client && saved.optString("provider") == "amazon-lwa-pkce-v1" &&
            !AuthState.jsonDeserialize(serialized).needsTokenRefresh
    }.getOrDefault(false)
    fun authorize(connection: HttpURLConnection) {
        check(current()); connection.setRequestProperty("Authorization", "Bearer $token")
    }
    companion object {
        fun capture(context: Context): QaBillingCredential? = runCatching {
            val policy = AmazonOAuthPolicy(context.getString(R.string.qa_lat_base_uri), context.getString(R.string.qa_lwa_client_id), context.packageName)
            val saved = OAuthVault(context).read() ?: return null
            check(saved.optString("resource") == policy.resource && saved.optString("client") == policy.client &&
                saved.optString("provider") == "amazon-lwa-pkce-v1")
            val serialized = saved.getString("auth"); val auth = AuthState.jsonDeserialize(serialized)
            val config = checkNotNull(auth.authorizationServiceConfiguration)
            check(policy.configurationMatches(config.authorizationEndpoint.toString(), config.tokenEndpoint.toString(), config.registrationEndpoint?.toString()))
            check(auth.isAuthorized && !auth.needsTokenRefresh)
            val token = checkNotNull(auth.accessToken)
            check(token.length in 1..8192 && token.all { it.code in 33..126 })
            QaBillingCredential(context.applicationContext, serialized, token, policy)
        }.getOrNull()
    }
}

internal class QaBillingTransport {
    data class Reply(val status: Int, val body: JSONObject)
    enum class Decision { DELIVERY_REQUIRED, REVOKED, BLOCKED, RETRY }
    data class Verification(val decision: Decision, val delivery: VerifiedDelivery? = null, val fulfilmentPending: Boolean = false)

    /** Only these fixed paths accept a credential. Redirects are never followed. */
    private fun post(credential: QaBillingCredential, path: String, body: JSONObject): Reply? = try {
        require(path in setOf("/v1/session", "/v1/receipts/verify", "/v1/entitlement", "/v1/fulfilments", "/v1/fulfilments/ack", "/v1/test-account/delete"))
        check(credential.current())
        val bytes = body.toString().toByteArray(Charsets.UTF_8); require(bytes.size <= 8192)
        val conn = URL(credential.policy.resource + path).openConnection() as HttpURLConnection
        try {
            conn.instanceFollowRedirects = false; conn.useCaches = false
            conn.connectTimeout = 10_000; conn.readTimeout = 10_000
            conn.requestMethod = "POST"; conn.doOutput = true
            credential.authorize(conn)
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "application/json")
            conn.outputStream.use { it.write(bytes) }
            val status = conn.responseCode
            check(status !in 300..399 && conn.getHeaderField("Cache-Control") == "no-store")
            check(conn.contentType?.startsWith("application/json", true) == true)
            val buffer = ByteArray(65_537); var used = 0
            (if (status in 200..299) conn.inputStream else conn.errorStream).use { input ->
                while (used < buffer.size) {
                    val count = input.read(buffer, used, buffer.size - used)
                    if (count < 0) break
                    used += count
                }
            }
            check(used in 1..65_536 && credential.current())
            Reply(status, JSONObject(String(buffer, 0, used, Charsets.UTF_8)))
        } finally { conn.disconnect() }
    } catch (_: Exception) { null } // No credential-bearing exceptions or provider bodies escape.

    fun session(credential: QaBillingCredential): QaBillingSession? {
        val reply = post(credential, "/v1/session", JSONObject()) ?: return null
        if (reply.status != 200 || reply.body.opt("authenticated") != true || reply.body.optString("environment") != "lat") return null
        val account = reply.body.optString("account")
        if (!account.matches(Regex("[a-f0-9]{64}"))) return null
        if (!reply.body.has("customer")) return null
        val customer = if (reply.body.isNull("customer")) null else reply.body.opt("customer") as? String ?: return null
        if (customer != null && (customer.length !in 1..4096 || customer.any { it.code < 32 || it.code == 127 })) return null
        return QaBillingSession(account, customer)
    }

    fun verify(credential: QaBillingCredential, session: QaBillingSession, receipt: UnverifiedReceipt): Verification {
        if (session.customer != receipt.customer || receipt.sku != SKU) return Verification(Decision.BLOCKED)
        val response = post(credential, "/v1/receipts/verify", JSONObject().put("receipt", receipt.receiptId))
            ?: return Verification(Decision.RETRY)
        return parseVerification(response, session, receipt)
    }
    /** Parsing alone never delivers a benefit; the pump obtains this body over authenticated HTTPS. */
    internal fun parseVerification(response: Reply, session: QaBillingSession, receipt: UnverifiedReceipt): Verification {
        if (session.customer != receipt.customer || receipt.sku != SKU) return Verification(Decision.BLOCKED)
        if (response.status in setOf(401, 403, 409, 422)) return Verification(Decision.BLOCKED)
        val body = response.body
        if (response.status != 200 || body.optString("environment") != "lat" || body.opt("account") != session.account ||
            body.opt("customer") != session.customer || body.opt("receipt") != receipt.receiptId || body.opt("sku") != SKU)
            return Verification(Decision.RETRY)
        return when (body.optString("state")) {
            "REVOKED" -> Verification(Decision.REVOKED)
            "ACTIVE" -> if (receipt.cancelled) Verification(Decision.BLOCKED)
                else if (body.opt("fulfilment_pending") !is Boolean) Verification(Decision.RETRY)
                else Verification(Decision.DELIVERY_REQUIRED,
                    VerifiedDelivery(receipt.receiptId, SKU, session.account, receipt.customer, "lat"), body.getBoolean("fulfilment_pending"))
            else -> Verification(Decision.RETRY)
        }
    }
    /** No acknowledgement, delivery or entitlement is implied by an outbox row. */
    fun outbox(credential: QaBillingCredential, session: QaBillingSession, after: String? = null): QaOutboxPage? {
        if (after != null && !QaOutboxPage.validId(after)) return null
        val request = JSONObject().also { if (after != null) it.put("after", after) }
        val response = post(credential, "/v1/fulfilments", request) ?: return null
        if (response.status != 200) return null
        return QaOutboxPage.parse(response.body, session, after)
    }
    fun acknowledge(credential: QaBillingCredential, delivery: VerifiedDelivery) {
        check(delivery.environment == "lat" && delivery.sku == SKU)
        val response = checkNotNull(post(credential, "/v1/fulfilments/ack", JSONObject().put("receipt", delivery.receipt)))
        check(response.status == 200 && response.body.opt("state") == "CLIENT_REPORTED" && credential.current())
    }
    fun deleteTestRecords(credential: QaBillingCredential): Boolean {
        val response = post(credential, "/v1/test-account/delete",
            JSONObject().put("confirmation", "DELETE_TEST_BILLING_DATA")) ?: return false
        return deletionConfirmed(response) && credential.current()
    }
    internal fun deletionConfirmed(response: Reply): Boolean = response.status == 200 &&
        response.body.length() == 2 && response.body.opt("state") == "DELETED" &&
        response.body.opt("environment") == "lat"
    companion object { const val SKU = "garmentiva_premium_lifetime" }
}
