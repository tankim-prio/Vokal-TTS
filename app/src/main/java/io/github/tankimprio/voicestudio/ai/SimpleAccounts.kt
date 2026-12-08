package io.github.tankimprio.voicestudio.ai

import android.content.Context
import io.github.tankimprio.voicestudio.VokalConfig
import io.github.tankimprio.voicestudio.domain.accounts.ConnectProgress
import io.github.tankimprio.voicestudio.domain.accounts.HuggingFace
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Colab gives apps no key, so the app can only remember that the user signed in to Colab with
 * Google. Shown as "Ready", never as a checked connection.
 */
class ColabAccountStore(context: Context) {
    private val prefs = context.getSharedPreferences("colab_account", Context.MODE_PRIVATE)
    private val _ready = MutableStateFlow(prefs.getBoolean(READY, false))
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    fun setReady(ready: Boolean) {
        prefs.edit().putBoolean(READY, ready).apply()
        _ready.value = ready
    }

    private companion object {
        const val READY = "ready"
    }
}

/**
 * Where the Studio's Bangla voice comes from: the owner's copy made on this phone by the one-time
 * setup, else the copy built into the app ([VokalConfig.BANGLA_VOICE_REPO]). Also keeps the setup's
 * four test clips so they can be played again.
 */
class BanglaVoiceStore(context: Context) {
    private val prefs = context.getSharedPreferences("bangla_voice", Context.MODE_PRIVATE)
    val testsDir = File(context.filesDir, "bangla-voice-tests")
    private val _localRepo = MutableStateFlow(prefs.getString(REPO, null)?.takeIf { HuggingFace.isRepoId(it) })
    val localRepo: StateFlow<String?> = _localRepo.asStateFlow()

    /** The copy Studio jobs use, or null (then Studio's backup Bangla voice is used). */
    val repo: String? get() = _localRepo.value ?: VokalConfig.BANGLA_VOICE_REPO.takeIf { HuggingFace.isRepoId(it) }

    fun save(repo: String) {
        require(HuggingFace.isRepoId(repo))
        prefs.edit().putString(REPO, repo).apply()
        _localRepo.value = repo
    }

    fun tests(): List<File> = testsDir.listFiles { f -> f.isFile && f.name.endsWith(".wav") }?.sortedBy { it.name }.orEmpty()

    private companion object {
        const val REPO = "repo"
    }
}

/**
 * Remembers half-finished account connections ("In progress · Step 2 of 4") so the user can
 * continue later. Only step numbers are kept: never a key, token or username.
 */
class ConnectProgressStore(context: Context) {
    private val prefs = context.getSharedPreferences("connect_progress", Context.MODE_PRIVATE)
    private val _progress = MutableStateFlow(read())
    val progress: StateFlow<Map<String, ConnectProgress>> = _progress.asStateFlow()

    fun get(service: String): ConnectProgress? = _progress.value[service]

    fun save(service: String, progress: ConnectProgress) {
        if (_progress.value[service] == progress) return
        prefs.edit().putString(service, progress.encode()).apply()
        _progress.value = _progress.value + (service to progress)
    }

    fun clear(service: String) {
        if (service !in _progress.value) return
        prefs.edit().remove(service).apply()
        _progress.value = _progress.value - service
    }

    private fun read(): Map<String, ConnectProgress> =
        SERVICES.mapNotNull { service -> ConnectProgress.decode(prefs.getString(service, null))?.let { service to it } }.toMap()

    companion object {
        const val KAGGLE = "kaggle"
        const val HUGGING_FACE = "huggingface"
        const val COLAB = "colab"
        /** The owner's Bangla voice setup through Colab (four steps). */
        const val BANGLA_COLAB = "bangla_colab"
        private val SERVICES = listOf(KAGGLE, HUGGING_FACE, COLAB, BANGLA_COLAB)
    }
}
