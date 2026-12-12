package com.garmentiva.app

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.io.File
import net.openid.appauth.AuthState

/** Real configured QA/Worker checks. They never create credentials or grant benefits. */
class LiveAuthSetupTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext.also {
        check(it.packageName == "com.garmentiva.app.qa")
        check(it.getString(R.string.qa_lat_base_uri).trimEnd('/') == ORIGIN)
        check(it.getString(R.string.qa_lwa_client_id) == CLIENT)
    }
    @Test fun fireTlsSessionRejectsMissingAndInvalidSyntheticCredentials() {
        context // Guard package and exact registered public configuration before network I/O.
        for (token in listOf(null, "Atza|invalid-synthetic-not-a-real-token")) {
            val connection = URL("$ORIGIN/v1/session").openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 15_000; connection.readTimeout = 15_000
                connection.requestMethod = "POST"; connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                token?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
                connection.outputStream.use { it.write("{}".toByteArray()) }
                assertEquals(401, connection.responseCode)
                assertEquals("no-store", connection.getHeaderField("Cache-Control"))
                val body = connection.errorStream.use { input ->
                    val buffer = ByteArray(8193); var used = 0
                    while (used < buffer.size) {
                        val count = input.read(buffer, used, buffer.size - used)
                        if (count < 0) break
                        used += count
                    }
                    check(used <= 8192); JSONObject(String(buffer, 0, used, Charsets.UTF_8))
                }
                assertEquals("AUTHENTICATION_REQUIRED", body.getString("state"))
                assertFalse(body.optBoolean("authenticated", false)); assertFalse(body.optBoolean("active", false))
            } finally { connection.disconnect() }
        }
    }
    @Test fun configuredSignInIsAvailableWhilePurchaseRemainsDisabled() {
        val app = context
        check(OAuthVault(app).read()?.optString("auth").isNullOrEmpty()) {
            "Run setup checks before real sign-in; never clear an existing session as a fixture"
        }
        val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val language = prefs.getString("language", null)
        val hadOnboarding = prefs.contains("onboarded"); val onboarded = prefs.getBoolean("onboarded", false)
        check(prefs.edit().putString("language", "en").putBoolean("onboarded", true).commit())
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.onNodeWithText("More", useUnmergedTree = true).performClick()
                compose.onNodeWithTag("tester-sign-in-start").performScrollTo().assertIsEnabled()
                captureQa("qa-configured-sign-in-ready.png")
                compose.onNodeWithTag("premium-buy").performScrollTo().assertIsNotEnabled()
            }
        } finally {
            val edit = prefs.edit()
            if (language == null) edit.remove("language") else edit.putString("language", language)
            if (hadOnboarding) edit.putBoolean("onboarded", onboarded) else edit.remove("onboarded")
            check(edit.commit())
        }
    }
    companion object {
        const val ORIGIN = "https://garmentiva-billing-lat.lanraybanks.workers.dev"
        const val CLIENT = "amzn1.application-oa2-client.46e779fca46e4180bdaa07ec110a111f"
    }
}

/** Run only after the owner completes real Amazon sign-in on this QA device.
 * Reads credentials through the app's own vault/controller without exporting them. */
class LiveAuthExistingSessionTest {
    @get:Rule val compose = createEmptyComposeRule()
    @Test fun existingEncryptedSessionIsVerifiedByTheRealWorker() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        check(context.packageName == "com.garmentiva.app.qa")
        check(context.getString(R.string.qa_lwa_client_id) == LiveAuthSetupTest.CLIENT)
        check(context.getString(R.string.qa_lat_base_uri).trimEnd('/') == LiveAuthSetupTest.ORIGIN)
        check(!OAuthVault(context).read()?.optString("auth").isNullOrEmpty()) { "Real owner sign-in is required first" }
        lateinit var controller: TesterSignInController
        instrumentation.runOnMainSync {
            controller = TesterSignInController(context)
            controller.resumeStoredSession()
        }
        try {
            compose.waitUntil(25_000) { controller.state.value != TesterSession.BUSY }
            assertEquals(TesterSession.VERIFIED, controller.state.value)
        } finally { instrumentation.runOnMainSync { controller.close() } }
    }
}

