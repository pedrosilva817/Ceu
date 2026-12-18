package pt.ceu.app.data.prefs

import android.content.Context
import pt.ceu.app.domain.i18n.AppLanguage

/**
 * Interface language preference. Plain SharedPreferences (not DataStore) because it must be read
 * synchronously at startup, before the first screen, widget or notification produces any text.
 */
object LanguageStore {
    private const val FILE_NAME = "ceu_language"
    private const val KEY_LANGUAGE = "language"

    fun read(context: Context): AppLanguage =
        AppLanguage.fromTag(prefs(context).getString(KEY_LANGUAGE, null))

    fun save(context: Context, language: AppLanguage) {
        prefs(context).edit().putString(KEY_LANGUAGE, language.tag).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
}
