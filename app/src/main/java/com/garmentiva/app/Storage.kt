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
import java.math.BigDecimal
import java.time.LocalDate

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
    fun candidate(parts: List<FabricPart> = emptyList()) = Candidate(id, care(), colour, fabric, separate,
        Composition.signature(parts.filter { it.garmentId == id }.map { it.share() }))
}
@Entity(tableName = "repairs", foreignKeys = [ForeignKey(entity = Garment::class, parentColumns = ["id"], childColumns = ["garmentId"], onDelete = ForeignKey.CASCADE)], indices = [Index("garmentId")])
data class Repair(@PrimaryKey val id: String = UUID.randomUUID().toString(), val garmentId: String, val description: String, val cost: String, val replacement: String?, val currency: String, val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "'COMPLETED'") val status: String = "COMPLETED",
    @ColumnInfo(defaultValue = "1") val costRecorded: Boolean = true,
    @ColumnInfo(defaultValue = "1") val version: Int = 1) {
    fun paid(): Money? = if (costRecorded) Money(BigDecimal(cost), currency) else null
}
@Entity(tableName = "garment_profiles", foreignKeys = [ForeignKey(entity = Garment::class, parentColumns = ["id"], childColumns = ["garmentId"], onDelete = ForeignKey.CASCADE)])
data class GarmentProfile(@PrimaryKey val garmentId: String, val brand: String = "", val size: String = "", val category: String = "UNKNOWN",
    val purchaseAmount: String? = null, val purchaseCurrency: String = "GBP", val purchaseDate: String? = null,
    val compositionSource: String = "USER_ENTERED", val version: Int = 1)
