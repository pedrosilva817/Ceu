package pt.ceu.app.domain

import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pt.ceu.app.domain.model.CurrentConditions
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.domain.util.RainAlertRules

class RainAlertRulesTest {

    private val now = Instant.parse("2026-11-20T10:20:00Z")

    private fun forecast(current: WeatherCondition, hours: List<Pair<WeatherCondition, Int?>>) = Forecast(
        latitude = 0.0,
        longitude = 0.0,
        source = ForecastSource.OPEN_METEO,
        modelId = "best_match",
        timeZone = ZoneOffset.UTC,
        fetchedAt = now,
        current = CurrentConditions(now, 15.0, current, true),
        hourly = hours.mapIndexed { i, (c, pop) ->
            HourlyForecast(
                time = Instant.parse("2026-11-20T10:00:00Z").plus(Duration.ofHours(i.toLong())),
                temperatureC = 15.0,
                condition = c,
                isDay = true,
                precipitationProbability = pop,
            )
        },
        daily = emptyList(),
    )

    @Test
    fun `alerts the first rainy hour in the next 3 h`() {
        val f = forecast(
            WeatherCondition.CLOUDY,
            listOf(WeatherCondition.CLOUDY to 10, WeatherCondition.CLOUDY to 20, WeatherCondition.RAIN to 70),
        )
        assertEquals(Instant.parse("2026-11-20T12:00:00Z"), RainAlertRules.upcomingRain(f, now)?.time)
    }

    @Test
    fun `high probability counts even without a rain condition`() {
        val f = forecast(WeatherCondition.CLOUDY, listOf(WeatherCondition.CLOUDY to 10, WeatherCondition.CLOUDY to 65))
        assertEquals(Instant.parse("2026-11-20T11:00:00Z"), RainAlertRules.upcomingRain(f, now)?.time)
    }

    @Test
    fun `no alert if already raining or rain is outside the window`() {
        assertNull(RainAlertRules.upcomingRain(forecast(WeatherCondition.RAIN, listOf(WeatherCondition.RAIN to 90)), now))
        val later = forecast(
            WeatherCondition.CLEAR,
            listOf(
                WeatherCondition.CLEAR to 0, WeatherCondition.CLEAR to 0, WeatherCondition.CLEAR to 0,
                WeatherCondition.CLEAR to 0, WeatherCondition.RAIN to 80,
            ),
        )
        assertNull(RainAlertRules.upcomingRain(later, now))
    }
}
