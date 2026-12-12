package com.garmentiva.app

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.Locale
import androidx.compose.ui.unit.dp

/** Rendering smoke only. No human language approval and no document export. */
class ReportTranslationTest {
    @get:Rule val compose = createEmptyComposeRule()
    @Test fun allFifteenDraftReportPanelsAndConfirmationsRender() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName == "com.garmentiva.app.qa")
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val language = prefs.getString("language", null)
        val hadOnboarding = prefs.contains("onboarded"); val onboarding = prefs.getBoolean("onboarded", false)
        try {
            for (locale in listOf("es", "de", "it", "pt-BR", "nl", "pl", "ar", "hi", "ja", "ko", "zh-Hans", "zh-Hant", "tr", "id", "sv")) {
                check(prefs.edit().putString("language", locale).putBoolean("onboarded", true).commit())
                val localized = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(locale)) })
                assertNotEquals("Draft report fell back to English", "Your records, ready to export", localized.getString(R.string.reports_title))
                ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                    scenario.onActivity { assertEquals(if (locale == "ar") 1 else 0, it.resources.configuration.layoutDirection) }
                    compose.onNodeWithText(localized.getString(R.string.more)).performClick()
                    for (option in listOf("purchase", "amounts", "descriptions"))
                        compose.onNodeWithTag("report-$option").performScrollTo().assertIsOff().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
                    compose.onNodeWithTag("export-garments").performScrollTo().assertIsEnabled().performClick()
                    compose.onNodeWithText(localized.getString(R.string.reports_confirm)).assertIsDisplayed()
                    compose.onNodeWithTag("report-confirm-save").assertIsEnabled()
                    captureQa("report-draft-$locale.png")
                    compose.onNodeWithText(localized.getString(R.string.cancel)).performClick()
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
