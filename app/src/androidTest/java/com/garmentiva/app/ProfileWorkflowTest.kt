package com.garmentiva.app

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ProfileWorkflowTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun database() = Room.databaseBuilder(context, GarmentDatabase::class.java, "garmentiva.db").addMigrations(*GarmentDatabase.ALL_MIGRATIONS).build()
    private fun prepare(): Garment {
        assertEquals("com.garmentiva.app.qa", context.packageName)
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("language", "en").putBoolean("onboarded", true).commit()
        val g = Garment(name = "QA details ${UUID.randomUUID()}", wash = "DO_NOT_WASH", confirmed = true, confirmedAt = System.currentTimeMillis())
        val db = database(); runBlocking { db.dao().saveConfirmed(g) }; db.close(); return g
    }
    private fun openDetails(g: Garment) {
        compose.onNodeWithText("Garments").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("garment-${g.id}"))
        compose.onNode(hasText("Details, wears & costs") and hasAnyAncestor(hasTestTag("garment-${g.id}"))).performScrollTo().performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("Edit garment details").fetchSemanticsNodes().isNotEmpty() }
    }
    @Test fun plannedRepairCanBeCompletedWithAnExplicitActualCost() {
        val g = prepare(); val db = database()
        val repair = Repair(garmentId = g.id, description = "QA repair ${UUID.randomUUID()}", cost = "0", replacement = "80", currency = "GBP", status = "PLANNED", costRecorded = false)
        runBlocking { db.dao().recordRepair(repair) }; db.close()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Care").performClick()
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("repair-${repair.id}"))
            compose.onNode(hasText("Actual repair cost not recorded") and hasAnyAncestor(hasTestTag("repair-${repair.id}"))).assertExists()
            compose.onNode(hasText("Edit repair") and hasAnyAncestor(hasTestTag("repair-${repair.id}"))).performScrollTo().performClick()
            compose.onNode(hasText("Planned") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
            compose.onNode(hasText("Completed") and hasClickAction()).performClick()
            compose.onNode(hasSetTextAction() and hasText("Actual repair cost") and hasAnyAncestor(isDialog())).performScrollTo().performTextReplacement("15")
            compose.onNode(hasText("Record repair") and hasAnyAncestor(isDialog())).performScrollTo().performClick()
            compose.waitUntil(10000) { compose.onAllNodes(hasText("Record repair") and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isEmpty() }
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("repair-${repair.id}"))
            compose.waitUntil(10000) { compose.onAllNodes(hasText("Completed") and hasAnyAncestor(hasTestTag("repair-${repair.id}"))).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(hasText("Completed") and hasAnyAncestor(hasTestTag("repair-${repair.id}"))).assertExists()
            compose.onNode(hasText("Recorded repair cost: £15.00") and hasAnyAncestor(hasTestTag("repair-${repair.id}"))).assertExists()
            compose.onNode(hasText("Estimated replacement cost avoided: £65.00") and hasAnyAncestor(hasTestTag("repair-${repair.id}"))).assertExists()
            compose.waitForIdle(); captureQa("en-tablet-completed-repair.png")
        }
        val reopened = database(); runBlocking { assertEquals("COMPLETED", reopened.dao().getRepair(repair.id)!!.status); assertEquals("15", reopened.dao().getRepair(repair.id)!!.cost) }; reopened.close()
    }
    @Test fun purchaseAndDuplicateWearEntryDriveRecordedCostPerWear() {
        val g = prepare()
        ActivityScenario.launch(MainActivity::class.java).use {
            openDetails(g)
            compose.onNodeWithText("Edit garment details").performScrollTo().performClick()
            compose.onNode(hasSetTextAction() and hasText("Purchase price (optional)")).performScrollTo().performTextReplacement("60")
            compose.onNodeWithText("Save details").performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("Save details").fetchSemanticsNodes().isEmpty() }
            repeat(2) {
                compose.onNodeWithText("Record a wear day").performScrollTo().performClick()
                compose.onNodeWithText("Confirm wear day").performClick()
                compose.waitUntil(10000) { compose.onAllNodesWithText("Confirm wear day").fetchSemanticsNodes().isEmpty() }
            }
            compose.onNodeWithTag("profile-content").performScrollToNode(hasText("1 recorded wear day"))
            compose.onNodeWithText("1 recorded wear day").assertExists()
            compose.onNodeWithText("Purchase cost per recorded wear day: £60.00").assertExists()
            compose.waitForIdle(); captureQa("en-tablet-garment-costs.png")
        }
        val db = database(); runBlocking { assertEquals("60", db.dao().getProfile(g.id)!!.purchaseAmount); assertEquals(1, db.dao().getWears(g.id).size); assertEquals("DO_NOT_WASH", db.dao().getGarment(g.id)!!.wash) }; db.close()
    }
    @Test fun compositionAboveOneHundredDisablesSaveAndValidCorrectionPersists() {
        val g = prepare(); val db = database()
        runBlocking { db.dao().saveProfile(GarmentProfile(g.id), listOf(FabricPart(g.id, "COTTON", "70"), FabricPart(g.id, "POLYESTER", "30"))) }; db.close()
        ActivityScenario.launch(MainActivity::class.java).use {
            openDetails(g); compose.onNodeWithText("Edit garment details").performScrollTo().performClick()
            val fields = compose.onAllNodes(hasSetTextAction() and hasText("Percentage (optional)"))
            fields[0].performScrollTo().performTextReplacement("80")
            compose.onNodeWithText("Save details").assertIsNotEnabled()
            fields[1].performScrollTo().performTextReplacement("20")
            compose.onNodeWithText("Save details").assertIsEnabled().performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("Save details").fetchSemanticsNodes().isEmpty() }
        }
        val reopened = database(); runBlocking { assertEquals(listOf("80", "20"), reopened.dao().getParts(listOf(g.id)).sortedBy { it.material }.map { it.percent }) }; reopened.close()
    }
}
