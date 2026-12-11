package io.github.tankimprio.voicestudio.ai

import android.content.Context
import io.github.tankimprio.voicestudio.domain.tts.KaggleStudio
import io.github.tankimprio.voicestudio.domain.tts.StudioFile
import io.github.tankimprio.voicestudio.domain.tts.StudioJob
import io.github.tankimprio.voicestudio.domain.tts.StudioTiming
import io.github.tankimprio.voicestudio.domain.tts.StudioVoice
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
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** What the Studio checked and used, read from the job's report. */
data class StudioReport(
    val sentences: Int,
    val takes: Int,
    val retried: Int,
    /** Share of letters the listening check heard as written (best quality only). */
    val match: Double?,
    val tagsUsed: List<String>,
    val tagsSkipped: List<String>,
    val lengthSeconds: Double,
    val workSeconds: Int,
)

enum class KaggleStage { SENDING, WAITING_FOR_GPU, MAKING, DOWNLOADING }

sealed interface KaggleRun {
    data object Idle : KaggleRun
    /** [words] and [best] give the time estimate; [stageSince] is when the current step began. */
    data class Working(
        val stage: KaggleStage,
        val startedAt: Long,
        val voice: StudioVoice,
        val offline: Boolean = false,
        val stageSince: Long = startedAt,
        val words: Int = 0,
        val best: Boolean = true,
    ) : KaggleRun
    data class Done(val speech: GeneratedSpeech, val report: StudioReport?) : KaggleRun
    data class Failed(val problem: KaggleProblem, val detail: String) : KaggleRun
}

/**
 * Runs one Studio job on the user's own Kaggle account and brings the audio back, with no clicks
 * in between. Lives for the whole app, so leaving the screen does not stop it; the job is saved, so
 * it is picked up again after the app was closed.
 */
