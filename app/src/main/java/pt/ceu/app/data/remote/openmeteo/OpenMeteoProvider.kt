package pt.ceu.app.data.remote.openmeteo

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
import pt.ceu.app.domain.util.ForecastBlender

/**
 * A Open-Meteo dá um só "modelo" na app: a previsão combinada. Num único pedido gratuito
 * obtém vários modelos globais e regionais e junta-os com [ForecastBlender].
 */
@Singleton
class OpenMeteoProvider @Inject constructor(
    private val api: OpenMeteoApi,
    private val mapper: OpenMeteoMapper,
) : WeatherProvider {

    override val source = ForecastSource.OPEN_METEO

    override val models = listOf(
        WeatherModel(source, BLEND_ID, "Combinado", "Média ponderada de ECMWF, ICON, Met Office, Météo-France, GFS e GEM"),
    )

    override suspend fun getForecast(lat: Double, lon: Double, model: WeatherModel, timeZone: ZoneId?): Forecast =
        safeApiCall {
            val response = api.forecast(lat, lon, MEMBERS.joinToString(",") { it.id })
            val now = Instant.now()
            val members = MEMBERS.mapNotNull { m ->
                runCatching { ForecastBlender.Member(m.id, mapper.map(response, m.id, now, multiModel = true)) }.getOrNull()
            }
            if (members.isEmpty()) {
                throw WeatherError.BadResponse(IllegalStateException("Nenhum modelo devolveu dados"))
            }
            ForecastBlender.blend(members, BLEND_ID, now, ::weight)
        }

    /** Modelo que entra na combinação e o seu peso, conforme a antecedência. */
    private class Member(val id: String, val shortRange: Double, val longRange: Double)

    companion object {
        const val BLEND_ID = "blend"

        /** Até aqui conta o peso de curto prazo (os modelos de alta resolução brilham nos 2 primeiros dias). */
        private const val SHORT_RANGE_HOURS = 48

        private val MEMBERS = listOf(
            Member("ecmwf_ifs025", shortRange = 1.5, longRange = 1.5),
            Member("icon_seamless", shortRange = 1.3, longRange = 1.0), // ICON-D2/EU no início
            Member("ukmo_seamless", shortRange = 1.2, longRange = 1.2),
            Member("meteofrance_seamless", shortRange = 1.3, longRange = 0.9), // AROME no início, ~4 dias
            Member("gfs_seamless", shortRange = 1.0, longRange = 1.0),
            Member("gem_seamless", shortRange = 0.8, longRange = 0.8),
        )

        val MEMBER_IDS: List<String> get() = MEMBERS.map { it.id }

        fun weight(modelId: String, leadHours: Long): Double {
            val m = MEMBERS.firstOrNull { it.id == modelId } ?: return 0.0
            return if (leadHours <= SHORT_RANGE_HOURS) m.shortRange else m.longRange
        }
    }
}
