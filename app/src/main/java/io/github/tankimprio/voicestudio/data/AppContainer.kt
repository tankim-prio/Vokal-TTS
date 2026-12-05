package io.github.tankimprio.voicestudio.data

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import io.github.tankimprio.voicestudio.ai.SpeechEngine
import io.github.tankimprio.voicestudio.ai.SpeechGenerator
import io.github.tankimprio.voicestudio.ai.StudioExchange
import io.github.tankimprio.voicestudio.ai.StudioImporter
import io.github.tankimprio.voicestudio.ai.VoicePackStore
import io.github.tankimprio.voicestudio.audio.WavRecorder
import io.github.tankimprio.voicestudio.data.db.VokalDatabase

private val Context.userPreferencesDataStore by preferencesDataStore(name = "user_preferences")

/** Creates and holds the app's shared objects (manual dependency injection). Everything is lazy. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val userPreferences: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext.userPreferencesDataStore)
    }

    val languageController: AppLanguageController by lazy { AppLanguageController() }

    val database: VokalDatabase by lazy { VokalDatabase.create(appContext) }

    val deviceInfo: DeviceInfoProvider by lazy { DeviceInfoProvider(appContext) }

    val voiceStorage: VoiceStorage by lazy { VoiceStorage(appContext.filesDir, appContext.cacheDir) }

    val voices: VoiceRepository by lazy { VoiceRepository(database, voiceStorage) }

    val passages: PassageLibrary by lazy { PassageLibrary(appContext.assets) }

    /** One on-device speech engine for the whole app (it keeps at most one voice in memory). */
    val speechEngine: SpeechEngine by lazy { SpeechEngine() }

    val voicePacks: VoicePackStore by lazy { VoicePackStore(appContext.filesDir, database.speechDao(), speechEngine) }

    val speech: SpeechGenerator by lazy {
        SpeechGenerator(appContext.filesDir, appContext.cacheDir, speechEngine, voicePacks, database.speechDao())
    }

    /** Hands the Studio file to Colab and finds the audio it downloads (through Downloads). */
    val studioExchange: StudioExchange by lazy { StudioExchange(appContext) }

    /** Adds audio made in the free Colab Studio to the History. */
    val studio: StudioImporter by lazy { StudioImporter(appContext.filesDir, appContext.cacheDir, database.speechDao()) }

    /** Each recording screen gets its own recorder. */
    fun newRecorder(): WavRecorder = WavRecorder(appContext)
}
