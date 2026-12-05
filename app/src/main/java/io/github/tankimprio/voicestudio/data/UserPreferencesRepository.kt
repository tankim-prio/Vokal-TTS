package io.github.tankimprio.voicestudio.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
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

    /** Studio keeps its own text, separate from "On this phone". */
    val studioDraft: Flow<String> = safeData.map { it[STUDIO_DRAFT_KEY].orEmpty() }

    suspend fun setTheme(theme: ThemePreference) = dataStore.edit { it[THEME_KEY] = theme.name }

    suspend fun setLargeText(enabled: Boolean) = dataStore.edit { it[LARGE_TEXT_KEY] = enabled }

    suspend fun setOnboardingComplete() = dataStore.edit { it[ONBOARDING_KEY] = true }

    suspend fun setScriptDraft(text: String) = dataStore.edit { it[SCRIPT_DRAFT_KEY] = text }

    suspend fun setStudioDraft(text: String) = dataStore.edit { it[STUDIO_DRAFT_KEY] = text }

    /** The voice last used for Text to Speech, and its speed. */
    val speechChoice: Flow<SpeechChoice> = safeData.map {
        SpeechChoice(
            voicePackId = it[VOICE_PACK_KEY],
            speed = (it[SPEED_KEY] ?: SpeechChoice.NORMAL_SPEED).coerceIn(SpeechChoice.MIN_SPEED, SpeechChoice.MAX_SPEED),
            expressiveness = (it[EXPRESSIVENESS_KEY] ?: SpeechChoice.DEFAULT_EXPRESSIVENESS)
                .coerceIn(SpeechChoice.MIN_EXPRESSIVENESS, SpeechChoice.MAX_EXPRESSIVENESS),
        )
    }

    suspend fun setSpeechChoice(choice: SpeechChoice) = dataStore.edit {
        if (choice.voicePackId == null) it.remove(VOICE_PACK_KEY) else it[VOICE_PACK_KEY] = choice.voicePackId
        it[SPEED_KEY] = choice.speed
        it[EXPRESSIVENESS_KEY] = choice.expressiveness
    }

    companion object {
        private val THEME_KEY = stringPreferencesKey("theme")
        private val LARGE_TEXT_KEY = booleanPreferencesKey("large_text")
        private val ONBOARDING_KEY = booleanPreferencesKey("onboarding_complete")
        private val SCRIPT_DRAFT_KEY = stringPreferencesKey("script_draft")
        private val STUDIO_DRAFT_KEY = stringPreferencesKey("studio_draft")
        private val VOICE_PACK_KEY = longPreferencesKey("voice_pack_id")
        private val SPEED_KEY = floatPreferencesKey("speech_speed")
        private val EXPRESSIVENESS_KEY = floatPreferencesKey("speech_expressiveness")

        fun parseTheme(value: String?): ThemePreference =
            ThemePreference.entries.firstOrNull { it.name == value } ?: ThemePreference.SYSTEM
    }
}

data class SpeechChoice(
    val voicePackId: Long? = null,
    val speed: Float = NORMAL_SPEED,
    val expressiveness: Float = DEFAULT_EXPRESSIVENESS,
) {
    companion object {
        const val NORMAL_SPEED = 1.0f
        const val MIN_SPEED = 0.5f
        const val MAX_SPEED = 2.0f
        const val DEFAULT_EXPRESSIVENESS = io.github.tankimprio.voicestudio.ai.SpeechEngine.DEFAULT_EXPRESSIVENESS
        const val MIN_EXPRESSIVENESS = io.github.tankimprio.voicestudio.ai.SpeechEngine.MIN_EXPRESSIVENESS
        const val MAX_EXPRESSIVENESS = io.github.tankimprio.voicestudio.ai.SpeechEngine.MAX_EXPRESSIVENESS
    }
}
