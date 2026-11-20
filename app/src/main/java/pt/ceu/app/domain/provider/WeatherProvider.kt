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
 * Contrato de cada fonte de previsão. Implementações mapeiam a resposta da API para [Forecast]
 * e lançam sempre [pt.ceu.app.domain.error.WeatherError] em caso de falha.
 */
interface WeatherProvider {
    val source: ForecastSource
    val models: List<WeatherModel>
    val defaultModel: WeatherModel get() = models.first()

    /** Falso quando a fonte precisa de configuração que falta (ex. chave de API). */
    val isConfigured: Flow<Boolean> get() = flowOf(true)

    /**
     * @param timeZone fuso da localização, quando conhecido. Fontes que não devolvem fuso
     * (Windy) usam-no para agrupar os dias; as outras podem ignorá-lo.
     */
    suspend fun getForecast(
        lat: Double,
        lon: Double,
        model: WeatherModel,
        timeZone: ZoneId? = null,
    ): Forecast

    /**
     * Vários modelos de uma vez (ecrã de Comparação). Por defeito faz pedidos em paralelo;
     * fontes que suportam pedidos multi-modelo (Open-Meteo) sobrepõem isto com um só pedido.
     * Falhas são devolvidas por modelo, para mostrar os restantes.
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
