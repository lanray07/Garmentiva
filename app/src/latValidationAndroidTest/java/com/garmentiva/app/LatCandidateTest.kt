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
    @Test fun evidencePickerReturnWaitsForResumeAndStillRejectsUntrustedOrigin() {
        candidate()
        assertFalse(LatInstallation.trusted(context))
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val result = java.util.concurrent.CountDownLatch(1)
        var saved = true
        lateinit var controller: PremiumController
        instrumentation.runOnMainSync {
            controller = createPremiumController(context)
            // Isolated synthetic SDK field only. No token, entitlement or store
            // origin is forged; the real origin gate must still reject this APK.
            controller.javaClass.getDeclaredField("customer").apply { isAccessible = true }.set(controller, "synthetic-lifecycle-owner")
            controller.pause()
            controller.exportBindingEvidence(android.net.Uri.parse("content://com.garmentiva.synthetic/evidence")) {
                saved = it; result.countDown()
            }
        }
        try {
            assertFalse("Picker result must not be rejected before resume", result.await(300, java.util.concurrent.TimeUnit.MILLISECONDS))
            instrumentation.runOnMainSync { controller.resume() }
            assertTrue(result.await(15, java.util.concurrent.TimeUnit.SECONDS))
            assertFalse(saved)
            assertTrue(controller.evidenceFailureCode in setOf("GVE-03", "GVE-04"))
            assertFalse(controller.reportsAllowed); assertFalse(controller.purchaseAllowed)
        } finally { instrumentation.runOnMainSync { controller.close() } }
    }
    @Test fun bindingEvidenceUsesAndroidCryptoAndDoesNotTrustSideloadedCandidate() {
        candidate()
        assertFalse(LatInstallation.trusted(context))
        val pair = java.security.KeyPairGenerator.getInstance("RSA").apply { initialize(3072) }.generateKeyPair()
        val sealed = com.garmentiva.core.BindingEvidenceEnvelope.encrypt("synthetic-only".toByteArray(), pair.public.encoded)
        val rsa = javax.crypto.Cipher.getInstance("RSA/ECB/OAEPPadding")
        rsa.init(javax.crypto.Cipher.DECRYPT_MODE, pair.private, javax.crypto.spec.OAEPParameterSpec("SHA-256", "MGF1",
            java.security.spec.MGF1ParameterSpec.SHA256, javax.crypto.spec.PSource.PSpecified.DEFAULT))
        val key = javax.crypto.spec.SecretKeySpec(rsa.doFinal(sealed.copyOfRange(10,394)), "AES")
        val aes = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        aes.init(javax.crypto.Cipher.DECRYPT_MODE, key, javax.crypto.spec.GCMParameterSpec(128,sealed.copyOfRange(394,406)))
        aes.updateAAD(sealed.copyOfRange(0,406))
        assertEquals("synthetic-only", String(aes.doFinal(sealed.copyOfRange(406,sealed.size)), Charsets.UTF_8))
        // Recipient asset is a bounded PUBLIC X509 key only, never a private key.
        val publicKey = context.assets.open("binding-evidence-recipient.der").use { it.readBytes() }
        val recipient = java.security.KeyFactory.getInstance("RSA").generatePublic(java.security.spec.X509EncodedKeySpec(publicKey))
        assertEquals(3072, (recipient as java.security.interfaces.RSAPublicKey).modulus.bitLength())
    }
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
                R.string.auth_deleted_billing, R.string.auth_delete_billing_failed, R.string.billing_evidence_save,
                R.string.billing_evidence_notice, R.string.billing_test_detail, R.string.billing_test_buy,
                R.string.billing_evidence_saved, R.string.billing_evidence_failed)) {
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
