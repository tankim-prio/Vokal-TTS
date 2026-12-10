package io.github.tankimprio.voicestudio.ai

import io.github.tankimprio.voicestudio.domain.tts.KaggleQuota
import io.github.tankimprio.voicestudio.domain.tts.KaggleStudio
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Why a Kaggle call failed, in words the app can explain. */
enum class KaggleProblem { NO_INTERNET, WRONG_KEY, NOT_VERIFIED, QUOTA, BUSY, KAGGLE_ERROR }

class KaggleException(val problem: KaggleProblem, val detail: String = "") : Exception(detail.ifEmpty { problem.name })

data class KaggleOutputFile(val name: String, val url: String)

/**
 * The few Kaggle API calls the Studio needs, over HTTPS with the user's own key. Same endpoints as
 * Kaggle's official command-line tool (kagglesdk): save and run a script, read its status and its files.
 */
class KaggleClient {
    suspend fun check(account: KaggleAccount) {
        call(account, "ListKernels", KaggleStudio.checkBody(account.username))
    }

    /** Saves the script as a new version of a private notebook ("vokal-studio" by default) and starts it. */
    suspend fun push(
        account: KaggleAccount,
        script: String,
        slug: String = KaggleStudio.KERNEL_SLUG,
        title: String = KaggleStudio.KERNEL_TITLE,
    ) {
        val response = call(account, "SaveKernel", KaggleStudio.saveKernelBody(account.username, script, slug, title))
        val error = response.optString("error")
        if (error.isNotBlank()) throw KaggleException(classify(error), error.take(300))
    }

    suspend fun status(account: KaggleAccount, slug: String = KaggleStudio.KERNEL_SLUG): Pair<KaggleStudio.Status, String> {
        val response = call(account, "GetKernelSessionStatus", KaggleStudio.kernelBody(account.username, slug))
        return KaggleStudio.status(response.optString("status")) to response.optString("failureMessage")
    }

    suspend fun outputs(account: KaggleAccount, slug: String = KaggleStudio.KERNEL_SLUG): List<KaggleOutputFile> {
        val files = call(account, "ListKernelSessionOutput", KaggleStudio.outputBody(account.username, slug)).optJSONArray("files")
            ?: return emptyList()
        return (0 until files.length()).mapNotNull { i ->
            val file = files.optJSONObject(i) ?: return@mapNotNull null
            val name = file.optString("fileName")
            val url = file.optString("url")
            if (name.isBlank() || url.isBlank()) null else KaggleOutputFile(name, url)
        }
    }

    /**
     * The weekly GPU time (Kaggle's own quota statistics). Null when Kaggle does not answer it, so the
     * app simply shows nothing rather than a guess.
     */
    suspend fun quota(account: KaggleAccount): KaggleQuota? = try {
        val answer = call(account, "GetAcceleratorQuotaStatistics", "{}")
        answer.optJSONObject("gpuQuota")?.let {
            KaggleQuota.of(
                used = it.optString("timeUsed").takeIf { v -> v.isNotBlank() },
                reserved = it.optString("timeReserved").takeIf { v -> v.isNotBlank() },
                allowed = it.optString("totalTimeAllowed").takeIf { v -> v.isNotBlank() },
                refresh = answer.optString("quotaRefreshTime").takeIf { v -> v.isNotBlank() },
            )
        }
    } catch (e: KaggleException) {
        null
    }

    /** Deletes a private notebook. Best effort: used to remove the Bangla setup script, which held a token. */
    suspend fun delete(account: KaggleAccount, slug: String) {
        call(account, "DeleteKernel", KaggleStudio.deleteBody(account.username, slug))
    }

    suspend fun download(account: KaggleAccount, file: KaggleOutputFile, target: File, maxBytes: Long) =
        withContext(Dispatchers.IO) {
            var url = file.url
            var hops = 0
            while (true) {
                if (!KaggleStudio.isSafeDownload(url)) throw KaggleException(KaggleProblem.KAGGLE_ERROR, "Unsafe download address")
                val connection = open(url)
                // Redirects are followed by hand, so the key goes only to Kaggle itself and never to the
                // file store a signed link points to.
                connection.instanceFollowRedirects = false
                if (KaggleStudio.sendsKey(url)) {
                    connection.setRequestProperty("Authorization", KaggleStudio.authorization(account.username, account.key))
                }
                try {
                    val code = connection.responseCode
                    if (code in 300..399) {
                        val next = connection.getHeaderField("Location")
                        if (next.isNullOrBlank() || ++hops > 5) throw KaggleException(KaggleProblem.KAGGLE_ERROR, "Download failed ($code)")
                        url = URL(URL(url), next).toString()
                        continue
                    }
                    if (code !in 200..299) throw KaggleException(KaggleProblem.KAGGLE_ERROR, "Download failed ($code)")
                    connection.inputStream.use { input ->
                        target.outputStream().use { out ->
                            val buffer = ByteArray(64 * 1024)
                            var total = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                total += read
                                if (total > maxBytes) throw KaggleException(KaggleProblem.KAGGLE_ERROR, "File too large")
                                out.write(buffer, 0, read)
                            }
                        }
                    }
                    return@withContext
                } catch (e: IOException) {
                    throw KaggleException(KaggleProblem.NO_INTERNET)
                } finally {
                    connection.disconnect()
                }
            }
        }

    private suspend fun call(account: KaggleAccount, method: String, body: String): JSONObject =
        withContext(Dispatchers.IO) {
            val connection = open(KaggleStudio.API + method)
            try {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("Accept", "application/json")
                connection.setRequestProperty("Authorization", KaggleStudio.authorization(account.username, account.key))
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val text = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = try {
                    JSONObject(text.ifBlank { "{}" })
                } catch (e: Exception) {
                    JSONObject()
                }
                val message = json.optString("message").ifBlank { json.optString("error") }
                when {
                    code == 401 -> throw KaggleException(KaggleProblem.WRONG_KEY, message)
                    // Kaggle limits how often its API is called; waiting a little fixes it.
                    code == 429 -> throw KaggleException(KaggleProblem.BUSY, message)
                    code == 403 -> throw KaggleException(classify(message).takeIf { it != KaggleProblem.KAGGLE_ERROR } ?: KaggleProblem.WRONG_KEY, message)
                    code !in 200..299 -> throw KaggleException(classify(message), message.ifBlank { "Kaggle answered $code" })
                }
                json
            } catch (e: IOException) {
                throw KaggleException(KaggleProblem.NO_INTERNET)
            } finally {
                connection.disconnect()
            }
        }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
        }

    private fun classify(message: String): KaggleProblem {
        val text = message.lowercase()
        return when {
            "phone" in text || "verif" in text -> KaggleProblem.NOT_VERIFIED
            "quota" in text || "limit" in text -> KaggleProblem.QUOTA
            "unauthenticated" in text || "permission" in text || "credential" in text -> KaggleProblem.WRONG_KEY
            else -> KaggleProblem.KAGGLE_ERROR
        }
    }
}