/** Exports only fixed schema checks and status codes, never provider bodies or credentials. */
class LiveAuthProviderDiagnosticTest {
    @Test fun registeredProviderMetadataMatchesPinnedContract() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName == "com.garmentiva.app.qa")
        check(context.getString(R.string.qa_lwa_client_id) == LiveAuthSetupTest.CLIENT)
        val saved = OAuthVault(context).read()?.optString("auth")
        check(!saved.isNullOrEmpty()) { "Real owner sign-in is required first" }
        val auth = AuthState.jsonDeserialize(saved!!)
        check(auth.isAuthorized) { "Token exchange did not produce an authorized session" }
        val token = checkNotNull(auth.accessToken)
        val report = JSONObject()
        try {
            val url = URL("https://api.amazon.com/auth/o2/tokeninfo?access_token=" + URLEncoder.encode(token, "UTF-8"))
            val conn = url.openConnection() as HttpURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 15_000; conn.readTimeout = 15_000
                conn.setRequestProperty("Accept", "application/json")
                report.put("provider_status", conn.responseCode)
                if (conn.responseCode == 200) {
                    val bytes = ByteArray(16_385); var used = 0
                    conn.inputStream.use { input ->
                        while (used < bytes.size) {
                            val count = input.read(bytes, used, bytes.size - used)
                            if (count < 0) break
                            used += count
                        }
                    }
                    check(used <= 16_384)
                    val body = JSONObject(String(bytes, 0, used, Charsets.UTF_8))
                    report.put("issuer_matches", body.opt("iss") == "https://www.amazon.com")
                    report.put("audience_matches", body.opt("aud") == LiveAuthSetupTest.CLIENT)
                    report.put("subject_matches", Regex("amzn1\\.account\\.[A-Za-z0-9_-]{1,200}").matches(body.optString("user_id")))
                    report.put("expiry_is_number", body.opt("exp") is Number)
                    report.put("expiry_valid", body.opt("exp") is Number && body.optDouble("exp") % 1.0 == 0.0 && body.optLong("exp") in 1L..3600L)
                    report.put("provider_error_absent", !body.has("error"))
                }
            } finally { conn.disconnect() }
        } catch (_: Exception) {
            // Exceptions may include the credential-bearing request URL. Never attach them.
            report.put("transport_or_parse_failed", true)
        }
        try {
            check(context.getString(R.string.qa_lat_base_uri).trimEnd('/') == LiveAuthSetupTest.ORIGIN)
            val conn = URL(LiveAuthSetupTest.ORIGIN + "/v1/session").openConnection() as HttpURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 15_000; conn.readTimeout = 15_000
                conn.requestMethod = "POST"; conn.doOutput = true
                conn.setRequestProperty("Authorization", "Bearer $token")
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write("{}".toByteArray()) }
                val status = conn.responseCode
                report.put("worker_status", status)
                val input = if (status == 200) conn.inputStream else conn.errorStream
                val bytes = ByteArray(8193)
                var used = 0
                input.use {
                    while (used < bytes.size) {
                        val count = it.read(bytes, used, bytes.size - used)
                        if (count < 0) break
                        used += count
                    }
                }
                check(used in 1..8192)
                val body = JSONObject(String(bytes, 0, used, Charsets.UTF_8))
                report.put("worker_authenticated", body.opt("authenticated") == true)
                val reason = body.optString("reason")
                if (reason in listOf("PROVIDER_TRANSPORT", "PROVIDER_HTTP")) report.put("worker_reason", reason)
            } finally { conn.disconnect() }
        } catch (_: Exception) { report.put("worker_transport_or_parse_failed", true) }
        val folder = File(context.getExternalFilesDir(null), "qa").apply { mkdirs() }
        File(folder, "provider-schema-check.json").writeText(report.toString(2))
        assertTrue("Provider schema checks: $report", report.optInt("provider_status") == 200 && report.optBoolean("worker_authenticated") &&
            listOf("issuer_matches", "audience_matches", "subject_matches", "expiry_valid", "provider_error_absent").all { report.optBoolean(it) })
    }
}
