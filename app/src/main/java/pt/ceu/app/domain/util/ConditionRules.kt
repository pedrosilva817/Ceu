package pt.ceu.app.domain.util

import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.domain.model.WeatherCondition.CLEAR
import pt.ceu.app.domain.model.WeatherCondition.CLOUDY
import pt.ceu.app.domain.model.WeatherCondition.DRIZZLE
import pt.ceu.app.domain.model.WeatherCondition.FOG
import pt.ceu.app.domain.model.WeatherCondition.HEAVY_RAIN
import pt.ceu.app.domain.model.WeatherCondition.MOSTLY_CLEAR
import pt.ceu.app.domain.model.WeatherCondition.PARTLY_CLOUDY
import pt.ceu.app.domain.model.WeatherCondition.LIGHT_RAIN
import pt.ceu.app.domain.model.WeatherCondition.RAIN
import pt.ceu.app.domain.model.WeatherCondition.SLEET
import pt.ceu.app.domain.model.WeatherCondition.SNOW
import pt.ceu.app.domain.model.WeatherCondition.THUNDERSTORM
import kotlin.math.max

object ConditionRules {

    /**
     * A period's representative condition: thunderstorm if any; otherwise the most severe precipitation
     * if it covers at least 15 % of the hours (and at least 2); otherwise the most frequent condition.
     *
     * @param daytimeOnly use only the hours between sunrise and sunset (when there are any).
     */
    fun dominant(hours: List<HourlyForecast>, daytimeOnly: Boolean = true): WeatherCondition {
        if (hours.isEmpty()) return CLOUDY
        val pool = if (daytimeOnly) hours.filter { it.isDay }.ifEmpty { hours } else hours
        if (pool.any { it.condition == THUNDERSTORM }) return THUNDERSTORM
        val wet = pool.filter { it.condition.isPrecipitation }
        if (wet.isNotEmpty() && wet.size >= max(2.0, pool.size * 0.15)) {
            return wet.maxBy { it.condition.severity }.condition
        }
        return pool.groupingBy { it.condition }.eachCount().maxBy { it.value }.key
    }
}
