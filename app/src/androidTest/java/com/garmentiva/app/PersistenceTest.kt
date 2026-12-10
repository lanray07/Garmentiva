package com.garmentiva.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PersistenceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun database(name: String) = Room.databaseBuilder(context, GarmentDatabase::class.java, name).build()
    private fun garment(name: String) = Garment(name = name, colour = "dark", fabric = "cotton", wash = "MACHINE", maxCelsius = 30, cycle = "GENTLE", confirmed = true)
    @Test fun garmentRepairAndTimerSurviveDatabaseReopen() = runBlocking {
        val name = "persistence-test.db"; context.deleteDatabase(name)
        var db = database(name); val g = garment("QA shirt")
        db.dao().save(g)
        db.dao().save(Repair(garmentId = g.id, description = "Button", cost = "15", replacement = "80", currency = "GBP"))
        db.dao().createLoad(listOf(g.id), "QA load")
        val load = db.dao().loads().first().single(); db.dao().start(load.id, 1000000)
        db.close(); db = database(name)
        assertEquals(g, db.dao().garments().first().single())
        assertEquals("15", db.dao().repairs().first().single().cost)
        assertEquals(4600000L, db.dao().loads().first().single().endsAt)
        assertFalse(db.dao().loads().first().single().completed)
        db.dao().deleteAll(); assertTrue(db.dao().repairs().first().isEmpty()); assertTrue(db.dao().loads().first().isEmpty())
        db.close(); context.deleteDatabase(name); Unit
    }
    @Test fun changedRestrictionBlocksPreviouslySavedLoad() = runBlocking {
        val name = "revalidation-test.db"; context.deleteDatabase(name); val db = database(name)
        val g = garment("QA shirt"); db.dao().save(g); db.dao().createLoad(listOf(g.id), "QA")
        val load = db.dao().loads().first().single(); db.dao().save(g.copy(wash = "DO_NOT_WASH"))
        try { db.dao().start(load.id, 1L); fail("Unsafe load started") } catch (_: IllegalArgumentException) { }
        assertNull(db.dao().loads().first().single().endsAt)
        db.close(); context.deleteDatabase(name); Unit
    }
    @Test fun unknownCareCannotBePersistedAsPlannedLoad() = runBlocking {
        val name = "unknown-test.db"; context.deleteDatabase(name); val db = database(name)
        val g = Garment(name = "Unknown"); db.dao().save(g)
        try { db.dao().createLoad(listOf(g.id), "Unsafe"); fail("Unknown care was accepted") } catch (_: IllegalArgumentException) { }
        assertTrue(db.dao().loads().first().isEmpty())
        db.close(); context.deleteDatabase(name); Unit
    }
    @Test fun archivedGarmentCannotStartPlannedLoad() = runBlocking {
        val name = "archive-test.db"; context.deleteDatabase(name); val db = database(name)
        val g = garment("QA shirt"); db.dao().save(g); db.dao().createLoad(listOf(g.id), "QA")
        val load = db.dao().loads().first().single(); db.dao().save(g.copy(archived = true))
        try { db.dao().start(load.id, 1L); fail("Archived garment accepted") } catch (_: IllegalArgumentException) { }
        db.close(); context.deleteDatabase(name); Unit
    }
}