class KaggleRunner(
    private val context: Context,
    private val accounts: KaggleAccountStore,
    private val client: KaggleClient,
    private val importer: StudioImporter,
    /** The Bangla voice copy for Studio jobs (owner's setup or built in), or null for the backup voice. */
    private val banglaRepo: () -> String? = { null },
    private val notifier: SetupNotifier? = null,
    /** The user's own Bangla voice for Studio (private dataset, Hugging Face token), or null. */
    private val ownBangla: () -> Pair<String, String>? = { null },
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = context.getSharedPreferences("kaggle_job", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow<KaggleRun>(KaggleRun.Idle)
    val state: StateFlow<KaggleRun> = _state.asStateFlow()
    private var job: Job? = null

    init {
        // A job from before the app was closed: keep waiting for it.
        val jobId = prefs.getString(JOB_ID, null)
        val voice = StudioVoice.fromKey(prefs.getString(VOICE, null))
        if (jobId != null && voice != null && prefs.getBoolean(SENT, false)) {
            // Back after the app was closed: show the step it was at, then look for the audio first.
            val started = prefs.getLong(STARTED, now())
            val text = prefs.getString(TEXT, "").orEmpty()
            val stage = prefs.getString(STAGE, null)?.let { name -> KaggleStage.entries.firstOrNull { it.name == name } }
                ?: KaggleStage.WAITING_FOR_GPU
            _state.value = KaggleRun.Working(
                stage, started, voice,
                stageSince = prefs.getLong(STAGE_SINCE, started),
                words = StudioTiming.words(text),
                best = prefs.getString(QUALITY, BEST) == BEST,
            )
            job = scope.launch { follow(jobId, voice, text) }
        } else {
            clearJob()
        }
    }

    private var prepared: Triple<String, StudioVoice, String>? = null
    private var last: Triple<String, StudioVoice, String>? = null

    /** Remembers the job while the user connects Kaggle for the first time. */
    fun prepare(text: String, voice: StudioVoice, quality: String) {
        prepared = Triple(text, voice, quality)
    }

    val hasPrepared: Boolean get() = prepared != null

    fun startPrepared() {
        val (text, voice, quality) = prepared ?: return
        prepared = null
        start(text, voice, quality)
    }

    /** The same text and voice again, after a problem was fixed. */
    fun retry() {
        val (text, voice, quality) = last ?: return
        start(text, voice, quality)
    }

    val canRetry: Boolean get() = last != null

    fun start(text: String, voice: StudioVoice, quality: String) {
        last = Triple(text, voice, quality)
        if (_state.value is KaggleRun.Working) return
        val account = accounts.account.value ?: run {
            _state.value = KaggleRun.Failed(KaggleProblem.WRONG_KEY, "")
            return
        }
        val jobId = UUID.randomUUID().toString()
        val started = now()
        prefs.edit()
            .putString(JOB_ID, jobId)
            .putString(VOICE, voice.key)
            .putString(TEXT, text)
            .putLong(STARTED, started)
            .putString(QUALITY, quality)
            .putBoolean(SENT, false)
            .apply()
        _state.value = KaggleRun.Working(KaggleStage.SENDING, started, voice, words = StudioTiming.words(text), best = quality == BEST)
        job = scope.launch {
            try {
                cancelling?.join() // a cancelled job's removal finishes before the next one is sent
                val template = withContext(Dispatchers.IO) { context.assets.open(RUNNER).bufferedReader().use { it.readText() } }
                val own = ownBangla()
                val json = StudioJob.withOwnBangla(
                    StudioJob.toJson(text, voice, quality = quality, jobId = jobId, banglaRepo = banglaRepo()),
                    voice, own?.first, own?.second,
                )
                val script = KaggleStudio.script(template, json)
                client.push(account, script)
                prefs.edit().putBoolean(SENT, true).apply()
                moveTo(KaggleStage.WAITING_FOR_GPU)
                follow(jobId, voice, text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: KaggleException) {
                fail(e.problem, e.detail)
            } catch (e: Exception) {
                fail(KaggleProblem.KAGGLE_ERROR, e.message.orEmpty())
            }
        }
    }

    /** Stops waiting. A run already started on Kaggle finishes there and only uses its own time. */
    fun stop() {
        job?.cancel()
        clearJob()
        _state.value = KaggleRun.Idle
    }

    private var cancelling: Job? = null

    /**
     * Stops the job for good: the app stops waiting and the script is removed from Kaggle, so a run
     * still in line or working there does not use more GPU time.
     */
    fun cancel() {
        val account = accounts.account.value
        job?.cancel()
        clearJob()
        _state.value = KaggleRun.Idle
        if (account != null) {
            cancelling = scope.launch {
                try {
                    client.delete(account, KaggleStudio.KERNEL_SLUG)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Nothing to remove, or no internet: Kaggle stops the script by itself at its limit.
                }
            }
        }
    }

    /** After the result was seen: ready for the next job. */
    fun dismiss() {
        if (_state.value !is KaggleRun.Working) _state.value = KaggleRun.Idle
    }

    /** Shows [stage] and remembers it, keeping the time it began when it does not change. */
    private fun moveTo(stage: KaggleStage) {
        val current = _state.value as? KaggleRun.Working ?: return
        if (current.stage == stage) {
            if (current.offline) _state.value = current.copy(offline = false)
            return
        }
        val since = now()
        prefs.edit().putString(STAGE, stage.name).putLong(STAGE_SINCE, since).apply()
        _state.value = current.copy(stage = stage, stageSince = since, offline = false)
    }

    private suspend fun follow(jobId: String, voice: StudioVoice, text: String) {
        val started = prefs.getLong(STARTED, now())
        val words = StudioTiming.words(text)
        val best = prefs.getString(QUALITY, BEST) == BEST
        var seenActive = false
        var failures = 0
        var first = true
        while (true) {
            // The first look after coming back is at once: the audio may be ready already.
            if (!first) delay(POLL_MS)
            first = false
            val account = accounts.account.value ?: return fail(KaggleProblem.WRONG_KEY, "")
            val (status, message) = try {
                client.status(account).also { failures = 0 }
            } catch (e: KaggleException) {
                val waitable = e.problem == KaggleProblem.NO_INTERNET || e.problem == KaggleProblem.BUSY
                if (waitable && ++failures < MAX_OFFLINE_POLLS) {
                    (_state.value as? KaggleRun.Working)?.let { _state.value = it.copy(offline = true) }
                    continue
                }
                return fail(e.problem, e.detail)
            }
            when (status) {
                KaggleStudio.Status.QUEUED -> {
                    seenActive = true
                    moveTo(KaggleStage.WAITING_FOR_GPU)
                }
                KaggleStudio.Status.RUNNING -> {
                    seenActive = true
                    if (prefs.getLong(WORK_STARTED, 0L) == 0L) prefs.edit().putLong(WORK_STARTED, now()).apply()
                    moveTo(KaggleStage.MAKING)
                }
                KaggleStudio.Status.COMPLETE -> {
                    // Kaggle can still show the previous run for a moment; the report names our job.
                    if (collect(account, jobId, text, voice, started)) return
                    if (seenActive && now() - started > STALE_MS) {
                        return fail(KaggleProblem.KAGGLE_ERROR, "The Studio finished without audio.")
                    }
                }
                KaggleStudio.Status.ERROR -> if (seenActive || now() - started > STALE_MS) {
                    return fail(KaggleProblem.KAGGLE_ERROR, message.ifBlank { "The Kaggle run stopped." })
                }
                KaggleStudio.Status.CANCELLED -> return fail(KaggleProblem.KAGGLE_ERROR, "The Kaggle run was cancelled.")
                KaggleStudio.Status.UNKNOWN -> Unit
            }
            // Limits only after looking for the result: a finished job is never called "too long".
            when (StudioTiming.overdue(started, prefs.getLong(WORK_STARTED, 0L), now(), words, best)) {
                StudioTiming.Overdue.WORK_TOO_LONG -> return fail(
                    KaggleProblem.KAGGLE_ERROR,
                    "The Studio worked for more than ${StudioTiming.workLimitMs(words, best) / 60_000} minutes.",
                )
                StudioTiming.Overdue.WAITED_TOO_LONG -> return fail(KaggleProblem.KAGGLE_ERROR, "Kaggle did not finish within 12 hours.")
                null -> Unit
            }
        }
    }

    /** True when this job's audio is in History, or when its report says it failed. */
    private suspend fun collect(account: KaggleAccount, jobId: String, text: String, voice: StudioVoice, started: Long): Boolean {
        val files = client.outputs(account)
        val reportFile = files.firstOrNull { it.name == KaggleStudio.REPORT_FILE } ?: return false
        val temp = File(context.cacheDir, "kaggle-report.json")
        client.download(account, reportFile, temp, MAX_REPORT_BYTES)
        val report = withContext(Dispatchers.IO) { JSONObject(temp.readText()) }.also { temp.delete() }
        if (report.optString("job_id") != jobId) return false
        if (!report.optBoolean("ok")) {
            fail(KaggleProblem.KAGGLE_ERROR, report.optString("error"))
            return true
        }
        val name = report.optString("file")
        val audio = files.firstOrNull { it.name == name } ?: return false
        moveTo(KaggleStage.DOWNLOADING)
        val download = File(context.cacheDir, "kaggle-$name")
        client.download(account, audio, download, StudioFile.MAX_BYTES)
        val speech = importer.importFile(download, name, text)
        clearJob()
        _state.value = KaggleRun.Done(speech, parse(report))
        notifier?.studioFinished(success = true)
        return true
    }

    private fun parse(json: JSONObject): StudioReport = StudioReport(
        sentences = json.optInt("sentences"),
        takes = json.optInt("takes"),
        retried = json.optInt("retried"),
        match = if (json.isNull("match")) null else json.optDouble("match"),
        tagsUsed = json.optJSONArray("tags_used").strings(),
        tagsSkipped = json.optJSONArray("tags_skipped").strings(),
        lengthSeconds = json.optDouble("length_seconds"),
        workSeconds = json.optInt("work_seconds"),
    )

    private fun JSONArray?.strings(): List<String> =
        if (this == null) emptyList() else (0 until length()).map { optString(it) }.filter { it.isNotBlank() }

    private fun fail(problem: KaggleProblem, detail: String) {
        clearJob()
        _state.value = KaggleRun.Failed(problem, detail)
        notifier?.studioFinished(success = false)
    }

    private fun clearJob() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val RUNNER = "studio/kaggle_runner.py"
        const val JOB_ID = "job_id"
        const val VOICE = "voice"
        const val TEXT = "text"
        const val STARTED = "started"
        const val SENT = "sent"
        const val STAGE = "stage"
        const val STAGE_SINCE = "stage_since"
        const val WORK_STARTED = "work_started"
        const val QUALITY = "quality"
        const val BEST = "best"
        const val POLL_MS = 10_000L
        const val STALE_MS = 3 * 60_000L
        const val MAX_OFFLINE_POLLS = 60
        const val MAX_REPORT_BYTES = 1_000_000L
    }
}
