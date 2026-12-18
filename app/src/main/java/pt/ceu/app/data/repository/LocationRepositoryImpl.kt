package pt.ceu.app.data.repository

import pt.ceu.app.domain.i18n.tr
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pt.ceu.app.data.local.LocationDao
import pt.ceu.app.data.local.LocationEntity
import pt.ceu.app.data.location.DeviceLocationSource
import pt.ceu.app.data.remote.openmeteo.GeocodingApi
import pt.ceu.app.data.remote.safeApiCall
import pt.ceu.app.domain.model.PlaceSuggestion
import pt.ceu.app.domain.model.SavedLocation
import pt.ceu.app.domain.repository.LocationRepository

@Singleton
class LocationRepositoryImpl @Inject constructor(
    private val dao: LocationDao,
    private val geocoding: GeocodingApi,
    private val device: DeviceLocationSource,
) : LocationRepository {

    override val locations: Flow<List<SavedLocation>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun search(query: String): List<PlaceSuggestion> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        return safeApiCall { geocoding.search(q) }.results.map {
            PlaceSuggestion(
                name = it.name,
                region = it.admin1,
                country = it.country,
                latitude = it.latitude,
                longitude = it.longitude,
                timeZone = it.timezone.toZoneId(),
            )
        }
    }

    override suspend fun add(place: PlaceSuggestion): Long {
        dao.getAll()
            .firstOrNull { !it.isDeviceLocation && it.isNear(place.latitude, place.longitude) }
            ?.let { return it.id }
        return dao.insert(
            LocationEntity(
                name = place.name,
                region = place.region,
                country = place.country,
                latitude = place.latitude,
                longitude = place.longitude,
                timeZone = place.timeZone?.id,
                isDeviceLocation = false,
                sortOrder = (dao.maxSortOrder() ?: -1) + 1,
            ),
        )
    }

    override suspend fun remove(id: Long) = dao.deleteById(id)

    override suspend fun reorder(idsInOrder: List<Long>) = dao.reorder(idsInOrder)

    override suspend fun refreshDeviceLocation(): SavedLocation? {
        val existing = dao.getDeviceLocation()
        val fix = device.currentFix() ?: return existing?.toDomain()
        val entity = LocationEntity(
            id = existing?.id ?: 0,
            name = fix.name ?: existing?.name ?: tr("Localização atual", "Current location"),
            region = fix.region,
            country = fix.country,
            latitude = fix.latitude,
            longitude = fix.longitude,
            // The device position is, by definition, in the device's time zone.
            timeZone = ZoneId.systemDefault().id,
            isDeviceLocation = true,
            sortOrder = -1,
        )
        val id = dao.upsert(entity).takeIf { it > 0 } ?: entity.id
        return entity.copy(id = id).toDomain()
    }

    override suspend fun removeDeviceLocation() = dao.deleteDeviceLocation()

    private fun LocationEntity.isNear(lat: Double, lon: Double) =
        abs(latitude - lat) < 0.01 && abs(longitude - lon) < 0.01
}

private fun String?.toZoneId(): ZoneId? = this?.let { runCatching { ZoneId.of(it) }.getOrNull() }

internal fun LocationEntity.toDomain() = SavedLocation(
    id = id,
    name = name,
    region = region,
    country = country,
    latitude = latitude,
    longitude = longitude,
    timeZone = timeZone.toZoneId(),
    isDeviceLocation = isDeviceLocation,
    sortOrder = sortOrder,
)
