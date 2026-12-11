package io.github.tankimprio.voicestudio.data

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import io.github.tankimprio.voicestudio.VokalConfig
import io.github.tankimprio.voicestudio.ai.BanglaColabSetup
import io.github.tankimprio.voicestudio.ai.BanglaSetupRunner
import io.github.tankimprio.voicestudio.ai.BanglaVoiceStore
import io.github.tankimprio.voicestudio.ai.HuggingFaceUploader
import io.github.tankimprio.voicestudio.ai.OwnVoiceStore
import io.github.tankimprio.voicestudio.ai.VoiceCreationRunner
import io.github.tankimprio.voicestudio.ai.ColabAccountStore
import io.github.tankimprio.voicestudio.ai.ConnectProgressStore
import io.github.tankimprio.voicestudio.ai.HuggingFaceAccountStore
import io.github.tankimprio.voicestudio.ai.HuggingFaceClient
import io.github.tankimprio.voicestudio.ai.HuggingFaceSignIn
import io.github.tankimprio.voicestudio.ai.KaggleAccountStore
import io.github.tankimprio.voicestudio.ai.KaggleClient
import io.github.tankimprio.voicestudio.ai.KaggleQuotaStore
import io.github.tankimprio.voicestudio.ai.KaggleRunner
import io.github.tankimprio.voicestudio.ai.SetupNotifier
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

    /** The user's Kaggle username and API key, encrypted on this phone. */
    val kaggleAccounts: KaggleAccountStore by lazy { KaggleAccountStore(appContext) }

    val kaggleClient: KaggleClient by lazy { KaggleClient() }

    /** Runs automatic Studio jobs on the user's Kaggle account; lives as long as the app. */
    val kaggleRunner: KaggleRunner by lazy {
        KaggleRunner(appContext, kaggleAccounts, kaggleClient, studio, { banglaVoice.repo }, notifier, {
            val dataset = ownVoices.studioChoice()
            val token = huggingFaceAccounts.account.value?.token
            if (dataset != null && token != null) dataset to token else null
        })
    }

    /** The Hugging Face account (signed in or a pasted token), encrypted on this phone. */
    val huggingFaceAccounts: HuggingFaceAccountStore by lazy { HuggingFaceAccountStore(appContext) }

    val huggingFaceClient: HuggingFaceClient by lazy { HuggingFaceClient() }

    /** "Sign in with Hugging Face" (PKCE); finished by OAuthRedirectActivity. */
    val huggingFaceSignIn: HuggingFaceSignIn by lazy {
        HuggingFaceSignIn(appContext, huggingFaceAccounts, huggingFaceClient, VokalConfig.HF_CLIENT_ID)
    }

    /** Colab has no key: only "the user signed in with Google" is remembered. */
    val colabAccount: ColabAccountStore by lazy { ColabAccountStore(appContext) }
    val connectProgress: ConnectProgressStore by lazy { ConnectProgressStore(appContext) }
    /** Notifications for work on Kaggle (Bangla voice setup, Studio jobs). */
    val notifier: SetupNotifier by lazy { SetupNotifier(appContext) }
    val kaggleQuota: KaggleQuotaStore by lazy { KaggleQuotaStore(kaggleAccounts, kaggleClient) }

    /** Which copy of the Bangla studio voice Studio jobs use, and the setup's test clips. */
    val banglaVoice: BanglaVoiceStore by lazy { BanglaVoiceStore(appContext) }

    /** The owner's one-time Bangla voice setup on Kaggle. */
    val banglaColab: BanglaColabSetup by lazy { BanglaColabSetup(huggingFaceAccounts, huggingFaceClient, banglaVoice, connectProgress) }
    val banglaSetup: BanglaSetupRunner by lazy {
        BanglaSetupRunner(appContext, kaggleAccounts, huggingFaceAccounts, kaggleClient, banglaVoice, notifier)
    }

    /** "Create my voice": the user's own voices and the job that cleans the recordings and makes a quick clone. */
    val ownVoices: OwnVoiceStore by lazy { OwnVoiceStore(appContext) }
    val voiceCreation: VoiceCreationRunner by lazy {
        VoiceCreationRunner(
            appContext, kaggleAccounts, huggingFaceAccounts, kaggleClient, HuggingFaceUploader(), voices, passages,
            voiceStorage, ownVoices, voicePacks, { banglaVoice.repo },
        )
    }

    /** Adds audio made in the free Colab Studio to the History. */
    val studio: StudioImporter by lazy { StudioImporter(appContext.filesDir, appContext.cacheDir, database.speechDao()) }

    /** Each recording screen gets its own recorder. */
    fun newRecorder(): WavRecorder = WavRecorder(appContext)
}
