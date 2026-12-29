package pt.ceu.app.ui.main

import pt.ceu.app.domain.model.WarningLevel
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.ui.common.SkyUi

/** Everything one main screen page shows, already formatted, in plain words. */
data class ForecastUi(
    val header: HeaderUi,
    val sky: SkyUi,
    /** IPMA's warnings in force, one group per colour, the most serious first. */
    val warnings: List<WarningGroupUi>,
    val today: TodayUi,
    /** The next 48 hours, from the current one, for the strip that scrolls sideways. */
    val hours: List<HourUi>,
    /** Today first, then the next days. */
    val days: List<DayUi>,
    /** "Previsão do IPMA" */
    val sourceLabel: String,
    /** "Atualizado há 5 min" */
    val updatedLabel: String,
    /** Local time at the location, "14:32". */
    val localTime: String,
)

data class HeaderUi(
    /** "18°" */
    val temperature: String,
    val condition: WeatherCondition,
    val isDay: Boolean,
    /** "Nublado" */
    val conditionLabel: String,
    /** "Máxima 21° · Mínima 12°" */
    val highLow: String,
    /** "Vento 20 km/h de noroeste" */
    val wind: String?,
    /** "Domingo, 21 de dezembro" */
    val dateLabel: String,
)

data class WarningGroupUi(
    val level: WarningLevel,
    /** "Aviso amarelo de chuva", "Aviso amarelo de chuva e vento" or "3 avisos amarelos" */
    val title: String,
    val warnings: List<WarningUi>,
)

data class WarningUi(
    val level: WarningLevel,
    /** "chuva" */
    val what: String,
    /** "Aviso amarelo de chuva" */
    val title: String,
    /** "Até amanhã às 06:00" or "De terça às 09:00 até às 21:00" */
    val period: String,
    /** IPMA's own words, when it gives any. */
    val text: String?,
)

/** The rest of today (and the night), in a sentence and in parts of the day. */
data class TodayUi(
    /** "Vai chover. Leve guarda-chuva." */
    val summary: String,
    /** The next three parts of the day: "Manhã", "Tarde", "Noite", "Amanhã de manhã"… */
    val periods: List<PeriodUi>,
)

data class PeriodUi(
    /** "Tarde" */
    val label: String,
    val condition: WeatherCondition,
    val isDay: Boolean,
    /** "15°" */
    val temperature: String,
    /** "Chuva 80%", or null when rain is unlikely. */
    val rain: String?,
    val contentDescription: String,
)

data class DayUi(
    /** "Hoje", "Amanhã", "Terça-feira" */
    val name: String,
    /** For the narrow day strip: "Hoje", "Amanhã", "Terça" */
    val shortName: String,
    /** "22 dez." */
    val shortDate: String,
    /** "22 de dezembro" */
    val date: String,
    val condition: WeatherCondition,
    /** "Chuva fraca" */
    val conditionLabel: String,
    /** "16°" */
    val max: String,
    val min: String,
    /** "Chuva 90%", or null when rain is unlikely. */
    val rain: String?,
    /** "Vento até 35 km/h", or IPMA's class ("Vento moderado") when there are no hourly speeds. */
    val wind: String?,
    /** Strong or very strong wind: the wind line stands out. */
    val windStrong: Boolean,
    /** Only when it matters: "Sol forte". */
    val notes: List<String>,
    val isToday: Boolean,
    val contentDescription: String,
    /** What opens when the day is tapped. */
    val detail: DayDetailUi,
)

/** Sheet with the hour-by-hour forecast of one day. */
data class DayDetailUi(
    /** "Terça-feira, 22 de dezembro" */
    val title: String,
    /** "Chuva fraca · Máxima 17° · Mínima 12°" */
    val summary: String,
    /** "Nascer do sol 07:57 · Pôr do sol 17:08" */
    val sun: String?,
    /** Hours of that day (empty if IPMA has no hourly forecast that far ahead). */
    val hours: List<HourUi>,
)

data class HourUi(
    /** "14:00", or "Agora" for the current hour in the strip. */
    val time: String,
    /** "Amanhã" on the first hour of a new day in the strip, otherwise null. */
    val dayLabel: String? = null,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val temperature: String,
    /** "Chuva 60%", or null when rain is unlikely. */
    val rain: String?,
    /** "Vento 25 km/h de norte" */
    val wind: String?,
    /** "25", for the hour strip. */
    val windSpeed: String? = null,
    /** Where the wind comes from, in degrees (0 = north), for the arrow. */
    val windFromDeg: Float? = null,
    val contentDescription: String,
)
