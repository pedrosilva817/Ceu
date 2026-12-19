package pt.ceu.app.domain.model

enum class TemperatureUnit { CELSIUS, FAHRENHEIT }

enum class WindSpeedUnit { KMH, MS, MPH, KNOTS, BEAUFORT }

enum class PrecipitationUnit { MM, INCH }

enum class DistanceUnit { KM, MILE }

/** Which air-quality index to show: the European (EEA) or the US (EPA) one. */
enum class AqiScale { EU, US }

/** What the hourly and daily forecasts show under the temperature. */
enum class PrecipitationDisplay { CHANCE, AMOUNT }

enum class ThemePreference { SYSTEM, LIGHT, DARK }

data class UserPreferences(
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val windSpeedUnit: WindSpeedUnit = WindSpeedUnit.KMH,
    val precipitationUnit: PrecipitationUnit = PrecipitationUnit.MM,
    val distanceUnit: DistanceUnit = DistanceUnit.KM,
    val use24h: Boolean = true,
    val aqiScale: AqiScale = AqiScale.EU,
    val precipitationDisplay: PrecipitationDisplay = PrecipitationDisplay.CHANCE,
    val theme: ThemePreference = ThemePreference.DARK,
    val rainAlertsEnabled: Boolean = false,
)
