package pt.ceu.app.data.remote.openmeteo

import pt.ceu.app.domain.i18n.tr
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import pt.ceu.app.data.remote.safeApiCall
import pt.ceu.app.domain.error.WeatherError
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.provider.WeatherProvider
import pt.ceu.app.domain.util.DaySummary
import pt.ceu.app.domain.util.ForecastBlender
import pt.ceu.app.data.remote.ipma.IpmaClient
import pt.ceu.app.data.remote.ipma.IpmaOverlay
import pt.ceu.app.domain.model.IPMA_MODEL_ID
import pt.ceu.app.domain.util.RainCalibration

/**
 * Open-Meteo offers a single "model" in the app: the blended forecast. One free request
 * fetches several global and regional models, which are merged with [ForecastBlender].
 */
@Singleton
class OpenMeteoProvider @Inject constructor(
    private val api: OpenMeteoApi,
    private val mapper: OpenMeteoMapper,
    private val ipma: IpmaClient,
) : WeatherProvider {

    override val source = ForecastSource.OPEN_METEO

    // A getter, so names follow the interface language.
    override val models get() = listOf(
        WeatherModel(source, BLEND_ID, tr("Combinado", "Blend"), tr("Temperatura e vento: AROME, ECMWF 9 km, ICON, Met Office e GFS. Chuva: probabilidade calibrada com observações", "Temperature and wind: AROME, ECMWF 9 km, ICON, Met Office and GFS. Rain: chance calibrated against observations")),
        WeatherModel(source, IPMA_MODEL_ID, "IPMA", tr("Previsão oficial do IPMA em Portugal, completada pelo combinado", "IPMA's official forecast in Portugal, completed by the blend")),
    )

    override suspend fun getForecast(lat: Double, lon: Double, model: WeatherModel, timeZone: ZoneId?): Forecast =
        safeApiCall {
            val response = api.forecast(lat, lon, MODEL_IDS.joinToString(","))
            val now = Instant.now()
            val members = MODEL_IDS.mapNotNull { id ->
                runCatching { ForecastBlender.Member(id, mapper.map(response, id, now, multiModel = true)) }.getOrNull()
            }
            if (members.isEmpty()) {
                throw WeatherError.BadResponse(IllegalStateException("No model returned data"))
            }
            val blended = ForecastBlender.blend(members, BLEND_ID, now, ::weight, RainCalibration.MODELS)
            val forecast = DaySummary.apply(blended, members.filter { it.modelId in RainCalibration.MODELS }.map { it.forecast }, now)
            if (model.id == IPMA_MODEL_ID) {
                // IPMA failing or not covering the place must not cost the forecast: the blend is kept.
                runCatching { ipma.forecastFor(lat, lon) }.getOrNull()
                    ?.let { (entries, zone) -> IpmaOverlay.apply(forecast, entries, zone) }
                    ?: forecast
            } else {
                forecast
            }
        }

    /** A model that takes part in the blend, and its weight depending on lead time. */
    private class Member(val id: String, val shortRange: Double, val longRange: Double)

    companion object {
        const val BLEND_ID = "blend"

        /** Up to this lead time the short-range weight applies (high-resolution models shine in the first 2 days). */
        private const val SHORT_RANGE_HOURS = 48

        // Short range: the high-resolution regional models lead (AROME ~1.3–2.5 km reaches northern
        // Portugal for 48 h; ICON-EU ~7 km). After that, ECMWF IFS at 9 km leads.
        private val MEMBERS = listOf(
            Member("meteofrance_seamless", shortRange = 2.0, longRange = 0.8), // AROME, then ARPEGE
            Member("ecmwf_ifs", shortRange = 1.5, longRange = 2.0), // IFS HRES 9 km
            Member("icon_seamless", shortRange = 1.3, longRange = 1.0), // ICON-D2/EU early on
            Member("ukmo_seamless", shortRange = 1.0, longRange = 1.2),
            Member("gfs_seamless", shortRange = 0.6, longRange = 0.8),
        )

        val MEMBER_IDS: List<String> get() = MEMBERS.map { it.id }

        /** Every model fetched: the blend's, plus the extra rain models (GEM, JMA), which only vote on rain. */
        val MODEL_IDS: List<String> get() = (MEMBER_IDS + RainCalibration.MODELS).distinct()

        fun weight(modelId: String, leadHours: Long): Double {
            val m = MEMBERS.firstOrNull { it.id == modelId } ?: return 0.0
            return if (leadHours <= SHORT_RANGE_HOURS) m.shortRange else m.longRange
        }
    }
}
