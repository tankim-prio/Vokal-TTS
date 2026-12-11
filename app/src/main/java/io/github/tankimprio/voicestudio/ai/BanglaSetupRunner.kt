package io.github.tankimprio.voicestudio.ai

import android.content.Context
import io.github.tankimprio.voicestudio.domain.accounts.BanglaSetup
import io.github.tankimprio.voicestudio.domain.accounts.HuggingFace
import io.github.tankimprio.voicestudio.domain.tts.KaggleStudio
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class SetupStage { SENDING, WAITING_FOR_GPU, WORKING, FINISHING }

sealed interface BanglaSetupRun {
    data object Idle : BanglaSetupRun
    /** [stageSince]: when the current stage began (for "long time in line"). */
    data class Working(
        val stage: SetupStage,
        val startedAt: Long,
        val stageSince: Long = startedAt,
        val offline: Boolean = false,
        /** The owner already chose "keep waiting" when asked about Colab. */
        val keepWaiting: Boolean = false,
    ) : BanglaSetupRun
    data class Done(val repo: String, val tests: List<File>) : BanglaSetupRun
    /** [stage]: the setup step that stopped, as the setup's report names it (null when unknown). */
    data class Failed(val problem: KaggleProblem, val detail: String, val stage: String? = null) : BanglaSetupRun
}

/**
 * The owner's one-time Bangla voice setup, run as a private script on the owner's Kaggle account
 * (BanglaSetup). Survives leaving the screen and closing the app, like Studio jobs.
 */
