package com.garmentiva.app

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

fun captureQa(name: String) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    instrumentation.waitForIdleSync()
    instrumentation.uiAutomation.waitForIdle(500, 5000)
    val folder = File(instrumentation.targetContext.getExternalFilesDir(null), "qa").apply { mkdirs() }
    val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: error("Screenshot unavailable")
    File(folder, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bitmap.recycle()
}
@RunWith(AndroidJUnit4::class)
class LocaleWorkflowTest {
    @get:Rule val compose = createEmptyComposeRule()
    @Test fun frenchHomeAndManualReviewRender() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        preferences.edit().putString("language", "fr").putBoolean("onboarded", true).commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.onNodeWithText("Accueil").assertExists()
                compose.onNodeWithText("Un peu de soin. Une histoire plus longue.").assertExists()
                compose.waitForIdle(); captureQa("fr-tablet-home.png")
                compose.onNodeWithText("Vérifier une étiquette").performClick()
                compose.onNodeWithText("Enregistrer la fiche confirmée").assertIsNotEnabled()
                compose.waitForIdle(); captureQa("fr-tablet-label-review.png")
            }
        } finally { preferences.edit().putString("language", "en").commit() }
    }
}
