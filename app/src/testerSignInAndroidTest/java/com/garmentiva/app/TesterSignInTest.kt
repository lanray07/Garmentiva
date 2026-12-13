package com.garmentiva.app

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.core.app.ActivityScenario
import com.garmentiva.core.AmazonOAuthPolicy
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.ResponseTypeValues
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.util.Locale

/** QA-only local SDK/Keystore/fallback tests, not live Amazon sign-in or purchases. */
class TesterSignInTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext.also { check(it.packageName == "com.garmentiva.app.qa") }
    private fun withVault(action: (OAuthVault) -> Unit) {
        val prefs = context.getSharedPreferences("qa_oauth_encrypted", Context.MODE_PRIVATE)
        val original = prefs.getString("session", null)
        try { action(OAuthVault(context)) }
        finally {
            val edit = prefs.edit().clear()
            if (original != null) edit.putString("session", original)
            check(edit.commit())
        }
    }
    @Test fun unconfiguredQaCannotStartBrowserAuthentication() = withVault {
        check(context.getString(R.string.qa_lwa_client_id).isEmpty())
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val language = prefs.getString("language", null)
        val hadOnboarding = prefs.contains("onboarded")
        val onboarded = prefs.getBoolean("onboarded", false)
        check(prefs.edit().putString("language", "en").putBoolean("onboarded", true).commit())
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.onNodeWithText("More", useUnmergedTree = true).performClick()
                compose.onNodeWithText("This build has no network permission", substring = true).assertDoesNotExist()
                compose.onNodeWithText("Developer QA can use Amazon services and Amazon tester sign-in.", substring = true).assertExists()
                compose.onNodeWithTag("tester-sign-in-start").performScrollTo().assertIsNotEnabled()
                compose.onNodeWithTag("test-billing-delete").performScrollTo().assertIsNotEnabled()
                compose.onNodeWithTag("tester-sign-out").performScrollTo().performClick()
                compose.onNodeWithTag("tester-sign-in-start").assertIsNotEnabled()
                captureQa("qa-sign-in-unconfigured.png")
            }
        } finally {
            val edit = prefs.edit()
            if (language == null) edit.remove("language") else edit.putString("language", language)
            if (hadOnboarding) edit.putBoolean("onboarded", onboarded) else edit.remove("onboarded")
            check(edit.commit())
        }
    }
    @Test fun androidKeystoreRoundTripDoesNotStorePlaintext() = withVault { vault ->
        val synthetic = "oauth:synthetic-not-a-real-token"
        vault.write(JSONObject().put("token", synthetic))
        val stored = context.getSharedPreferences("qa_oauth_encrypted", Context.MODE_PRIVATE).getString("session", "")!!
        assertFalse(stored.contains(synthetic))
        assertEquals(synthetic, vault.read()!!.getString("token"))
    }
    @Test fun tamperedCiphertextFailsClosed() = withVault { vault ->
        vault.write(JSONObject().put("token", "synthetic"))
        val prefs = context.getSharedPreferences("qa_oauth_encrypted", Context.MODE_PRIVATE)
        val envelope = JSONObject(prefs.getString("session", null)!!)
        val data = Base64.decode(envelope.getString("data"), Base64.NO_WRAP)
        data[0] = (data[0].toInt() xor 1).toByte()
        envelope.put("data", Base64.encodeToString(data, Base64.NO_WRAP))
        check(prefs.edit().putString("session", envelope.toString()).commit())
        assertThrows(GeneralSecurityException::class.java) { vault.read() }
    }
    @Test fun clearingSessionRemovesEncryptedCredentials() = withVault { vault ->
        vault.write(JSONObject().put("token", "synthetic")); vault.clear()
        assertNull(vault.read())
    }
    @Test fun deleteAllSessionHookRemovesCredentials() = withVault { vault ->
        vault.write(JSONObject().put("token", "synthetic"))
        InstrumentationRegistry.getInstrumentation().runOnMainSync { assertTrue(clearTesterSessions(context)) }
        assertNull(vault.read())
    }
    @Test fun appAuthGeneratesS256AndPinnedTransportRejectsForeignHosts() {
        val policy = AmazonOAuthPolicy("https://garmentiva-billing-lat.synthetic.workers.dev/", "amzn1.application-oa2-client.synthetic")
        val config = AuthorizationServiceConfiguration(Uri.parse(policy.authorization), Uri.parse(policy.token))
        val request = AuthorizationRequest.Builder(config, policy.client, ResponseTypeValues.CODE, Uri.parse(policy.redirect))
            .setScope("profile:user_id").build()
        assertEquals("S256", request.codeVerifierChallengeMethod)
        val digest = MessageDigest.getInstance("SHA-256").digest(request.codeVerifier!!.toByteArray(Charsets.US_ASCII))
        assertEquals(Base64.encodeToString(digest, Base64.NO_PADDING or Base64.NO_WRAP or Base64.URL_SAFE), request.codeVerifierChallenge)
        assertEquals("profile:user_id", request.scope)
        assertEquals(policy.redirect, request.redirectUri.toString())
        assertTrue(policy.configurationMatches(config.authorizationEndpoint.toString(), config.tokenEndpoint.toString(), null))
        val relayed = AuthorizationResponse.Builder(request).fromUri(Uri.parse(policy.appRedirect +
            "?code=synthetic-code-not-valid&state=" + request.state)).build()
        val exchange = relayed.createTokenExchangeRequest()
        assertEquals(policy.redirect, exchange.redirectUri.toString())
        assertEquals(request.codeVerifier, exchange.codeVerifier)
        assertEquals(policy.client, exchange.clientId)
        assertThrows(IllegalArgumentException::class.java) { PinnedOAuthConnection(policy).openConnection(Uri.parse("https://foreign.example/token")) }
    }
    @Test fun packagedQaSignInLocalesHaveActualTranslatedResources() {
        val locales = if (context.resources.getBoolean(R.bool.qa_auth_draft_preview))
            listOf("en", "fr", "es", "de", "it", "pt-BR", "nl", "pl", "ar", "hi", "ja", "ko", "zh-Hans", "zh-Hant", "tr", "id", "sv") else listOf("en", "fr")
        val keys = listOf(R.string.auth_title, R.string.auth_detail, R.string.auth_sign_in, R.string.auth_sign_out,
            R.string.auth_unconfigured, R.string.auth_loading, R.string.auth_signed_in, R.string.auth_signed_out,
            R.string.auth_failed, R.string.auth_sign_out_note, R.string.auth_privacy_detail)
        for (locale in locales) {
            val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(locale)) }
            val localized = context.createConfigurationContext(config)
            for (key in keys) assertTrue(localized.getString(key).isNotBlank())
            if (locale != "en") assertNotEquals("Sign in with Amazon", localized.getString(R.string.auth_sign_in))
        }
    }
}