class BanglaSetupRunner(
    private val context: Context,
    private val kaggle: KaggleAccountStore,
    private val huggingFace: HuggingFaceAccountStore,
    private val client: KaggleClient,
    private val voice: BanglaVoiceStore,
    private val notifier: SetupNotifier? = null,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = context.getSharedPreferences("bangla_setup_job", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow<BanglaSetupRun>(BanglaSetupRun.Idle)
    val state: StateFlow<BanglaSetupRun> = _state.asStateFlow()
    private var job: Job? = null

    init {
        val jobId = prefs.getString(JOB_ID, null)
        if (jobId != null && prefs.getBoolean(SENT, false)) {
            val started = prefs.getLong(STARTED, now())
            val stage = prefs.getString(STAGE, null)?.let { name -> SetupStage.entries.firstOrNull { it.name == name } }
                ?: SetupStage.WAITING_FOR_GPU
            _state.value = BanglaSetupRun.Working(stage, started, prefs.getLong(STAGE_SINCE, started), keepWaiting = prefs.getBoolean(KEEP_WAITING, false))
            job = scope.launch { follow(jobId) }
        } else {
            prefs.edit().clear().apply()
        }
    }

    fun start() {
        if (_state.value is BanglaSetupRun.Working) return
        val account = kaggle.account.value ?: return fail(KaggleProblem.WRONG_KEY, "")
        val hf = huggingFace.account.value ?: return fail(KaggleProblem.KAGGLE_ERROR, "Connect Hugging Face first.")
        val jobId = UUID.randomUUID().toString()
        val started = now()
        prefs.edit().putString(JOB_ID, jobId).putLong(STARTED, started).putBoolean(SENT, false).apply()
        _state.value = BanglaSetupRun.Working(SetupStage.SENDING, started)
        job = scope.launch {
            try {
                val template = withContext(Dispatchers.IO) {
                    context.assets.open(BanglaSetup.RUNNER_ASSET).bufferedReader().use { it.readText() }
                }
                val script = KaggleStudio.script(template, BanglaSetup.toJson(hf.token, jobId))
                client.push(account, script, BanglaSetup.KERNEL_SLUG, BanglaSetup.KERNEL_TITLE)
                prefs.edit().putBoolean(SENT, true).apply()
                // Sent: from here on Kaggle has it, usually first in line for a free GPU.
                moveTo(SetupStage.WAITING_FOR_GPU)
                follow(jobId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: KaggleException) {
                fail(e.problem, e.detail)
            } catch (e: Exception) {
                fail(KaggleProblem.KAGGLE_ERROR, e.message.orEmpty())
            }
        }
    }

    /** Stops the setup and deletes its private script from Kaggle (which also stops a run there). */
    fun stop() {
        job?.cancel()
        val sent = prefs.getBoolean(SENT, false)
        prefs.edit().clear().apply()
        _state.value = BanglaSetupRun.Idle
        if (sent) removeScript()
    }

    /** The owner chose to keep waiting for Kaggle: the Colab question is not asked again for this setup. */
    fun keepWaiting() {
        val current = _state.value as? BanglaSetupRun.Working ?: return
        prefs.edit().putBoolean(KEEP_WAITING, true).apply()
        _state.value = current.copy(keepWaiting = true)
    }

    fun dismiss() {
        if (_state.value !is BanglaSetupRun.Working) _state.value = BanglaSetupRun.Idle
    }

    /** Shows [stage] and remembers it, keeping the time it began when it does not change. */
    private fun moveTo(stage: SetupStage) {
        val current = _state.value as? BanglaSetupRun.Working ?: return
        if (current.stage == stage) {
            if (current.offline) _state.value = current.copy(offline = false)
            return
        }
        val since = now()
        prefs.edit().putString(STAGE, stage.name).putLong(STAGE_SINCE, since).apply()
        _state.value = current.copy(stage = stage, stageSince = since, offline = false)
    }

    /** Ten minutes in line without starting: tell the owner once, if the app is not on screen. */
    private fun offerColabIfWaitingLong() {
        val current = _state.value as? BanglaSetupRun.Working ?: return
        if (current.stage != SetupStage.WAITING_FOR_GPU || prefs.getBoolean(OFFER_NOTIFIED, false)) return
        if (!BanglaSetup.shouldOfferColab(current.stageSince, now(), current.keepWaiting)) return
        prefs.edit().putBoolean(OFFER_NOTIFIED, true).apply()
        notifier?.colabOffer()
    }

    private suspend fun follow(jobId: String) {
        val started = prefs.getLong(STARTED, now())
        var seenActive = false
        var failures = 0
        while (true) {
            delay(POLL_MS)
            val account = kaggle.account.value ?: return fail(KaggleProblem.WRONG_KEY, "")
            when (BanglaSetup.overdue(started, prefs.getLong(WORK_STARTED, 0L), now())) {
                BanglaSetup.Overdue.WORK_TOO_LONG -> return fail(KaggleProblem.KAGGLE_ERROR, "The work on Kaggle took more than 75 minutes.")
                BanglaSetup.Overdue.WAITED_TOO_LONG -> return fail(KaggleProblem.KAGGLE_ERROR, "Kaggle did not finish within 12 hours.")
                null -> Unit
            }
            val (status, message) = try {
                client.status(account, BanglaSetup.KERNEL_SLUG).also { failures = 0 }
            } catch (e: KaggleException) {
                val waitable = e.problem == KaggleProblem.NO_INTERNET || e.problem == KaggleProblem.BUSY
                if (waitable && ++failures < MAX_OFFLINE_POLLS) {
                    (_state.value as? BanglaSetupRun.Working)?.let { _state.value = it.copy(offline = true) }
                    continue
                }
                return fail(e.problem, e.detail)
            }
            when (status) {
                KaggleStudio.Status.QUEUED -> {
                    seenActive = true
                    moveTo(SetupStage.WAITING_FOR_GPU)
                    offerColabIfWaitingLong()
                }
                KaggleStudio.Status.RUNNING -> {
                    seenActive = true
                    if (prefs.getLong(WORK_STARTED, 0L) == 0L) prefs.edit().putLong(WORK_STARTED, now()).apply()
                    moveTo(SetupStage.WORKING)
                }
                KaggleStudio.Status.COMPLETE -> {
                    if (collect(account, jobId, started)) return
                    // Kaggle can show an older run for a moment; without our report for long, stop clearly.
                    val waited = now() - started
                    if ((seenActive && waited > STALE_MS) || waited > NO_RESULT_MS) {
                        return fail(KaggleProblem.KAGGLE_ERROR, "The setup finished without a result.")
                    }
                }
                KaggleStudio.Status.ERROR -> if (seenActive || now() - started > STALE_MS) {
                    return fail(KaggleProblem.KAGGLE_ERROR, message.ifBlank { "The Kaggle run stopped." })
                }
                KaggleStudio.Status.CANCELLED -> return fail(KaggleProblem.KAGGLE_ERROR, "The Kaggle run was cancelled.")
                KaggleStudio.Status.UNKNOWN -> Unit
            }
        }
    }

    private suspend fun collect(account: KaggleAccount, jobId: String, started: Long): Boolean {
        val files = client.outputs(account, BanglaSetup.KERNEL_SLUG)
        val reportFile = files.firstOrNull { it.name == BanglaSetup.REPORT_FILE } ?: return false
        val temp = File(context.cacheDir, "bangla-setup-report.json")
        client.download(account, reportFile, temp, MAX_REPORT_BYTES)
        val report = withContext(Dispatchers.IO) { JSONObject(temp.readText()) }.also { temp.delete() }
        if (report.optString("job_id") != jobId) return false
        if (!report.optBoolean("ok")) {
            fail(KaggleProblem.KAGGLE_ERROR, report.optString("error").takeLast(MAX_ERROR_CHARS), report.optString("stage").ifBlank { null })
            return true
        }
        val repo = report.optString("repo")
        if (!HuggingFace.isRepoId(repo)) {
            fail(KaggleProblem.KAGGLE_ERROR, "The setup returned no voice name.")
            return true
        }
        moveTo(SetupStage.FINISHING)
        voice.testsDir.mkdirs()
        val tests = files.filter { BanglaSetup.isTestFile(it.name) }.map { file ->
            File(voice.testsDir, file.name).also { client.download(account, file, it, MAX_TEST_BYTES) }
        }
        voice.save(repo)
        prefs.edit().clear().apply()
        removeScript()
        _state.value = BanglaSetupRun.Done(repo, tests.sortedBy { BanglaSetup.TESTS.indexOf(it.name.removePrefix(BanglaSetup.TEST_PREFIX).removeSuffix(".wav")) })
        notifier?.setupFinished(success = true)
        return true
    }

    private fun fail(problem: KaggleProblem, detail: String, stage: String? = null) {
        val sent = prefs.getBoolean(SENT, false)
        prefs.edit().clear().apply()
        _state.value = BanglaSetupRun.Failed(problem, detail, stage)
        if (sent) removeScript()
        notifier?.setupFinished(success = false)
    }

    /**
     * The setup script carries the Hugging Face token, so it is deleted from Kaggle as soon as it is
     * finished, failed or stopped. Best effort: the script is private to the owner either way.
     */
    private fun removeScript() {
        val account = kaggle.account.value ?: return
        scope.launch {
            try {
                client.delete(account, BanglaSetup.KERNEL_SLUG)
            } catch (e: Exception) {
                // Nothing more to do: the notebook stays private.
            }
        }
    }

    private companion object {
        const val JOB_ID = "job_id"
        const val STARTED = "started"
        const val SENT = "sent"
        const val STAGE = "stage"
        const val STAGE_SINCE = "stage_since"
        const val WORK_STARTED = "work_started"
        const val KEEP_WAITING = "keep_waiting"
        const val OFFER_NOTIFIED = "offer_notified"
        const val POLL_MS = 15_000L
        const val STALE_MS = 3 * 60_000L
        const val NO_RESULT_MS = 20 * 60_000L
        const val MAX_OFFLINE_POLLS = 80
        const val MAX_REPORT_BYTES = 200_000L
        const val MAX_ERROR_CHARS = 2_000
        const val MAX_TEST_BYTES = 5_000_000L
    }
}
