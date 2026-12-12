package com.garmentiva.app

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.Locale
import java.util.UUID

/** Real editor and image transformations; no Room, purchase, recognition or user records. */
class LabelConfirmationTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val confirmation = "I checked the original label and entered its restrictions. Missing information remains unknown."
    private val save = "Save confirmed record"
    private fun editor(initial: Garment, saved: (Garment) -> Unit = {}) {
        check(context.packageName == "com.garmentiva.app.qa")
        val english = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.UK) })
        compose.setContent {
            val registryOwner = checkNotNull(LocalActivityResultRegistryOwner.current)
            CompositionLocalProvider(LocalContext provides english, LocalActivityResultRegistryOwner provides registryOwner) {
                MaterialTheme { GarmentEditor(initial, {}, { garment, completed -> saved(garment); completed(false) }) }
            }
        }
    }
    private fun confirm() {
        compose.onNodeWithText(confirmation).performScrollTo().performClick()
        compose.onNodeWithText(save).assertIsEnabled()
    }
    @Test fun editingReviewedInstructionsRequiresConfirmationOfTheCurrentFields() {
        val saved = mutableListOf<Garment>()
        editor(Garment(name = "QA review snapshot", wash = "MACHINE", maxCelsius = 30, cycle = "GENTLE")) { saved += it }
        compose.onNodeWithText(save).assertIsNotEnabled()
        confirm()
        compose.onNode(hasSetTextAction() and hasText("Maximum label temperature (°C)")).performScrollTo().performTextReplacement("40")
        compose.onNodeWithText(save).assertIsNotEnabled()
        confirm()
        compose.onNode(hasSetTextAction() and hasText("Special instructions from label")).performScrollTo().performTextInput("Professional advice required")
        compose.onNodeWithText(save).assertIsNotEnabled()
        confirm()
        compose.onNode(hasSetTextAction() and hasText("Garment name")).performScrollTo().performTextReplacement("QA changed garment")
        compose.onNodeWithText(save).assertIsNotEnabled()
        assertTrue(saved.isEmpty())
        confirm()
        compose.onNodeWithText(save).performClick()
        compose.runOnIdle {
            assertEquals(1, saved.size)
            assertEquals(40, saved.single().maxCelsius)
            assertEquals("Professional advice required", saved.single().notes)
            assertEquals("QA changed garment", saved.single().name)
        }
    }
    @Test fun rotationAndCropInvalidatePriorPhotoConfirmation() {
        val source = File(context.cacheDir, "qa-confirmation-${UUID.randomUUID()}.png")
        val bitmap = Bitmap.createBitmap(240, 120, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GRAY) }
        source.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }; bitmap.recycle()
        val saved = mutableListOf<Garment>()
        try {
            editor(Garment(name = "QA photo review", image = source.path)) { saved += it }
            confirm()
            for (action in listOf("Rotate 90°", "Crop centre 20%")) {
                compose.onNodeWithText(action).performScrollTo().performClick()
                compose.waitForIdle()
                compose.waitUntil(10000) { compose.onAllNodes(hasText(action) and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText(save).assertIsNotEnabled()
                confirm()
                compose.onNodeWithText(save).performClick()
                compose.waitForIdle()
            }
            compose.runOnIdle {
                assertEquals(2, saved.size)
                assertNotEquals(source.path, saved[0].image)
                assertNotEquals(saved[0].image, saved[1].image)
                assertTrue(saved.all { it.confirmed })
            }
        } finally {
            source.delete()
            saved.mapNotNull { it.image }.forEach { File(it).delete() }
        }
    }
}
