package pt.ceu.app.domain.util

import java.time.Duration
import java.time.Instant
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.HourlyForecast

/** Decides whether it is worth warning that rain is coming soon. */
object RainAlertRules {

    /**
     * First hour within the next [window] with precipitation (condition) or probability ≥ [minProbability].
     * No alert if it is already raining now.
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
