package com.garmentiva.app

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationSettingsWorkflowTest {
    @get:Rule val compose = createEmptyComposeRule()
    @Test fun notificationDestinationIsConsumedAndRecreationPreservesLaterNavigation() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("language", "en").putBoolean("onboarded", true).commit()
        ActivityScenario.launch<MainActivity>(android.content.Intent(context, MainActivity::class.java).putExtra(LaundryNotifications.OPEN_LAUNDRY, true)).use { activity ->
            compose.onNodeWithText(context.getString(R.string.planner_title)).assertExists()
            compose.onNodeWithText("More").performClick()
            compose.onNodeWithText("Laundry notifications").assertExists()
            activity.recreate()
            compose.onNodeWithText("Laundry notifications").assertExists()
        }
    }
    @Test fun localizedAccessibleOptInPersistsAndCanBeDisabled() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName == "com.garmentiva.app.qa")
        if (android.os.Build.VERSION.SDK_INT >= 33) InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(context.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        try {
            for (language in listOf("en", "fr")) {
                context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("language", language).putBoolean("onboarded", true).commit()
                LaundryNotifications.setEnabled(context, false)
                val label = if (language == "fr") "Me prévenir lorsqu’un rappel de lessive arrive à échéance" else "Notify me when a laundry reminder is due"
                ActivityScenario.launch(MainActivity::class.java).use { activity ->
                    compose.onNodeWithText(if (language == "fr") "Plus" else "More").performClick()
                    compose.onNodeWithContentDescription(label).performScrollTo().assertIsOff().performClick()
                    compose.waitUntil(10000) { LaundryNotifications.enabled(context) }
                    compose.waitUntil(10000) {
                        try { compose.onNodeWithContentDescription(label).assertIsOn(); true }
                        catch (_: AssertionError) { false }
                    }
                    compose.onNodeWithContentDescription(label).assertIsOn()
                    activity.recreate()
                    compose.onNodeWithContentDescription(label).performScrollTo().assertIsOn().performClick()
                    compose.waitUntil(10000) { !LaundryNotifications.enabled(context) }
                    compose.waitUntil(10000) {
                        try { compose.onNodeWithContentDescription(label).assertIsOff(); true }
                        catch (_: AssertionError) { false }
                    }
                    compose.onNodeWithContentDescription(label).assertIsOff()
                    InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                    val image = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
                    try {
                        val file = java.io.File(context.getExternalFilesDir(null), "notification-validation/$language-settings.png")
                        file.parentFile!!.mkdirs()
                        file.outputStream().use { check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)) }
                    } finally { image.recycle() }
                }
            }
        } finally {
            LaundryNotifications.setEnabled(context, false)
            context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("language", "en").commit()
        }
    }
}
