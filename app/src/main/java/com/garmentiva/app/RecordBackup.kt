package com.garmentiva.app

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.JsonReader
import android.util.JsonToken
import androidx.room.Room
import com.garmentiva.core.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.security.MessageDigest
import java.math.BigDecimal
import java.time.LocalDate
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.UUID
import java.util.concurrent.Callable
import java.util.zip.*

/** Local records/photos only. Never transports OAuth, purchases, keys or app privileges. */
internal class RecordBackup(private val context: Context, private val database: GarmentDatabase) {
    private fun labelsRoot(): File {
        val base = context.filesDir.canonicalFile
        val labels = File(base, "labels")
        require(labels.canonicalFile == labels) // Never follow a replaced labels directory into other storage.
        require(!labels.exists() || labels.isDirectory)
        return labels
    }
    private fun JSONObject.keysSet() = keys().asSequence().toSet()
    private fun strictRecords(bytes: ByteArray): JSONObject {
        val text = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
        JsonReader(StringReader(text)).use { reader ->
            reader.isLenient = false
            fun value(depth: Int): Any {
                require(depth <= 16)
                return when (reader.peek()) {
                    JsonToken.BEGIN_OBJECT -> JSONObject().apply {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            require(length() < 128)
                            val key = reader.nextName(); require(key.length <= 128 && !has(key)); put(key, value(depth + 1))
                        }
                        reader.endObject()
                    }
                    JsonToken.BEGIN_ARRAY -> JSONArray().apply {
                        reader.beginArray()
                        while (reader.hasNext()) { require(length() < MAX_ROWS); put(value(depth + 1)) }
                        reader.endArray()
                    }
                    JsonToken.STRING -> reader.nextString().also { require(it.length <= 16_384) }
                    JsonToken.NUMBER -> {
                        val number = reader.nextString(); require(number.matches(Regex("-?(0|[1-9][0-9]*)")))
                        val parsed = number.toLong(); if (parsed in Int.MIN_VALUE..Int.MAX_VALUE) parsed.toInt() else parsed
                    }
                    JsonToken.NULL -> { reader.nextNull(); JSONObject.NULL }
                    JsonToken.BOOLEAN -> reader.nextBoolean()
                    else -> error("Invalid record JSON")
                }
            }
            val result = value(0) as JSONObject
            require(reader.peek() == JsonToken.END_DOCUMENT)
            return result
        }
    }
    companion object {
        private val order = listOf("garments", "loads", "repairs", "care_revisions", "garment_profiles", "fabric_parts", "wear_days", "load_garments")
        private val imageKey = Regex("images/[0-9a-f]{64}\\.jpg")
        private const val MAX_ROWS = 10_000
        private const val MAX_FILE = 32 * 1024 * 1024
        fun transferCapacity(): Int = minOf(PortableVault.MAX_PLAIN.toLong(), Runtime.getRuntime().maxMemory() / 16).toInt()
        private fun availableHeap(): Long { val runtime=Runtime.getRuntime();return runtime.maxMemory()-(runtime.totalMemory()-runtime.freeMemory()) }
        fun bounded(input: InputStream, limit: Int): ByteArray {
            val effective=minOf(limit.toLong(),transferCapacity().toLong(),availableHeap()/8).toInt()
            val out = ByteArrayOutputStream(); val buffer = ByteArray(16_384)
            while (true) { val count = input.read(buffer); if (count < 0) break
                require(out.size().toLong() + count <= effective); out.write(buffer, 0, count) }
            return out.toByteArray()
        }
        private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }
    }
    class Prepared internal constructor(internal val tables: JSONObject, internal val images: Map<String, ByteArray>) {
        val garmentCount get() = tables.getJSONArray("garments").length()
        val repairCount get() = tables.getJSONArray("repairs").length()
        val loadCount get() = tables.getJSONArray("loads").length()
        val imageCount get() = images.size
        internal fun discard() { images.values.forEach { it.fill(0) } }
    }
    private fun schema(version: Int): JSONObject {
        require(version in 1..3)
        return JSONObject(context.assets.open("com.garmentiva.app.GarmentDatabase/$version.json").bufferedReader().use { it.readText() }).getJSONObject("database")
    }
    private fun entities(version: Int): List<JSONObject> {
        val array = schema(version).getJSONArray("entities")
        return (0 until array.length()).map { array.getJSONObject(it) }
    }
    private fun snapshot(db: GarmentDatabase): JSONObject = db.runInTransaction(Callable {
        val tables = JSONObject()
        var encodedSize = 0L
        for (entity in entities(3)) {
            val name = entity.getString("tableName"); val rows = JSONArray()
            db.openHelper.writableDatabase.query("SELECT * FROM `$name` LIMIT ${MAX_ROWS + 1}").use { cursor ->
                require(cursor.count <= MAX_ROWS)
                while (cursor.moveToNext()) {
                    val row = JSONObject()
                    for (i in 0 until cursor.columnCount) row.put(cursor.getColumnName(i), when (cursor.getType(i)) {
                        Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                        Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i)
                        Cursor.FIELD_TYPE_STRING -> cursor.getString(i).also { require(it.length <= 16_384) }
                        else -> error("Unsupported record type")
                    })
                    encodedSize += row.toString().toByteArray(Charsets.UTF_8).size + 2
                    require(encodedSize <= minOf(MAX_FILE, transferCapacity()/4) - 4096)
                    rows.put(row)
                }
            }
            tables.put(name, rows)
        }
        tables
    })
    private fun imageRows(tables: JSONObject): List<JSONObject> = listOf("garments", "care_revisions").flatMap { name ->
        val rows = tables.optJSONArray(name) ?: JSONArray()
        (0 until rows.length()).map { rows.getJSONObject(it) }.filter { !it.isNull("image") }
    }
    fun export(password: CharArray): ByteArray {
        val capacity=minOf(transferCapacity().toLong(),availableHeap()/8).toInt()
        require(capacity>=65_536)
        // Hold the write transaction while collecting referenced photos: edits/deletion cannot race a snapshot.
        val plain = database.runInTransaction(Callable {
            val tables = snapshot(database); val images = linkedMapOf<String, ByteArray>()
            val root = labelsRoot()
            for (row in imageRows(tables)) {
                val file = File(row.getString("image")).canonicalFile
                require(file.path.startsWith(root.path + File.separator) && file.isFile && file.length() <= MAX_FILE)
                val bytes = file.inputStream().use { bounded(it, MAX_FILE) }
                val key = "images/${hash(bytes)}.jpg"
                images.putIfAbsent(key, bytes); row.put("image", key)
                require(images.values.sumOf { it.size.toLong() } <= capacity)
            }
            val records = JSONObject().put("format", 1).put("databaseVersion", 3).put("tables", tables).toString().toByteArray(Charsets.UTF_8)
            require(records.size <= MAX_FILE && images.size <= MAX_ROWS)
            val stream = ByteArrayOutputStream()
            ZipOutputStream(stream).use { zip ->
                for ((name, bytes) in linkedMapOf("records.json" to records) + images) {
                    require(stream.size().toLong() + bytes.size + 1024 <= capacity)
                    val entry = ZipEntry(name).apply { method = ZipEntry.STORED; size = bytes.size.toLong(); compressedSize = size; crc = CRC32().apply { update(bytes) }.value }
                    zip.putNextEntry(entry); zip.write(bytes); zip.closeEntry()
                }
            }
            stream.toByteArray().also { require(it.size <= capacity) }
        })
        return try { PortableVault.encrypt(plain, password) } finally { plain.fill(0) }
    }
    fun prepare(sealed: ByteArray, password: CharArray): Prepared {
        require(sealed.size.toLong() <= transferCapacity().toLong()+PortableVault.OVERHEAD)
        require(sealed.size.toLong()*8 <= availableHeap()+sealed.size)
        val plain = PortableVault.decrypt(sealed, password)
        val files = linkedMapOf<String, ByteArray>()
        try {
            var total = 0L
            ZipInputStream(ByteArrayInputStream(plain)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    require(!entry.isDirectory && entry.method == ZipEntry.STORED && files.size <= MAX_ROWS)
                    require(entry.name == "records.json" || imageKey.matches(entry.name))
                    require(entry.name !in files && entry.size in 1..MAX_FILE.toLong())
                    val bytes = bounded(zip, MAX_FILE); require(bytes.size.toLong() == entry.size)
                    total += bytes.size; require(total <= PortableVault.MAX_PLAIN)
                    if (entry.name != "records.json") require(entry.name == "images/${hash(bytes)}.jpg")
                    files[entry.name] = bytes; zip.closeEntry()
                }
            }
            val recordBytes=requireNotNull(files.remove("records.json"))
            require(recordBytes.size <= minOf(MAX_FILE,transferCapacity()/4))
            val records = strictRecords(recordBytes)
            require(records.keysSet() == setOf("format", "databaseVersion", "tables") && records.get("format") == 1)
            val version = records.getInt("databaseVersion"); require(records.get("databaseVersion") is Int)
            val tables = records.getJSONObject("tables")
            require(tables.keysSet() == entities(version).map { it.getString("tableName") }.toSet())
            val requiredImages = imageRows(tables).map { it.getString("image") }.toSet()
            require(requiredImages.all(imageKey::matches) && requiredImages == files.keys)
            val migrated = migrateAndValidate(version, tables)
            return Prepared(migrated, files)
        } catch (error: Exception) { files.values.forEach { it.fill(0) }; throw error }
        finally { plain.fill(0) }
    }
    private fun content(entity: JSONObject, row: JSONObject): ContentValues {
        val fields = entity.getJSONArray("fields")
        require(row.keysSet() == (0 until fields.length()).map { fields.getJSONObject(it).getString("columnName") }.toSet())
        return ContentValues().apply {
            for (i in 0 until fields.length()) {
                val field = fields.getJSONObject(i); val key = field.getString("columnName"); val value = row.get(key)
                if (value == JSONObject.NULL) { require(!field.getBoolean("notNull")); putNull(key) }
                else if (field.getString("affinity") == "TEXT") { require(value is String && value.length <= 16_384); put(key, value) }
                else {
                    require(value is Int || value is Long)
                    val number=(value as Number).toLong()
                    if(key !in setOf("confirmedAt","createdAt","endsAt","pausedRemaining","recordedAt")) require(number in Int.MIN_VALUE..Int.MAX_VALUE)
                    put(key,number)
                }
            }
        }
    }
    private fun migrateAndValidate(version: Int, tables: JSONObject): JSONObject {
        val name = "backup-stage-${UUID.randomUUID()}.db"
        val file = context.getDatabasePath(name)
        file.parentFile!!.mkdirs()
        check(file.createNewFile()) // Refuse any collision before entering the cleanup scope.
        var room: GarmentDatabase? = null
        try {
            SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
                db.setForeignKeyConstraintsEnabled(true)
                val schema = schema(version); val specs = entities(version).associateBy { it.getString("tableName") }
                for ((table, entity) in specs) {
                    db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                    val indexes = entity.getJSONArray("indices")
                    for (i in 0 until indexes.length()) db.execSQL(indexes.getJSONObject(i).getString("createSql").replace("\${TABLE_NAME}", table))
                }
                db.beginTransaction()
                try {
                    for (table in order.filter { it in specs }) {
                        val rows = tables.getJSONArray(table); require(rows.length() <= MAX_ROWS)
                        for (i in 0 until rows.length()) db.insertOrThrow(table, null, content(specs.getValue(table), rows.getJSONObject(i)))
                    }
                    db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)")
                    db.execSQL("INSERT INTO room_master_table VALUES (42, ?)", arrayOf(schema.getString("identityHash")))
                    db.version = version; db.setTransactionSuccessful()
                } finally { db.endTransaction() }
                db.rawQuery("PRAGMA foreign_key_check", null).use { require(!it.moveToFirst()) }
                db.rawQuery("PRAGMA integrity_check", null).use { require(it.moveToFirst() && it.getString(0) == "ok") }
            }
            room = Room.databaseBuilder(context, GarmentDatabase::class.java, name).addMigrations(*GarmentDatabase.ALL_MIGRATIONS).build()
            val migrated = snapshot(room)
            room.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { require(!it.moveToFirst()) }
            for (table in listOf("garments", "care_revisions")) {
                val rows = migrated.getJSONArray(table)
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONObject(i)
                    if(table=="garments") require(row.getString("name").isNotBlank() && row.getString("name").length<=120)
                    else require(row.getString("provenance") in setOf("MANUAL_CONFIRMATION","LEGACY_USER_CONFIRMATION"))
                    Wash.valueOf(row.getString("wash")); listOf("bleach", "tumble", "iron").forEach { Restriction.valueOf(row.getString(it)) }
                    if (!row.isNull("cycle")) Cycle.valueOf(row.getString("cycle"))
                    require(row.getLong(if (table == "garments") "careVersion" else "version") > 0)
                    if (!row.isNull("maxCelsius")) require(row.getInt("maxCelsius") in 1..95)
                    for (key in listOf("confirmed", "archived", "separate")) if (row.has(key)) require(row.getInt(key) in 0..1)
                }
            }
            fun rows(table: String): List<JSONObject> { val array = migrated.getJSONArray(table); return (0 until array.length()).map { array.getJSONObject(it) } }
            for (row in rows("loads")) {
                require(row.getString("name").isNotBlank() && row.getString("name").length<=120)
                Cycle.valueOf(row.getString("cycle")); require(row.getInt("maxCelsius") in 1..95)
                require(row.getInt("completed") in 0..1 && row.getInt("cancelled") in 0..1)
                Reminder(row.getInt("durationMinutes"), if(row.isNull("endsAt")) null else row.getLong("endsAt"),
                    if(row.isNull("pausedRemaining")) null else row.getLong("pausedRemaining"), row.getInt("completed")==1, row.getInt("cancelled")==1)
            }
            for (row in rows("repairs")) {
                require(row.getString("description").isNotBlank() && row.getString("description").length<=1000)
                val status = RepairStatus.valueOf(row.getString("status")); require(row.getInt("costRecorded") in 0..1 && row.getInt("version") > 0)
                val cost = BigDecimal(row.getString("cost")); Money(cost, row.getString("currency"))
                require(row.getInt("costRecorded") == 1 || cost.compareTo(BigDecimal.ZERO) == 0)
                require(status != RepairStatus.COMPLETED || row.getInt("costRecorded") == 1)
                if (!row.isNull("replacement")) Money(BigDecimal(row.getString("replacement")), row.getString("currency"))
            }
            for (row in rows("garment_profiles")) {
                GarmentCategory.valueOf(row.getString("category")); CompositionSource.valueOf(row.getString("compositionSource"))
                require(row.getString("brand").length<=120 && row.getString("size").length<=40)
                if(row.getString("compositionSource")=="UNKNOWN") require(rows("fabric_parts").none { it.getString("garmentId")==row.getString("garmentId") })
                require(row.getInt("version") > 0)
                Money(if(row.isNull("purchaseAmount")) BigDecimal.ZERO else BigDecimal(row.getString("purchaseAmount")),row.getString("purchaseCurrency"))
                if (!row.isNull("purchaseDate")) LocalDate.parse(row.getString("purchaseDate"))
            }
            for (parts in rows("fabric_parts").groupBy { it.getString("garmentId") }.values)
                Composition.validate(parts.map { FibreShare(Fibre.valueOf(it.getString("material")),if(it.isNull("percent"))null else BigDecimal(it.getString("percent"))) })
            for (row in rows("wear_days")) require(LocalDate.parse(row.getString("wornOn"))<=LocalDate.now())
            return migrated
        } finally {
            room?.close()
            // These are exclusively created staging files, never the active database.
            context.deleteDatabase(name)
        }
    }
    fun restore(prepared: Prepared) {
        require(!LaundryNotifications.enabled(context)) // No transferred reminder may start notifying automatically.
        val specs = entities(3).associateBy { it.getString("tableName") }
        val folder = labelsRoot().resolve("restore-${UUID.randomUUID()}")
        check(folder.mkdirs())
        var committed = false
        try {
            for ((key, bytes) in prepared.images) folder.resolve(key.removePrefix("images/")).outputStream().use { it.write(bytes) }
            database.runInTransaction {
                val db = database.openHelper.writableDatabase
                for (table in order) db.query("SELECT COUNT(*) FROM `$table`").use { require(it.moveToFirst() && it.getLong(0) == 0L) }
                for (table in order) {
                    val rows = prepared.tables.getJSONArray(table)
                    for (i in 0 until rows.length()) {
                        val values = content(specs.getValue(table), rows.getJSONObject(i))
                        if (table in listOf("garments", "care_revisions") && values.getAsString("image") != null)
                            values.put("image", folder.resolve(values.getAsString("image").removePrefix("images/")).path)
                        db.insert(table, SQLiteDatabase.CONFLICT_ABORT, values)
                    }
                }
                db.query("PRAGMA foreign_key_check").use { require(!it.moveToFirst()) }
            }
            committed = true
        } finally {
            if (!committed) folder.deleteRecursively()
        }
    }
}
