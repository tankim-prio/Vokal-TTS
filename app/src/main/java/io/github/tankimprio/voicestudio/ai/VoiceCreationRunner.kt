package io.github.tankimprio.voicestudio.ai

import android.content.Context
import io.github.tankimprio.voicestudio.data.PassageLibrary
import io.github.tankimprio.voicestudio.data.VoiceRepository
import io.github.tankimprio.voicestudio.data.VoiceStorage
import io.github.tankimprio.voicestudio.domain.accounts.HuggingFace
import io.github.tankimprio.voicestudio.domain.tts.KaggleStudio
import io.github.tankimprio.voicestudio.domain.voice.CreationRecording
import io.github.tankimprio.voicestudio.domain.voice.OfflineVoice
import io.github.tankimprio.voicestudio.domain.voice.VoiceCreation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** QUICK: clean the recordings and make a quick clone. OFFLINE: train the small voice for "In this phone". */
enum class VoiceTask { QUICK, OFFLINE }

sealed interface VoiceCreationRun {
    data object Idle : VoiceCreationRun

    /**
     * [step]: 1 upload (QUICK) or send (OFFLINE), 2 waiting for a free GPU, 3 cleaning / training,
     * 4 bringing it back. [uploaded]/[total] count real files sent in step 1.
     */
    data class Working(
        val voiceId: Long,
        val task: VoiceTask,
        val step: Int,
        val startedAt: Long,
        val uploaded: Int = 0,
        val total: Int = 0,
        val offline: Boolean = false,
    ) : VoiceCreationRun

    data class Done(val voiceId: Long, val task: VoiceTask) : VoiceCreationRun
    data class Failed(
        val voiceId: Long,
        val task: VoiceTask,
        val problem: KaggleProblem,
        val detail: String,
        val stage: String? = null,
    ) : VoiceCreationRun
}

/** The user's own voices made with "Create my voice": their private dataset, and which one Studio uses. */
class OwnVoiceStore(context: Context) {
    private val prefs = context.getSharedPreferences("own_voices", Context.MODE_PRIVATE)
    private val _studio = MutableStateFlow(prefs.getString(STUDIO, null)?.takeIf { HuggingFace.isRepoId(it) })

    /** The saved quick clone that Studio offers for Bangla, or null. */
    val studioDataset: StateFlow<String?> = _studio.asStateFlow()

    private val _useInStudio = MutableStateFlow(prefs.getBoolean(USE, true))
    /** Whether Studio's Bangla voices speak with the user's own voice (on by default once saved). */
    val useInStudio: StateFlow<Boolean> = _useInStudio.asStateFlow()

    fun setUseInStudio(use: Boolean) {
        prefs.edit().putBoolean(USE, use).apply()
        _useInStudio.value = use
    }

    /** The dataset Studio should use now, or null for the built-in Bangla voices. */
    fun studioChoice(): String? = _studio.value?.takeIf { _useInStudio.value }

    fun dataset(voiceId: Long): String? = prefs.getString("dataset_$voiceId", null)
    fun setDataset(voiceId: Long, repo: String) = prefs.edit().putString("dataset_$voiceId", repo).apply()
    fun isSaved(voiceId: Long): Boolean = prefs.getBoolean("saved_$voiceId", false)

    /** How many recording pieces the last offline voice was trained on (0 when unknown). */
    fun trainedPieces(voiceId: Long): Int = prefs.getInt("pieces_$voiceId", 0)
    fun setTrainedPieces(voiceId: Long, pieces: Int) = prefs.edit().putInt("pieces_$voiceId", pieces).apply()

    fun save(voiceId: Long) {
        val repo = dataset(voiceId) ?: return
        prefs.edit().putBoolean("saved_$voiceId", true).putString(STUDIO, repo).apply()
        _studio.value = repo
    }

    /** Forgets a voice (deleted, or its online copy removed). */
    fun forget(voiceId: Long) {
        val repo = dataset(voiceId)
        val editor = prefs.edit().remove("dataset_$voiceId").remove("saved_$voiceId")
        if (repo != null && repo == _studio.value) {
            editor.remove(STUDIO)
            _studio.value = null
        }
        editor.apply()
    }

