package pt.ceu.app.ui.common

import pt.ceu.app.domain.model.WeatherCondition

/** Kind of sky, for the background gradient and animations. */
enum class SkyKind {
    CLEAR_DAY, CLEAR_NIGHT,
    PARTLY_CLOUDY_DAY, PARTLY_CLOUDY_NIGHT,
    CLOUDY_DAY, CLOUDY_NIGHT,
    RAIN, THUNDER, SNOW, FOG,
}

fun skyKindOf(condition: WeatherCondition, isDay: Boolean): SkyKind = when (condition) {
    WeatherCondition.CLEAR, WeatherCondition.MOSTLY_CLEAR ->
        if (isDay) SkyKind.CLEAR_DAY else SkyKind.CLEAR_NIGHT
    WeatherCondition.PARTLY_CLOUDY ->
        if (isDay) SkyKind.PARTLY_CLOUDY_DAY else SkyKind.PARTLY_CLOUDY_NIGHT
    WeatherCondition.CLOUDY ->
        if (isDay) SkyKind.CLOUDY_DAY else SkyKind.CLOUDY_NIGHT
    WeatherCondition.FOG -> SkyKind.FOG
    WeatherCondition.DRIZZLE, WeatherCondition.LIGHT_RAIN, WeatherCondition.RAIN, WeatherCondition.HEAVY_RAIN -> SkyKind.RAIN
    WeatherCondition.SLEET, WeatherCondition.SNOW -> SkyKind.SNOW
    WeatherCondition.THUNDERSTORM -> SkyKind.THUNDER
}

/** Sky + condition (the condition decides the particles: drops, flakes, clouds). */
data class SkyUi(val kind: SkyKind, val condition: WeatherCondition, val isDay: Boolean)
