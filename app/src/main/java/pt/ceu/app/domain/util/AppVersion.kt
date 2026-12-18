package pt.ceu.app.domain.util

/** Semantic versions such as "0.2.0" or a release tag such as "v0.2.0". */
object AppVersion {

    /** [major, minor, patch]; missing or non-numeric parts count as 0 ("v1.2" → [1, 2, 0], "1.2.0-beta" → [1, 2, 0]). */
    fun parse(version: String): List<Int> =
        version.trim().removePrefix("v").removePrefix("V")
            .split('.', '-', '+')
            .take(3)
            .map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
            .let { it + List(3 - it.size) { 0 } }

    /** True when [candidate] is a later version than [current]. */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = parse(candidate)
        val b = parse(current)
        for (i in 0 until 3) {
            if (a[i] != b[i]) return a[i] > b[i]
        }
        return false
    }

    /** Android versionCode derived from the version name, so it always grows: 1.2.3 → 10203. */
    fun code(version: String): Int = parse(version).let { (major, minor, patch) -> major * 10_000 + minor * 100 + patch }
}
