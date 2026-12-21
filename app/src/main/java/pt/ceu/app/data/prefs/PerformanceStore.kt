package pt.ceu.app.data.prefs

import android.app.ActivityManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * "Lite mode", shown in Settings as animations off: still weather icons and no colour fades.
 * Plain SharedPreferences, read synchronously at startup like the language.
 * Default: on (no animations) on phones with less than 3 GB of memory, off elsewhere; once set,
 * the choice is kept, including the one made by the old lite APK.
 */
object PerformanceStore {
    private const val FILE_NAME = "ceu_performance"
    private const val KEY_LITE = "lite_mode"

    /** Current value, observable from Compose. */
    var liteMode by mutableStateOf(false)
        private set

    fun init(context: Context) {
        val prefs = prefs(context)
        if (!prefs.contains(KEY_LITE)) {
            prefs.edit().putBoolean(KEY_LITE, isWeakDevice(context)).apply()
        }
        liteMode = prefs.getBoolean(KEY_LITE, false)
    }

    fun setLiteMode(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_LITE, enabled).apply()
        liteMode = enabled
    }

    private fun isWeakDevice(context: Context): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo().also(am::getMemoryInfo)
        return am.isLowRamDevice || info.totalMem < 3L * 1024 * 1024 * 1024
    }

    private fun prefs(context: Context) = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
}
