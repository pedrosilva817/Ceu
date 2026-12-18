package pt.ceu.app.domain.provider

import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.WeatherModel

/**
 * Contract for each forecast source. Implementations map the API response to [Forecast]
 * and always throw [pt.ceu.app.domain.error.WeatherError] on failure.
 */
interface WeatherProvider {
    val source: ForecastSource
    val models: List<WeatherModel>
    val defaultModel: WeatherModel get() = models.first()

    /** False when the source needs configuration that is missing (e.g. an API key). */
    val isConfigured: Flow<Boolean> get() = flowOf(true)

    /**
     * @param timeZone the location's time zone, when known. Sources that do not return a time zone
     * use it to group days; the others may ignore it.
     */
    suspend fun getForecast(
        lat: Double,
        lon: Double,
        model: WeatherModel,
        timeZone: ZoneId? = null,
    ): Forecast

    fun model(id: String?): WeatherModel = models.firstOrNull { it.id == id } ?: defaultModel
}
