package app.trademonitoring.feature.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/** The interface languages of the app (see `locales_config.xml`). Not related to the Russian-content switch. */
enum class AppLanguage(val tag: String, val nameRes: Int) {
    Russian("ru", R.string.settings_language_ru),
    English("en", R.string.settings_language_en),
    Ukrainian("uk", R.string.settings_language_uk);

    companion object {
        /** The language of the interface for [language]; anything else gets the default resources, which are Russian. */
        fun of(language: String?): AppLanguage = entries.firstOrNull { it.tag == language } ?: Russian
    }
}

/** Switches the per-app language. The activity is recreated with the new resources; the app keeps running. */
fun applyLanguage(language: AppLanguage) {
    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
}
