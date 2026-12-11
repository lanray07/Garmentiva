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

/** Draft resources only under -PtranslationPreview=true; not release-language certification. */
@RunWith(AndroidJUnit4::class)
class TranslationDraftTest {
    @get:Rule val compose = createEmptyComposeRule()
    private fun preview(language: String, home: String, scan: String, save: String, more: String, notice: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName == "com.garmentiva.app.qa")
        val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val previous = preferences.getString("language", "") ?: ""
        val onboarded = preferences.getBoolean("onboarded", false)
        preferences.edit().putString("language", language).putBoolean("onboarded", true).commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.onNodeWithText(home).assertExists()
                captureQa("draft-$language-home.png")
                compose.onNodeWithText(scan).performClick()
                compose.onNodeWithText(save).assertIsNotEnabled()
                captureQa("draft-$language-label.png")
                compose.onNodeWithText(if (language == "es") "Cancelar" else "Abbrechen", useUnmergedTree = true).performClick()
                compose.onNodeWithText(more).performClick()
                compose.onNodeWithText(notice).assertExists()
                captureQa("draft-$language-settings.png")
            }
        } finally { preferences.edit().putString("language", previous).putBoolean("onboarded", onboarded).commit() }
    }
    @Test fun spanishDraftRendersAndCannotSaveUnconfirmedCare() = preview("es", "Inicio", "Revisar una etiqueta", "Guardar ficha confirmada", "Más", "Notificaciones de colada")
    @Test fun germanDraftRendersAndCannotSaveUnconfirmedCare() = preview("de", "Start", "Pflegeetikett prüfen", "Bestätigten Eintrag speichern", "Mehr", "Wäschebenachrichtigungen")
}
