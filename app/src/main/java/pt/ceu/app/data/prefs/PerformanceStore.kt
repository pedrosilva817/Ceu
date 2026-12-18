package pt.ceu.app.data.prefs

import android.app.ActivityManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import pt.ceu.app.BuildConfig

/**
 * "Lite mode" for slow phones: a static sky (no rain, cloud or star animation) and no colour fades.
 * Plain SharedPreferences, read synchronously at startup like the language.
 * Default: on in the lite APK and on low-memory phones, off elsewhere; once set, the choice is kept
 * (so updating the lite APK to the normal one keeps the light look).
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
            prefs.edit().putBoolean(KEY_LITE, BuildConfig.LITE || isWeakDevice(context)).apply()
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
