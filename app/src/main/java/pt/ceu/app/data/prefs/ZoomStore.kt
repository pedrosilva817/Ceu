package pt.ceu.app.data.prefs

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * Size of everything in the app, in percent, chosen in Settings (on top of the phone's own text size).
 * Smaller also means more hours and days fit across the screen; bigger means fewer.
 * Plain SharedPreferences, read synchronously at startup so the first frame already has the right size.
 */
object ZoomStore {
    const val MIN = 60
    const val MAX = 140
    const val DEFAULT = 100
    private const val STEP = 10
    private const val FILE_NAME = "ceu_zoom"
    private const val KEY_PERCENT = "percent"

    /** Current value, observable from Compose. */
    var percent by mutableIntStateOf(DEFAULT)
        private set

    fun init(context: Context) {
        percent = prefs(context).getInt(KEY_PERCENT, DEFAULT).coerceIn(MIN, MAX)
    }

    fun increase(context: Context) = set(context, percent + STEP)

    fun decrease(context: Context) = set(context, percent - STEP)

    fun reset(context: Context) = set(context, DEFAULT)

    private fun set(context: Context, value: Int) {
        percent = value.coerceIn(MIN, MAX)
        prefs(context).edit().putInt(KEY_PERCENT, percent).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
}
