package com.garmentiva.app

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import android.content.res.Configuration
import java.util.Locale
import com.garmentiva.core.AmazonOAuthPolicy

/** Exact signed main-package artifact checks. No purchase, fake entitlement or server call. */
class LatCandidateTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun candidate() {
        check(context.packageName == "com.garmentiva.app")
        assertEquals(0, context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE)
        assertTrue(context.resources.getBoolean(R.bool.commercial_lat))
        assertFalse(context.resources.getBoolean(R.bool.billing_checkout_enabled))
        assertEquals(PackageManager.PERMISSION_GRANTED, context.checkSelfPermission("android.permission.INTERNET"))
    }
    @Test fun exactSignedCandidateIsNonDebuggableAndCheckoutDisabled() { candidate() }
    @Test fun allSeventeenDraftLocalesAreActuallyPackaged() {
        candidate()
        val locales = listOf("en", "fr", "es", "de", "it", "pt-BR", "nl", "pl", "ar", "hi", "ja", "ko", "zh-Hans", "zh-Hant", "tr", "id", "sv")
        val english = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) })
        val baseline = english.getString(R.string.premium_reports_locked)
        val notices = mutableSetOf<String>()
        val deletionTitles = mutableSetOf<String>()
        for (tag in locales) {
            val locale = Locale.forLanguageTag(tag)
            val localized = context.createConfigurationContext(Configuration(context.resources.configuration).apply {
                setLocale(locale); setLayoutDirection(locale)
            })
            notices += localized.getString(R.string.premium_qa_notice)
            deletionTitles += localized.getString(R.string.auth_delete_billing)
            for (key in listOf(R.string.auth_delete_billing_confirm, R.string.auth_deleting_billing,
                R.string.auth_deleted_billing, R.string.auth_delete_billing_failed)) {
                assertTrue(localized.getString(key).isNotBlank())
                if (tag != "en") assertNotEquals("Deletion copy fell back for $tag", english.getString(key), localized.getString(key))
            }
            val text = localized.getString(R.string.premium_reports_locked)
            assertTrue(text.isNotBlank())
            if (tag != "en") assertNotEquals("Unexpected English fallback for $tag", baseline, text)
            if (tag == "ar") assertEquals(1, localized.resources.configuration.layoutDirection)
        }
        assertEquals(17, notices.size) // Resource presence only, never semantic approval.
        assertEquals(17, deletionTitles.size)
    }
    @Test fun commercialRegistrationCannotReuseQaIdentity() {
        candidate()
        val client = context.getString(R.string.qa_lwa_client_id)
        val host = context.getString(R.string.qa_lat_base_uri)
        assertNotEquals("amzn1.application-oa2-client.46e779fca46e4180bdaa07ec110a111f", client)
        if (client.isEmpty()) assertTrue(host.isEmpty())
        else {
            val policy = AmazonOAuthPolicy(host, client, context.packageName)
            assertEquals("com.garmentiva.app://oauth/callback", policy.appRedirect)
            assertEquals("https://garmentiva-billing-lat.lanraybanks.workers.dev", policy.resource)
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val auth = TesterSignInController(context)
            try {
                if (client.isEmpty()) assertEquals(TesterSession.UNCONFIGURED, auth.state.value)
                else assertNotEquals(TesterSession.UNCONFIGURED, auth.state.value)
            } finally { auth.close() }
        }
    }
    @Test fun signedAppKeepsReportsAndCheckoutLockedWithoutVerifiedPurchase() {
        candidate()
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val language = prefs.getString("language", null)
        val hadOnboarding = prefs.contains("onboarded"); val onboarded = prefs.getBoolean("onboarded", false)
        try {
            check(prefs.edit().putString("language", "en").putBoolean("onboarded", true).commit())
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                compose.onNodeWithText("More").performClick()
                val signIn = compose.onNodeWithTag("tester-sign-in-start").performScrollTo()
                if (context.getString(R.string.qa_lwa_client_id).isEmpty()) signIn.assertIsNotEnabled() else signIn.assertIsEnabled()
                compose.onNodeWithTag("test-billing-delete").performScrollTo().assertIsNotEnabled()
                compose.onNodeWithTag("premium-buy").performScrollTo().assertIsNotEnabled()
                for (kind in listOf("garments", "repairs", "wear"))
                    compose.onNodeWithTag("export-$kind").performScrollTo().assertIsNotEnabled()
                scenario.onActivity { assertFalse(it.premiumController.reportsAllowed); assertFalse(it.premiumController.purchaseAllowed) }
            }
        } finally {
            val edit = prefs.edit()
            if (language == null) edit.remove("language") else edit.putString("language", language)
            if (hadOnboarding) edit.putBoolean("onboarded", onboarded) else edit.remove("onboarded")
            check(edit.commit())
        }
    }
}
