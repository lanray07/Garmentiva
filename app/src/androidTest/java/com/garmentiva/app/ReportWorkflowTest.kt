package com.garmentiva.app

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import androidx.compose.ui.unit.dp

class ReportWorkflowTest {
    @get:Rule val compose = createEmptyComposeRule()
    @Test fun exportChoicesAndPlaintextNoticeRenderInEnglishAndFrench() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName == "com.garmentiva.app.qa")
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val language = prefs.getString("language", null)
        val hadOnboarding = prefs.contains("onboarded"); val onboarding = prefs.getBoolean("onboarded", false)
        try {
            for (locale in listOf("en", "fr")) {
                check(prefs.edit().putString("language", locale).putBoolean("onboarded", true).commit())
                ActivityScenario.launch(MainActivity::class.java).use {
                    compose.onNodeWithText(if (locale == "fr") "Plus" else "More").performClick()
                    for (kind in listOf("garments", "repairs", "wear"))
                        compose.onNodeWithTag("export-$kind").performScrollTo().assertIsEnabled().assertIsDisplayed()
                    compose.onNodeWithText(if (locale == "fr") "Vos données, prêtes à exporter" else "Your records, ready to export")
                        .performScrollTo().assertIsDisplayed()
                    compose.onNodeWithText(if (locale == "fr") "Les rapports contiennent des données personnelles" else "Reports contain personal records", substring = true)
                        .assertExists()
                    for (option in listOf("purchase", "amounts", "descriptions"))
                        compose.onNodeWithTag("report-$option").performScrollTo().assertIsOff().assertHeightIsAtLeast(48.dp)
                    compose.onNodeWithTag("export-garments").performScrollTo().performClick()
                    compose.onNodeWithTag("report-confirm-dialog").assertExists()
                    compose.onNodeWithTag("report-confirm-save").assertIsEnabled()
                    compose.onNodeWithText(if (locale == "fr") "Annuler" else "Cancel").performClick()
                    compose.onNodeWithTag("report-confirm-dialog").assertDoesNotExist()
                }
            }
        } finally {
            val edit = prefs.edit()
            if (language == null) edit.remove("language") else edit.putString("language", language)
            if (hadOnboarding) edit.putBoolean("onboarded", onboarding) else edit.remove("onboarded")
            check(edit.commit())
        }
    }
}
