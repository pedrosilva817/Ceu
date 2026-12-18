package pt.ceu.app.domain.provider

import java.time.ZoneId
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.util.suspendRunCatching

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
     * (Windy) use it to group days; the others may ignore it.
     */
    suspend fun getForecast(
        lat: Double,
        lon: Double,
        model: WeatherModel,
        timeZone: ZoneId? = null,
    ): Forecast

    /**
     * Several models at once (Comparison screen). By default it makes parallel requests;
     * sources that support multi-model requests may override this with a single request.
     * Failures are returned per model, so the others can still be shown.
     */
    suspend fun getForecasts(
        lat: Double,
        lon: Double,
        models: List<WeatherModel>,
        timeZone: ZoneId? = null,
    ): Map<WeatherModel, Result<Forecast>> = coroutineScope {
        models
            .map { model -> model to async { suspendRunCatching { getForecast(lat, lon, model, timeZone) } } }
            .associate { (model, deferred) -> model to deferred.await() }
    }

    fun model(id: String?): WeatherModel = models.firstOrNull { it.id == id } ?: defaultModel
}
