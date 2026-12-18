package pt.ceu.app.domain.i18n

import java.util.Locale

/** Languages the app's interface is available in. Portuguese (Portugal) is the default. */
enum class AppLanguage(val tag: String, val nativeName: String) {
    PORTUGUESE("pt-PT", "Português"),
    ENGLISH("en", "English");

    val locale: Locale get() = Locale.forLanguageTag(tag)

    companion object {
        val DEFAULT = PORTUGUESE
        fun fromTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag == tag } ?: DEFAULT
    }
}

/**
 * Current interface language. Set once at startup (from the saved preference) and when the user
 * changes it in Settings, which then restarts the UI. Plain Kotlin, so mappers stay testable on the JVM.
 */
object I18n {
    @Volatile
    var language: AppLanguage = AppLanguage.DEFAULT

    val isEnglish: Boolean get() = language == AppLanguage.ENGLISH
    val locale: Locale get() = language.locale
}

/** Picks the text for the current language. Text stays next to the code that uses it. */
fun tr(pt: String, en: String): String = if (I18n.isEnglish) en else pt
