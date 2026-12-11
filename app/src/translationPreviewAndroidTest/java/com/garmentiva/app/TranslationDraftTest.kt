package com.garmentiva.app

import android.content.Context
import android.content.res.Configuration
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertFalse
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
    private fun preview(language: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName == "com.garmentiva.app.qa")
        val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val previous = preferences.getString("language", "") ?: ""
        val onboarded = preferences.getBoolean("onboarded", false)
        val configuration = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) }
        val localized = context.createConfigurationContext(configuration)
        val home = localized.getString(R.string.home)
        val scan = localized.getString(R.string.scan)
        val save = localized.getString(R.string.save)
        val more = localized.getString(R.string.more)
        val notice = localized.getString(R.string.notifications_title)
        // Dutch may legitimately use "Home". Reject a wholly English navigation pair.
        assertFalse("Draft resources fell back to English", home == "Home" && more == "More")
        assertNotEquals("Draft notification resources fell back to English", "Laundry notifications", notice)
        preferences.edit().putString("language", language).putBoolean("onboarded", true).commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity -> assertEquals(if (language == "ar") 1 else 0, activity.resources.configuration.layoutDirection) }
                compose.onNodeWithText(home).assertExists()
                captureQa("draft-$language-home.png")
                compose.onNodeWithText(scan).performClick()
                compose.onNodeWithText(save).assertIsNotEnabled()
                captureQa("draft-$language-label.png")
                compose.onNodeWithText(localized.getString(R.string.cancel), useUnmergedTree = true).performClick()
                compose.onNodeWithText(more).performClick()
                compose.onNodeWithText(notice).assertExists()
                captureQa("draft-$language-settings.png")
            }
        } finally { preferences.edit().putString("language", previous).putBoolean("onboarded", onboarded).commit() }
    }
    @Test fun spanishDraft() = preview("es")
    @Test fun germanDraft() = preview("de")
    @Test fun italianDraft() = preview("it")
    @Test fun brazilianPortugueseDraft() = preview("pt-BR")
    @Test fun dutchDraft() = preview("nl")
    @Test fun polishDraft() = preview("pl")
    @Test fun arabicDraftRtl() = preview("ar")
    @Test fun hindiDraft() = preview("hi")
    @Test fun japaneseDraft() = preview("ja")
    @Test fun koreanDraft() = preview("ko")
    @Test fun simplifiedChineseDraft() = preview("zh-Hans")
    @Test fun traditionalChineseDraft() = preview("zh-Hant")
    @Test fun turkishDraft() = preview("tr")
    @Test fun indonesianDraft() = preview("id")
    @Test fun swedishDraft() = preview("sv")
}
