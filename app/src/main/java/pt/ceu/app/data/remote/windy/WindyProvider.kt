package pt.ceu.app.data.remote.windy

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
     * Modelos da Point Forecast API (confirmados na documentação oficial). O ECMWF não está disponível nesta API.
     * A chave "Trial" devolve dados baralhados de propósito (só para testar a integração).
     */
    override val models = listOf(
        WeatherModel(source, "gfs", "GFS", "Global (NOAA), passos de 3 h"),
        WeatherModel(source, "icon", "ICON", "Global (DWD)"),
        WeatherModel(source, "iconEu", "ICON-EU", "Europa, inclui Portugal, passos de 1 h"),
        WeatherModel(source, "arome", "AROME", "França e arredores (não cobre Portugal)"),
    )

    override val isConfigured: Flow<Boolean> = keyStore.windyKey.map { !it.isNullOrBlank() }

    override suspend fun getForecast(lat: Double, lon: Double, model: WeatherModel, timeZone: ZoneId?): Forecast {
        val key = keyStore.currentWindyKey() ?: throw WeatherError.MissingApiKey()
        return safeApiCall {
            val json = try {
                api.pointForecast(request(lat, lon, model, WindyParameters.FULL, key))
            } catch (e: retrofit2.HttpException) {
                // Alguns modelos não têm todos os parâmetros: repete com o conjunto mínimo.
                if (e.code() != 400) throw e
                api.pointForecast(request(lat, lon, model, WindyParameters.CORE, key))
            }
            mapper.map(json, lat, lon, model.id, timeZone ?: ZoneId.systemDefault(), Instant.now())
        }
    }

    private fun request(lat: Double, lon: Double, model: WeatherModel, params: List<String>, key: String) =
        WindyRequest(lat = lat, lon = lon, model = model.id, parameters = params, key = key)
}
