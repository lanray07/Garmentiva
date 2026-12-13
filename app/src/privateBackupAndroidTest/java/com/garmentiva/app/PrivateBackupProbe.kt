package com.garmentiva.app

import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteDatabase
import android.os.Bundle
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.garmentiva.core.PortableVault
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID

/** Explicit opt-in private-data rehearsal. Never restores to the user's active QA or main DB. */
class PrivateBackupProbe {
    private fun canonical(value: Any?): String = when(value) {
        is JSONObject -> value.keys().asSequence().sorted().joinToString(prefix="{",postfix="}") { JSONObject.quote(it)+":"+canonical(value.get(it)) }
        is JSONArray -> (0 until value.length()).map { canonical(value.get(it)) }.sorted().joinToString(prefix="[",postfix="]")
        is String -> JSONObject.quote(value)
        else -> value.toString()
    }
    @Test fun protectedPrivateRecordsRestoreIntoAnIsolatedDatabaseOnly() {
        val instrumentation=InstrumentationRegistry.getInstrumentation();val base=instrumentation.targetContext
        check(base.packageName=="com.garmentiva.app.qa")
        val inbox=File(base.cacheDir,"preservation-input")
        val root=File(base.cacheDir,"private-restore-probe-${UUID.randomUUID()}").apply { mkdirs() }
        var database: GarmentDatabase?=null
        var phrase: CharArray?=null
        var prepared: RecordBackup.Prepared?=null
        var exported: RecordBackup.Prepared?=null
        var stage="read-input"
        try {
            val request=JSONObject(File(inbox,"probe.private.json").readText())
            val pass=request.getString("ephemeralPhrase").toCharArray();phrase=pass
            val context=object:ContextWrapper(base) {
                override fun getApplicationContext():Context=this
                override fun getFilesDir()=File(root,"files").apply { mkdirs() }
                override fun getDatabasePath(name:String)=File(root,"db/$name").also { it.parentFile!!.mkdirs() }
                override fun deleteDatabase(name:String)=SQLiteDatabase.deleteDatabase(getDatabasePath(name))
                override fun getSharedPreferences(name:String,mode:Int)=base.getSharedPreferences(root.name+name,mode)
            }
            stage="create-isolated-database"
            database=Room.databaseBuilder(context,GarmentDatabase::class.java,"isolated.db").addMigrations(*GarmentDatabase.ALL_MIGRATIONS).build()
            val service=RecordBackup(context,database)
            val bytes=File(inbox,"backup.garmvault").inputStream().use { RecordBackup.bounded(it,PortableVault.MAX_PLAIN+PortableVault.OVERHEAD) }
            stage="prepare-saved-records"
            val current=try { service.prepare(bytes,pass) } finally { bytes.fill(0) };prepared=current
            val expected=canonical(current.tables)
            stage="restore-isolated-records";service.restore(current)
            // Export the restored data through the actual production implementation, not a second importer.
            stage="export-restored-records";val sealed=service.export(pass)
            stage="prepare-roundtrip-records"
            val restored=try { service.prepare(sealed,pass) } finally { sealed.fill(0) };exported=restored
            stage="compare-records-and-photos"
            assertTrue("Private record roundtrip mismatch",expected==canonical(restored.tables))
            assertTrue("Private photo roundtrip mismatch",current.images.keys==restored.images.keys && current.images.all { (key,value)->value.contentEquals(restored.images.getValue(key)) })
            instrumentation.sendStatus(2,Bundle().apply {
                putString("private_selected_records_roundtrip_verified","true")
                putString("private_referenced_photos_verified","true")
                putString("private_source_has_garments",(current.garmentCount>0).toString())
                putString("personal_main_database_modified","false")
            })
        } catch (error:Throwable) {
            instrumentation.sendStatus(2,Bundle().apply {
                putString("private_probe_failure_stage",stage)
                putString("private_probe_failure_type",error.javaClass.simpleName)
                putString("private_probe_failure_location",error.stackTrace.firstOrNull { it.className==RecordBackup::class.java.name }?.let { "RecordBackup:${it.lineNumber}" } ?: "outside-record-backup")
            })
            // Do not put personal row values, file names or SQLite parameter errors in JUnit output.
            fail("Private restore probe did not pass; original installation and recovery vaults are retained")
        } finally {
            phrase?.fill('\u0000');prepared?.discard();exported?.discard();database?.close();root.deleteRecursively()
            File(inbox,"backup.garmvault").delete();File(inbox,"probe.private.json").delete();inbox.delete()
        }
    }
}
