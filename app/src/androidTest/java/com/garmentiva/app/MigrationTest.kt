package com.garmentiva.app

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @Test fun versionTwoUpgradePreservesCareHistoryAndDoesNotInventPurchaseOrWearData() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "qa-migration-v2.db"; context.deleteDatabase(name)
        val schema = JSONObject(InstrumentationRegistry.getInstrumentation().context.assets.open("com.garmentiva.app.GarmentDatabase/2.json").bufferedReader().use { it.readText() }).getJSONObject("database")
        val file = context.getDatabasePath(name); file.parentFile!!.mkdirs()
        val legacy = SQLiteDatabase.openOrCreateDatabase(file, null)
        val entities = schema.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i); val table = entity.getString("tableName")
            legacy.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
            val indexes = entity.getJSONArray("indices")
            for (j in 0 until indexes.length()) legacy.execSQL(indexes.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
        }
        legacy.execSQL("INSERT INTO garments VALUES ('v2-garment', 'Existing shirt', 'dark', 'cotton', 0, 'DO_NOT_WASH', NULL, NULL, 'FORBIDDEN', 'FORBIDDEN', 'UNKNOWN', 1, 1000, 2, '', NULL, 0)")
        legacy.execSQL("INSERT INTO repairs VALUES ('v2-repair', 'v2-garment', 'Button', '15', '80', 'GBP', 1000)")
        legacy.execSQL("INSERT INTO care_revisions VALUES ('v2-history', 'v2-garment', 2, 1000, 1000, 'MANUAL_CONFIRMATION', 'DO_NOT_WASH', NULL, NULL, 'FORBIDDEN', 'FORBIDDEN', 'UNKNOWN', '', NULL)")
        legacy.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)")
        legacy.execSQL("INSERT INTO room_master_table VALUES (42, ?)", arrayOf(schema.getString("identityHash")))
        legacy.version = 2; legacy.close()
        val db = Room.databaseBuilder(context, GarmentDatabase::class.java, name).addMigrations(*GarmentDatabase.ALL_MIGRATIONS).build()
        val details = db.dao().profileDetails("v2-garment")
        assertNull(details.profile.purchaseAmount); assertTrue(details.wears.isEmpty()); assertTrue(details.parts.isEmpty())
        assertEquals("DO_NOT_WASH", db.dao().getGarment("v2-garment")!!.wash)
        assertEquals("v2-history", db.dao().history("v2-garment").first().single().id)
        assertEquals("COMPLETED", details.repairs.single().status); assertEquals("15", details.repairs.single().paid()!!.amount.toPlainString())
        db.close(); context.deleteDatabase(name); Unit
    }
    @Test fun versionOneRecordsAndUncertainDatesSurviveMigration() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val testContext = InstrumentationRegistry.getInstrumentation().context
        val name = "qa-migration-v1.db"; context.deleteDatabase(name)
        val schema = JSONObject(testContext.assets.open("com.garmentiva.app.GarmentDatabase/1.json").bufferedReader().use { it.readText() }).getJSONObject("database")
        val file = context.getDatabasePath(name); file.parentFile!!.mkdirs()
        val legacy = SQLiteDatabase.openOrCreateDatabase(file, null)
        val entities = schema.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val table = entity.getString("tableName")
            legacy.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
            val indexes = entity.getJSONArray("indices")
            for (j in 0 until indexes.length()) legacy.execSQL(indexes.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
        }
        fun oldGarment(id: String, confirmed: Boolean) = ContentValues().apply {
            put("id", id); put("name", id); put("colour", "dark"); put("fabric", "cotton"); put("separate", 0)
            put("wash", "MACHINE"); put("maxCelsius", 30); put("cycle", "GENTLE"); put("bleach", "FORBIDDEN"); put("tumble", "FORBIDDEN"); put("iron", "UNKNOWN")
            put("confirmed", if (confirmed) 1 else 0); putNull("confirmedAt"); put("careVersion", 3); put("notes", ""); putNull("image"); put("archived", 0)
        }
        legacy.insertOrThrow("garments", null, oldGarment("legacy-confirmed", true))
        legacy.insertOrThrow("garments", null, oldGarment("legacy-unknown", false))
        legacy.execSQL("INSERT INTO loads VALUES ('legacy-load', 'Existing load', 30, 'GENTLE', 4600000, 0)")
        legacy.execSQL("INSERT INTO load_garments VALUES ('legacy-load', 'legacy-confirmed')")
        legacy.execSQL("INSERT INTO repairs VALUES ('legacy-repair', 'legacy-confirmed', 'Button', '15', '80', 'GBP', 1000)")
        legacy.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)")
        legacy.execSQL("INSERT INTO room_master_table VALUES (42, ?)", arrayOf(schema.getString("identityHash")))
        legacy.version = 1; legacy.close()

        val db = Room.databaseBuilder(context, GarmentDatabase::class.java, name).addMigrations(*GarmentDatabase.ALL_MIGRATIONS).build()
        val current = db.dao().getGarment("legacy-confirmed")!!
        assertEquals(3, current.careVersion); assertNull(current.confirmedAt)
        val audit = db.dao().history(current.id).first().single()
        assertEquals(3, audit.version); assertNull(audit.confirmedAt); assertEquals("LEGACY_USER_CONFIRMATION", audit.provenance)
        assertTrue(db.dao().history("legacy-unknown").first().isEmpty())
        val load = db.dao().getLoad("legacy-load")!!
        assertEquals(60, load.durationMinutes); assertFalse(load.cancelled); assertNull(load.pausedRemaining); assertEquals(4600000L, load.endsAt)
        assertEquals(listOf(current.id), db.dao().members(load.id))
        assertEquals("15", db.dao().repairs().first().single().cost)
        assertEquals("COMPLETED", db.dao().repairs().first().single().status)
        assertTrue(db.dao().repairs().first().single().costRecorded)
        assertTrue(db.dao().fabricParts().first().isEmpty())
        assertTrue(db.dao().wears().first().isEmpty())
        db.dao().saveConfirmed(current.copy(wash = "DO_NOT_WASH", confirmedAt = 9000))
        assertEquals(listOf(4, 3), db.dao().history(current.id).first().map { it.version })
        db.close(); context.deleteDatabase(name); Unit
    }
}
