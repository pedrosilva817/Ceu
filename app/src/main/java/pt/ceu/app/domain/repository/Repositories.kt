package pt.ceu.app.domain.repository

import java.time.Duration
import kotlinx.coroutines.flow.Flow
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.PlaceSuggestion
import pt.ceu.app.domain.model.SavedLocation
import pt.ceu.app.domain.model.TemperatureUnit
import pt.ceu.app.domain.model.ThemePreference
import pt.ceu.app.domain.model.UserPreferences
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.model.WindSpeedUnit

interface ForecastRepository {
    /** Latest stored forecast (or null). Emits again whenever [refresh] writes. */
    fun observeCached(location: SavedLocation, model: WeatherModel): Flow<Forecast?>

    /** Fetches from the network (with retry and backoff), stores in the cache and returns it. Throws [WeatherError]. */
    suspend fun refresh(location: SavedLocation, model: WeatherModel): Forecast

    suspend fun pruneCache(olderThan: Duration)
}

interface LocationRepository {
    /** Device location (if any) first, then saved places in the user's order. */
    val locations: Flow<List<SavedLocation>>

    suspend fun search(query: String): List<PlaceSuggestion>

    /** Returns the id (the existing one, if the place is already saved). */
    suspend fun add(place: PlaceSuggestion): Long

    suspend fun remove(id: Long)

    suspend fun reorder(idsInOrder: List<Long>)

    /** Updates the "current location" entry. Null if there is no permission or position. */
    suspend fun refreshDeviceLocation(): SavedLocation?

    suspend fun removeDeviceLocation()
}

/** Updates the home screen widget (implemented with Glance). */
interface WidgetUpdater {
    suspend fun update()
}

interface SettingsRepository {
    val preferences: Flow<UserPreferences>

    suspend fun setTemperatureUnit(unit: TemperatureUnit)
    suspend fun setWindSpeedUnit(unit: WindSpeedUnit)
    suspend fun setTheme(theme: ThemePreference)
    suspend fun setRainAlertsEnabled(enabled: Boolean)

    /** Changes several preferences at once (units and formats). */
    suspend fun update(transform: (UserPreferences) -> UserPreferences)
}
