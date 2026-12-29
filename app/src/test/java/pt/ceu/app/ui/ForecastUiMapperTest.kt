package pt.ceu.app.ui

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pt.ceu.app.domain.model.CurrentConditions
import pt.ceu.app.domain.model.DailyForecast
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.model.SavedLocation
import pt.ceu.app.domain.model.WarningLevel
import pt.ceu.app.domain.model.WeatherWarning
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.ui.common.UnitFormatter
import pt.ceu.app.ui.main.ForecastUiMapper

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

    private fun map(at: Instant = now, f: Forecast = forecast()) = ForecastUiMapper(UnitFormatter(), at).map(location, f, "Previsão do IPMA")

    @Test
    fun `header in plain words`() {
        val h = map().header
        assertEquals("15°", h.temperature)
        assertEquals("Nublado", h.conditionLabel)
        assertEquals("Máx. 18° · Mín. 10°", h.highLow)
        assertEquals("Sexta-feira, 20 de novembro", h.dateLabel)
    }

    @Test
    fun `today says when the rain comes and what to do`() {
        assertEquals("Chuva a partir das 20:00. Leve guarda-chuva.", map().today.summary)
    }

    @Test
    fun `today in parts of the day`() {
        val p = map().today.periods
        assertEquals(listOf("Esta tarde", "Esta noite", "Amanhã de manhã"), p.map { it.label })
        assertEquals(listOf("15°", "12°", "12°"), p.map { it.temperature }) // warmest, coldest, average
        assertEquals(listOf(null, "Chuva 40%", null), p.map { it.rain }) // 10% is not worth mentioning; 44% → 40%
        assertEquals(WeatherCondition.CLOUDY, p[1].condition) // one hour of rain does not make a rainy night
    }

    @Test
    fun `next days and their hours`() {
        val days = map().days
        assertEquals(listOf("Hoje", "Amanhã"), days.map { it.name })
        assertEquals("20 de novembro", days[0].date)
        assertEquals("Chuva 60%", days[0].rain)
        assertNull(days[1].rain)
        val detail = days[0].detail
        assertEquals(8, detail.hours.size) // 16:00 to 23:00
        assertEquals("16:00", detail.hours.first().time)
        assertEquals("Nascer do sol 07:35 · Pôr do sol 17:18", detail.sun)
    }

    @Test
    fun `hour strip starts now and names each new day`() {
        val hours = map().hours
        assertEquals(24, hours.size) // all the sample has, less than 48 h
        assertEquals("Agora", hours[0].time)
        assertEquals("17:00", hours[1].time)
        assertNull(hours[1].dayLabel)
        assertEquals("00:00", hours[8].time)
        assertEquals("Amanhã", hours[8].dayLabel)
        assertEquals("Chuva 40%", hours[3].rain)
        assertEquals("Segunda", ForecastUiMapper(UnitFormatter(), now).day(forecast(), forecast().daily[0].copy(date = LocalDate.of(2026, 11, 23)), today).shortName)
    }

    @Test
    fun `warnings say what, how serious and until when`() {
        val f = forecast().copy(
            warnings = listOf(
                WeatherWarning(WarningLevel.ORANGE, "Vento", Instant.parse("2026-11-20T12:00:00Z"), Instant.parse("2026-11-21T06:00:00Z")),
                WeatherWarning(WarningLevel.YELLOW, "Precipitação", Instant.parse("2026-11-20T18:00:00Z"), Instant.parse("2026-11-21T06:00:00Z"), "Chuva por vezes forte."),
                WeatherWarning(WarningLevel.YELLOW, "Nevoeiro", Instant.parse("2026-11-20T03:00:00Z"), Instant.parse("2026-11-20T09:00:00Z")),
            ),
        )
        val w = map(f = f).warnings
        assertEquals(2, w.size) // the fog warning is over
        assertEquals("Aviso laranja de vento", w[0].title)
        assertEquals("Até amanhã às 06:00", w[0].warnings.single().period)
        assertEquals("Aviso amarelo de chuva", w[1].title)
        assertEquals("De hoje às 18:00 até amanhã às 06:00", w[1].warnings.single().period)
        assertEquals("Chuva por vezes forte.", w[1].warnings.single().text)
    }

    @Test
    fun `warnings of the same colour share one label, most serious colour first`() {
        fun w(level: WarningLevel, type: String, fromHour: Long = 0) = WeatherWarning(
            level, type, now.plus(Duration.ofHours(fromHour)), now.plus(Duration.ofHours(fromHour + 6)),
        )
        fun titles(vararg warnings: WeatherWarning) = map(f = forecast().copy(warnings = warnings.toList())).warnings.map { it.title }

        val yellow = WarningLevel.YELLOW
        assertEquals(
            listOf("Aviso vermelho de vento", "Aviso amarelo de chuva e vento"),
            titles(w(yellow, "Precipitação"), w(WarningLevel.RED, "Vento"), w(yellow, "Vento")),
        )
        // The same warning in two periods is still one kind; both periods are in the details.
        val twice = map(f = forecast().copy(warnings = listOf(w(yellow, "Vento"), w(yellow, "Vento", 12)))).warnings.single()
        assertEquals("Aviso amarelo de vento", twice.title)
        assertEquals(2, twice.warnings.size)
        assertEquals(listOf("3 avisos amarelos"), titles(w(yellow, "Vento"), w(yellow, "Neve"), w(yellow, "Trovoada")))
    }

    @Test
    fun `an old cached forecast starts at the current hour`() {
        val ui = map(at = Instant.parse("2026-11-20T20:21:00Z")) // fetched at 16:25, opened 4 h later
        // "Now" shows the 20:00 hour (15.0 - 4·0.2 = 14.2 → 14°, raining), not the 16:00 data.
        assertEquals("14°", ui.header.temperature)
        assertEquals(WeatherCondition.RAIN.label, ui.header.conditionLabel)
        assertEquals("Chuva até por volta das 21:00. Leve guarda-chuva.", ui.today.summary)
    }
}
