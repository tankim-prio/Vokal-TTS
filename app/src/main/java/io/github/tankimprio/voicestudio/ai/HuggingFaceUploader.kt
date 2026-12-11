package io.github.tankimprio.voicestudio.ai

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Puts the user's recordings into a PRIVATE dataset in their own Hugging Face account, with the
 * Hub's documented upload steps (Git LFS batch, then one commit). Nothing goes anywhere else.
 */
class HuggingFaceUploader {
    /** Creates the private dataset; an existing one (from an earlier try) is reused. */
    suspend fun createPrivateDataset(token: String, repo: String) = withContext(Dispatchers.IO) {
        val (owner, name) = repo.split('/', limit = 2)
        val body = JSONObject().put("type", "dataset").put("name", name).put("private", true)
        if (owner.isBlank()) throw KaggleException(KaggleProblem.KAGGLE_ERROR, "Hugging Face: no user name")
        val code = send("POST", "$HUB/api/repos/create", token, "application/json", body.toString().toByteArray()).first
        if (code != 200 && code != 409) fail(code, "create the private recordings folder")
    }

    /**
     * Uploads [files] (path in the dataset to the file on this phone) and [texts] (small files) in one
     * commit. [onProgress] receives how many files are done, counted for real.
     */
    suspend fun upload(
        token: String,
        repo: String,
        files: Map<String, File>,
        texts: Map<String, String>,
        message: String,
        onProgress: (done: Int, total: Int) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val hashes = files.mapValues { (_, file) -> sha256(file) }
        var done = 0
        for ((path, file) in files) {
            coroutineContext.ensureActive()
            uploadLfs(token, repo, file, hashes.getValue(path))
            onProgress(++done, files.size)
        }
        val lines = StringBuilder()
        lines.append(JSONObject().put("key", "header").put("value", JSONObject().put("summary", message)).toString()).append('\n')
        for ((path, file) in files) {
            val value = JSONObject().put("path", path).put("algo", "sha256").put("oid", hashes.getValue(path)).put("size", file.length())
            lines.append(JSONObject().put("key", "lfsFile").put("value", value).toString()).append('\n')
        }
        for ((path, content) in texts) {
            val encoded = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            val value = JSONObject().put("path", path).put("encoding", "base64").put("content", encoded)
            lines.append(JSONObject().put("key", "file").put("value", value).toString()).append('\n')
        }
        val (code, _) = send("POST", "$HUB/api/datasets/$repo/commit/main", token, "application/x-ndjson", lines.toString().toByteArray())
        if (code !in 200..299) fail(code, "save the recordings")
    }

    /** Deletes the dataset with everything in it (recordings and cleaned copies). */
    suspend fun deleteDataset(token: String, repo: String): Boolean = withContext(Dispatchers.IO) {
        val name = repo.substringAfter('/')
        val body = JSONObject().put("type", "dataset").put("name", name).toString().toByteArray()
        val code = send("DELETE", "$HUB/api/repos/delete", token, "application/json", body).first
        code in 200..299 || code == 404
    }

    private fun uploadLfs(token: String, repo: String, file: File, oid: String) {
        val request = JSONObject()
            .put("operation", "upload")
            .put("transfers", JSONArray().put("basic"))
            .put("hash_algo", "sha256")
            .put("objects", JSONArray().put(JSONObject().put("oid", oid).put("size", file.length())))
        val (code, text) = send(
            "POST", "$HUB/datasets/$repo.git/info/lfs/objects/batch", token, "application/vnd.git-lfs+json",
            request.toString().toByteArray(), accept = "application/vnd.git-lfs+json",
        )
        if (code !in 200..299) fail(code, "prepare an upload")
        val item = JSONObject(text).getJSONArray("objects").getJSONObject(0)
        item.optJSONObject("error")?.let { throw KaggleException(KaggleProblem.KAGGLE_ERROR, "Hugging Face: " + it.optString("message")) }
        val actions = item.optJSONObject("actions") ?: return // already stored
        val upload = actions.optJSONObject("upload") ?: return
        val put = open(upload.getString("href"))
        try {
            put.requestMethod = "PUT"
            put.doOutput = true
            put.setFixedLengthStreamingMode(file.length())
            upload.optJSONObject("header")?.let { header -> header.keys().forEach { put.setRequestProperty(it, header.getString(it)) } }
            put.outputStream.use { out -> file.inputStream().use { it.copyTo(out, 64 * 1024) } }
            if (put.responseCode !in 200..299) fail(put.responseCode, "upload a recording")
        } catch (e: IOException) {
            throw KaggleException(KaggleProblem.NO_INTERNET)
        } finally {
            put.disconnect()
        }
        actions.optJSONObject("verify")?.takeIf { it.optString("href").startsWith("$HUB/") }?.let { verify ->
            val body = JSONObject().put("oid", oid).put("size", file.length()).toString().toByteArray()
            val code2 = send("POST", verify.getString("href"), token, "application/vnd.git-lfs+json", body).first
            if (code2 !in 200..299) fail(code2, "check an upload")
        }
    }

    /** Sends a request with the token (only ever to huggingface.co) and returns the code and body. */
    private fun send(
        method: String,
        url: String,
        token: String,
        type: String,
        body: ByteArray,
        accept: String = "application/json",
    ): Pair<Int, String> {
        require(url.startsWith("$HUB/")) { "The token is only sent to Hugging Face" }
        val connection = open(url)
        return try {
            connection.requestMethod = method
            connection.doOutput = true
            connection.setRequestProperty("Authorization", "Bearer ${token.trim()}")
            connection.setRequestProperty("Content-Type", type)
            connection.setRequestProperty("Accept", accept)
            connection.setFixedLengthStreamingMode(body.size)
            connection.outputStream.use { it.write(body) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            code to (stream?.bufferedReader()?.use { it.readText().take(MAX_ANSWER) } ?: "")
        } catch (e: IOException) {
            throw KaggleException(KaggleProblem.NO_INTERNET)
        } finally {
            connection.disconnect()
        }
    }

    private fun fail(code: Int, what: String): Nothing = throw KaggleException(
        if (code == 401 || code == 403) KaggleProblem.WRONG_KEY else KaggleProblem.KAGGLE_ERROR,
        "Hugging Face could not $what ($code).",
    )

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 120_000
        }

    private companion object {
        const val HUB = "https://huggingface.co"
        const val MAX_ANSWER = 200_000
    }
}
