package pt.ceu.app.data.prefs

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The weather icon drawings to use. All are Céu's own. */
enum class IconSet { LINE_COLOUR, LINE_WHITE, FILLED }

/** Sections of the main screen that can be hidden and reordered (the header is always first). */
enum class HomeSection { HOURLY, DAILY, RAIN_CHART, DETAILS, SUN_MOON, AIR_QUALITY, POLLEN }

/**
 * Look and behaviour choices read synchronously (at startup, by the widget and by the background sync),
 * so plain SharedPreferences like [LanguageStore]; observable from Compose.
 */
object DisplayStore {
    private const val FILE_NAME = "ceu_display"
    private const val KEY_ICONS = "icon_set"
    private const val KEY_SECTIONS = "sections"
    private const val KEY_HIDDEN = "hidden_sections"
    private const val KEY_SKY_SHOWN = "sky_shown"
    private const val KEY_SKY_ANIMATED = "sky_animated"
    private const val KEY_REFRESH = "refresh_minutes"
    private const val KEY_MODEL = "forecast_model"

    /** Choices offered for the background refresh (WorkManager's minimum is 15 minutes). */
    val RefreshChoices = listOf(30, 60, 120, 180)

    var iconSet by mutableStateOf(IconSet.LINE_COLOUR)
        private set
    var sections by mutableStateOf(HomeSection.entries.toList())
        private set
    var hiddenSections by mutableStateOf(emptySet<HomeSection>())
        private set
    var skyShown by mutableStateOf(true)
        private set
    var skyAnimated by mutableStateOf(true)
        private set
    var refreshMinutes by mutableStateOf(120)
        private set

    private val model = MutableStateFlow<String?>(null)
    /** The chosen forecast model id; null = IPMA (the default). */
    val forecastModel: StateFlow<String?> = model.asStateFlow()

    fun init(context: Context) {
        val p = prefs(context)
        iconSet = p.getString(KEY_ICONS, null).toEnum(IconSet.LINE_COLOUR)
        val saved = p.getString(KEY_SECTIONS, null)?.split(',')?.mapNotNull { n -> HomeSection.entries.firstOrNull { it.name == n } }.orEmpty()
        // Sections added in later versions go at the end.
        sections = (saved + HomeSection.entries).distinct()
        hiddenSections = p.getString(KEY_HIDDEN, null)?.split(',')?.mapNotNull { n -> HomeSection.entries.firstOrNull { it.name == n } }.orEmpty().toSet()
        skyShown = p.getBoolean(KEY_SKY_SHOWN, true)
        skyAnimated = p.getBoolean(KEY_SKY_ANIMATED, true)
        refreshMinutes = p.getInt(KEY_REFRESH, 120)
        model.value = p.getString(KEY_MODEL, null)
    }

    fun setIconSet(context: Context, set: IconSet) {
        iconSet = set
        prefs(context).edit().putString(KEY_ICONS, set.name).apply()
    }

    fun setSections(context: Context, order: List<HomeSection>, hidden: Set<HomeSection>) {
        sections = order
        hiddenSections = hidden
        prefs(context).edit()
            .putString(KEY_SECTIONS, order.joinToString(",") { it.name })
            .putString(KEY_HIDDEN, hidden.joinToString(",") { it.name })
            .apply()
    }

    fun setSky(context: Context, shown: Boolean, animated: Boolean) {
        skyShown = shown
        skyAnimated = animated
        prefs(context).edit().putBoolean(KEY_SKY_SHOWN, shown).putBoolean(KEY_SKY_ANIMATED, animated).apply()
    }

    fun setRefreshMinutes(context: Context, minutes: Int) {
        refreshMinutes = minutes
        prefs(context).edit().putInt(KEY_REFRESH, minutes).apply()
    }

    fun setForecastModel(context: Context, id: String?) {
        model.value = id
        prefs(context).edit().putString(KEY_MODEL, id).apply()
    }

    /** Back to the defaults (used when the user resets the screen layout). */
    fun resetSections(context: Context) = setSections(context, HomeSection.entries.toList(), emptySet())

    private fun prefs(context: Context) = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
        this?.let { n -> enumValues<T>().firstOrNull { it.name == n } } ?: default
}
