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
class LaundryWorkflowTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun database() = Room.databaseBuilder(context, GarmentDatabase::class.java, "garmentiva.db").addMigrations(*GarmentDatabase.ALL_MIGRATIONS).build()
    private fun preferences() { context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("language", "en").putBoolean("onboarded", true).commit() }

    @Test fun timerControlsPersistTheirActions() {
        preferences()
        val db = database()
        val garment = Garment(name = "QA timer ${UUID.randomUUID()}", colour = "dark", fabric = "cotton", wash = "MACHINE", maxCelsius = 30, cycle = "GENTLE", confirmed = true, confirmedAt = 1000)
        val loadId = runBlocking {
            db.dao().saveConfirmed(garment)
            val name = "QA load ${UUID.randomUUID()}"
            db.dao().createLoad(listOf(garment.id), name, 30)
            db.dao().loads().first().first { it.name == name }.id
        }
        db.close()
        fun button(text: String): SemanticsNodeInteraction {
            compose.awaitListItem(hasTestTag("load-$loadId"))
            return compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag("load-$loadId")))
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Laundry").performClick()
            val start = button("Start reminder").performScrollTo()
            compose.waitUntil(10000) {
                compose.onAllNodes(hasText("Start reminder") and hasAnyAncestor(hasTestTag("load-$loadId")) and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            start.assertIsEnabled().performClick()
            compose.waitUntil(10000) { compose.onAllNodes(hasText("Pause reminder") and hasAnyAncestor(hasTestTag("load-$loadId"))).fetchSemanticsNodes().isNotEmpty() }
            button("Pause reminder").performScrollTo().performClick()
            compose.waitUntil(10000) { compose.onAllNodes(hasText("Resume reminder") and hasAnyAncestor(hasTestTag("load-$loadId"))).fetchSemanticsNodes().isNotEmpty() }
            button("Resume reminder").performScrollTo().assertIsEnabled()
            button("Add 15 minutes").performScrollTo().performClick()
            button("Resume reminder").performScrollTo().performClick()
            button("Cancel load").performScrollTo().performClick()
            compose.onNode(hasText("Cancel load") and hasAnyAncestor(isDialog())).performClick()
            compose.waitUntil(10000) { compose.onAllNodes(hasText("Load cancelled") and hasAnyAncestor(hasTestTag("load-$loadId"))).fetchSemanticsNodes().isNotEmpty() }
            compose.waitForIdle(); captureQa("en-tablet-cancelled-load.png")
        }
        val reopened = database()
        runBlocking { val load = reopened.dao().getLoad(loadId)!!; assertTrue(load.cancelled); assertFalse(load.completed); assertNull(load.endsAt); assertNull(load.pausedRemaining) }
        reopened.close()
    }

    @Test fun confirmedHistoryIsVisibleAndReadOnly() {
        preferences()
        val db = database()
        val garment = Garment(name = "QA history ${UUID.randomUUID()}", wash = "MACHINE", maxCelsius = 30, cycle = "GENTLE", confirmed = true, confirmedAt = 1000)
        runBlocking {
            db.dao().saveConfirmed(garment)
            db.dao().saveConfirmed(garment.copy(wash = "DO_NOT_WASH", confirmedAt = 2000))
        }
        db.close()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Garments").performClick()
            compose.awaitListItem(hasTestTag("garment-${garment.id}"))
            compose.onNode(hasText("Confirmed label history") and hasAnyAncestor(hasTestTag("garment-${garment.id}"))).performScrollTo().performClick()
            compose.onNode(hasText("Care record 2") and hasAnyAncestor(isDialog())).assertExists()
            compose.onNode(hasText("Do not wash") and hasAnyAncestor(isDialog())).assertExists()
            compose.onNode(hasScrollToIndexAction() and hasAnyAncestor(isDialog())).performScrollToNode(hasText("Care record 1"))
            compose.onNode(hasText("Care record 1") and hasAnyAncestor(isDialog())).assertExists()
            compose.onNode(hasText("Machine wash") and hasAnyAncestor(isDialog())).performScrollTo().assertIsDisplayed()
            compose.waitForIdle(); captureQa("en-tablet-care-history.png")
        }
    }
}
