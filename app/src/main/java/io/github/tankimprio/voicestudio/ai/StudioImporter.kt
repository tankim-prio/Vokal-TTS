package io.github.tankimprio.voicestudio.ai

import android.content.ContentResolver
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import io.github.tankimprio.voicestudio.data.db.GenerationEntity
import io.github.tankimprio.voicestudio.data.db.SpeechDao
import io.github.tankimprio.voicestudio.domain.tts.StudioFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID

/** Why a Studio audio file could not be added. */
enum class StudioImportProblem { NOT_AUDIO, TOO_LARGE, STORAGE }

class StudioImportException(val problem: StudioImportProblem) : Exception(problem.name)

/**
 * Adds audio made in the free Colab Studio (or any audio file the user picks) to the History, so it
 * can be played, saved and shared like speech made on the phone. The file is copied into private
 * storage; nothing is uploaded.
 */
class StudioImporter(
    private val filesDir: File,
    private val cacheDir: File,
    private val dao: SpeechDao,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend fun import(resolver: ContentResolver, uri: Uri, script: String): GeneratedSpeech = withContext(Dispatchers.IO) {
        val displayName = displayName(resolver, uri)
        val extension = StudioFile.extensionOf(displayName)
            ?: StudioFile.extensionForMime(resolver.getType(uri))
            ?: throw StudioImportException(StudioImportProblem.NOT_AUDIO)
        store(displayName, extension, script) { resolver.openInputStream(uri) }
    }

    /** Audio already downloaded by the app (Kaggle Studio). The file is moved into History. */
    suspend fun importFile(file: File, displayName: String, script: String): GeneratedSpeech = withContext(Dispatchers.IO) {
        val extension = StudioFile.extensionOf(displayName) ?: throw StudioImportException(StudioImportProblem.NOT_AUDIO)
        try {
            store(displayName, extension, script) { file.inputStream() }
        } finally {
            file.delete()
        }
    }

    private suspend fun store(
        displayName: String?,
        extension: String,
        script: String,
        open: () -> InputStream?,
    ): GeneratedSpeech {
        val temp = File(cacheDir, "studio-${UUID.randomUUID()}.$extension")
        try {
            val input = open() ?: throw StudioImportException(StudioImportProblem.STORAGE)
            input.use { source ->
                temp.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = source.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > StudioFile.MAX_BYTES) throw StudioImportException(StudioImportProblem.TOO_LARGE)
                        out.write(buffer, 0, read)
                    }
                }
            }
            val (durationMs, sampleRate) = measure(temp)
            if (durationMs <= 0) throw StudioImportException(StudioImportProblem.NOT_AUDIO)
            val outputs = File(filesDir, SpeechGenerator.OUTPUTS).apply { mkdirs() }
            val target = File(outputs, "studio-${UUID.randomUUID()}.$extension")
            if (!temp.renameTo(target)) {
                temp.copyTo(target)
                temp.delete()
            }
            val generation = GenerationEntity(
                text = script.trim().ifEmpty { displayName ?: target.name }.take(SpeechGenerator.HISTORY_TEXT_MAX),
                voicePackId = null,
                voiceName = StudioFile.voiceName(displayName),
                speakerId = 0,
                speed = 1f,
                fileName = target.name,
                durationMs = durationMs,
                sampleRate = sampleRate,
                createdAt = now(),
            )
            val id = dao.insertGeneration(generation)
            return GeneratedSpeech(generation.copy(id = id), target)
        } catch (e: IOException) {
            temp.delete()
            throw StudioImportException(StudioImportProblem.STORAGE)
        } catch (e: SecurityException) {
            temp.delete()
            throw StudioImportException(StudioImportProblem.STORAGE)
        } catch (e: Throwable) {
            temp.delete()
            throw e
        }
    }

    private fun displayName(resolver: ContentResolver, uri: Uri): String? = try {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (e: Exception) {
        null
    }

    /** Duration in ms (0 when the file is not playable audio) and sample rate (0 when unknown). */
    private fun measure(file: File): Pair<Long, Int> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val rate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 0
            } else {
                0
            }
            if (hasAudio) duration to rate else 0L to 0
        } catch (e: RuntimeException) {
            0L to 0
        } finally {
            try {
                retriever.release()
            } catch (e: Exception) {
                // Nothing more to free.
            }
        }
    }
}
