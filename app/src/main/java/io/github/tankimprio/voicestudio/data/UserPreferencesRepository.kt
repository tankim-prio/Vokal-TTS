package io.github.tankimprio.voicestudio.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class ThemePreference { SYSTEM, LIGHT, DARK }

/** Everything the UI shell needs at start-up. */
data class AppSettings(
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val largeText: Boolean = false,
    val onboardingComplete: Boolean = false,
)

/** Small user preferences stored on the device with DataStore (never uploaded anywhere). */
class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) {

    private val safeData: Flow<Preferences> = dataStore.data.catch { error ->
        // An unreadable file must not crash the app: fall back to defaults.
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    val settings: Flow<AppSettings> = safeData
        .map { prefs ->
            AppSettings(
                theme = parseTheme(prefs[THEME_KEY]),
                largeText = prefs[LARGE_TEXT_KEY] ?: false,
                onboardingComplete = prefs[ONBOARDING_KEY] ?: false,
            )
        }
        .distinctUntilChanged()

    /** The unsaved Text-to-Speech script, kept so work survives closing the app. */
    val scriptDraft: Flow<String> = safeData.map { it[SCRIPT_DRAFT_KEY].orEmpty() }

    suspend fun setTheme(theme: ThemePreference) = dataStore.edit { it[THEME_KEY] = theme.name }

    suspend fun setLargeText(enabled: Boolean) = dataStore.edit { it[LARGE_TEXT_KEY] = enabled }

    suspend fun setOnboardingComplete() = dataStore.edit { it[ONBOARDING_KEY] = true }

    suspend fun setScriptDraft(text: String) = dataStore.edit { it[SCRIPT_DRAFT_KEY] = text }

    companion object {
        private val THEME_KEY = stringPreferencesKey("theme")
        private val LARGE_TEXT_KEY = booleanPreferencesKey("large_text")
        private val ONBOARDING_KEY = booleanPreferencesKey("onboarding_complete")
        private val SCRIPT_DRAFT_KEY = stringPreferencesKey("script_draft")

        fun parseTheme(value: String?): ThemePreference =
            ThemePreference.entries.firstOrNull { it.name == value } ?: ThemePreference.SYSTEM
    }
}