    private companion object {
        const val STUDIO = "studio_dataset"
        const val USE = "use_in_studio"
    }
}

/**
 * "Create my voice": uploads one voice's recordings to the user's private Hugging Face dataset,
 * runs the private Kaggle notebook that cleans them and makes a quick clone, and brings back
 * the files to listen to. Lives for the whole app and survives closing it once the job is sent.
 */
class VoiceCreationRunner(
    private val context: Context,
    private val kaggle: KaggleAccountStore,
    private val huggingFace: HuggingFaceAccountStore,
    private val client: KaggleClient,
    private val uploader: HuggingFaceUploader,
    private val voices: VoiceRepository,
    private val passages: PassageLibrary,
    private val storage: VoiceStorage,
    private val ownVoices: OwnVoiceStore,
    private val voicePacks: VoicePackStore,
    private val banglaRepo: () -> String?,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = context.getSharedPreferences("voice_creation_job", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow<VoiceCreationRun>(VoiceCreationRun.Idle)
    val state: StateFlow<VoiceCreationRun> = _state.asStateFlow()
    private var job: Job? = null

    init {
        val jobId = prefs.getString(JOB_ID, null)
        val voiceId = prefs.getLong(VOICE_ID, -1L)
        if (jobId != null && voiceId >= 0 && prefs.getBoolean(SENT, false)) {
            val task = runCatching { VoiceTask.valueOf(prefs.getString(TASK, null).orEmpty()) }.getOrDefault(VoiceTask.QUICK)
            _state.value = VoiceCreationRun.Working(voiceId, task, prefs.getInt(STEP, 2), prefs.getLong(STARTED, now()))
            job = scope.launch { follow(voiceId, task, jobId) }
        } else {
            prefs.edit().clear().apply()
        }
    }

    /** Quick clone: uploads the recordings, cleans them and makes a sample. */
    fun start(voiceId: Long) = launch(voiceId, VoiceTask.QUICK)

    /** Offline voice: trains the small model on the cleaned recordings (needs a quick clone first). */
    fun train(voiceId: Long) = launch(voiceId, VoiceTask.OFFLINE)

    private fun launch(voiceId: Long, task: VoiceTask) {
        if (_state.value is VoiceCreationRun.Working) return
        val account = kaggle.account.value ?: return fail(voiceId, task, KaggleProblem.WRONG_KEY, "")
        val hf = huggingFace.account.value ?: return fail(voiceId, task, KaggleProblem.KAGGLE_ERROR, "Connect Hugging Face first.")
        val jobId = UUID.randomUUID().toString()
        val started = now()
        prefs.edit().putString(JOB_ID, jobId).putLong(VOICE_ID, voiceId).putLong(STARTED, started)
            .putString(TASK, task.name).putBoolean(SENT, false).apply()
        _state.value = VoiceCreationRun.Working(voiceId, task, 1, started)
        job = scope.launch {
            try {
                val json = when (task) {
                    VoiceTask.QUICK -> {
                        val dataset = VoiceCreation.datasetRepo(hf.username, voiceId)
                        upload(voiceId, hf.token, dataset)
                        ownVoices.setDataset(voiceId, dataset)
                        VoiceCreation.jobJson(jobId, dataset, hf.token, banglaRepo())
                    }
                    VoiceTask.OFFLINE -> {
                        val dataset = ownVoices.dataset(voiceId)
                            ?: throw KaggleException(KaggleProblem.KAGGLE_ERROR, "Create my voice first.")
                        val pkg = voices.observeVoice(voiceId).first()?.recordingPackage
                            ?: throw KaggleException(KaggleProblem.KAGGLE_ERROR, "This voice was not found.")
                        val minutes = OfflineVoice.trainMinutes(pkg)
                        prefs.edit().putInt(TRAIN_MINUTES, minutes).apply()
                        OfflineVoice.jobJson(jobId, dataset, hf.token, minutes)
                    }
                }
                val template = withContext(Dispatchers.IO) {
                    context.assets.open(task.asset).bufferedReader().use { it.readText() }
                }
                client.push(account, KaggleStudio.script(template, json), task.slug, task.title)
                prefs.edit().putBoolean(SENT, true).apply()
                moveTo(2)
                follow(voiceId, task, jobId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: KaggleException) {
                fail(voiceId, task, e.problem, e.detail)
            } catch (e: Exception) {
                fail(voiceId, task, KaggleProblem.KAGGLE_ERROR, e.message.orEmpty())
            }
        }
    }

    private suspend fun upload(voiceId: Long, token: String, dataset: String) {
        val recordings = voices.recordingsFor(voiceId) ?: throw KaggleException(KaggleProblem.KAGGLE_ERROR, "This voice was not found.")
        if (recordings.sessions.isEmpty()) throw KaggleException(KaggleProblem.KAGGLE_ERROR, "This voice has no saved recordings.")
        val library = passages.passages(recordings.language).associateBy { it.id }
        val files = LinkedHashMap<String, File>()
        val sessions = recordings.sessions.map { r ->
            val path = VoiceCreation.sessionPath(r.file.name).also { files[it] = r.file }
            val passage = library[r.passageId]
            CreationRecording(path, passage?.text.orEmpty(), passage?.revision == r.passageRevision, r.recordedAt)
        }
        val rooms = recordings.rooms.map { r ->
            CreationRecording(VoiceCreation.roomPath(r.file.name).also { files[it] = r.file }, "", true, r.recordedAt)
        }
        val manifest = VoiceCreation.manifest(recordings.language.code, sessions, rooms)
        uploader.createPrivateDataset(token, dataset)
        uploader.upload(
            token, dataset, files,
            mapOf("manifest.json" to manifest, "README.md" to README),
            "Recordings from Vokal TTS",
        ) { done, total ->
            (_state.value as? VoiceCreationRun.Working)?.let { _state.value = it.copy(uploaded = done, total = total) }
        }
    }

    /** Stops and deletes the private notebook from Kaggle (it holds the Hugging Face token). */
    fun stop() {
        job?.cancel()
        val task = (_state.value as? VoiceCreationRun.Working)?.task ?: VoiceTask.QUICK
        val sent = prefs.getBoolean(SENT, false)
        prefs.edit().clear().apply()
        _state.value = VoiceCreationRun.Idle
        if (sent) removeScript(task)
    }

    fun dismiss() {
        if (_state.value !is VoiceCreationRun.Working) _state.value = VoiceCreationRun.Idle
    }

    /** The result files on this phone, or empty when this voice has none. */
    fun results(voiceId: Long): Map<String, File> =
        VoiceCreation.RESULT_FILES.associateWith { File(storage.cloneDir(voiceId), it) }.filterValues { it.isFile }

    /** Deletes the private dataset (recordings and cleaned copies) from Hugging Face and the results here. */
    suspend fun deleteOnline(voiceId: Long): Boolean {
        val token = huggingFace.account.value?.token ?: return false
        val repo = ownVoices.dataset(voiceId) ?: return true
        val deleted = uploader.deleteDataset(token, repo)
        if (deleted) {
            ownVoices.forget(voiceId)
            withContext(Dispatchers.IO) { storage.cloneDir(voiceId).deleteRecursively() }
        }
        return deleted
    }

    private fun moveTo(step: Int) {
        val current = _state.value as? VoiceCreationRun.Working ?: return
        if (current.step == step && !current.offline) return
        prefs.edit().putInt(STEP, step).apply()
        _state.value = current.copy(step = step, offline = false)
    }

    private suspend fun follow(voiceId: Long, task: VoiceTask, jobId: String) {
        val started = prefs.getLong(STARTED, now())
        val giveUpAfter = when (task) {
            VoiceTask.QUICK -> VoiceCreation.GIVE_UP_AFTER_MS
            VoiceTask.OFFLINE -> OfflineVoice.giveUpAfterMs(prefs.getInt(TRAIN_MINUTES, 300))
        }
        var seenActive = false
        var failures = 0
        while (true) {
            delay(POLL_MS)
            val account = kaggle.account.value ?: return fail(voiceId, task, KaggleProblem.WRONG_KEY, "")
            if (now() - started > giveUpAfter) {
                return fail(voiceId, task, KaggleProblem.KAGGLE_ERROR, "Kaggle did not finish in time.")
            }
            val (status, message) = try {
                client.status(account, task.slug).also { failures = 0 }
            } catch (e: KaggleException) {
                val waitable = e.problem == KaggleProblem.NO_INTERNET || e.problem == KaggleProblem.BUSY
                if (waitable && ++failures < MAX_OFFLINE_POLLS) {
                    (_state.value as? VoiceCreationRun.Working)?.let { _state.value = it.copy(offline = true) }
                    continue
                }
                return fail(voiceId, task, e.problem, e.detail)
            }
            when (status) {
                KaggleStudio.Status.QUEUED -> {
                    seenActive = true
                    moveTo(2)
                }
                KaggleStudio.Status.RUNNING -> {
                    seenActive = true
                    moveTo(3)
                }
                KaggleStudio.Status.COMPLETE -> {
                    if (collect(account, voiceId, task, jobId)) return
                    val waited = now() - started
                    if ((seenActive && waited > STALE_MS) || waited > NO_RESULT_MS) {
                        return fail(voiceId, task, KaggleProblem.KAGGLE_ERROR, "Kaggle finished without a result.")
                    }
                }
                KaggleStudio.Status.ERROR -> if (seenActive || now() - started > STALE_MS) {
                    return fail(voiceId, task, KaggleProblem.KAGGLE_ERROR, message.ifBlank { "The Kaggle run stopped." })
                }
                KaggleStudio.Status.CANCELLED -> return fail(voiceId, task, KaggleProblem.KAGGLE_ERROR, "The Kaggle run was cancelled.")
                KaggleStudio.Status.UNKNOWN -> Unit
            }
        }
    }

    private suspend fun collect(account: KaggleAccount, voiceId: Long, task: VoiceTask, jobId: String): Boolean {
        val files = client.outputs(account, task.slug)
        val reportFile = files.firstOrNull { it.name == VoiceCreation.REPORT_FILE } ?: return false
        val temp = File(context.cacheDir, "voice-creation-report.json")
        client.download(account, reportFile, temp, MAX_REPORT_BYTES)
        val report = withContext(Dispatchers.IO) { JSONObject(temp.readText()) }.also { temp.delete() }
        if (report.optString("job_id") != jobId) return false
        if (!report.optBoolean("ok")) {
            fail(voiceId, task, KaggleProblem.KAGGLE_ERROR, report.optString("error").takeLast(MAX_ERROR_CHARS), report.optString("stage").ifBlank { null })
            return true
        }
        moveTo(4)
        if (task == VoiceTask.OFFLINE) {
            ownVoices.setTrainedPieces(voiceId, report.optInt("segments"))
            return collectOffline(account, voiceId, files)
        }
        val dir = storage.cloneDir(voiceId)
        withContext(Dispatchers.IO) { dir.deleteRecursively(); dir.mkdirs() }
        for (name in VoiceCreation.RESULT_FILES) {
            val file = files.firstOrNull { it.name == name } ?: continue
            client.download(account, file, File(dir, name), MAX_AUDIO_BYTES)
        }
        withContext(Dispatchers.IO) {
            File(dir, REPORT_COPY).writeText(
                JSONObject()
                    .put("deep_filter", report.optBoolean("deep_filter"))
                    .put("room_samples", report.optInt("room_samples"))
                    .put("reference_text", report.optString("reference_text"))
                    .toString(),
            )
        }
        finish(voiceId, task)
        return true
    }

    /** Brings the trained offline voice to the phone and adds it to "In this phone" under the voice's name. */
    private suspend fun collectOffline(account: KaggleAccount, voiceId: Long, files: List<KaggleOutputFile>): Boolean {
        val archive = files.firstOrNull { it.name == OfflineVoice.ARCHIVE } ?: run {
            fail(voiceId, VoiceTask.OFFLINE, KaggleProblem.KAGGLE_ERROR, "The trained voice file is missing.")
            return true
        }
        val temp = File(context.cacheDir, OfflineVoice.ARCHIVE)
        try {
            client.download(account, archive, temp, OfflineVoice.MAX_ARCHIVE_BYTES)
            val summary = voices.observeVoice(voiceId).first()
            val version = voicePacks.observe().first().count { it.voiceProfileId == voiceId } + 1
            val baseName = summary?.name?.ifBlank { null } ?: context.getString(io.github.tankimprio.voicestudio.R.string.cv_my_voice)
            when (val result = voicePacks.importFile(temp, OfflineVoice.packName(baseName, version), voiceId)) {
                is ImportResult.Imported -> finish(voiceId, VoiceTask.OFFLINE)
                is ImportResult.Problem -> fail(voiceId, VoiceTask.OFFLINE, KaggleProblem.KAGGLE_ERROR, "The phone could not load the voice (${result.problem}).")
            }
        } finally {
            withContext(Dispatchers.IO) { temp.delete() }
        }
        return true
    }

    private fun finish(voiceId: Long, task: VoiceTask) {
        prefs.edit().clear().apply()
        removeScript(task)
        _state.value = VoiceCreationRun.Done(voiceId, task)
    }

    /** What the notebook reported, for the result screen: (DeepFilterNet ran, room samples used). */
    fun reportOf(voiceId: Long): Pair<Boolean, Int>? = try {
        val json = JSONObject(File(storage.cloneDir(voiceId), REPORT_COPY).readText())
        json.optBoolean("deep_filter") to json.optInt("room_samples")
    } catch (e: Exception) {
        null
    }

    private fun fail(voiceId: Long, task: VoiceTask, problem: KaggleProblem, detail: String, stage: String? = null) {
        val sent = prefs.getBoolean(SENT, false)
        prefs.edit().clear().apply()
        _state.value = VoiceCreationRun.Failed(voiceId, task, problem, detail, stage)
        if (sent) removeScript(task)
    }

    private fun removeScript(task: VoiceTask) {
        val account = kaggle.account.value ?: return
        scope.launch {
            try {
                client.delete(account, task.slug)
            } catch (e: Exception) {
                // The notebook stays private to the user either way.
            }
        }
    }

    private companion object {
        const val JOB_ID = "job_id"
        const val VOICE_ID = "voice_id"
        const val STARTED = "started"
        const val SENT = "sent"
        const val STEP = "step"
        const val TASK = "task"
        const val TRAIN_MINUTES = "train_minutes"
        const val POLL_MS = 15_000L
        const val STALE_MS = 3 * 60_000L
        const val NO_RESULT_MS = 20 * 60_000L
        const val MAX_OFFLINE_POLLS = 80
        const val MAX_REPORT_BYTES = 200_000L
        const val MAX_ERROR_CHARS = 2_000
        const val MAX_AUDIO_BYTES = 20_000_000L
        const val REPORT_COPY = "report.json"
        const val README = "# Private recordings\n\nMade by the Vokal TTS app for its owner's own voice. " +
            "Keep this dataset private. Delete it from the app or from Hugging Face at any time.\n"
    }
}

private val VoiceTask.slug get() = if (this == VoiceTask.QUICK) VoiceCreation.KERNEL_SLUG else OfflineVoice.KERNEL_SLUG
private val VoiceTask.title get() = if (this == VoiceTask.QUICK) VoiceCreation.KERNEL_TITLE else OfflineVoice.KERNEL_TITLE
private val VoiceTask.asset get() = if (this == VoiceTask.QUICK) VoiceCreation.RUNNER_ASSET else OfflineVoice.RUNNER_ASSET
