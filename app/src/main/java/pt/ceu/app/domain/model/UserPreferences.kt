package pt.ceu.app.domain.model

enum class TemperatureUnit { CELSIUS, FAHRENHEIT }

enum class WindSpeedUnit { KMH, MS, KNOTS }

enum class ThemePreference { SYSTEM, LIGHT, DARK }

data class UserPreferences(
    val defaultSource: ForecastSource = ForecastSource.OPEN_METEO,
    /** Nulo = modelo por defeito da fonte. */
    val defaultModelId: String? = null,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val windSpeedUnit: WindSpeedUnit = WindSpeedUnit.KMH,
    val theme: ThemePreference = ThemePreference.DARK,
    val rainAlertsEnabled: Boolean = false,
)
