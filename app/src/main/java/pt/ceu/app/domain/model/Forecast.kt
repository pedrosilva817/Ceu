@file:UseSerializers(InstantSerializer::class, LocalDateSerializer::class, ZoneIdSerializer::class)

package pt.ceu.app.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/**
 * Modelo único de previsão, independente da fonte. Unidades normalizadas:
 * °C, km/h, mm, hPa, km (visibilidade), % (humidade, nebulosidade, probabilidade).
 * Campos nulos = a fonte não fornece esse dado (a UI omite o cartão correspondente).
 */
@Serializable
data class Forecast(
    val latitude: Double,
    val longitude: Double,
    val source: ForecastSource,
    val modelId: String,
    val timeZone: ZoneId,
    val fetchedAt: Instant,
    val current: CurrentConditions,
    /** Até 10 dias (o que a fonte tiver), a começar na hora atual. */
    val hourly: List<HourlyForecast>,
    /** Até 10 dias, a começar hoje (data local da localização). */
    val daily: List<DailyForecast>,
)

@Serializable
data class CurrentConditions(
    val time: Instant,
    val temperatureC: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val apparentTemperatureC: Double? = null,
    val relativeHumidity: Int? = null,
    val dewPointC: Double? = null,
    val pressureHpa: Double? = null,
    val windSpeedKmh: Double? = null,
    val windGustKmh: Double? = null,
    val windDirectionDeg: Double? = null,
    val visibilityKm: Double? = null,
    val uvIndex: Double? = null,
    val precipitationMm: Double? = null,
    val cloudCoverPct: Int? = null,
)

@Serializable
data class HourlyForecast(
    val time: Instant,
    val temperatureC: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val precipitationProbability: Int? = null,
    /** Precipitação acumulada no intervalo que termina nesta hora (mm). */
    val precipitationMm: Double? = null,
    val apparentTemperatureC: Double? = null,
    val relativeHumidity: Int? = null,
    val dewPointC: Double? = null,
    val pressureHpa: Double? = null,
    val windSpeedKmh: Double? = null,
    val windGustKmh: Double? = null,
    val windDirectionDeg: Double? = null,
    val cloudCoverPct: Int? = null,
    val visibilityKm: Double? = null,
    val uvIndex: Double? = null,
    /** Previsão combinada: diferença entre o modelo mais quente e o mais frio (°C). */
    val temperatureSpreadC: Double? = null,
    /** Previsão combinada: quantos modelos contribuíram. */
    val modelCount: Int? = null,
)

@Serializable
data class DailyForecast(
    val date: LocalDate,
    val minC: Double,
    val maxC: Double,
    val condition: WeatherCondition,
    val precipitationProbability: Int? = null,
    val precipitationSumMm: Double? = null,
    val sunrise: Instant? = null,
    val sunset: Instant? = null,
    val uvIndexMax: Double? = null,
    val windSpeedMaxKmh: Double? = null,
    val windGustMaxKmh: Double? = null,
    /** Previsão combinada: maior diferença entre modelos nas máximas ou mínimas (°C). */
    val temperatureSpreadC: Double? = null,
    /** Previsão combinada: quantos modelos contribuíram. */
    val modelCount: Int? = null,
)
