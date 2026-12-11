package io.github.tankimprio.voicestudio.ai

import android.content.Context
import io.github.tankimprio.voicestudio.VokalConfig
import io.github.tankimprio.voicestudio.domain.accounts.ConnectProgress
import io.github.tankimprio.voicestudio.domain.accounts.HuggingFace
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import io.github.tankimprio.voicestudio.domain.tts.KaggleQuota
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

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

    /** When the owner last saw Colab's "Cannot connect to GPU" (see ColabLimit), or null. */
    private val _gpuLimitAt = MutableStateFlow(prefs.getLong(LIMIT_AT, 0L).takeIf { it > 0 })
    val gpuLimitAt: StateFlow<Long?> = _gpuLimitAt.asStateFlow()

    fun markGpuLimit(at: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(LIMIT_AT, at).apply()
        _gpuLimitAt.value = at
    }

    fun clearGpuLimit() {
        prefs.edit().remove(LIMIT_AT).apply()
        _gpuLimitAt.value = null
    }

    private companion object {
        const val READY = "ready"
        const val LIMIT_AT = "gpu_limit_at"
    }
}

/**
 * This week's Kaggle GPU time, read from Kaggle and kept for a few minutes so the account rows do not
 * ask again on every screen. Unknown when Kaggle does not answer: then nothing is guessed.
 */
class KaggleQuotaStore(private val accounts: KaggleAccountStore, private val client: KaggleClient) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _quota = MutableStateFlow<KaggleQuota?>(null)
    val quota: StateFlow<KaggleQuota?> = _quota.asStateFlow()
    private val _checked = MutableStateFlow(false)
    /** True once Kaggle was asked at least once (so "unknown" can be told apart from "loading"). */
    val checked: StateFlow<Boolean> = _checked.asStateFlow()
    private var lastAsked = 0L
    private var asking: Job? = null

    fun refresh(force: Boolean = false) {
        val account = accounts.account.value ?: run {
            _quota.value = null
            return
        }
        val now = System.currentTimeMillis()
        if (asking?.isActive == true || (!force && now - lastAsked < KEEP_MS)) return
        lastAsked = now
        asking = scope.launch {
            _quota.value = client.quota(account)
            _checked.value = true
        }
    }

    private companion object {
        const val KEEP_MS = 5 * 60_000L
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
