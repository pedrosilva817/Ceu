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
    /** Air quality and pollen (Open-Meteo / Copernicus CAMS); null when unavailable. */
    val airQuality: AirQuality? = null,
)

@Serializable
data class AirQuality(
    val time: Instant,
    /** European Air Quality Index (EEA): 0–20 good … above 100 extremely poor. */
    val europeanAqi: Int,
    /** US EPA index (0–500), when available. */
    val usAqi: Int? = null,
    val pm25: Double? = null,
    val pm10: Double? = null,
    /** Next hours' index, for the bar chart. */
    val hourly: List<AqiHour> = emptyList(),
    /** Highest pollen over the next 24 h (grains/m³); null outside Europe or with no data. */
    val pollen: Pollen? = null,
)

@Serializable
data class AqiHour(val time: Instant, val aqi: Int, val usAqi: Int? = null)

@Serializable
data class Pollen(
    /** Alder, birch and olive. */
    val trees: Double,
    val grasses: Double,
    /** Mugwort and ragweed. */
    val weeds: Double,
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
