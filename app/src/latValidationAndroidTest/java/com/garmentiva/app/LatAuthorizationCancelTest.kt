package com.garmentiva.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import net.openid.appauth.AuthState
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Anonymous browser-cancel/return loop. Refuses any saved owner access token.
 * Never enters credentials/consent, performs a purchase, or clears app data.
 */
class LatAuthorizationCancelTest {
    @get:Rule val compose = createEmptyComposeRule()
    @Test(timeout = 150_000) fun anonymousBrowserCancellationReturnsResponsiveAndSignedOut() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        check(context.packageName == "com.garmentiva.app" && context.resources.getBoolean(R.bool.commercial_lat))
        check(context.getString(R.string.qa_lwa_client_id).isNotEmpty())
        val safe = runCatching {
            val saved = OAuthVault(context).read()?.optString("auth")
            saved.isNullOrEmpty() || AuthState.jsonDeserialize(saved).accessToken == null
        }.getOrDefault(false)
        check(safe) { "Refusing to cancel or repurpose a real owner session" }
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val language = prefs.getString("language", null)
        val hadOnboarding = prefs.contains("onboarded"); val onboarded = prefs.getBoolean("onboarded", false)
        check(prefs.edit().putString("language", "en").putBoolean("onboarded", true).commit())
        fun pulse() {
            val completed = CountDownLatch(1)
            Handler(Looper.getMainLooper()).post { completed.countDown() }
            if (!completed.await(5, TimeUnit.SECONDS)) {
                // Symbolic stack only: no messages, locals, credentials or provider bodies.
                val frames = Looper.getMainLooper().thread.stackTrace.take(16)
                    .joinToString("; ") { "${it.className}#${it.methodName}:${it.lineNumber}" }
                fail("Main looper missed 5s deadline after browser cancellation. $frames")
            }
        }
        fun browser() = instrumentation.uiAutomation.rootInActiveWindow?.packageName?.toString() == "org.chromium.webview_shell"
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.onNodeWithText("More").performClick()
                repeat(3) {
                    compose.onNodeWithTag("tester-sign-in-start").performScrollTo().assertIsEnabled().performClick()
                    val opened = SystemClock.elapsedRealtime()
                    while (!browser() && SystemClock.elapsedRealtime() - opened < 30_000) SystemClock.sleep(100)
                    assertTrue("The actual configured browser did not open", browser())
                    val cancelled = SystemClock.elapsedRealtime()
                    // Cancel the actual anonymous system-browser handoff, never accept consent.
                    assertTrue(instrumentation.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
                    pulse()
                    compose.waitUntil(10_000) {
                        runCatching {
                            compose.onAllNodes(hasTestTag("tester-sign-in-status") and
                                hasText(context.getString(R.string.auth_signed_out))).fetchSemanticsNodes().isNotEmpty()
                        }.getOrDefault(false)
                    }
                    compose.onNodeWithTag("tester-sign-in-status").assertTextEquals(context.getString(R.string.auth_signed_out))
                    compose.onNodeWithTag("tester-sign-in-start").assertIsEnabled()
                    assertTrue("Anonymous cancel/return exceeded the 5s focus-response budget",
                        SystemClock.elapsedRealtime() - cancelled < 5_000)
                }
            }
        } finally {
            val edit = prefs.edit()
            if (language == null) edit.remove("language") else edit.putString("language", language)
            if (hadOnboarding) edit.putBoolean("onboarded", onboarded) else edit.remove("onboarded")
            check(edit.commit())
        }
    }
}
