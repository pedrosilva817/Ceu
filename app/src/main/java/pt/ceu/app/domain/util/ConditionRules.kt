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
import pt.ceu.app.domain.model.WeatherCondition.RAIN
import pt.ceu.app.domain.model.WeatherCondition.SLEET
import pt.ceu.app.domain.model.WeatherCondition.SNOW
import pt.ceu.app.domain.model.WeatherCondition.THUNDERSTORM
import kotlin.math.max

object ConditionRules {

    /** Códigos WMO 4677 simplificados, usados pela Open-Meteo. */
    fun fromWmo(code: Int): WeatherCondition = when (code) {
        0 -> CLEAR
        1 -> MOSTLY_CLEAR
        2 -> PARTLY_CLOUDY
        3 -> CLOUDY
        45, 48 -> FOG
        51, 53, 55 -> DRIZZLE
        56, 57, 66, 67 -> SLEET
        61, 63, 80, 81 -> RAIN
        65, 82 -> HEAVY_RAIN
        71, 73, 75, 77, 85, 86 -> SNOW
        95, 96, 99 -> THUNDERSTORM
        else -> CLOUDY
    }

    /**
     * Deriva a condição a partir de parâmetros brutos, para fontes sem código de condição (Windy).
     *
     * @param precipitationType tipo de precipitação da Windy: 0 nenhuma, 1 chuva, 3 chuva gelada,
     * 5 neve, 6 neve húmida, 7 mistura chuva/neve, 8 granizo miúdo.
     */
    fun derive(
        cloudCoverPct: Double?,
        precipitationMmPerHour: Double,
        temperatureC: Double,
        precipitationType: Int? = null,
        relativeHumidity: Double? = null,
        capeJkg: Double? = null,
        convectiveMmPerHour: Double? = null,
    ): WeatherCondition {
        val precipitating = precipitationMmPerHour >= 0.1
        if (precipitating) {
            val convective = (convectiveMmPerHour ?: 0.0) >= 0.5
            if (capeJkg != null && capeJkg >= 500.0 && convective) return THUNDERSTORM
            return when {
                precipitationType == 5 || precipitationType == 6 -> SNOW
                precipitationType == 3 || precipitationType == 7 || precipitationType == 8 -> SLEET
                precipitationType == null && temperatureC <= 0.5 -> SNOW
                precipitationMmPerHour < 0.5 -> DRIZZLE
                precipitationMmPerHour < 4.0 -> RAIN
                else -> HEAVY_RAIN
            }
        }
        if (relativeHumidity != null && relativeHumidity >= 98.0) return FOG
        val cover = cloudCoverPct ?: return CLEAR
        return when {
            cover < 10.0 -> CLEAR
            cover < 30.0 -> MOSTLY_CLEAR
            cover < 70.0 -> PARTLY_CLOUDY
            else -> CLOUDY
        }
    }

    /**
     * Condição representativa de um dia: trovoada se houver; senão a precipitação mais severa
     * se ocupar pelo menos 15 % das horas de dia; senão a condição mais frequente durante o dia.
     */
    fun dominant(hours: List<HourlyForecast>): WeatherCondition {
        if (hours.isEmpty()) return CLOUDY
        val pool = hours.filter { it.isDay }.ifEmpty { hours }
        if (pool.any { it.condition == THUNDERSTORM }) return THUNDERSTORM
        val wet = pool.filter { it.condition.isPrecipitation }
        if (wet.isNotEmpty() && wet.size >= max(1.0, pool.size * 0.15)) {
            return wet.maxBy { it.condition.severity }.condition
        }
        return pool.groupingBy { it.condition }.eachCount().maxBy { it.value }.key
    }
}
