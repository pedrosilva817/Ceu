package pt.ceu.app.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import pt.ceu.app.domain.model.UserPreferences
import pt.ceu.app.domain.repository.SettingsRepository

/** Choices kept in DataStore. Units, formats and looks chosen in earlier versions are no longer read. */
@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override val preferences: Flow<UserPreferences> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p -> UserPreferences(rainAlertsEnabled = p[RAIN_ALERTS] ?: false) }
        .distinctUntilChanged()

    override suspend fun setRainAlertsEnabled(enabled: Boolean) {
        dataStore.edit { it[RAIN_ALERTS] = enabled }
    }

    private companion object {
        val RAIN_ALERTS = booleanPreferencesKey("rain_alerts")
    }
}
