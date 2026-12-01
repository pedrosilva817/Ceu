package pt.ceu.app.data.remote.openmeteo

import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import pt.ceu.app.data.remote.safeApiCall
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.provider.WeatherProvider
import pt.ceu.app.domain.util.suspendRunCatching

@Singleton
class OpenMeteoProvider @Inject constructor(
    private val api: OpenMeteoApi,
    private val mapper: OpenMeteoMapper,
) : WeatherProvider {

    override val source = ForecastSource.OPEN_METEO

    override val models = listOf(
        WeatherModel(source, "best_match", "Automático", "A Open-Meteo escolhe o melhor modelo para o local"),
        WeatherModel(source, "ecmwf_ifs025", "ECMWF IFS", "Global, 0,25°"),
        WeatherModel(source, "gfs_seamless", "GFS", "NOAA, global"),
        WeatherModel(source, "icon_seamless", "ICON", "DWD, global com detalhe na Europa"),
        WeatherModel(source, "meteofrance_seamless", "Météo-France", "ARPEGE/AROME, ~4 dias"),
        WeatherModel(source, "gem_seamless", "GEM", "Canadá (ECCC), global"),
    )

    override suspend fun getForecast(lat: Double, lon: Double, model: WeatherModel, timeZone: ZoneId?): Forecast =
        safeApiCall {
            val response = api.forecast(lat, lon, model.id)
            mapper.map(response, model.id, Instant.now())
        }

    /** Um único pedido com todos os modelos; o mapeamento falha (ou não) por modelo. */
    override suspend fun getForecasts(
        lat: Double,
        lon: Double,
        models: List<WeatherModel>,
        timeZone: ZoneId?,
    ): Map<WeatherModel, Result<Forecast>> {
        val response = suspendRunCatching {
            safeApiCall { api.forecast(lat, lon, models.joinToString(",") { it.id }) }
        }
        val now = Instant.now()
        return models.associateWith { model ->
            response.mapCatching { r -> safeApiCall { mapper.map(r, model.id, now, multiModel = models.size > 1) } }
        }
    }
}
