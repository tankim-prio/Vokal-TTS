package io.github.tankimprio.voicestudio.data

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/** Interface language options. Independent from the voice-recording language (spec section 17). */
enum class AppLanguage(val tag: String?) {
    SYSTEM(null),
    ENGLISH("en"),
    BANGLA("bn"),
    ;

    companion object {
        fun fromTag(tag: String?): AppLanguage {
            if (tag.isNullOrBlank()) return SYSTEM
            val language = tag.substringBefore('-').lowercase()
            return entries.firstOrNull { it.tag == language } ?: SYSTEM
        }
    }
}

/**
 * Switches the app language using AndroidX per-app locales.
 * The choice is stored by AppCompat itself (and by Android 13+ in system settings).
 */
class AppLanguageController {

    fun current(): AppLanguage {
        val locales = AppCompatDelegate.getApplicationLocales()
        return if (locales.isEmpty) AppLanguage.SYSTEM else AppLanguage.fromTag(locales[0]?.toLanguageTag())
    }

    fun set(language: AppLanguage) {
        val locales = language.tag
            ?.let { LocaleListCompat.forLanguageTags(it) }
            ?: LocaleListCompat.getEmptyLocaleList()
        AppCompatDelegate.setApplicationLocales(locales)
    }
}
