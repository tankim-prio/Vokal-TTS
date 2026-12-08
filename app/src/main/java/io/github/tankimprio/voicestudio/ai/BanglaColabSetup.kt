package io.github.tankimprio.voicestudio.ai

import io.github.tankimprio.voicestudio.domain.accounts.BanglaSetup
import io.github.tankimprio.voicestudio.domain.accounts.ConnectProgress
import io.github.tankimprio.voicestudio.domain.accounts.HuggingFace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the last check of the owner's Hugging Face copy found. */
sealed interface ColabCheck {
    data object Idle : ColabCheck
    data object Checking : ColabCheck
    data object NotYet : ColabCheck
    data object NoInternet : ColabCheck
    data class Ready(val repo: String) : ColabCheck
}

/**
 * The Bangla voice setup through Colab, in four steps the owner does by hand (Google lets no app run
 * Colab): copy the token, open the notebook, run it, then the app checks the owner's Hugging Face for
 * the finished copy. Only the step number is remembered here; the token stays in its encrypted store.
 */
class BanglaColabSetup(
    private val huggingFace: HuggingFaceAccountStore,
    private val client: HuggingFaceClient,
    private val voice: BanglaVoiceStore,
    private val progress: ConnectProgressStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _check = MutableStateFlow<ColabCheck>(ColabCheck.Idle)
    val check: StateFlow<ColabCheck> = _check.asStateFlow()
    private var checking: Job? = null

    /** The step to open at: the saved one, or the first. */
    fun resumeStep(): Int = ConnectProgress.resumeStep(progress.get(KEY), BanglaSetup.COLAB_STEPS)

    fun saveStep(step: Int) = progress.save(KEY, ConnectProgress(step.coerceIn(0, BanglaSetup.COLAB_STEPS - 1), BanglaSetup.COLAB_STEPS))

    fun startOver() {
        checking?.cancel()
        progress.clear(KEY)
        _check.value = ColabCheck.Idle
    }

    /** The owner's token, only to copy it for the notebook. */
    fun token(): String? = huggingFace.account.value?.token

    /** Looks for the finished copy in the owner's Hugging Face account. */
    fun checkNow() {
        val account = huggingFace.account.value ?: return
        if (checking?.isActive == true) return
        val repo = HuggingFace.copyRepo(account.username)
        _check.value = ColabCheck.Checking
        checking = scope.launch {
            _check.value = when (client.copyReady(account.token, repo)) {
                true -> {
                    voice.save(repo)
                    progress.clear(KEY)
                    ColabCheck.Ready(repo)
                }
                false -> ColabCheck.NotYet
                null -> ColabCheck.NoInternet
            }
        }
    }

    private companion object {
        const val KEY = ConnectProgressStore.BANGLA_COLAB
    }
}
