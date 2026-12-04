package io.github.tankimprio.voicestudio.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PreferencesParsingTest {

    @Test
    fun `saved theme values are parsed and unknown values fall back to system`() {
        assertEquals(ThemePreference.DARK, UserPreferencesRepository.parseTheme("DARK"))
        assertEquals(ThemePreference.LIGHT, UserPreferencesRepository.parseTheme("LIGHT"))
        assertEquals(ThemePreference.SYSTEM, UserPreferencesRepository.parseTheme(null))
        assertEquals(ThemePreference.SYSTEM, UserPreferencesRepository.parseTheme("purple"))
    }

    @Test
    fun `language tags map to interface languages`() {
        assertEquals(AppLanguage.BANGLA, AppLanguage.fromTag("bn"))
        assertEquals(AppLanguage.BANGLA, AppLanguage.fromTag("bn-BD"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en-US"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag("fr"))
    }
}
