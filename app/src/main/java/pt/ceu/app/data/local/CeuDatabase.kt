package pt.ceu.app.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Database(
    entities = [LocationEntity::class, CachedForecastEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class CeuDatabase : RoomDatabase() {
    abstract fun locationDao(): LocationDao
    abstract fun forecastDao(): ForecastDao
}

@Entity(tableName = "locations")
data class LocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val region: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double,
    val timeZone: String?,
    val isDeviceLocation: Boolean,
    val sortOrder: Int,
)

/** Última previsão por localização + fonte + modelo, guardada como JSON do modelo de domínio. */
@Entity(
    tableName = "cached_forecasts",
    primaryKeys = ["locationKey", "source", "modelId"],
)
data class CachedForecastEntity(
    val locationKey: String,
    val source: String,
    val modelId: String,
    val payload: String,
    val fetchedAt: Long,
)

@Dao
abstract class LocationDao {
    @Query("SELECT * FROM locations ORDER BY isDeviceLocation DESC, sortOrder ASC, id ASC")
    abstract fun observeAll(): Flow<List<LocationEntity>>

    @Query("SELECT * FROM locations")
    abstract suspend fun getAll(): List<LocationEntity>

    @Query("SELECT * FROM locations WHERE isDeviceLocation = 1 LIMIT 1")
    abstract suspend fun getDeviceLocation(): LocationEntity?

    @Query("SELECT MAX(sortOrder) FROM locations WHERE isDeviceLocation = 0")
    abstract suspend fun maxSortOrder(): Int?

    @Insert
    abstract suspend fun insert(entity: LocationEntity): Long

    @Upsert
    abstract suspend fun upsert(entity: LocationEntity): Long

    @Query("DELETE FROM locations WHERE id = :id")
    abstract suspend fun deleteById(id: Long)

    @Query("DELETE FROM locations WHERE isDeviceLocation = 1")
    abstract suspend fun deleteDeviceLocation()

    @Query("UPDATE locations SET sortOrder = :order WHERE id = :id")
    abstract suspend fun setSortOrder(id: Long, order: Int)

    @Transaction
    open suspend fun reorder(idsInOrder: List<Long>) {
        idsInOrder.forEachIndexed { index, id -> setSortOrder(id, index) }
    }
}

@Dao
interface ForecastDao {
    @Query("SELECT * FROM cached_forecasts WHERE locationKey = :key AND source = :source AND modelId = :modelId")
    fun observe(key: String, source: String, modelId: String): Flow<CachedForecastEntity?>

    @Query("SELECT * FROM cached_forecasts WHERE locationKey = :key AND source = :source AND modelId = :modelId")
    suspend fun get(key: String, source: String, modelId: String): CachedForecastEntity?

    @Upsert
    suspend fun upsert(entity: CachedForecastEntity)

    @Query("DELETE FROM cached_forecasts WHERE fetchedAt < :threshold")
    suspend fun deleteOlderThan(threshold: Long)
}
