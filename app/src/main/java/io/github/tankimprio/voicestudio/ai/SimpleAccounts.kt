package io.github.tankimprio.voicestudio.ai

import android.content.Context
import io.github.tankimprio.voicestudio.VokalConfig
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
