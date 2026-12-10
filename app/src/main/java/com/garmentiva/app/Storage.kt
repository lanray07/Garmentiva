package com.garmentiva.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.garmentiva.core.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

@Entity(tableName = "garments")
data class Garment(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String, val colour: String = "", val fabric: String = "", val separate: Boolean = false,
    val wash: String = "UNKNOWN", val maxCelsius: Int? = null, val cycle: String? = null,
    val bleach: String = "UNKNOWN", val tumble: String = "UNKNOWN", val iron: String = "UNKNOWN",
    val confirmed: Boolean = false, val confirmedAt: Long? = null, val careVersion: Int = 1,
    val notes: String = "", val image: String? = null, val archived: Boolean = false
) {
    fun care() = Care(Wash.valueOf(wash), maxCelsius, cycle?.let(Cycle::valueOf), Restriction.valueOf(bleach), Restriction.valueOf(tumble), Restriction.valueOf(iron), confirmed, specialInstructions = notes, version = careVersion)
    fun candidate() = Candidate(id, care(), colour, fabric, separate)
}
@Entity(tableName = "repairs", foreignKeys = [ForeignKey(entity = Garment::class, parentColumns = ["id"], childColumns = ["garmentId"], onDelete = ForeignKey.CASCADE)], indices = [Index("garmentId")])
data class Repair(@PrimaryKey val id: String = UUID.randomUUID().toString(), val garmentId: String, val description: String, val cost: String, val replacement: String?, val currency: String, val createdAt: Long = System.currentTimeMillis())
@Entity(tableName = "loads")
data class LaundryLoad(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String, val maxCelsius: Int, val cycle: String, val endsAt: Long?, val completed: Boolean = false,
    @ColumnInfo(defaultValue = "60") val durationMinutes: Int = 60,
    val pausedRemaining: Long? = null,
    @ColumnInfo(defaultValue = "0") val cancelled: Boolean = false
) {
    fun reminder() = Reminder(durationMinutes, endsAt, pausedRemaining, completed, cancelled)
    fun withReminder(reminder: Reminder) = copy(endsAt = reminder.endsAt, pausedRemaining = reminder.pausedRemaining, completed = reminder.completed, cancelled = reminder.cancelled)
    fun review(garments: List<Garment>): LoadDecision {
        val result = LaundrySafety.reviewPlan(garments.map { it.candidate() }, maxCelsius, Cycle.valueOf(cycle))
        return if (garments.any { it.archived }) LoadDecision(null, null, result.issues + "ARCHIVED_GARMENT") else result
    }
}
@Entity(tableName = "care_revisions", foreignKeys = [ForeignKey(entity = Garment::class, parentColumns = ["id"], childColumns = ["garmentId"], onDelete = ForeignKey.CASCADE)], indices = [Index("garmentId"), Index(value = ["garmentId", "version"], unique = true)])
data class CareRevision(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val garmentId: String, val version: Int, val recordedAt: Long, val confirmedAt: Long?, val provenance: String,
    val wash: String, val maxCelsius: Int?, val cycle: String?, val bleach: String, val tumble: String, val iron: String,
    val notes: String, val image: String?
) {
    companion object {
        fun from(garment: Garment, now: Long) = CareRevision(
            garmentId = garment.id, version = garment.careVersion, recordedAt = now,
            confirmedAt = garment.confirmedAt, provenance = "MANUAL_CONFIRMATION",
            wash = garment.wash, maxCelsius = garment.maxCelsius, cycle = garment.cycle,
            bleach = garment.bleach, tumble = garment.tumble, iron = garment.iron,
            notes = garment.notes, image = garment.image
        )
    }
}
@Entity(tableName = "load_garments", primaryKeys = ["loadId", "garmentId"], foreignKeys = [ForeignKey(entity = LaundryLoad::class, parentColumns = ["id"], childColumns = ["loadId"], onDelete = ForeignKey.CASCADE), ForeignKey(entity = Garment::class, parentColumns = ["id"], childColumns = ["garmentId"], onDelete = ForeignKey.CASCADE)], indices = [Index("garmentId")])
data class LoadGarment(val loadId: String, val garmentId: String)
@Dao
interface GarmentDao {
    @Query("SELECT * FROM garments ORDER BY name COLLATE NOCASE") fun garments(): Flow<List<Garment>>
    @Query("SELECT * FROM repairs ORDER BY createdAt DESC") fun repairs(): Flow<List<Repair>>
    @Query("SELECT * FROM loads ORDER BY rowid DESC") fun loads(): Flow<List<LaundryLoad>>
    @Query("SELECT * FROM care_revisions WHERE garmentId = :id ORDER BY version DESC") fun history(id: String): Flow<List<CareRevision>>
    @Query("SELECT g.* FROM garments g INNER JOIN load_garments m ON g.id = m.garmentId WHERE m.loadId = :id ORDER BY g.name COLLATE NOCASE") fun loadGarments(id: String): Flow<List<Garment>>
    @Query("SELECT * FROM garments WHERE id = :id") suspend fun getGarment(id: String): Garment?
    @Upsert suspend fun save(garment: Garment)
    @Update suspend fun update(load: LaundryLoad)
    @Insert suspend fun save(revision: CareRevision)
    @Insert suspend fun save(repair: Repair)
    @Insert suspend fun save(load: LaundryLoad)
    @Insert suspend fun save(members: List<LoadGarment>)
    @Query("SELECT * FROM garments WHERE id IN (:ids)") suspend fun getGarments(ids: List<String>): List<Garment>
    @Query("SELECT * FROM loads WHERE id = :id") suspend fun getLoad(id: String): LaundryLoad?
    @Query("SELECT garmentId FROM load_garments WHERE loadId = :id") suspend fun members(id: String): List<String>
    @Query("UPDATE garments SET archived = :archived WHERE id = :id") suspend fun archive(id: String, archived: Boolean)
    @Query("DELETE FROM garments") suspend fun clearGarments()
    @Query("DELETE FROM loads") suspend fun clearLoads()
    @Transaction suspend fun deleteAll() { clearLoads(); clearGarments() }
    @Transaction suspend fun saveConfirmed(garment: Garment, now: Long = System.currentTimeMillis()) {
        require(garment.name.isNotBlank() && garment.name.length <= 120 && garment.confirmed && garment.confirmedAt != null)
        require(garment.maxCelsius == null || garment.maxCelsius in 1..95)
        garment.care() // Validate stable enum identifiers before writing either record.
        val current = getGarment(garment.id)
        require(current == null || current.careVersion == garment.careVersion) { "STALE_CARE_RECORD" }
        val next = garment.copy(careVersion = current?.let { Math.addExact(it.careVersion, 1) } ?: 1, archived = current?.archived ?: garment.archived)
        save(next)
        save(CareRevision.from(next, now))
    }
    @Transaction suspend fun createLoad(ids: List<String>, name: String, durationMinutes: Int = 60) {
        require(name.isNotBlank() && name.length <= 120)
        Reminder(durationMinutes)
        val current = getGarments(ids)
        require(current.size == ids.size && current.none { it.archived })
        val decision = LaundrySafety.machineLoad(current.map { it.candidate() })
        require(decision.allowed)
        val load = LaundryLoad(name = name.trim(), maxCelsius = decision.maxCelsius!!, cycle = decision.cycle!!.name, endsAt = null, durationMinutes = durationMinutes)
        save(load); save(ids.map { LoadGarment(load.id, it) })
    }
    @Transaction suspend fun start(id: String, now: Long) {
        val load = requireNotNull(getLoad(id))
        val current = getGarments(members(id))
        require(load.review(current).allowed)
        update(load.withReminder(load.reminder().start(now)))
    }
    @Transaction suspend fun pause(id: String, now: Long) {
        val load = requireNotNull(getLoad(id))
        update(load.withReminder(load.reminder().pause(now)))
    }
    @Transaction suspend fun resume(id: String, now: Long) {
        val load = requireNotNull(getLoad(id))
        require(load.review(getGarments(members(id))).allowed)
        update(load.withReminder(load.reminder().resume(now)))
    }
    @Transaction suspend fun extend(id: String, now: Long, minutes: Int) {
        val load = requireNotNull(getLoad(id))
        update(load.withReminder(load.reminder().extend(now, minutes)))
    }
    @Transaction suspend fun cancel(id: String) {
        val load = requireNotNull(getLoad(id))
        update(load.withReminder(load.reminder().cancel()))
    }
    @Transaction suspend fun complete(id: String) {
        val load = requireNotNull(getLoad(id))
        update(load.withReminder(load.reminder().complete()))
    }
}
@Database(entities = [Garment::class, Repair::class, LaundryLoad::class, LoadGarment::class, CareRevision::class], version = 2, exportSchema = true)
abstract class GarmentDatabase : RoomDatabase() {
    abstract fun dao(): GarmentDao
    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE loads ADD COLUMN durationMinutes INTEGER NOT NULL DEFAULT 60")
                db.execSQL("ALTER TABLE loads ADD COLUMN pausedRemaining INTEGER")
                db.execSQL("ALTER TABLE loads ADD COLUMN cancelled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE TABLE IF NOT EXISTS care_revisions (id TEXT NOT NULL, garmentId TEXT NOT NULL, version INTEGER NOT NULL, recordedAt INTEGER NOT NULL, confirmedAt INTEGER, provenance TEXT NOT NULL, wash TEXT NOT NULL, maxCelsius INTEGER, cycle TEXT, bleach TEXT NOT NULL, tumble TEXT NOT NULL, iron TEXT NOT NULL, notes TEXT NOT NULL, image TEXT, PRIMARY KEY(id), FOREIGN KEY(garmentId) REFERENCES garments(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_care_revisions_garmentId ON care_revisions (garmentId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_care_revisions_garmentId_version ON care_revisions (garmentId, version)")
                // Preserve the original attestation timestamp; migration time is not label confirmation time.
                db.execSQL("INSERT INTO care_revisions (id, garmentId, version, recordedAt, confirmedAt, provenance, wash, maxCelsius, cycle, bleach, tumble, iron, notes, image) SELECT id || ':legacy:' || careVersion, id, careVersion, ?, confirmedAt, 'LEGACY_USER_CONFIRMATION', wash, maxCelsius, cycle, bleach, tumble, iron, notes, image FROM garments WHERE confirmed = 1", arrayOf(System.currentTimeMillis()))
            }
        }
    }
}
class GarmentViewModel(application: Application) : AndroidViewModel(application) {
    private val database = Room.databaseBuilder(application, GarmentDatabase::class.java, "garmentiva.db").addMigrations(GarmentDatabase.MIGRATION_1_2).build()
    private val dao = database.dao()
    val garments = dao.garments().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val repairs = dao.repairs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val loads = dao.loads().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val error = MutableStateFlow(false)
    private fun action(onResult: (Boolean) -> Unit = {}, block: suspend () -> Unit) {
        viewModelScope.launch {
            try { block(); onResult(true) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { error.value = true; onResult(false) }
        }
    }
    fun save(garment: Garment, onResult: (Boolean) -> Unit = {}) = action(onResult) { dao.saveConfirmed(garment) }
    fun archive(id: String, archived: Boolean) = action { dao.archive(id, archived) }
    fun history(id: String) = dao.history(id)
    fun loadGarments(id: String) = dao.loadGarments(id)
    fun repair(repair: Repair) = action { dao.save(repair) }
    fun createLoad(ids: List<String>, name: String, minutes: Int = 60, onResult: (Boolean) -> Unit = {}) = action(onResult) { dao.createLoad(ids, name, minutes) }
    fun start(id: String) = action { dao.start(id, System.currentTimeMillis()) }
    fun pause(id: String) = action { dao.pause(id, System.currentTimeMillis()) }
    fun resume(id: String) = action { dao.resume(id, System.currentTimeMillis()) }
    fun extend(id: String, minutes: Int) = action { dao.extend(id, System.currentTimeMillis(), minutes) }
    fun cancel(id: String) = action { dao.cancel(id) }
    fun complete(id: String) = action { dao.complete(id) }
    fun deleteAll() = action {
        dao.deleteAll()
        getApplication<Application>().filesDir.resolve("labels").deleteRecursively()
        getApplication<Application>().cacheDir.resolve("captures").deleteRecursively()
    }
    override fun onCleared() { database.close() }
}
