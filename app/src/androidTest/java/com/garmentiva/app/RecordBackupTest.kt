package com.garmentiva.app

import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.garmentiva.core.PortableVault
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import java.io.*
import java.util.*
import java.util.zip.*

/** All databases, photos and settings are isolated fixtures; never touches the personal Fire DB. */
class RecordBackupTest {
    private lateinit var context: Context
    private lateinit var root: File
    private val opened = mutableListOf<GarmentDatabase>()
    private val password = "Synthetic recovery phrase 2026 é".toCharArray()
    @Before fun setup() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        check(base.packageName == "com.garmentiva.app.qa")
        root = File(base.cacheDir, "backup-tests-${UUID.randomUUID()}").apply { mkdirs() }
        context = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir() = File(root, "files").apply { mkdirs() }
            override fun getDatabasePath(name: String) = File(root, "db/$name").also { it.parentFile!!.mkdirs() }
            override fun deleteDatabase(name: String) = SQLiteDatabase.deleteDatabase(getDatabasePath(name))
            override fun getSharedPreferences(name: String, mode: Int) = base.getSharedPreferences(root.name + name, mode)
        }
    }
    @After fun cleanup() { opened.forEach { it.close() }; root.deleteRecursively() }
    private fun db(name: String) = Room.databaseBuilder(context, GarmentDatabase::class.java, name).addMigrations(*GarmentDatabase.ALL_MIGRATIONS).build().also { opened.add(it) }
    private fun seed(source: GarmentDatabase) = runBlocking {
        val folder = context.filesDir.resolve("labels").apply { mkdirs() }
        val photo = folder.resolve("synthetic.jpg")
        Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).let { bitmap ->
            photo.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }; bitmap.recycle()
        }
        val dao = source.dao()
        dao.saveConfirmed(Garment(id="restricted",name="Synthetic silk",wash="DO_NOT_WASH",bleach="FORBIDDEN",tumble="FORBIDDEN",confirmed=true,confirmedAt=1000,image=photo.path,notes="Synthetic restrictive note"),2000)
        dao.saveConfirmed(Garment(id="machine",name="Synthetic cotton",colour="dark",fabric="cotton",wash="MACHINE",maxCelsius=30,cycle="GENTLE",bleach="FORBIDDEN",tumble="FORBIDDEN",confirmed=true,confirmedAt=1100),2100)
        dao.recordRepair(Repair(id="repair",garmentId="restricted",description="Synthetic stitch",cost="10.50",replacement="90",currency="GBP",createdAt=3000))
        dao.saveProfile(GarmentProfile("machine",brand="Synthetic",category="SHIRT",purchaseAmount="50.00",purchaseDate="2025-01-01"),listOf(FabricPart("machine","COTTON","100")))
        dao.recordWear(WearDay(id="wear",garmentId="machine",wornOn="2025-01-02",recordedAt=4000))
        dao.createLoad(listOf("machine"),"Synthetic load",45)
        photo.readBytes()
    }
    @Test fun pythonUnicodeEnvelopeIsCompatibleOnAndroid() {
        val fixture = Properties().apply { InstrumentationRegistry.getInstrumentation().context.assets.open("portable-vault-fixture.properties").use { load(it) } }
        val sealed = fixture.getProperty("sealed_hex").chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val phrase = String(Base64.getDecoder().decode(fixture.getProperty("pass_utf8_b64")), Charsets.UTF_8).toCharArray()
        assertArrayEquals(Base64.getDecoder().decode(fixture.getProperty("plain_b64")), PortableVault.decrypt(sealed,phrase))
    }
    @Test fun allEightTablesAndPhotosRoundTripWithRestrictiveCareIntact() = runBlocking {
        val source=db("source.db");val photo=seed(source);val destination=db("destination.db")
        val service=RecordBackup(context,destination)
        val prepared=service.prepare(RecordBackup(context,source).export(password),password)
        assertEquals(2,prepared.garmentCount);assertEquals(1,prepared.imageCount);assertEquals(1,prepared.loadCount)
        service.restore(prepared)
        val garment=destination.dao().getGarment("restricted")!!
        assertEquals("DO_NOT_WASH",garment.wash);assertEquals("FORBIDDEN",garment.bleach);assertEquals("FORBIDDEN",garment.tumble)
        assertEquals(1000L,garment.confirmedAt);assertEquals(1,garment.careVersion)
        assertArrayEquals(photo,File(garment.image!!).readBytes());assertNotEquals(source.dao().getGarment("restricted")!!.image,garment.image)
        val revision=destination.dao().history("restricted").first().single()
        assertEquals(2000L,revision.recordedAt);assertEquals("MANUAL_CONFIRMATION",revision.provenance)
        assertArrayEquals(photo,File(revision.image!!).readBytes())
        assertEquals(source.dao().reportRepairs(),destination.dao().reportRepairs())
        assertEquals(source.dao().reportProfiles(),destination.dao().reportProfiles())
        assertEquals(source.dao().getParts(listOf("machine")),destination.dao().getParts(listOf("machine")))
        assertEquals(source.dao().reportWears(),destination.dao().reportWears())
        assertEquals(source.dao().loads().first(),destination.dao().loads().first())
        val load=source.dao().loads().first().single();assertEquals(listOf("machine"),destination.dao().members(load.id))
        assertFalse(LaundryNotifications.enabled(context))
    }
    @Test fun nonemptyDestinationIsNotOverwritten() = runBlocking {
        val source=db("source.db");seed(source);val destination=db("destination.db")
        destination.dao().save(Garment(id="existing",name="Existing record"))
        val service=RecordBackup(context,destination);val prepared=service.prepare(RecordBackup(context,source).export(password),password)
        assertThrows(Exception::class.java) { service.restore(prepared) }
        assertEquals(listOf("existing"),destination.dao().reportGarments().map { it.id })
        assertTrue(destination.dao().reportRepairs().isEmpty())
    }
    @Test fun wrongPassphraseAndTamperingDoNotWriteRecords() = runBlocking {
        val source=db("source.db");seed(source);val destination=db("destination.db");val service=RecordBackup(context,destination)
        val sealed=RecordBackup(context,source).export(password)
        assertThrows(Exception::class.java) { service.prepare(sealed,"Different synthetic phrase 2026".toCharArray()) }
        sealed[sealed.lastIndex]=(sealed.last().toInt() xor 1).toByte()
        assertThrows(Exception::class.java) { service.prepare(sealed,password) }
        assertTrue(destination.dao().reportGarments().isEmpty())
    }
    private fun archive(records: JSONObject, extras: Map<String,ByteArray> = emptyMap()): ByteArray {
        val out=ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name,bytes) in linkedMapOf("records.json" to records.toString().toByteArray(Charsets.UTF_8))+extras) {
                zip.putNextEntry(ZipEntry(name).apply { method=ZipEntry.STORED;size=bytes.size.toLong();compressedSize=size;crc=CRC32().apply { update(bytes) }.value })
                zip.write(bytes);zip.closeEntry()
            }
        }
        return PortableVault.encrypt(out.toByteArray(),password)
    }
    private fun emptyRecords(version: Int): JSONObject {
        val schema=JSONObject(context.assets.open("com.garmentiva.app.GarmentDatabase/$version.json").bufferedReader().use { it.readText() }).getJSONObject("database")
        val tables=JSONObject();val entities=schema.getJSONArray("entities")
        for (i in 0 until entities.length())tables.put(entities.getJSONObject(i).getString("tableName"),JSONArray())
        return JSONObject().put("format",1).put("databaseVersion",version).put("tables",tables)
    }
    @Test fun traversalAndUnexpectedEntriesAreRejected() {
        val service=RecordBackup(context,db("target.db"))
        assertThrows(Exception::class.java) { service.prepare(archive(emptyRecords(3),mapOf("../escape" to byteArrayOf(1))),password) }
        assertFalse(File(root.parentFile,"escape").exists())
    }
    @Test fun futureSchemaAndForeignKeysAreRejected() {
        val service=RecordBackup(context,db("target.db"))
        val future=emptyRecords(3).put("databaseVersion",4)
        assertThrows(Exception::class.java) { service.prepare(archive(future),password) }
        val invalid=emptyRecords(3)
        invalid.getJSONObject("tables").getJSONArray("load_garments").put(JSONObject().put("loadId","missing").put("garmentId","missing"))
        assertThrows(Exception::class.java) { service.prepare(archive(invalid),password) }
        val unverifiedHistory=legacy(2)
        unverifiedHistory.getJSONObject("tables").getJSONArray("care_revisions").getJSONObject(0).put("provenance","UNVERIFIED")
        assertThrows(Exception::class.java) { service.prepare(archive(unverifiedHistory),password) }
    }
    @Test fun notificationsMustBeOffBeforeRestore() = runBlocking {
        val source=db("source.db");seed(source);val destination=db("destination.db");val service=RecordBackup(context,destination)
        val prepared=service.prepare(RecordBackup(context,source).export(password),password)
        LaundryNotifications.setEnabled(context,true)
        assertThrows(Exception::class.java) { service.restore(prepared) }
        assertTrue(destination.dao().reportGarments().isEmpty())
    }
    @Test fun externalPhotoReferencesCannotBeExported() = runBlocking {
        val source=db("source.db");val external=File(root,"outside-labels.jpg").apply { writeBytes(byteArrayOf(1)) }
        source.dao().save(Garment(name="Synthetic external",image=external.path))
        assertThrows(Exception::class.java) { RecordBackup(context,source).export(password) }
        Unit
    }
    @Test fun replacedLabelDirectoryCannotEscapePrivatePhotoStorage() = runBlocking {
        val source=db("source.db")
        val external=File(root,"outside-labels").apply { mkdirs() }
        File(external,"synthetic.jpg").writeBytes(byteArrayOf(1))
        android.system.Os.symlink(external.path,File(context.filesDir,"labels").path)
        source.dao().save(Garment(name="Synthetic symlink",image=File(context.filesDir,"labels/synthetic.jpg").path))
        assertThrows(Exception::class.java) { RecordBackup(context,source).export(password) }
        Unit
    }
    private fun legacy(version: Int): JSONObject {
        val records=emptyRecords(version);val tables=records.getJSONObject("tables")
        val garment=JSONObject("""{"id":"legacy","name":"Synthetic legacy","colour":"dark","fabric":"silk","separate":1,"wash":"DO_NOT_WASH","maxCelsius":null,"cycle":null,"bleach":"FORBIDDEN","tumble":"FORBIDDEN","iron":"UNKNOWN","confirmed":1,"confirmedAt":null,"careVersion":3,"notes":"Synthetic restrictive note","image":null,"archived":0}""")
        tables.getJSONArray("garments").put(garment)
        tables.getJSONArray("repairs").put(JSONObject("""{"id":"legacy-repair","garmentId":"legacy","description":"Synthetic repair","cost":"15.00","replacement":"80","currency":"GBP","createdAt":1000}"""))
        if(version==2)tables.getJSONArray("care_revisions").put(JSONObject("""{"id":"legacy-history","garmentId":"legacy","version":3,"recordedAt":2000,"confirmedAt":null,"provenance":"MANUAL_CONFIRMATION","wash":"DO_NOT_WASH","maxCelsius":null,"cycle":null,"bleach":"FORBIDDEN","tumble":"FORBIDDEN","iron":"UNKNOWN","notes":"Synthetic restrictive note","image":null}"""))
        return records
    }
    private fun restoreLegacy(version: Int) = runBlocking {
        val destination=db("target.db");val service=RecordBackup(context,destination)
        service.restore(service.prepare(archive(legacy(version)),password))
        val garment=destination.dao().getGarment("legacy")!!
        assertEquals("DO_NOT_WASH",garment.wash);assertEquals("FORBIDDEN",garment.tumble);assertNull(garment.confirmedAt)
        val history=destination.dao().history("legacy").first().single()
        assertEquals(3,history.version);assertNull(history.confirmedAt)
        assertEquals(if(version==1)"LEGACY_USER_CONFIRMATION" else "MANUAL_CONFIRMATION",history.provenance)
        assertEquals("15.00",destination.dao().reportRepairs().single().cost)
        assertTrue(destination.dao().reportProfiles().isEmpty());assertTrue(destination.dao().reportWears().isEmpty())
    }
    @Test fun versionOneBackupMigratesWithoutInventingConfirmationDates() { restoreLegacy(1) }
    @Test fun versionTwoBackupKeepsOriginalHistory() { restoreLegacy(2) }
    @Test fun oversizedCareIntegersCannotWrapIntoValidValues() {
        val service=RecordBackup(context,db("target.db"))
        for (key in listOf("maxCelsius","confirmed","careVersion")) {
            val records=legacy(1)
            records.getJSONObject("tables").getJSONArray("garments").getJSONObject(0).put(key,4294967326L)
            assertThrows(Exception::class.java) { service.prepare(archive(records),password) }
        }
    }
}
