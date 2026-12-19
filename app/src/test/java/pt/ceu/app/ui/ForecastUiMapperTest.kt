package pt.ceu.app.ui

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ceu.app.domain.model.CurrentConditions
import pt.ceu.app.domain.model.DailyForecast
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.model.SavedLocation
import pt.ceu.app.domain.model.TemperatureUnit
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.ui.common.SkyKind
import pt.ceu.app.ui.common.TimeFormat
import pt.ceu.app.ui.common.UnitFormatter
import pt.ceu.app.ui.main.ForecastUiMapper
import pt.ceu.app.ui.main.HourlyItemUi
import pt.ceu.app.ui.main.PressureTrend

class ForecastUiMapperTest {

    private val zone = ZoneId.of("Europe/Lisbon") // UTC+0 in November
    private val now = Instant.parse("2026-11-20T16:30:00Z")
    private val today = LocalDate.of(2026, 11, 20)

    private val location = SavedLocation(1, "Lisboa", "Lisboa", "Portugal", 38.72, -9.14, zone, false, 0)

    private fun forecast(): Forecast {
        val start = Instant.parse("2026-11-20T16:00:00Z")
        val hourly = (0 until 24).map { i ->
            HourlyForecast(
                time = start.plus(Duration.ofHours(i.toLong())),
                temperatureC = 15.0 - i * 0.2,
                condition = if (i == 4) WeatherCondition.RAIN else WeatherCondition.CLOUDY,
                isDay = i < 2,
                precipitationProbability = when (i) {
                    3 -> 44
                    1 -> 10
                    else -> null
                },
                precipitationMm = if (i == 4) 1.2 else 0.0,
                pressureHpa = 1018.0 + i * 0.5,
            )
        }
        return Forecast(
            latitude = 38.72,
            longitude = -9.14,
            source = ForecastSource.IPMA,
            modelId = "best_match",
            timeZone = zone,
            fetchedAt = Instant.parse("2026-11-20T16:25:00Z"),
            current = CurrentConditions(
                time = start,
                temperatureC = 15.0,
                condition = WeatherCondition.CLOUDY,
                isDay = true,
                apparentTemperatureC = 12.0,
                relativeHumidity = 70,
                dewPointC = 9.6,
                pressureHpa = 1018.0,
                windSpeedKmh = 18.0,
                windGustKmh = 30.0,
                windDirectionDeg = 315.0,
                uvIndex = 1.0,
                visibilityKm = 24.0,
            ),
            hourly = hourly,
            daily = listOf(
                DailyForecast(
                    date = today, minC = 10.0, maxC = 18.0, condition = WeatherCondition.CLOUDY,
                    precipitationProbability = 60, precipitationSumMm = 1.2,
                    sunrise = Instant.parse("2026-11-20T07:35:00Z"), sunset = Instant.parse("2026-11-20T17:18:00Z"),
                ),
                DailyForecast(
                    date = today.plusDays(1), minC = 8.0, maxC = 20.0, condition = WeatherCondition.CLEAR,
                    precipitationProbability = 10,
                    sunrise = Instant.parse("2026-11-21T07:36:00Z"), sunset = Instant.parse("2026-11-21T17:17:00Z"),
                ),
            ),
        )
    }

    private fun map(fmt: UnitFormatter = UnitFormatter()) = ForecastUiMapper(fmt, now).map(location, forecast(), "Open-Meteo · Melhor modelo")

    @Test
    fun `header and relative texts`() {
        val ui = map()
        assertEquals("15°", ui.header.temperature)
        assertEquals("Nublado", ui.header.condition)
        assertEquals("Máx.: 18° Mín.: 10°", ui.header.highLow)
        assertEquals("Previsão: IPMA", ui.header.sourceNote)
        assertEquals("15° | Nublado", ui.header.compactLine)
        assertEquals("Atualizado há 5 min", ui.updatedLabel)
        assertEquals(SkyKind.CLOUDY_DAY, ui.sky.kind)
    }

