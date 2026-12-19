package pt.ceu.app.domain.util

import java.time.Duration
import java.time.Instant
import kotlin.math.PI
import kotlin.math.cos
import pt.ceu.app.domain.i18n.tr

/**
 * Moon phase from the mean synodic month (accurate to within about a day, enough for an icon
 * and the dates of the next full and new moon).
 */
object MoonPhase {

    /** Mean length of a lunar cycle, in days. */
    const val SYNODIC_DAYS = 29.530588853

    /** A known new moon: 6 January 2000, 18:14 UTC. */
    private val REFERENCE: Instant = Instant.parse("2000-01-06T18:14:00Z")

    /** Position in the cycle, 0 = new moon, 0.5 = full moon. */
    fun cycle(at: Instant): Double {
        val days = Duration.between(REFERENCE, at).seconds / 86_400.0
        return ((days / SYNODIC_DAYS) % 1.0 + 1.0) % 1.0
    }

    /** Lit fraction of the disc, 0..1. */
    fun illumination(cycle: Double): Double = (1 - cos(2 * PI * cycle)) / 2

    /** Next time the cycle reaches [target] (0 = new moon, 0.5 = full moon). */
    fun next(target: Double, from: Instant): Instant {
        var delta = target - cycle(from)
        if (delta <= 0.0) delta += 1.0
        return from.plusSeconds((delta * SYNODIC_DAYS * 86_400).toLong())
    }

    fun name(cycle: Double): String = when {
        cycle < 0.0339 || cycle >= 0.9661 -> tr("Lua nova", "New moon")
        cycle < 0.2161 -> tr("Crescente", "Waxing crescent")
        cycle < 0.2839 -> tr("Quarto crescente", "First quarter")
        cycle < 0.4661 -> tr("Crescente gibosa", "Waxing gibbous")
        cycle < 0.5339 -> tr("Lua cheia", "Full moon")
        cycle < 0.7161 -> tr("Minguante gibosa", "Waning gibbous")
        cycle < 0.7839 -> tr("Quarto minguante", "Last quarter")
        else -> tr("Minguante", "Waning crescent")
    }
}
