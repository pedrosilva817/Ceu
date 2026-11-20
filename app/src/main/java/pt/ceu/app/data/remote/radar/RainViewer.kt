package pt.ceu.app.data.remote.radar

import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import pt.ceu.app.data.remote.safeApiCall
import pt.ceu.app.domain.model.RadarFrame
import pt.ceu.app.domain.repository.RadarRepository
import retrofit2.http.GET

/**
 * RainViewer (radar de precipitação, gratuito, sem chave). Base URL: https://api.rainviewer.com/
 * Termos: atribuição obrigatória; a API pública limita o zoom das tiles (usamos no máximo 7).
 */
interface RainViewerApi {
    @GET("public/weather-maps.json")
    suspend fun weatherMaps(): RainViewerMaps
}

@Serializable
data class RainViewerMaps(
    val host: String,
    val radar: RainViewerRadar? = null,
)

@Serializable
data class RainViewerRadar(
    val past: List<RainViewerFrame> = emptyList(),
    val nowcast: List<RainViewerFrame> = emptyList(),
)

@Serializable
data class RainViewerFrame(val time: Long, val path: String)

@Singleton
class RadarRepositoryImpl @Inject constructor(
    private val api: RainViewerApi,
) : RadarRepository {

    override suspend fun frames(): List<RadarFrame> = safeApiCall {
        val maps = api.weatherMaps()
        val radar = maps.radar ?: return@safeApiCall emptyList()
        fun RainViewerFrame.toDomain(forecast: Boolean) = RadarFrame(
            time = Instant.ofEpochSecond(time),
            // 256 px, esquema de cor 2, suavizado 1, neve 1
            tileUrlTemplate = "${maps.host}$path/256/{z}/{x}/{y}/2/1_1.png",
            isForecast = forecast,
        )
        radar.past.map { it.toDomain(false) } + radar.nowcast.map { it.toDomain(true) }
    }
}