    @Test
    fun `hourly forecast with Now and sun markers`() {
        val items = map().hourly
        assertEquals(24 + 2, items.size) // sunset today + sunrise tomorrow; today's sunrise has passed

        val first = items[0] as HourlyItemUi.Hour
        assertEquals("Agora", first.label)

        assertEquals("17:00", (items[1] as HourlyItemUi.Hour).label)
        val sunset = items[2] as HourlyItemUi.SunEvent
        assertEquals("17:18", sunset.time)
        assertEquals(false, sunset.isSunrise)

        val sunrise = items.filterIsInstance<HourlyItemUi.SunEvent>().last()
        assertTrue(sunrise.isSunrise)
        assertEquals("07:36", sunrise.time)
        // Sunrise appears right after hour 07
        val idx = items.indexOf(sunrise)
        assertEquals("07:00", (items[idx - 1] as HourlyItemUi.Hour).label)
    }

    @Test
    fun `hourly shows the chance of rain and the wind`() {
        val hours = map().hourly.filterIsInstance<HourlyItemUi.Hour>()
        assertEquals("10%", hours[1].precipitationChance)
        assertEquals("44%", hours[3].precipitationChance)
    }

    @Test
    fun `rain chart`() {
        val ui = map()
        val chart = ui.rainChart!!
        assertEquals("Agora", chart.labels.first().second)
        assertTrue(chart.values.all { it in 0f..1f })
        assertNull(ui.airQuality)
    }

    @Test
    fun `10-day forecast bars`() {
        val rows = map().daily
        assertEquals("hoje", rows[0].dayLabel)
        assertFalse(rows[1].dayLabel.contains("-feira"))
        // Week: 8..20 °C
        assertEquals(2f / 12f, rows[0].rangeStart, 0.001f)
        assertEquals(10f / 12f, rows[0].rangeEnd, 0.001f)
        assertEquals(7f / 12f, rows[0].currentMarker!!, 0.001f)
        assertNull(rows[1].currentMarker)
        assertEquals(0f, rows[1].rangeStart, 0.001f)
        assertEquals(1f, rows[1].rangeEnd, 0.001f)
        assertEquals("60%", rows[0].precipitationChance)
        assertNull(rows[1].precipitationChance)
    }

    @Test
    fun `summary and detail cards`() {
        val ui = map()
        assertEquals("Possibilidade de chuva por volta das 20:00.", ui.hourlySummary)

        val d = ui.details
        assertEquals("PÔR DO SOL", d.sun!!.title)
        assertEquals("17:18", d.sun!!.nextTime)
        assertEquals("Nascer do sol: 07:36", d.sun!!.secondary)

        assertEquals("18", d.wind!!.speed)
        assertEquals("km/h", d.wind!!.unit)
        assertEquals("NO", d.wind!!.compass)

        assertEquals("12°", d.feelsLike!!.value)
        assertEquals("O vento faz parecer mais frio.", d.feelsLike!!.detail)

        assertEquals("70%", d.humidity!!.value)
        assertEquals("1,2 mm", d.precipitation!!.amount)
        assertEquals("Hoje", d.precipitation!!.period)
        assertEquals("Baixo", d.uv!!.level)
        assertEquals("Visibilidade perfeita.", d.visibility!!.detail)
        assertEquals(PressureTrend.RISING, d.pressure!!.trend)
    }

    @Test
    fun `without amounts (IPMA) the precipitation tile shows the day's chance`() {
        val f = forecast().let { f ->
            f.copy(
                hourly = f.hourly.map { it.copy(precipitationMm = null) },
                daily = f.daily.map { it.copy(precipitationSumMm = null) },
            )
        }
        val p = ForecastUiMapper(UnitFormatter(), now).map(location, f, "IPMA").details.precipitation!!
        assertEquals("60%", p.amount)
        assertEquals("Hoje", p.period)
    }

    @Test
    fun `imperial temperature units`() {
        val ui = map(UnitFormatter(TemperatureUnit.FAHRENHEIT))
        assertEquals("59°", ui.header.temperature) // 15 °C
    }

    @Test
    fun `an old cached forecast starts at the current hour`() {
        val later = Instant.parse("2026-11-20T20:21:00Z") // fetched at 16:25, opened 4 h later
        val ui = ForecastUiMapper(UnitFormatter(), later)
            .map(location, forecast(), "Open-Meteo")

        val firstHour = ui.hourly.filterIsInstance<HourlyItemUi.Hour>().first()
        assertEquals(pt.ceu.app.domain.i18n.tr("Agora", "Now"), firstHour.label)
        // "Now" shows the 20:00 hour (15.0 - 4·0.2 = 14.2 → 14°, raining), not the 16:00 data.
        assertEquals("14°", ui.header.temperature)
        assertEquals(WeatherCondition.RAIN.label, ui.header.condition)
    }
}