@Entity(tableName = "fabric_parts", primaryKeys = ["garmentId", "material"], foreignKeys = [ForeignKey(entity = Garment::class, parentColumns = ["id"], childColumns = ["garmentId"], onDelete = ForeignKey.CASCADE)])
data class FabricPart(val garmentId: String, val material: String, val percent: String? = null) {
    fun share() = FibreShare(Fibre.valueOf(material), percent?.let(::BigDecimal))
}
@Entity(tableName = "wear_days", foreignKeys = [ForeignKey(entity = Garment::class, parentColumns = ["id"], childColumns = ["garmentId"], onDelete = ForeignKey.CASCADE)], indices = [Index("garmentId"), Index(value = ["garmentId", "wornOn"], unique = true)])
data class WearDay(@PrimaryKey val id: String = UUID.randomUUID().toString(), val garmentId: String, val wornOn: String, val recordedAt: Long = System.currentTimeMillis())
data class ProfileDetails(val profile: GarmentProfile, val parts: List<FabricPart>, val wears: List<WearDay>, val repairs: List<Repair>)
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
    fun review(garments: List<Garment>, parts: List<FabricPart> = emptyList()): LoadDecision {
        val result = LaundrySafety.reviewPlan(garments.map { it.candidate(parts) }, maxCelsius, Cycle.valueOf(cycle))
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
data class LoadSnapshot(val load: LaundryLoad, val members: Set<String>)
data class ReportSnapshot(val garments: List<Garment>, val profiles: List<GarmentProfile>,
    val repairs: List<Repair>, val wears: List<WearDay>)
@Dao
interface GarmentDao {
    @Query("SELECT * FROM garments ORDER BY id LIMIT 10001") suspend fun reportGarments(): List<Garment>
    @Query("SELECT * FROM garment_profiles ORDER BY garmentId LIMIT 10001") suspend fun reportProfiles(): List<GarmentProfile>
    @Query("SELECT * FROM repairs ORDER BY id LIMIT 10001") suspend fun reportRepairs(): List<Repair>
    @Query("SELECT * FROM wear_days ORDER BY id LIMIT 10001") suspend fun reportWears(): List<WearDay>
    @Transaction suspend fun reportSnapshot(): ReportSnapshot {
        val result = ReportSnapshot(reportGarments(), reportProfiles(), reportRepairs(), reportWears())
        require(listOf(result.garments.size, result.profiles.size, result.repairs.size, result.wears.size)
            .all { it <= CsvReport.MAX_ROWS })
        return result
    }
    @Query("SELECT * FROM garments ORDER BY name COLLATE NOCASE") fun garments(): Flow<List<Garment>>
    @Query("SELECT * FROM repairs ORDER BY createdAt DESC") fun repairs(): Flow<List<Repair>>
    @Query("SELECT * FROM loads ORDER BY rowid DESC") fun loads(): Flow<List<LaundryLoad>>
    @Query("SELECT * FROM garment_profiles") fun profiles(): Flow<List<GarmentProfile>>
    @Query("SELECT * FROM fabric_parts ORDER BY material") fun fabricParts(): Flow<List<FabricPart>>
    @Query("SELECT * FROM fabric_parts WHERE garmentId IN (:ids)") suspend fun getParts(ids: List<String>): List<FabricPart>
    @Query("SELECT * FROM garment_profiles WHERE garmentId = :id") suspend fun getProfile(id: String): GarmentProfile?
    @Query("SELECT * FROM wear_days ORDER BY wornOn DESC") fun wears(): Flow<List<WearDay>>
    @Query("SELECT * FROM wear_days WHERE garmentId = :id ORDER BY wornOn DESC") suspend fun getWears(id: String): List<WearDay>
    @Query("SELECT * FROM repairs WHERE garmentId = :id ORDER BY createdAt DESC") suspend fun getRepairs(id: String): List<Repair>
    @Query("SELECT * FROM repairs WHERE id = :id") suspend fun getRepair(id: String): Repair?
    @Query("SELECT * FROM care_revisions WHERE garmentId = :id ORDER BY version DESC") fun history(id: String): Flow<List<CareRevision>>
    @Query("SELECT g.* FROM garments g INNER JOIN load_garments m ON g.id = m.garmentId WHERE m.loadId = :id ORDER BY g.name COLLATE NOCASE") fun loadGarments(id: String): Flow<List<Garment>>
    @Query("SELECT * FROM garments WHERE id = :id") suspend fun getGarment(id: String): Garment?
    @Upsert suspend fun save(garment: Garment)
    @Update suspend fun update(load: LaundryLoad)
    @Insert suspend fun save(revision: CareRevision)
    @Insert suspend fun save(repair: Repair)
    @Update suspend fun update(repair: Repair)
    @Upsert suspend fun save(profile: GarmentProfile)
    @Insert suspend fun saveParts(parts: List<FabricPart>)
    @Query("DELETE FROM fabric_parts WHERE garmentId = :id") suspend fun clearParts(id: String)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertWear(wear: WearDay): Long
    @Query("DELETE FROM wear_days WHERE id = :id") suspend fun removeWear(id: String)
    @Insert suspend fun save(load: LaundryLoad)
    @Insert suspend fun save(members: List<LoadGarment>)
    @Query("SELECT * FROM garments WHERE id IN (:ids)") suspend fun getGarments(ids: List<String>): List<Garment>
    @Query("SELECT * FROM loads WHERE id = :id") suspend fun getLoad(id: String): LaundryLoad?
    @Query("SELECT garmentId FROM load_garments WHERE loadId = :id") suspend fun members(id: String): List<String>
    @Query("DELETE FROM load_garments WHERE loadId = :id") suspend fun clearMembers(id: String)
    @Query("UPDATE garments SET archived = :archived WHERE id = :id") suspend fun archive(id: String, archived: Boolean)
    @Query("DELETE FROM garments") suspend fun clearGarments()
    @Query("DELETE FROM loads") suspend fun clearLoads()
    @Transaction suspend fun deleteAll() { clearLoads(); clearGarments() }
    @Transaction suspend fun profileDetails(id: String): ProfileDetails {
        requireNotNull(getGarment(id))
        return ProfileDetails(getProfile(id) ?: GarmentProfile(id, compositionSource = "UNKNOWN"), getParts(listOf(id)), getWears(id), getRepairs(id))
    }
    @Transaction suspend fun saveProfile(profile: GarmentProfile, parts: List<FabricPart>) {
        requireNotNull(getGarment(profile.garmentId))
        require(profile.brand.length <= 120 && profile.size.length <= 40)
        GarmentCategory.valueOf(profile.category)
        val source = CompositionSource.valueOf(profile.compositionSource)
        require(source != CompositionSource.UNKNOWN || parts.isEmpty())
        require(parts.all { it.garmentId == profile.garmentId })
        Composition.validate(parts.map { it.share() })
        Money(profile.purchaseAmount?.let(::BigDecimal) ?: BigDecimal.ZERO, profile.purchaseCurrency)
        profile.purchaseDate?.let { LocalDate.parse(it) }
        val current = getProfile(profile.garmentId)
        require(current == null || current.version == profile.version) { "STALE_PROFILE" }
        save(profile.copy(version = current?.let { Math.addExact(it.version, 1) } ?: 1))
        clearParts(profile.garmentId); saveParts(parts)
    }
    @Transaction suspend fun recordWear(wear: WearDay): Boolean {
        val garment = requireNotNull(getGarment(wear.garmentId)); require(!garment.archived)
        require(LocalDate.parse(wear.wornOn) <= LocalDate.now())
        return insertWear(wear) != -1L
    }
    @Transaction suspend fun recordRepair(repair: Repair) {
        requireNotNull(getGarment(repair.garmentId))
        require(repair.description.isNotBlank() && repair.description.length <= 1000)
        val status = RepairStatus.valueOf(repair.status)
        require(status != RepairStatus.COMPLETED || repair.costRecorded)
        Money(BigDecimal(repair.cost), repair.currency)
        require(repair.costRecorded || BigDecimal(repair.cost).compareTo(BigDecimal.ZERO) == 0)
        repair.replacement?.let { Money(BigDecimal(it), repair.currency) }
        val current = getRepair(repair.id)
        require(current == null || (current.version == repair.version && current.garmentId == repair.garmentId)) { "STALE_REPAIR" }
        val next = repair.copy(version = current?.let { Math.addExact(it.version, 1) } ?: 1, createdAt = current?.createdAt ?: repair.createdAt)
        if (current == null) save(next) else update(next)
    }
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
        val parts = getParts(ids)
        val decision = LaundrySafety.machineLoad(current.map { it.candidate(parts) })
        require(decision.allowed)
        val load = LaundryLoad(name = name.trim(), maxCelsius = decision.maxCelsius!!, cycle = decision.cycle!!.name, endsAt = null, durationMinutes = durationMinutes)
        save(load); save(ids.map { LoadGarment(load.id, it) })
    }
    @Transaction suspend fun plannedLoadSnapshot(id: String): LoadSnapshot {
        val load = requireNotNull(getLoad(id))
        require(load.reminder().status == ReminderStatus.PLANNED)
        return LoadSnapshot(load, members(id).toSet())
    }
    @Transaction suspend fun editPlannedLoad(expected: LaundryLoad, expectedMembers: Set<String>, ids: List<String>, name: String, durationMinutes: Int) {
        val currentLoad = requireNotNull(getLoad(expected.id))
        require(currentLoad == expected && members(expected.id).toSet() == expectedMembers) { "STALE_LOAD" }
        require(currentLoad.reminder().status == ReminderStatus.PLANNED)
        require(name.isNotBlank() && name.length <= 120)
        Reminder(durationMinutes)
        val current = getGarments(ids)
        require(current.size == ids.size && current.none { it.archived })
        val parts = getParts(ids)
        val decision = LaundrySafety.machineLoad(current.map { it.candidate(parts) })
        require(decision.allowed)
        update(currentLoad.copy(name = name.trim(), durationMinutes = durationMinutes, maxCelsius = decision.maxCelsius!!, cycle = decision.cycle!!.name))
        clearMembers(expected.id)
        save(ids.map { LoadGarment(expected.id, it) })
    }
    @Transaction suspend fun start(id: String, now: Long) {
        val load = requireNotNull(getLoad(id))
        val current = getGarments(members(id))
        require(load.review(current, getParts(current.map { it.id })).allowed)
        update(load.withReminder(load.reminder().start(now)))
    }
    @Transaction suspend fun pause(id: String, now: Long) {
        val load = requireNotNull(getLoad(id))
        update(load.withReminder(load.reminder().pause(now)))
    }
    @Transaction suspend fun resume(id: String, now: Long) {
        val load = requireNotNull(getLoad(id))
        val current = getGarments(members(id))
        require(load.review(current, getParts(current.map { it.id })).allowed)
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
@Database(entities = [Garment::class, Repair::class, LaundryLoad::class, LoadGarment::class, CareRevision::class, GarmentProfile::class, FabricPart::class, WearDay::class], version = 3, exportSchema = true)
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
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE repairs ADD COLUMN status TEXT NOT NULL DEFAULT 'COMPLETED'")
                db.execSQL("ALTER TABLE repairs ADD COLUMN costRecorded INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE repairs ADD COLUMN version INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE TABLE IF NOT EXISTS garment_profiles (garmentId TEXT NOT NULL, brand TEXT NOT NULL, size TEXT NOT NULL, category TEXT NOT NULL, purchaseAmount TEXT, purchaseCurrency TEXT NOT NULL, purchaseDate TEXT, compositionSource TEXT NOT NULL, version INTEGER NOT NULL, PRIMARY KEY(garmentId), FOREIGN KEY(garmentId) REFERENCES garments(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE TABLE IF NOT EXISTS fabric_parts (garmentId TEXT NOT NULL, material TEXT NOT NULL, percent TEXT, PRIMARY KEY(garmentId, material), FOREIGN KEY(garmentId) REFERENCES garments(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE TABLE IF NOT EXISTS wear_days (id TEXT NOT NULL, garmentId TEXT NOT NULL, wornOn TEXT NOT NULL, recordedAt INTEGER NOT NULL, PRIMARY KEY(id), FOREIGN KEY(garmentId) REFERENCES garments(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_wear_days_garmentId ON wear_days (garmentId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_wear_days_garmentId_wornOn ON wear_days (garmentId, wornOn)")
            }
        }
        val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
    }
}
class GarmentViewModel(application: Application) : AndroidViewModel(application) {
    private val database = Room.databaseBuilder(application, GarmentDatabase::class.java, "garmentiva.db").addMigrations(*GarmentDatabase.ALL_MIGRATIONS).build()
    private val dao = database.dao()
    val garments = dao.garments().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val repairs = dao.repairs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val loads = dao.loads().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val profiles = dao.profiles().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val fabricParts = dao.fabricParts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val wears = dao.wears().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val error = MutableStateFlow(false)
    internal val reportExporter by lazy { ReportExporter(application, viewModelScope) { dao.reportSnapshot() } }
    internal val backupManager by lazy { BackupManager(application, database, viewModelScope) }
    private fun action(onResult: (Boolean) -> Unit = {}, reportError: Boolean = true, block: suspend () -> Unit) {
        viewModelScope.launch {
            try { block(); LaundryNotifications.reconcile(getApplication(), database); onResult(true) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { if (reportError) error.value = true; onResult(false) }
        }
    }
    fun save(garment: Garment, onResult: (Boolean) -> Unit = {}) = action(onResult) { dao.saveConfirmed(garment) }
    fun archive(id: String, archived: Boolean) = action { dao.archive(id, archived) }
    fun history(id: String) = dao.history(id)
    suspend fun profileDetails(id: String) = dao.profileDetails(id)
    suspend fun reportSnapshot() = dao.reportSnapshot()
    fun loadGarments(id: String) = dao.loadGarments(id)
    suspend fun plannedLoadSnapshot(id: String) = dao.plannedLoadSnapshot(id)
    fun repair(repair: Repair, onResult: (Boolean) -> Unit = {}) = action(onResult) { dao.recordRepair(repair) }
    fun saveProfile(profile: GarmentProfile, parts: List<FabricPart>, onResult: (Boolean) -> Unit) = action(onResult) { dao.saveProfile(profile, parts) }
    fun recordWear(wear: WearDay, onResult: (Boolean) -> Unit) = action(onResult) { dao.recordWear(wear) }
    fun removeWear(id: String, onResult: (Boolean) -> Unit = {}) = action(onResult) { dao.removeWear(id) }
    fun createLoad(ids: List<String>, name: String, minutes: Int = 60, onResult: (Boolean) -> Unit = {}) = action(onResult) { dao.createLoad(ids, name, minutes) }
    fun editLoad(expected: LaundryLoad, expectedMembers: Set<String>, ids: List<String>, name: String, minutes: Int, onResult: (Boolean) -> Unit) = action(onResult, reportError = false) { dao.editPlannedLoad(expected, expectedMembers, ids, name, minutes) }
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
