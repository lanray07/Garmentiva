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
class SupportWorkflowTest {
    @get:Rule val compose = createEmptyComposeRule()
    @Test fun publicSupportControlsRenderInBothLanguagesAndRetainQaIdentity() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        try {
            for (language in listOf("en", "fr")) {
                prefs.edit().putString("language", language).putBoolean("onboarded", true).commit()
                ActivityScenario.launch(MainActivity::class.java).use {
                    compose.onNodeWithText("Garmentiva QA").assertExists()
                    compose.onNodeWithText(if (language == "fr") "Plus" else "More").performClick()
                    listOf(
                        if (language == "fr") "Lire la politique de confidentialité sur GitHub" else "Read the privacy policy on GitHub",
                        if (language == "fr") "Obtenir de l’aide sur GitHub" else "Get support on GitHub",
                        if (language == "fr") "Contacter l’assistance par e-mail" else "Email support"
                    ).forEach { label -> compose.onNodeWithText(label).performScrollTo().assertIsDisplayed() }
                }
            }
        } finally { prefs.edit().putString("language", "en").commit() }
    }
}
