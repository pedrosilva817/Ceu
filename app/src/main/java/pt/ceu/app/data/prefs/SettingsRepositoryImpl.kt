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
import pt.ceu.app.domain.model.TemperatureUnit
import pt.ceu.app.domain.model.ThemePreference
import pt.ceu.app.domain.model.UserPreferences
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.model.WindSpeedUnit
import pt.ceu.app.domain.repository.SettingsRepository

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val apiKeyStore: ApiKeyStore,
) : SettingsRepository {

    override val preferences: Flow<UserPreferences> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            val defaults = UserPreferences()
            UserPreferences(
                defaultSource = p[DEFAULT_SOURCE].toEnum(defaults.defaultSource),
                defaultModelId = p[DEFAULT_MODEL],
                temperatureUnit = p[TEMP_UNIT].toEnum(defaults.temperatureUnit),
                windSpeedUnit = p[WIND_UNIT].toEnum(defaults.windSpeedUnit),
                theme = p[THEME].toEnum(defaults.theme),
                rainAlertsEnabled = p[RAIN_ALERTS] ?: defaults.rainAlertsEnabled,
            )
        }
        .distinctUntilChanged()

    override val windyKeyConfigured: Flow<Boolean> = apiKeyStore.windyKey.map { !it.isNullOrBlank() }

    override val hasCustomWindyKey: Flow<Boolean> = apiKeyStore.hasUserKey

    override suspend fun setDefaultModel(model: WeatherModel) {
        dataStore.edit {
            it[DEFAULT_SOURCE] = model.source.name
            it[DEFAULT_MODEL] = model.id
        }
    }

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

    override suspend fun setWindyApiKey(key: String?) = apiKeyStore.setWindyKey(key)

    private companion object {
        val DEFAULT_SOURCE = stringPreferencesKey("default_source")
        val DEFAULT_MODEL = stringPreferencesKey("default_model")
        val TEMP_UNIT = stringPreferencesKey("temperature_unit")
        val WIND_UNIT = stringPreferencesKey("wind_unit")
        val THEME = stringPreferencesKey("theme")
        val RAIN_ALERTS = booleanPreferencesKey("rain_alerts")
    }
}

private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
    this?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default
