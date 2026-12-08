package io.github.tankimprio.voicestudio.domain.tts

import java.util.Base64

/**
 * Rules for running the Studio on the user's own free Kaggle account through Kaggle's official API
 * (the same calls the Kaggle command-line tool makes). Pure Kotlin, so it is unit-tested.
 */
object KaggleStudio {
    const val API = "https://api.kaggle.com/v1/kernels.KernelsApiService/"
    const val KERNEL_SLUG = "vokal-studio"

    /** Kaggle derives the slug from the title, so they must match. */
    const val KERNEL_TITLE = "Vokal Studio"
    const val PLACEHOLDER = "__VOKAL_JOB__"
    const val REPORT_FILE = "vokal-report.json"

    /** Web pages the setup screen opens. */
    const val SIGN_UP_URL = "https://www.kaggle.com/account/login?phase=startRegisterTab"
    const val SETTINGS_URL = "https://www.kaggle.com/settings"

    /** Kaggle's page for creating API tokens (linked from kaggle.com/docs/api). */
    const val API_TOKENS_URL = "https://www.kaggle.com/settings/api"

    enum class Status { QUEUED, RUNNING, COMPLETE, ERROR, CANCELLED, UNKNOWN }

    /**
     * Kaggle answers with names such as "RUNNING" (sometimes with a "KERNEL_WORKER_STATUS_" prefix).
     * QUEUED is Kaggle's default value (0), and Kaggle leaves default values out of its answer, so a
     * successful answer without a status means the script is waiting in line for a GPU.
     */
    fun status(raw: String?): Status {
        val name = raw?.trim()?.uppercase().orEmpty()
        return when {
            name.isEmpty() -> Status.QUEUED
            name.endsWith("QUEUED") || name.endsWith("NEW_SCRIPT") -> Status.QUEUED
            name.endsWith("RUNNING") -> Status.RUNNING
            name.endsWith("COMPLETE") -> Status.COMPLETE
            name.endsWith("ERROR") -> Status.ERROR
            name.contains("CANCEL") -> Status.CANCELLED
            else -> Status.UNKNOWN
        }
    }

    /** New API tokens (KGAT_…) are sent as a Bearer token, older keys with the username. */
    fun authorization(username: String, key: String): String {
        val token = key.trim()
        return if (token.startsWith("KGAT_")) {
            "Bearer $token"
        } else {
            "Basic " + Base64.getEncoder().encodeToString("${username.trim()}:$token".toByteArray(Charsets.UTF_8))
        }
    }

    /** Usernames are letters, digits and hyphens; keys are long letters and digits. */
    fun looksValid(username: String, key: String): Boolean =
        Regex("[A-Za-z0-9-]{3,40}").matches(username.trim()) && Regex("[A-Za-z0-9_]{20,200}").matches(key.trim())

    /** The runner script with the Studio file built in (Base64, so any text is safe). */
    fun script(template: String, jobJson: String): String {
        require(template.split(PLACEHOLDER).size == 2) { "The runner must contain the job placeholder once" }
        val encoded = Base64.getEncoder().encodeToString(jobJson.toByteArray(Charsets.UTF_8))
        return template.replace(PLACEHOLDER, encoded)
    }

    fun saveKernelBody(username: String, script: String, slug: String = KERNEL_SLUG, title: String = KERNEL_TITLE): String =
        buildString {
            append("{\"slug\":").append(StudioJob.quote("${username.trim()}/$slug"))
            append(",\"newTitle\":").append(StudioJob.quote(title))
            append(",\"text\":").append(StudioJob.quote(script))
            append(",\"language\":\"python\",\"kernelType\":\"script\"")
            append(",\"isPrivate\":true,\"enableGpu\":true,\"enableInternet\":true")
            append(",\"datasetDataSources\":[],\"kernelDataSources\":[],\"competitionDataSources\":[]")
            append(",\"modelDataSources\":[],\"categoryIds\":[]}")
        }

    fun kernelBody(username: String, slug: String = KERNEL_SLUG): String =
        "{\"userName\":${StudioJob.quote(username.trim())},\"kernelSlug\":${StudioJob.quote(slug)}}"

    fun outputBody(username: String, slug: String = KERNEL_SLUG): String =
        "{\"userName\":${StudioJob.quote(username.trim())},\"kernelSlug\":${StudioJob.quote(slug)},\"pageSize\":50}"

    /** Deletes a finished private script (the Bangla setup removes its own, which held a token). */
    fun deleteBody(username: String, slug: String): String = kernelBody(username, slug)

    /** Output files must come over HTTPS; Kaggle's own hosts get the key, other hosts (signed links) never do. */
    fun isSafeDownload(url: String): Boolean = url.startsWith("https://")

    fun sendsKey(url: String): Boolean {
        val host = url.removePrefix("https://").substringBefore('/').substringBefore(':').lowercase()
        return host == "kaggle.com" || host.endsWith(".kaggle.com")
    }

    fun checkBody(username: String): String = "{\"user\":${StudioJob.quote(username.trim())},\"pageSize\":1}"
}
