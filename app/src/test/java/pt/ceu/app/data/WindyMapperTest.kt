package pt.ceu.app.data

import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import pt.ceu.app.TestResources
import pt.ceu.app.data.remote.windy.WindyMapper
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.WeatherCondition

class WindyMapperTest {

    private val mapper = WindyMapper()
    private val lisbon = ZoneId.of("Europe/Lisbon")
    private val now = Instant.parse("2026-11-20T10:20:00Z")

    private fun forecast() = mapper.map(
        json = TestResources.json.decodeFromString(JsonObject.serializer(), TestResources.read("windy_gfs.json")),
        latitude = 38.72,
        longitude = -9.14,
        modelId = "gfs",
        zone = lisbon,
        now = now,
    )

    @Test
    fun `converte unidades e vento`() {
        val f = forecast()
        assertEquals(ForecastSource.WINDY, f.source)
        assertEquals(3, f.hourly.size)

        val first = f.hourly[0]
        assertEquals(15.0, first.temperatureC, 0.001) // 288,15 K
        assertEquals(10.0, first.dewPointC!!, 0.001) // 283,15 K
        assertEquals(1013.25, first.pressureHpa!!, 0.001) // 101325 Pa
        assertEquals(18.0, first.windSpeedKmh!!, 0.001) // 5 m/s
        assertEquals(0.0, first.windDirectionDeg!!, 0.001) // v = -5 → vento de norte
        assertEquals(36.0, first.windGustKmh!!, 0.001) // 10 m/s

        val second = f.hourly[1]
        assertEquals(90.0, second.windDirectionDeg!!, 0.001) // u = -5 → vento de este
    }

    @Test
    fun `acumula precipitação por intervalo de 3 h`() {
        val f = forecast()
        assertEquals(3.0, f.hourly[0].precipitationMm!!, 0.001) // 0,003 m
        assertEquals(0.0, f.hourly[1].precipitationMm!!, 0.001)
        assertEquals(9.0, f.hourly[2].precipitationMm!!, 0.001)
        assertEquals(12.0, f.daily.single().precipitationSumMm!!, 0.001)
    }

    @Test
    fun `deriva condições a partir dos parâmetros`() {
        val f = forecast()
        assertEquals(WeatherCondition.RAIN, f.hourly[0].condition) // 1 mm/h, ptype chuva
        assertEquals(WeatherCondition.CLEAR, f.hourly[1].condition) // sem nuvens nem chuva
        assertEquals(WeatherCondition.THUNDERSTORM, f.hourly[2].condition) // CAPE 1500 + convectiva
        assertEquals(WeatherCondition.THUNDERSTORM, f.daily.single().condition)
    }

    @Test
    fun `atual é o ponto mais próximo e diária tem sol calculado`() {
        val f = forecast()
        assertEquals(Instant.parse("2026-11-20T10:00:00Z"), f.current.time)
        assertEquals(15.0, f.current.temperatureC, 0.001)
        assertNull(f.current.uvIndex) // a Windy não fornece UV
        assertNull(f.current.visibilityKm)

        val day = f.daily.single()
        assertEquals(15.0, day.minC, 0.001)
        assertEquals(18.0, day.maxC, 0.001)
        assertNotNull(day.sunrise)
        assertNotNull(day.sunset)
    }
}
