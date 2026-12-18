package pt.ceu.app.data.remote.windy

import pt.ceu.app.domain.i18n.tr
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pt.ceu.app.data.prefs.ApiKeyStore
import pt.ceu.app.data.remote.safeApiCall
import pt.ceu.app.domain.error.WeatherError
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.provider.WeatherProvider

@Singleton
class WindyProvider @Inject constructor(
    private val api: WindyApi,
    private val mapper: WindyMapper,
    private val keyStore: ApiKeyStore,
) : WeatherProvider {

    override val source = ForecastSource.WINDY

    /**
     * Point Forecast API models (confirmed in the official docs). ECMWF is not available in this API.
     * The "Trial" key returns intentionally scrambled data (only for testing the integration).
     */
    // A getter, so names follow the interface language.
    override val models get() = listOf(
        WeatherModel(source, "gfs", "GFS", tr("Global (NOAA), passos de 3 h", "Global (NOAA), 3 h steps")),
        WeatherModel(source, "icon", "ICON", "Global (DWD)"),
        WeatherModel(source, "iconEu", "ICON-EU", tr("Europa, inclui Portugal, passos de 1 h", "Europe, includes Portugal, 1 h steps")),
        WeatherModel(source, "arome", "AROME", tr("França e arredores (não cobre Portugal)", "France and surroundings (does not cover Portugal)")),
    )

    override val isConfigured: Flow<Boolean> = keyStore.windyKey.map { !it.isNullOrBlank() }

    override suspend fun getForecast(lat: Double, lon: Double, model: WeatherModel, timeZone: ZoneId?): Forecast {
        val key = keyStore.currentWindyKey() ?: throw WeatherError.MissingApiKey()
        return safeApiCall {
            val json = try {
                api.pointForecast(request(lat, lon, model, WindyParameters.FULL, key))
            } catch (e: retrofit2.HttpException) {
                // Some models lack some parameters: retry with the minimal set.
                if (e.code() != 400) throw e
                api.pointForecast(request(lat, lon, model, WindyParameters.CORE, key))
            }
            mapper.map(json, lat, lon, model.id, timeZone ?: ZoneId.systemDefault(), Instant.now())
        }
    }

    private fun request(lat: Double, lon: Double, model: WeatherModel, params: List<String>, key: String) =
        WindyRequest(lat = lat, lon = lon, model = model.id, parameters = params, key = key)
}
