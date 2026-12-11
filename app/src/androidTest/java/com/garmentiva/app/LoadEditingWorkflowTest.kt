package com.garmentiva.app

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class LoadEditingWorkflowTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun database() = Room.databaseBuilder(context, GarmentDatabase::class.java, "garmentiva.db").addMigrations(*GarmentDatabase.ALL_MIGRATIONS).build()
    private fun seed(language: String = "en", archived: Boolean = false): Triple<LaundryLoad, Garment, Garment> {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("language", language).putBoolean("onboarded", true).commit()
        val id = UUID.randomUUID().toString().take(8)
        val a = Garment(name = "QA original $id", colour = "dark", fabric = "cotton", wash = "MACHINE", maxCelsius = 40, cycle = "NORMAL", confirmed = true, confirmedAt = 1000)
        val b = a.copy(id = UUID.randomUUID().toString(), name = "QA gentle $id", maxCelsius = 30, cycle = "GENTLE")
        val db = database()
        val load = runBlocking { db.dao().saveConfirmed(a); db.dao().saveConfirmed(b); db.dao().createLoad(listOf(a.id), "QA edit $id"); if (archived) db.dao().archive(a.id, true); db.dao().loads().first().first { it.name == "QA edit $id" } }
        db.close(); return Triple(load, a, b)
    }
    private fun open(load: LaundryLoad, french: Boolean = false) {
        compose.onNodeWithText(if (french) "Lessive" else "Laundry").performClick()
        compose.awaitListItem(hasTestTag("load-${load.id}"))
        compose.onNode(hasText(if (french) "Modifier la lessive prévue" else "Edit planned load") and hasAnyAncestor(hasTestTag("load-${load.id}"))).performScrollTo().performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithTag("edit-load-name").fetchSemanticsNodes().isNotEmpty() }
    }
    private fun dialogText(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog()))
    private fun replace(tag: String, text: String) { compose.onNodeWithTag(tag).performScrollTo().performTextReplacement(text) }
    private fun waitClosed() { compose.waitUntil(10000) { compose.onAllNodesWithTag("edit-load-name").fetchSemanticsNodes().isEmpty() } }

    @Test fun editChangesMembershipAndDurationAndCancelLeavesRecordsUntouched() {
        val (load, a, b) = seed()
        ActivityScenario.launch(MainActivity::class.java).use {
            open(load)
            replace("edit-load-name", "Abandoned edit")
            dialogText("Cancel").performClick(); waitClosed()
            val unchanged = database(); runBlocking { assertEquals(load, unchanged.dao().getLoad(load.id)) }; unchanged.close()
            open(load)
            dialogText(a.name).performScrollTo().performClick()
            dialogText("Save planned load").assertIsNotEnabled()
            dialogText(b.name).performScrollTo().performClick()
            replace("edit-load-name", "QA edited gentle load")
            replace("edit-load-duration", "0")
            dialogText("Save planned load").assertIsNotEnabled()
            replace("edit-load-duration", "45")
            dialogText("Save planned load").assertIsEnabled().performClick(); waitClosed()
            compose.awaitListItem(hasText("QA edited gentle load") and hasAnyAncestor(hasTestTag("load-${load.id}")))
            compose.awaitListItem(hasText(b.name) and hasAnyAncestor(hasTestTag("load-${load.id}")))
            compose.onNode(hasText("QA edited gentle load") and hasAnyAncestor(hasTestTag("load-${load.id}"))).assertExists()
            compose.waitForIdle(); captureQa("en-tablet-edited-load.png")
        }
        val db = database(); runBlocking {
            val updated = db.dao().getLoad(load.id)!!
            assertEquals("QA edited gentle load", updated.name); assertEquals(45, updated.durationMinutes)
            assertEquals(30, updated.maxCelsius); assertEquals("GENTLE", updated.cycle)
            assertEquals(listOf(b.id), db.dao().members(load.id)); assertNull(updated.endsAt)
        }; db.close()
    }

    @Test fun archivedMemberCanBeRemovedWithoutRelaxingItsCare() {
        val (load, a, b) = seed(archived = true)
        ActivityScenario.launch(MainActivity::class.java).use {
            open(load)
            dialogText("Save planned load").assertIsNotEnabled()
            dialogText("${a.name} (archived — remove from this load)").performScrollTo().performClick()
            dialogText(b.name).performScrollTo().performClick()
            dialogText("Save planned load").assertIsEnabled().performClick(); waitClosed()
        }
        val db = database(); runBlocking { assertEquals(listOf(b.id), db.dao().members(load.id)); assertTrue(db.dao().getGarment(a.id)!!.archived); assertEquals(40, db.dao().getGarment(a.id)!!.maxCelsius) }; db.close()
    }

    @Test fun staleEditorPreservesInputAndCannotOverwriteNewerDetails() {
        val (load, a, _) = seed()
        ActivityScenario.launch(MainActivity::class.java).use {
            open(load)
            val db = database(); runBlocking { db.dao().editPlannedLoad(load, setOf(a.id), listOf(a.id), "QA newer saved load", 30) }; db.close()
            replace("edit-load-name", "QA unsaved stale input")
            dialogText("Save planned load").performClick()
            compose.waitUntil(10000) { compose.onAllNodes(hasText("This load could not be saved.", substring = true)).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("edit-load-name").assertTextContains("QA unsaved stale input")
            dialogText("Cancel").performClick(); waitClosed()
            open(load)
            compose.onNodeWithTag("edit-load-name").assertTextContains("QA newer saved load")
            compose.onNodeWithTag("edit-load-duration").assertTextContains("30")
            dialogText("Cancel").performClick(); waitClosed()
        }
    }

    @Test fun frenchEditorRendersAndSavesLocalizedWorkflow() {
        val (load, _, _) = seed(language = "fr")
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                open(load, french = true)
                val expandedButtonBottom = dialogText("Enregistrer la lessive prévue").fetchSemanticsNode().boundsInRoot.bottom
                replace("edit-load-name", "QA lessive modifiée")
                replace("edit-load-duration", "35")
                dialogText("Enregistrer la lessive prévue").assertIsEnabled().assertIsDisplayed()
                compose.waitForIdle(); captureQa("fr-tablet-load-editor-keyboard.png")
                compose.onNodeWithTag("edit-load-duration").performImeAction()
                // IME dismissal finishes after the Compose action. Let the window
                // expand before capturing, rather than recording its resize frame.
                try {
                    compose.waitUntil(10000) {
                        dialogText("Enregistrer la lessive prévue").fetchSemanticsNode().boundsInRoot.bottom >= expandedButtonBottom - 4f
                    }
                } catch (timeout: ComposeTimeoutException) {
                    throw AssertionError("Editor did not expand: initial=$expandedButtonBottom current=${dialogText("Enregistrer la lessive prévue").fetchSemanticsNode().boundsInRoot.bottom} display=${context.resources.displayMetrics.heightPixels}", timeout)
                }
                compose.waitForIdle(); captureQa("fr-tablet-load-editor.png")
                dialogText("Enregistrer la lessive prévue").performClick(); waitClosed()
            }
            val db = database(); runBlocking { val saved = db.dao().getLoad(load.id)!!; assertEquals("QA lessive modifiée", saved.name); assertEquals(35, saved.durationMinutes) }; db.close()
        } finally { context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("language", "en").commit() }
    }
}
