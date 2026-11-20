package pt.ceu.app.domain.repository

import java.time.Duration
import kotlinx.coroutines.flow.Flow
import pt.ceu.app.domain.error.WeatherError
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.PlaceSuggestion
import pt.ceu.app.domain.model.RadarFrame
import pt.ceu.app.domain.model.SavedLocation
import pt.ceu.app.domain.model.TemperatureUnit
import pt.ceu.app.domain.model.ThemePreference
import pt.ceu.app.domain.model.UserPreferences
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.model.WindSpeedUnit

interface ForecastRepository {
    /** Última previsão guardada (ou null). Emite de novo sempre que [refresh] grava. */
    fun observeCached(location: SavedLocation, model: WeatherModel): Flow<Forecast?>

    /** Vai à rede (com retry e backoff), grava na cache e devolve. Lança [WeatherError]. */
    suspend fun refresh(location: SavedLocation, model: WeatherModel): Forecast

    /** Previsões de vários modelos para comparação (sem cache). Falhas vêm por modelo. */
    suspend fun compare(location: SavedLocation, models: List<WeatherModel>): List<ModelForecastResult>

    suspend fun pruneCache(olderThan: Duration)
}

data class ModelForecastResult(
    val model: WeatherModel,
    val forecast: Forecast?,
    val error: WeatherError?,
)

interface LocationRepository {
    /** Localização do dispositivo (se existir) primeiro, depois favoritos pela ordem do utilizador. */
    val locations: Flow<List<SavedLocation>>

    suspend fun search(query: String): List<PlaceSuggestion>

    /** Devolve o id (o existente, se a localidade já estiver guardada). */
    suspend fun add(place: PlaceSuggestion): Long

    suspend fun remove(id: Long)

    suspend fun reorder(idsInOrder: List<Long>)

    /** Atualiza a entrada "localização atual". Null se não houver permissão ou posição. */
    suspend fun refreshDeviceLocation(): SavedLocation?

    suspend fun removeDeviceLocation()
}

/** Atualiza o widget de ecrã inicial (implementado com Glance). */
interface WidgetUpdater {
    suspend fun update()
}

interface RadarRepository {
    /** Imagens de radar recentes (e previsão a curto prazo, se houver), por ordem cronológica. */
    suspend fun frames(): List<RadarFrame>
}

interface SettingsRepository {
    val preferences: Flow<UserPreferences>

    /** Há chave da Windy utilizável (introduzida pelo utilizador ou em local.properties). */
    val windyKeyConfigured: Flow<Boolean>

    /** O utilizador introduziu uma chave nas Definições. */
    val hasCustomWindyKey: Flow<Boolean>

    suspend fun setDefaultModel(model: WeatherModel)
    suspend fun setTemperatureUnit(unit: TemperatureUnit)
    suspend fun setWindSpeedUnit(unit: WindSpeedUnit)
    suspend fun setTheme(theme: ThemePreference)
    suspend fun setRainAlertsEnabled(enabled: Boolean)

    /** null ou vazio remove a chave guardada. */
    suspend fun setWindyApiKey(key: String?)
}
