package com.garmentiva.app

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CareAndTimerTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun database(name: String) = Room.databaseBuilder(context, GarmentDatabase::class.java, name).addMigrations(*GarmentDatabase.ALL_MIGRATIONS).build()
    private fun garment() = Garment(name = "QA care history", colour = "dark", fabric = "cotton", wash = "MACHINE", maxCelsius = 40, cycle = "NORMAL", confirmed = true, confirmedAt = 1000)

    @Test fun historyAndCurrentRecordAreWrittenTogetherAndStaleEditsReject() = runBlocking {
        val name = "qa-care-audit.db"; context.deleteDatabase(name)
        val db = database(name); val g = garment()
        db.dao().saveConfirmed(g, 1000)
        db.dao().saveConfirmed(g.copy(wash = "DO_NOT_WASH", confirmedAt = 2000), 2000)
        val history = db.dao().history(g.id).first()
        assertEquals(listOf(2, 1), history.map { it.version })
        assertEquals(listOf("DO_NOT_WASH", "MACHINE"), history.map { it.wash })
        assertEquals(2, db.dao().getGarment(g.id)!!.careVersion)
        try { db.dao().saveConfirmed(g.copy(maxCelsius = 60), 3000); fail("Stale edit accepted") } catch (_: IllegalArgumentException) { }
        assertEquals("DO_NOT_WASH", db.dao().getGarment(g.id)!!.wash)
        assertEquals(2, db.dao().history(g.id).first().size)
        db.dao().archive(g.id, true)
        assertEquals(2, db.dao().history(g.id).first().size)
        assertEquals(2, db.dao().getGarment(g.id)!!.careVersion)
        db.dao().deleteAll(); assertTrue(db.dao().history(g.id).first().isEmpty())
        db.close(); context.deleteDatabase(name); Unit
    }

    @Test fun configurableTimerTransitionsPersistAcrossReopen() = runBlocking {
        val name = "qa-reminder-transitions.db"; context.deleteDatabase(name)
        var db = database(name); val g = garment(); db.dao().saveConfirmed(g)
        db.dao().createLoad(listOf(g.id), "Thirty minutes", 30)
        val id = db.dao().loads().first().single().id
        db.dao().start(id, 1_000_000)
        db.dao().pause(id, 1_600_000)
        db.close(); db = database(name)
        var load = db.dao().getLoad(id)!!
        assertNull(load.endsAt); assertEquals(1_200_000L, load.pausedRemaining)
        db.dao().extend(id, 2_000_000, 15)
        db.dao().resume(id, 2_000_000)
        load = db.dao().getLoad(id)!!
        assertEquals(4_100_000L, load.endsAt); assertNull(load.pausedRemaining)
        db.dao().cancel(id)
        try { db.dao().start(id, 3_000_000); fail("Cancelled load started") } catch (_: IllegalArgumentException) { }
        db.close(); db = database(name)
        load = db.dao().getLoad(id)!!
        assertTrue(load.cancelled); assertFalse(load.completed); assertNull(load.endsAt)
        db.close(); context.deleteDatabase(name); Unit
    }

    @Test fun changedCareBlocksResumeAndRetainsPausedState() = runBlocking {
        val name = "qa-paused-safety.db"; context.deleteDatabase(name)
        val db = database(name); val g = garment(); db.dao().saveConfirmed(g)
        db.dao().createLoad(listOf(g.id), "Paused load")
        val id = db.dao().loads().first().single().id
        db.dao().start(id, 1000); db.dao().pause(id, 2000)
        db.dao().saveConfirmed(g.copy(maxCelsius = 30, confirmedAt = 3000))
        try { db.dao().resume(id, 4000); fail("Stale temperature accepted") } catch (_: IllegalArgumentException) { }
        assertNotNull(db.dao().getLoad(id)!!.pausedRemaining)
        assertNull(db.dao().getLoad(id)!!.endsAt)
        db.close(); context.deleteDatabase(name); Unit
    }
}
