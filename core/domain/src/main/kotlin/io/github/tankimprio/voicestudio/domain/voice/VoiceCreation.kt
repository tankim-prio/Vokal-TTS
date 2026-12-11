package io.github.tankimprio.voicestudio.domain.voice

import io.github.tankimprio.voicestudio.domain.audio.RoomSound
import io.github.tankimprio.voicestudio.domain.tts.StudioJob

/** One saved recording as the voice-creation job sees it. */
data class CreationRecording(
    /** Path inside the private dataset, e.g. "sessions/1a2b.wav". */
    val path: String,
    /** The passage the user read; exact words matter for the reference. */
    val text: String,
    /** False when the passage changed since recording, so its words may not match. */
    val textMatches: Boolean,
    val recordedAt: Long,
)

/**
 * "Create my voice" (owner decision 2026-12-11), step 2 of the own-voice plan:
 * the recordings go to the user's own private Hugging Face dataset, a private Kaggle notebook
 * cleans them (this sitting's room sound, then DeepFilterNet) and makes a quick clone
 * (reference-based, not trained) for the user to listen to.
 */
object VoiceCreation {
    const val KERNEL_SLUG = "vokal-my-voice"
    const val KERNEL_TITLE = "Vokal My Voice"
    const val RUNNER_ASSET = "studio/create_voice_runner.py"
    const val JOB_KIND = "create_voice"
    const val REPORT_FILE = "vokal-report.json"
    val RESULT_FILES = listOf("before.wav", "after.wav", "sample.wav", "reference.wav")

    /** What the quick clone says, so the user hears their voice on words they did not record. */
    const val SAMPLE_TEXT = "এটা আমার নিজের কণ্ঠে তৈরি একটি নমুনা। শুনে দেখুন, কেমন লাগছে।"

    /** Kaggle and the cleaning take a while; past this the job is treated as stuck. */
    const val GIVE_UP_AFTER_MS = 6 * 60 * 60_000L

    /** The private dataset that holds one voice's recordings: "<user>/vokal-my-voice-<id>". */
    fun datasetRepo(username: String, voiceId: Long): String = "${username.trim()}/vokal-my-voice-$voiceId"

    fun datasetPage(repo: String): String = "https://huggingface.co/datasets/$repo"

    /** Path of a recording inside the dataset. */
    fun sessionPath(fileName: String) = "sessions/$fileName"
    fun roomPath(fileName: String) = "room/$fileName"

    /**
     * manifest.json: every session with its words and the room-sound sample of its sitting
     * ([RoomSound.sampleFor]); room samples listed by path.
     */
    fun manifest(language: String, sessions: List<CreationRecording>, rooms: List<CreationRecording>): String {
        val times = rooms.map { it.recordedAt }
        return buildString {
            append("{\"version\":1,\"language\":").append(StudioJob.quote(language))
            append(",\"sessions\":[")
            sessions.forEachIndexed { i, s ->
                if (i > 0) append(',')
                val room = RoomSound.sampleFor(s.recordedAt, times)?.let { t -> rooms.first { it.recordedAt == t } }
                append("{\"file\":").append(StudioJob.quote(s.path))
                append(",\"text\":").append(StudioJob.quote(s.text))
                append(",\"text_matches\":").append(s.textMatches)
                append(",\"room\":").append(room?.let { StudioJob.quote(it.path) } ?: "null")
                append('}')
            }
            append("],\"rooms\":[")
            append(rooms.joinToString(",") { StudioJob.quote(it.path) })
            append("]}")
        }
    }

    /** The job for the Kaggle notebook. It holds the Hugging Face token, so the notebook is private and removed after. */
    fun jobJson(jobId: String, dataset: String, hfToken: String, banglaRepo: String?): String = buildString {
        append("{\"app\":\"vokal-tts\",\"kind\":\"").append(JOB_KIND).append('"')
        append(",\"job_id\":").append(StudioJob.quote(jobId))
        append(",\"dataset\":").append(StudioJob.quote(dataset))
        append(",\"hf_token\":").append(StudioJob.quote(hfToken))
        if (banglaRepo != null) append(",\"bangla_repo\":").append(StudioJob.quote(banglaRepo))
        append(",\"sample_text\":").append(StudioJob.quote(SAMPLE_TEXT))
        append('}')
    }

    /** Readable name of the notebook's stage, for the problem card. */
    fun stageStep(stage: String?): Int = when (stage) {
        null, "", "check", "download" -> 1
        "clean" -> 2
        "reference", "sample" -> 3
        else -> 4
    }
}

/**
 * The offline voice (owner decision 2026-12-11): a small Piper (VITS) model fine-tuned on Kaggle
 * from the cleaned recordings, exported for sherpa-onnx and imported into "In this phone".
 * It is a trained voice, unlike the quick clone.
 */
object OfflineVoice {
    const val KERNEL_SLUG = "vokal-my-offline-voice"
    const val KERNEL_TITLE = "Vokal My Offline Voice"
    const val RUNNER_ASSET = "studio/train_offline_runner.py"
    const val JOB_KIND = "train_offline"
    const val ARCHIVE = "vits-piper-bn_BD-vokal-medium.tar.bz2"
    const val MAX_ARCHIVE_BYTES = 150_000_000L

    /** Kaggle stops a notebook after 12 hours; training gets a fixed share of that, by package size. */
    fun trainMinutes(pkg: io.github.tankimprio.voicestudio.domain.recording.RecordingPackage): Int =
        when (pkg.targetMinutes) {
            in 0..5 -> 90
            in 6..10 -> 120
            in 11..20 -> 180
            in 21..30 -> 240
            else -> 300
        }

    /** The whole job may take the training time plus setup, export and the wait for a GPU. */
    fun giveUpAfterMs(trainMinutes: Int): Long = (trainMinutes + 6 * 60) * 60_000L

    /** "My voice 1 · v2": every training makes a new version; earlier ones are kept. */
    fun packName(voiceName: String, version: Int): String = "${voiceName.trim()} · v$version"

    fun jobJson(jobId: String, dataset: String, hfToken: String, trainMinutes: Int): String = buildString {
        append("{\"app\":\"vokal-tts\",\"kind\":\"").append(JOB_KIND).append('"')
        append(",\"job_id\":").append(StudioJob.quote(jobId))
        append(",\"dataset\":").append(StudioJob.quote(dataset))
        append(",\"hf_token\":").append(StudioJob.quote(hfToken))
        append(",\"train_minutes\":").append(trainMinutes)
        append('}')
    }
}
