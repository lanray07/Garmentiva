package com.garmentiva.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.*
import com.garmentiva.core.*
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
data class LaundryLoad(@PrimaryKey val id: String = UUID.randomUUID().toString(), val name: String, val maxCelsius: Int, val cycle: String, val endsAt: Long?, val completed: Boolean = false)
@Entity(tableName = "load_garments", primaryKeys = ["loadId", "garmentId"], foreignKeys = [ForeignKey(entity = LaundryLoad::class, parentColumns = ["id"], childColumns = ["loadId"], onDelete = ForeignKey.CASCADE), ForeignKey(entity = Garment::class, parentColumns = ["id"], childColumns = ["garmentId"], onDelete = ForeignKey.CASCADE)], indices = [Index("garmentId")])
data class LoadGarment(val loadId: String, val garmentId: String)
@Dao
interface GarmentDao {
    @Query("SELECT * FROM garments ORDER BY name COLLATE NOCASE") fun garments(): Flow<List<Garment>>
    @Query("SELECT * FROM repairs ORDER BY createdAt DESC") fun repairs(): Flow<List<Repair>>
    @Query("SELECT * FROM loads ORDER BY rowid DESC") fun loads(): Flow<List<LaundryLoad>>
    @Upsert suspend fun save(garment: Garment)
    @Insert suspend fun save(repair: Repair)
    @Insert suspend fun save(load: LaundryLoad)
    @Insert suspend fun save(members: List<LoadGarment>)
    @Query("SELECT * FROM garments WHERE id IN (:ids)") suspend fun getGarments(ids: List<String>): List<Garment>
    @Query("SELECT * FROM loads WHERE id = :id") suspend fun getLoad(id: String): LaundryLoad?
    @Query("SELECT garmentId FROM load_garments WHERE loadId = :id") suspend fun members(id: String): List<String>
    @Query("UPDATE loads SET completed = 1 WHERE id = :id") suspend fun complete(id: String)
    @Query("DELETE FROM garments") suspend fun clearGarments()
    @Query("DELETE FROM loads") suspend fun clearLoads()
    @Transaction suspend fun deleteAll() { clearLoads(); clearGarments() }
    @Transaction suspend fun createLoad(ids: List<String>, name: String) {
        val current = getGarments(ids)
        require(current.size == ids.size && current.none { it.archived })
        val decision = LaundrySafety.machineLoad(current.map { it.candidate() })
        require(decision.allowed)
        val load = LaundryLoad(name = name, maxCelsius = decision.maxCelsius!!, cycle = decision.cycle!!.name, endsAt = null)
        save(load); save(ids.map { LoadGarment(load.id, it) })
    }
    @Query("UPDATE loads SET endsAt = :endsAt WHERE id = :id") suspend fun setEnd(id: String, endsAt: Long)
    @Transaction suspend fun start(id: String, now: Long) {
        val load = requireNotNull(getLoad(id)); require(!load.completed && load.endsAt == null)
        val current = getGarments(members(id))
        val decision = LaundrySafety.machineLoad(current.map { it.candidate() })
        require(current.isNotEmpty() && current.none { it.archived } && decision.allowed && load.maxCelsius <= decision.maxCelsius!! && Cycle.valueOf(load.cycle).ordinal >= decision.cycle!!.ordinal)
        setEnd(id, now + 60 * 60 * 1000)
    }
}
@Database(entities = [Garment::class, Repair::class, LaundryLoad::class, LoadGarment::class], version = 1, exportSchema = true)
abstract class GarmentDatabase : RoomDatabase() { abstract fun dao(): GarmentDao }
class GarmentViewModel(application: Application) : AndroidViewModel(application) {
    private val database = Room.databaseBuilder(application, GarmentDatabase::class.java, "garmentiva.db").build()
    private val dao = database.dao()
    val garments = dao.garments().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val repairs = dao.repairs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val loads = dao.loads().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val error = MutableStateFlow(false)
    private fun action(block: suspend () -> Unit) { viewModelScope.launch { try { block() } catch (_: Exception) { error.value = true } } }
    fun save(garment: Garment) = action { dao.save(garment) }
    fun repair(repair: Repair) = action { dao.save(repair) }
    fun createLoad(ids: List<String>, name: String) = action { dao.createLoad(ids, name) }
    fun start(id: String) = action { dao.start(id, System.currentTimeMillis()) }
    fun complete(id: String) = action { dao.complete(id) }
    fun deleteAll() = action {
        dao.deleteAll()
        getApplication<Application>().filesDir.resolve("labels").deleteRecursively()
        getApplication<Application>().cacheDir.resolve("captures").deleteRecursively()
    }
    override fun onCleared() { database.close() }
}
