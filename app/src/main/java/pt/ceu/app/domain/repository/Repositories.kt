package pt.ceu.app.domain.repository

import java.time.Duration
import kotlinx.coroutines.flow.Flow
import pt.ceu.app.domain.error.WeatherError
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

    /** Forecasts from several models for comparison (not cached). Failures come per model. */
    suspend fun compare(location: SavedLocation, models: List<WeatherModel>): List<ModelForecastResult>

    suspend fun pruneCache(olderThan: Duration)
}

data class ModelForecastResult(
    val model: WeatherModel,
    val forecast: Forecast?,
    val error: WeatherError?,
)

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

    /** A usable Windy key exists (entered by the user or in local.properties). */
    val windyKeyConfigured: Flow<Boolean>

    /** The user entered a key in Settings. */
    val hasCustomWindyKey: Flow<Boolean>

    suspend fun setDefaultModel(model: WeatherModel)
    suspend fun setTemperatureUnit(unit: TemperatureUnit)
    suspend fun setWindSpeedUnit(unit: WindSpeedUnit)
    suspend fun setTheme(theme: ThemePreference)
    suspend fun setRainAlertsEnabled(enabled: Boolean)

    /** Null or empty removes the stored key. */
    suspend fun setWindyApiKey(key: String?)
}
