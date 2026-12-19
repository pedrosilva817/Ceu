package pt.ceu.app.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import pt.ceu.app.domain.model.AqiScale
import pt.ceu.app.domain.model.DistanceUnit
import pt.ceu.app.domain.model.PrecipitationDisplay
import pt.ceu.app.domain.model.PrecipitationUnit
import pt.ceu.app.ui.common.TimeFormat
import pt.ceu.app.domain.model.TemperatureUnit
import pt.ceu.app.domain.model.ThemePreference
import pt.ceu.app.domain.model.UserPreferences
import pt.ceu.app.domain.model.WindSpeedUnit
import pt.ceu.app.domain.repository.SettingsRepository

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override val preferences: Flow<UserPreferences> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            val defaults = UserPreferences()
            UserPreferences(
                temperatureUnit = p[TEMP_UNIT].toEnum(defaults.temperatureUnit),
                windSpeedUnit = p[WIND_UNIT].toEnum(defaults.windSpeedUnit),
                precipitationUnit = p[PRECIP_UNIT].toEnum(defaults.precipitationUnit),
                distanceUnit = p[DISTANCE_UNIT].toEnum(defaults.distanceUnit),
                use24h = p[USE_24H] ?: defaults.use24h,
                aqiScale = p[AQI_SCALE].toEnum(defaults.aqiScale),
                precipitationDisplay = p[PRECIP_DISPLAY].toEnum(defaults.precipitationDisplay),
                theme = p[THEME].toEnum(defaults.theme),
                rainAlertsEnabled = p[RAIN_ALERTS] ?: defaults.rainAlertsEnabled,
            )
        }
        .distinctUntilChanged()
        // Times are formatted in many places (widget, notifications, lists): one global switch.
        .onEach { TimeFormat.use24h = it.use24h }

    override suspend fun setTemperatureUnit(unit: TemperatureUnit) {
        dataStore.edit { it[TEMP_UNIT] = unit.name }
    }

    override suspend fun setWindSpeedUnit(unit: WindSpeedUnit) {
        dataStore.edit { it[WIND_UNIT] = unit.name }
    }

    override suspend fun setTheme(theme: ThemePreference) {
        dataStore.edit { it[THEME] = theme.name }
    }

    override suspend fun setRainAlertsEnabled(enabled: Boolean) {
        dataStore.edit { it[RAIN_ALERTS] = enabled }
    }

    override suspend fun update(transform: (UserPreferences) -> UserPreferences) {
        dataStore.edit { p ->
            val old = UserPreferences(
                temperatureUnit = p[TEMP_UNIT].toEnum(TemperatureUnit.CELSIUS),
                windSpeedUnit = p[WIND_UNIT].toEnum(WindSpeedUnit.KMH),
                precipitationUnit = p[PRECIP_UNIT].toEnum(PrecipitationUnit.MM),
                distanceUnit = p[DISTANCE_UNIT].toEnum(DistanceUnit.KM),
                use24h = p[USE_24H] ?: true,
                aqiScale = p[AQI_SCALE].toEnum(AqiScale.EU),
                precipitationDisplay = p[PRECIP_DISPLAY].toEnum(PrecipitationDisplay.CHANCE),
                theme = p[THEME].toEnum(ThemePreference.DARK),
                rainAlertsEnabled = p[RAIN_ALERTS] ?: false,
            )
            val new = transform(old)
            p[TEMP_UNIT] = new.temperatureUnit.name
            p[WIND_UNIT] = new.windSpeedUnit.name
            p[PRECIP_UNIT] = new.precipitationUnit.name
            p[DISTANCE_UNIT] = new.distanceUnit.name
            p[USE_24H] = new.use24h
            p[AQI_SCALE] = new.aqiScale.name
            p[PRECIP_DISPLAY] = new.precipitationDisplay.name
            p[THEME] = new.theme.name
            p[RAIN_ALERTS] = new.rainAlertsEnabled
        }
    }

    private companion object {
        val TEMP_UNIT = stringPreferencesKey("temperature_unit")
        val WIND_UNIT = stringPreferencesKey("wind_unit")
        val THEME = stringPreferencesKey("theme")
        val RAIN_ALERTS = booleanPreferencesKey("rain_alerts")
        val PRECIP_UNIT = stringPreferencesKey("precipitation_unit")
        val DISTANCE_UNIT = stringPreferencesKey("distance_unit")
        val USE_24H = booleanPreferencesKey("use_24h")
        val AQI_SCALE = stringPreferencesKey("aqi_scale")
        val PRECIP_DISPLAY = stringPreferencesKey("precipitation_display")
    }
}

private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
    this?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default
