package com.garmentiva.app

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.test.platform.app.InstrumentationRegistry
import net.openid.appauth.AuthState
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

/** Opt-in observer only after the owner completes real main-package sign-in.
 * Never creates credentials, binds customers, deletes data, purchases or fulfils.
 * Provider/session identifiers, tokens and response bodies never leave this process.
 */
class LatExistingSessionTest {
    @Test fun existingMainPackageSessionIsVerifiedWithoutGrantingUnboundAccess() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        check(context.packageName == "com.garmentiva.app")
        check(context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0)
        check(context.resources.getBoolean(R.bool.commercial_lat))
        check(!context.resources.getBoolean(R.bool.billing_checkout_enabled))
        val credential = checkNotNull(QaBillingCredential.capture(context)) { "Complete real main-package sign-in first" }
        val saved = runCatching { OAuthVault(context).read()?.optString("auth")?.let(AuthState::jsonDeserialize) }.getOrNull()
        assertNotNull("An authorized encrypted session is required", saved)
        val request = saved?.lastAuthorizationResponse?.request
        assertTrue("Stored authorization must use this registered client", request?.clientId == credential.policy.client)
        assertTrue("Authorization scope must remain minimal", request?.scope == "profile:user_id")
        assertTrue("Authorization must retain S256", request?.codeVerifierChallengeMethod == "S256")
        val session = checkNotNull(QaBillingTransport().session(credential)) { "Hosted session verification did not pass" }
        assertTrue("This observer is only for the current independently unbound pilot", session.customer == null)

        val result = runCatching {
            val connection = URL(credential.policy.resource + "/v1/entitlement").openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false; connection.useCaches = false
                connection.connectTimeout = 15_000; connection.readTimeout = 15_000
                connection.requestMethod = "POST"; connection.doOutput = true
                credential.authorize(connection)
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("Accept", "application/json")
                connection.outputStream.use { it.write("{}".toByteArray()) }
                check(connection.responseCode == 200 && connection.getHeaderField("Cache-Control") == "no-store")
                check(connection.contentType?.startsWith("application/json", true) == true)
                val bytes = ByteArray(8193); var used = 0
                connection.inputStream.use { input ->
                    while (used < bytes.size) {
                        val count = input.read(bytes, used, bytes.size - used)
                        if (count < 0) break
                        used += count
                    }
                }
                check(used in 1..8192 && credential.current())
                JSONObject(String(bytes, 0, used, Charsets.UTF_8))
            } finally { connection.disconnect() }
        }.getOrNull()
        assertNotNull("Hosted entitlement check did not pass", result)
        assertTrue("Wrong receipt environment", result?.opt("environment") == "lat")
        assertTrue("Wrong authenticated owner", result?.opt("account") == session.account)
        assertTrue("Unbound access must remain disabled", result?.opt("active") == false)
        assertTrue("No customer may be claimed by this observer", result?.has("customer") == true && result.isNull("customer"))
        assertTrue("Session changed or expired", credential.current())
        instrumentation.sendStatus(2, Bundle().apply {
            putString("garmentiva_main_session_verified", "true")
            putString("garmentiva_unbound_entitlement_disabled", "true")
            putString("garmentiva_purchase_or_fulfilment_attempted", "false")
        })
    }
}
