@file:UseSerializers(InstantSerializer::class, LocalDateSerializer::class, ZoneIdSerializer::class)

package pt.ceu.app.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/**
 * Source-independent forecast model. Normalised units:
 * °C, km/h, mm, hPa, km (visibility), % (humidity, cloud cover, probability).
 * Null fields = the source does not provide that data (the UI hides the matching card).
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
    /** Up to 10 days (whatever the source has), starting at the current hour. */
    val hourly: List<HourlyForecast>,
    /** Up to 10 days, starting today (local date at the location). */
    val daily: List<DailyForecast>,
    /** IPMA's yellow, orange and red warnings in force for the place, the most serious first. */
    val warnings: List<WeatherWarning> = emptyList(),
)

/** Ordered from the least to the most serious. */
@Serializable
enum class WarningLevel { YELLOW, ORANGE, RED }

@Serializable
data class WeatherWarning(
    val level: WarningLevel,
    /** IPMA's name for the weather, in Portuguese: "Precipitação", "Vento", "Agitação Marítima"… */
    val type: String,
    val start: Instant,
    val end: Instant,
    /** IPMA's own description, often empty. */
    val text: String = "",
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
    /** Precipitation accumulated over the interval ending at this hour (mm). */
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
    /** How many hours this row stands for: 1, or 3 where IPMA's forecast is 3-hourly. */
    val stepHours: Int = 1,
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
    /** IPMA only: 1 weak, 2 moderate, 3 strong precipitation (IPMA gives no amounts). */
    val precipitationIntensity: Int? = null,
    /** IPMA only: 1 weak, 2 moderate, 3 strong, 4 very strong wind. */
    val windClass: Int? = null,
)
