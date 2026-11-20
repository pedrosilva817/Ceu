package pt.ceu.app.domain.util

import java.time.Duration
import java.time.Instant
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.HourlyForecast

/** Decide se vale a pena avisar que vai chover em breve. */
object RainAlertRules {

    /**
     * Primeira hora nas próximas [window] com precipitação (condição) ou probabilidade ≥ [minProbability].
     * Não avisa se já estiver a chover agora.
     */
    fun upcomingRain(
        forecast: Forecast,
        now: Instant,
        window: Duration = Duration.ofHours(3),
        minProbability: Int = 60,
    ): HourlyForecast? {
        if (forecast.current.condition.isPrecipitation) return null
        val end = now.plus(window)
        return forecast.hourly.firstOrNull {
            it.time.isAfter(now) && it.time.isBefore(end) &&
                (it.condition.isPrecipitation || (it.precipitationProbability ?: 0) >= minProbability)
        }
    }
}
