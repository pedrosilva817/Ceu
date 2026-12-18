package pt.ceu.app.domain.util

import pt.ceu.app.domain.model.CurrentConditions
import pt.ceu.app.domain.model.HourlyForecast

/** An hour of the forecast as the "now" conditions. */
fun HourlyForecast.toCurrent() = CurrentConditions(
    time = time,
    temperatureC = temperatureC,
    condition = condition,
    isDay = isDay,
    apparentTemperatureC = apparentTemperatureC,
    relativeHumidity = relativeHumidity,
    dewPointC = dewPointC,
    pressureHpa = pressureHpa,
    windSpeedKmh = windSpeedKmh,
    windGustKmh = windGustKmh,
    windDirectionDeg = windDirectionDeg,
    visibilityKm = visibilityKm,
    uvIndex = uvIndex,
    precipitationMm = precipitationMm,
    cloudCoverPct = cloudCoverPct,
)
