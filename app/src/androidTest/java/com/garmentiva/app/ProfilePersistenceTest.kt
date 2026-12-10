package com.garmentiva.app

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.garmentiva.core.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.math.BigDecimal

@RunWith(AndroidJUnit4::class)
class ProfilePersistenceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun database(name: String) = Room.databaseBuilder(context, GarmentDatabase::class.java, name).addMigrations(*GarmentDatabase.ALL_MIGRATIONS).build()
    @Test fun futureAndArchivedWearDaysAreRejected() = runBlocking {
        val name = "qa-wear-validation.db"; context.deleteDatabase(name); val db = database(name)
        val g = Garment(name = "QA wear validation"); db.dao().save(g)
        try { db.dao().recordWear(WearDay(garmentId = g.id, wornOn = LocalDate.now().plusDays(1).toString())); fail("Future wear accepted") } catch (_: IllegalArgumentException) { }
        db.dao().archive(g.id, true)
        try { db.dao().recordWear(WearDay(garmentId = g.id, wornOn = LocalDate.now().toString())); fail("Archived wear accepted") } catch (_: IllegalArgumentException) { }
        assertTrue(db.dao().getWears(g.id).isEmpty())
        db.close(); context.deleteDatabase(name); Unit
    }
    @Test fun profilesCompositionWearsAndRepairsPersistWithoutChangingCare() = runBlocking {
        val name = "qa-profile.db"; context.deleteDatabase(name); var db = database(name)
        val g = Garment(name = "QA profile", wash = "DO_NOT_WASH", confirmed = true, confirmedAt = 1000)
        db.dao().saveConfirmed(g)
        val profile = GarmentProfile(g.id, brand = "Example", category = "JACKET", purchaseAmount = "60", purchaseCurrency = "GBP", compositionSource = "LABEL_TRANSCRIPTION")
        db.dao().saveProfile(profile, listOf(FabricPart(g.id, "COTTON", "80"), FabricPart(g.id, "POLYESTER", null)))
        val today = LocalDate.now()
        repeat(30) { index -> assertTrue(db.dao().recordWear(WearDay(garmentId = g.id, wornOn = today.minusDays(index.toLong()).toString()))) }
        assertFalse(db.dao().recordWear(WearDay(garmentId = g.id, wornOn = today.toString())))
        db.dao().recordRepair(Repair(garmentId = g.id, description = "Button", cost = "15", replacement = "80", currency = "GBP"))
        db.close(); db = database(name)
        val details = db.dao().profileDetails(g.id)
        assertEquals(30, details.wears.size); assertEquals(2, details.parts.size); assertNull(details.parts.first { it.material == "POLYESTER" }.percent)
        assertEquals("DO_NOT_WASH", db.dao().getGarment(g.id)!!.wash); assertEquals(1, db.dao().getGarment(g.id)!!.careVersion)
        val costs = GarmentCosts.overview(Money(BigDecimal(details.profile.purchaseAmount), "GBP"), details.repairs.map { Expense(it.id, it.paid()!!) }, details.wears.size)
        assertEquals(BigDecimal("2.50"), costs.totalPerWear)
        db.dao().removeWear(details.wears.first().id); assertEquals(29, db.dao().getWears(g.id).size)
        db.dao().deleteAll(); assertTrue(db.dao().profiles().first().isEmpty()); assertTrue(db.dao().fabricParts().first().isEmpty()); assertTrue(db.dao().wears().first().isEmpty())
        db.close(); context.deleteDatabase(name); Unit
    }
    @Test fun invalidCompositionAndStaleEditsRollbackAtomically() = runBlocking {
        val name = "qa-profile-validation.db"; context.deleteDatabase(name); val db = database(name)
        val g = Garment(name = "QA"); db.dao().save(g)
        val profile = GarmentProfile(g.id)
        db.dao().saveProfile(profile, listOf(FabricPart(g.id, "COTTON", "100")))
        try { db.dao().saveProfile(profile, listOf(FabricPart(g.id, "COTTON", "80"), FabricPart(g.id, "WOOL", "30"))); fail("Over 100 accepted") } catch (_: IllegalArgumentException) { }
        assertEquals("100", db.dao().getParts(listOf(g.id)).single().percent)
        db.dao().saveProfile(profile.copy(brand = "New"), emptyList())
        try { db.dao().saveProfile(profile.copy(brand = "Stale"), emptyList()); fail("Stale profile accepted") } catch (_: IllegalArgumentException) { }
        assertEquals("New", db.dao().getProfile(g.id)!!.brand)
        db.close(); context.deleteDatabase(name); Unit
    }
    @Test fun unknownCostsStayUnknownAndCompletedRepairsRequireAnAmount() = runBlocking {
        val name = "qa-repair-status.db"; context.deleteDatabase(name); val db = database(name)
        val g = Garment(name = "QA"); db.dao().save(g)
        val planned = Repair(garmentId = g.id, description = "Mend seam", cost = "0", replacement = "80", currency = "GBP", status = "PLANNED", costRecorded = false)
        db.dao().recordRepair(planned)
        assertNull(db.dao().getRepair(planned.id)!!.paid())
        try { db.dao().recordRepair(planned.copy(status = "COMPLETED")); fail("Unknown completion cost accepted") } catch (_: IllegalArgumentException) { }
        db.dao().recordRepair(planned.copy(status = "COMPLETED", costRecorded = true, cost = "15"))
        assertEquals("15", db.dao().getRepair(planned.id)!!.paid()!!.amount.toPlainString())
        try { db.dao().recordRepair(planned.copy(description = "Stale")); fail("Stale repair accepted") } catch (_: IllegalArgumentException) { }
        db.close(); context.deleteDatabase(name); Unit
    }
    @Test fun compositionChangeInvalidatesAnExistingMixedLoad() = runBlocking {
        val name = "qa-composition-plan.db"; context.deleteDatabase(name); val db = database(name)
        val first = Garment(name = "A", wash = "MACHINE", maxCelsius = 30, cycle = "GENTLE", colour = "dark", fabric = "mixed", confirmed = true)
        val second = first.copy(id = java.util.UUID.randomUUID().toString(), name = "B")
        db.dao().save(first); db.dao().save(second); db.dao().createLoad(listOf(first.id, second.id), "QA load")
        val load = db.dao().loads().first().single()
        db.dao().saveProfile(GarmentProfile(first.id), listOf(FabricPart(first.id, "COTTON", "80"), FabricPart(first.id, "POLYESTER", "20")))
        try { db.dao().start(load.id, 1000); fail("Different composition accepted") } catch (_: IllegalArgumentException) { }
        assertNull(db.dao().getLoad(load.id)!!.endsAt)
        db.close(); context.deleteDatabase(name); Unit
    }
    @Test fun instrumentationUsesAnIsolatedQaPackage() {
        assertEquals("com.garmentiva.app.qa", context.packageName)
        val main = runCatching { context.packageManager.getApplicationInfo("com.garmentiva.app", 0) }.getOrNull()
        if (main != null) assertNotEquals(main.uid, context.applicationInfo.uid)
    }
}
