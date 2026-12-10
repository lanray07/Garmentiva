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
class LoadEditingTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun garment(name: String = "QA load member", temperature: Int = 40, cycle: String = "NORMAL") = Garment(name = name, colour = "dark", fabric = "cotton", wash = "MACHINE", maxCelsius = temperature, cycle = cycle, confirmed = true, confirmedAt = 1000)
    private fun database(name: String) = Room.databaseBuilder(context, GarmentDatabase::class.java, name).addMigrations(*GarmentDatabase.ALL_MIGRATIONS).build()
    private fun checkDatabase(name: String, block: suspend (GarmentDatabase) -> Unit) = runBlocking {
        context.deleteDatabase(name)
        val db = database(name)
        try { block(db) } finally { db.close(); context.deleteDatabase(name) }
    }
    private suspend fun rejects(block: suspend () -> Unit) {
        try { block(); fail("Unsafe or stale load edit accepted") } catch (_: IllegalArgumentException) { }
    }

    @Test fun replacementPersistsAndRecalculatesWithoutChangingCare() = runBlocking {
        val name = "qa-load-edit-reopen.db"; context.deleteDatabase(name)
        var db = database(name); val a = garment(); val b = garment("QA gentler", 30, "VERY_GENTLE")
        db.dao().saveConfirmed(a); db.dao().saveConfirmed(b)
        db.dao().createLoad(listOf(a.id), "Original", 60)
        val original = db.dao().loads().first().single()
        db.dao().editPlannedLoad(original, setOf(a.id), listOf(b.id), "  Delicates  ", 45)
        db.close(); db = database(name)
        val updated = db.dao().getLoad(original.id)!!
        assertEquals("Delicates", updated.name); assertEquals(45, updated.durationMinutes)
        assertEquals(30, updated.maxCelsius); assertEquals("VERY_GENTLE", updated.cycle)
        assertEquals(listOf(b.id), db.dao().members(original.id)); assertNull(updated.endsAt)
        assertEquals(1, db.dao().history(a.id).first().size); assertEquals(1, db.dao().history(b.id).first().size)
        db.dao().start(original.id, 1000); assertEquals(2_701_000L, db.dao().getLoad(original.id)!!.endsAt)
        db.close(); context.deleteDatabase(name); Unit
    }

    @Test fun invalidMembershipNeverChangesTheSavedLoad() = checkDatabase("qa-load-invalid-members.db") { db ->
        val dao = db.dao(); val a = garment(); val archived = garment(); val unknown = garment().copy(confirmed = false)
        val hand = garment().copy(wash = "HAND"); val notes = garment().copy(notes = "Special instructions")
        listOf(a, archived, unknown, hand, notes).forEach { dao.save(it) }; dao.archive(archived.id, true)
        dao.createLoad(listOf(a.id), "Original")
        val original = dao.loads().first().single()
        for (ids in listOf(emptyList(), listOf(a.id, a.id), listOf("missing"), listOf(archived.id), listOf(unknown.id), listOf(hand.id), listOf(notes.id))) {
            rejects { dao.editPlannedLoad(original, setOf(a.id), ids, "Changed", 20) }
            assertEquals(original, dao.getLoad(original.id)); assertEquals(listOf(a.id), dao.members(original.id))
        }
    }

    @Test fun staleMetadataCannotOverwriteAnotherEdit() = checkDatabase("qa-load-stale-metadata.db") { db ->
        val dao = db.dao(); val a = garment(); dao.saveConfirmed(a); dao.createLoad(listOf(a.id), "Original")
        val original = dao.loads().first().single()
        dao.editPlannedLoad(original, setOf(a.id), listOf(a.id), "First edit", 45)
        assertEquals("First edit", dao.plannedLoadSnapshot(original.id).load.name)
        rejects { dao.editPlannedLoad(original, setOf(a.id), listOf(a.id), "Stale edit", 90) }
        assertEquals("First edit", dao.getLoad(original.id)!!.name); assertEquals(45, dao.getLoad(original.id)!!.durationMinutes)
    }

    @Test fun staleMembershipRejectsEvenWhenAllLoadSettingsAreIdentical() = checkDatabase("qa-load-stale-members.db") { db ->
        val dao = db.dao(); val a = garment(); val b = garment(); listOf(a, b).forEach { dao.saveConfirmed(it) }
        dao.createLoad(listOf(a.id), "Same settings")
        val original = dao.loads().first().single()
        dao.editPlannedLoad(original, setOf(a.id), listOf(b.id), original.name, original.durationMinutes)
        assertEquals(original, dao.getLoad(original.id))
        rejects { dao.editPlannedLoad(original, setOf(a.id), listOf(a.id), "Stale edit", 30) }
        assertEquals(listOf(b.id), dao.members(original.id))
    }

    @Test fun startedPausedCompletedAndCancelledLoadsCannotBeEdited() = checkDatabase("qa-load-locked.db") { db ->
        val dao = db.dao(); val a = garment(); dao.saveConfirmed(a)
        for (state in listOf("running", "paused", "completed", "cancelled")) {
            dao.createLoad(listOf(a.id), state)
            val planned = dao.loads().first().first { it.name == state }
            if (state == "cancelled") dao.cancel(planned.id) else {
                dao.start(planned.id, 1000)
                if (state == "paused") dao.pause(planned.id, 2000)
                if (state == "completed") dao.complete(planned.id)
            }
            val locked = dao.getLoad(planned.id)!!
            rejects { dao.plannedLoadSnapshot(planned.id) }
            rejects { dao.editPlannedLoad(planned, setOf(a.id), listOf(a.id), "Stale planned", 20) }
            rejects { dao.editPlannedLoad(locked, setOf(a.id), listOf(a.id), "Locked state", 20) }
            assertEquals(locked, dao.getLoad(planned.id)); assertEquals(listOf(a.id), dao.members(planned.id))
        }
    }

    @Test fun savingUsesCurrentRestrictionsAndComposition() = checkDatabase("qa-load-current-care.db") { db ->
        val dao = db.dao(); val a = garment(); val b = garment(); listOf(a, b).forEach { dao.saveConfirmed(it) }
        dao.createLoad(listOf(a.id), "Review")
        val original = dao.loads().first().single()
        dao.saveConfirmed(a.copy(maxCelsius = 30, cycle = "GENTLE"))
        dao.editPlannedLoad(original, setOf(a.id), listOf(a.id), original.name, 60)
        val updated = dao.getLoad(original.id)!!
        assertEquals(30, updated.maxCelsius); assertEquals("GENTLE", updated.cycle)
        dao.saveProfile(GarmentProfile(a.id), listOf(FabricPart(a.id, "COTTON", "100")))
        dao.saveProfile(GarmentProfile(b.id), listOf(FabricPart(b.id, "POLYESTER", "100")))
        rejects { dao.editPlannedLoad(updated, setOf(a.id), listOf(a.id, b.id), "Mixed", 30) }
        dao.saveConfirmed(dao.getGarment(a.id)!!.copy(wash = "DO_NOT_WASH"))
        rejects { dao.editPlannedLoad(updated, setOf(a.id), listOf(a.id), "Restricted", 30) }
        assertEquals(updated, dao.getLoad(updated.id)); assertEquals(listOf(a.id), dao.members(updated.id))
    }

    @Test fun invalidNameAndDurationRetainSavedDetails() = checkDatabase("qa-load-invalid-details.db") { db ->
        val dao = db.dao(); val a = garment(); dao.saveConfirmed(a); dao.createLoad(listOf(a.id), "Original")
        val original = dao.loads().first().single()
        for ((name, duration) in listOf(" " to 60, "x".repeat(121) to 60, "Valid" to 0, "Valid" to 1441)) {
            rejects { dao.editPlannedLoad(original, setOf(a.id), listOf(a.id), name, duration) }
            assertEquals(original, dao.getLoad(original.id)); assertEquals(listOf(a.id), dao.members(original.id))
        }
    }

    @Test fun databaseWriteFailureRollsBackSettingsAndMembershipTogether() = checkDatabase("qa-load-atomic-edit.db") { db ->
        val dao = db.dao(); val a = garment(); val b = garment().copy(id = "qa-trigger-target")
        listOf(a, b).forEach { dao.saveConfirmed(it) }; dao.createLoad(listOf(a.id), "Original")
        val original = dao.loads().first().single()
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER qa_reject_member BEFORE INSERT ON load_garments WHEN NEW.garmentId = 'qa-trigger-target' BEGIN SELECT RAISE(ABORT, 'QA forced membership write failure'); END")
        val failed = runCatching { dao.editPlannedLoad(original, setOf(a.id), listOf(b.id), "Changed", 45) }
        assertTrue(failed.isFailure)
        assertEquals(original, dao.getLoad(original.id)); assertEquals(listOf(a.id), dao.members(original.id))
    }
}
