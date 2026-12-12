package com.garmentiva.app

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Actual HTTPS rejection/relay checks only. No valid token, receipt or entitlement is created. */
class LatConfiguredEndpointTest {
    @Test fun commercialLatEndpointRequiresAuthenticationAndReturnsOnlyToMainPackage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName == "com.garmentiva.app")
        val host = context.getString(R.string.qa_lat_base_uri).trimEnd('/')
        check(host == "https://garmentiva-billing-lat.lanraybanks.workers.dev")
        check(context.getString(R.string.qa_lwa_client_id) == "amzn1.application-oa2-client.d72a3cf507bb48daaf9f57dee026099b")
        for (token in listOf(null, "Atza|invalid-synthetic-not-a-real-token")) {
            val connection = URL("$host/v1/session").openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false; connection.useCaches = false
                connection.connectTimeout = 15_000; connection.readTimeout = 15_000
                connection.requestMethod = "POST"; connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                token?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
                connection.outputStream.use { it.write("{}".toByteArray()) }
                assertEquals(401, connection.responseCode)
                assertEquals("no-store", connection.getHeaderField("Cache-Control"))
                val bytes = connection.errorStream.use { it.readBytes() }; check(bytes.size <= 8192)
                assertEquals("AUTHENTICATION_REQUIRED", JSONObject(String(bytes, Charsets.UTF_8)).getString("state"))
            } finally { connection.disconnect() }
        }
        val relay = URL("$host/oauth/amazon/callback?state=synthetic_state_1234567890&code=synthetic-code-1234567890")
            .openConnection() as HttpURLConnection
        try {
            relay.instanceFollowRedirects = false; relay.connectTimeout = 15_000; relay.readTimeout = 15_000
            assertEquals(200, relay.responseCode); assertEquals("no-store", relay.getHeaderField("Cache-Control"))
            val bytes = relay.inputStream.use { it.readBytes() }; check(bytes.size <= 8192)
            val html = String(bytes, Charsets.UTF_8)
            assertTrue(html.contains("com.garmentiva.app://oauth/callback"))
            assertFalse(html.contains("com.garmentiva.app.qa://"))
        } finally { relay.disconnect() }
    }
}
