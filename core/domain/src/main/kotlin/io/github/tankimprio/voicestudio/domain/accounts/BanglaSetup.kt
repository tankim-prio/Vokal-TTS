package io.github.tankimprio.voicestudio.domain.accounts

import io.github.tankimprio.voicestudio.domain.tts.StudioJob

/**
 * The one-time Bangla voice setup the owner starts from the app. It runs on the owner's own Kaggle
 * account as a private script, copies IndicF5 with its emotional samples to the owner's Hugging Face
 * account, and returns four short test clips.
 */
object BanglaSetup {
    const val KERNEL_SLUG = "vokal-bangla-setup"
    const val KERNEL_TITLE = "Vokal Bangla Setup"
    const val REPORT_FILE = "vokal-setup-report.json"
    const val TEST_PREFIX = "vokal-test-"
    const val RUNNER_ASSET = "studio/bangla_setup_runner.py"

    /** The test clips, in the order the result screen plays them. */
    val TESTS = listOf("female-happy", "female-sad", "male-happy", "male-sad")

    /** The job the setup script reads. The token is only ever inside the owner's private script. */
    fun toJson(hfToken: String, jobId: String): String = buildString {
        append("{\"app\":\"vokal-tts\",\"kind\":\"bangla-setup\",\"version\":1")
        append(",\"job_id\":").append(StudioJob.quote(jobId))
        append(",\"hf_token\":").append(StudioJob.quote(hfToken.trim()))
        append("}")
    }

    /** The setup's own page on Kaggle, to see its real state there. */
    fun kagglePage(username: String): String = "https://www.kaggle.com/code/${username.trim()}/$KERNEL_SLUG"

    /**
     * After this long in Kaggle's line without starting, the app asks once: keep waiting, or switch to
     * Colab (which usually gets a GPU at once).
     */
    const val COLAB_OFFER_MS = 10 * 60_000L

    /** True when the "keep waiting or switch to Colab?" question should show now. */
    fun shouldOfferColab(queuedSince: Long, now: Long, alreadyAnswered: Boolean): Boolean =
        !alreadyAnswered && now - queuedSince >= COLAB_OFFER_MS

    /** The same setup as a Colab notebook, opened straight from the app (main branch of the public repo). */
    const val COLAB_NOTEBOOK_URL =
        "https://colab.research.google.com/github/tankim-prio/Vokal-TTS/blob/main/studio/Vokal_Bangla_Voice_Setup.ipynb"

    /**
     * The Colab way is one tap in the app (copy the token and open Colab), then the owner runs the
     * notebook. Saved as step 1 of 2 ("started") so Home can show it and keep checking.
     */
    const val COLAB_STEPS = 2

    /** How often the app looks for the finished copy while the Colab way has started. */
    const val COLAB_CHECK_EVERY_MS = 60_000L

    /**
     * A file the setup uploads last, in the same commit as everything else: when it can be read, the
     * owner's copy is complete.
     */
    fun copyReadyUrl(repo: String): String = "https://huggingface.co/$repo/resolve/main/vokal/samples.json"

    /** After this long in Kaggle's line for a GPU, the app says so (the wait itself is normal). */
    const val LONG_QUEUE_MS = 30 * 60_000L

    /** The work itself (copy, samples, tests) takes about 25 minutes; this is its limit. */
    const val WORK_LIMIT_MS = 75 * 60_000L

    /** Waiting in line has no limit of its own, but the app stops following after this long. */
    const val MAX_TOTAL_MS = 12 * 60 * 60_000L

    /** True once a wait in line started at [queuedSince] counts as long. */
    fun isLongQueue(queuedSince: Long, now: Long): Boolean = now - queuedSince >= LONG_QUEUE_MS

    /**
     * Why the app should stop following the setup, or null to keep going. Only the working time
     * counts against the work limit ([workStartedAt] is 0 until Kaggle starts the script); time in
     * line for a GPU does not.
     */
    fun overdue(sentAt: Long, workStartedAt: Long, now: Long): Overdue? = when {
        workStartedAt > 0 && now - workStartedAt > WORK_LIMIT_MS -> Overdue.WORK_TOO_LONG
        now - sentAt > MAX_TOTAL_MS -> Overdue.WAITED_TOO_LONG
        else -> null
    }

    enum class Overdue { WORK_TOO_LONG, WAITED_TOO_LONG }

    fun isTestFile(name: String): Boolean =
        name.startsWith(TEST_PREFIX) && name.endsWith(".wav") && name.removePrefix(TEST_PREFIX).removeSuffix(".wav") in TESTS
}
