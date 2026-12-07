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

    fun isTestFile(name: String): Boolean =
        name.startsWith(TEST_PREFIX) && name.endsWith(".wav") && name.removePrefix(TEST_PREFIX).removeSuffix(".wav") in TESTS
}
