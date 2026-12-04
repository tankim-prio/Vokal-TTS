package io.github.tankimprio.voicestudio.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class ThemePreference { SYSTEM, LIGHT, DARK }

/** Stores small user preferences on the device with DataStore (never uploaded anywhere). */
class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) {

    val themePreference: Flow<ThemePreference> = dataStore.data
        .catch { error ->
            // A corrupted or unreadable file must not crash the app: fall back to defaults.
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs -> parseTheme(prefs[THEME_KEY]) }

    suspend fun setThemePreference(theme: ThemePreference) {
        dataStore.edit { prefs -> prefs[THEME_KEY] = theme.name }
    }

    companion object {
        private val THEME_KEY = stringPreferencesKey("theme")

        fun parseTheme(value: String?): ThemePreference =
            ThemePreference.entries.firstOrNull { it.name == value } ?: ThemePreference.SYSTEM
    }
}
