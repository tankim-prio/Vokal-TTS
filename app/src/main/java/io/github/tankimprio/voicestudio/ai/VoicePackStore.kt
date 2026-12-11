package io.github.tankimprio.voicestudio.ai

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import io.github.tankimprio.voicestudio.data.db.SpeechDao
import io.github.tankimprio.voicestudio.data.db.VoicePackEntity
import io.github.tankimprio.voicestudio.domain.tts.ArchivePaths
import io.github.tankimprio.voicestudio.domain.tts.LayoutResult
import io.github.tankimprio.voicestudio.domain.tts.TextLanguage
import io.github.tankimprio.voicestudio.domain.tts.VoiceLanguage
import io.github.tankimprio.voicestudio.domain.tts.VoiceNaming
import io.github.tankimprio.voicestudio.domain.tts.VoicePackDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

/** A voice with a readable title and the language it reads. */
data class VoiceItem(val pack: VoicePackEntity, val title: String, val language: VoiceLanguage, val region: String?)

/** Why an import did not produce a usable voice. */
enum class ImportProblem { NOT_AN_ARCHIVE, TOO_LARGE, NOT_ENOUGH_SPACE, NO_MODEL, SEVERAL_MODELS, NO_TOKENS, CANNOT_LOAD, FAILED }

sealed interface ImportResult {
    data class Imported(val pack: VoicePackEntity) : ImportResult
    data class Problem(val problem: ImportProblem) : ImportResult
}

/**
 * Imports voice files chosen by the user (Storage Access Framework, no storage permission) into
 * private storage: files/voice-packs/<folder>. Accepts .zip, .tar.bz2 and .tar.gz packages of a
 * sherpa-onnx VITS/Piper voice. A voice is kept only if the engine can really load it.
 */
class VoicePackStore(
    private val filesDir: File,
    private val dao: SpeechDao,
    private val engine: SpeechEngine,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val root get() = File(filesDir, ROOT)

    fun observe(): Flow<List<VoicePackEntity>> = dao.observeVoicePacks()

    private val languageCache = java.util.concurrent.ConcurrentHashMap<Long, VoiceLanguage>()

    /** Voices with friendly names; the language comes from the file name or, failing that, the voice's letters. */
    fun observeItems(): Flow<List<VoiceItem>> = dao.observeVoicePacks().map { packs ->
        packs.map { pack ->
            val description = VoiceNaming.describe(pack.name)
            // The original package and model names keep the language even after the user renames a voice.
            val fromNames = VoiceNaming.languageFromNames(pack.name, pack.modelPath.substringBefore('/'), pack.modelPath)
            val language = if (fromNames != VoiceLanguage.OTHER) {
                fromNames
            } else {
                languageCache.getOrPut(pack.id) { detectFromTokens(pack) }
            }
            // The user's own trained voices keep the name they gave them and come first.
            if (pack.voiceProfileId != null) {
                VoiceItem(pack, pack.name, language, null)
            } else {
                VoiceItem(pack, description.displayName, language, description.region)
            }
        }.sortedByDescending { it.pack.voiceProfileId != null }
    }.flowOn(Dispatchers.IO)

    private fun detectFromTokens(pack: VoicePackEntity): VoiceLanguage = try {
        files(pack).tokens.bufferedReader().use { reader ->
            if (TextLanguage.tokensAreBangla(reader.lineSequence())) VoiceLanguage.BANGLA else VoiceLanguage.OTHER
        }
    } catch (e: IOException) {
        VoiceLanguage.OTHER
    }

    suspend fun find(id: Long): VoicePackEntity? = dao.voicePack(id)

    fun files(pack: VoicePackEntity): VoiceFiles {
        val folder = File(root, pack.folder)
        return VoiceFiles(
            model = File(folder, pack.modelPath),
            tokens = File(folder, pack.tokensPath),
            lexicon = pack.lexiconPath?.let { File(folder, it) },
            espeakData = pack.espeakDataPath?.let { File(folder, it) },
        )
    }

    suspend fun import(resolver: ContentResolver, uri: Uri, profileId: Long? = null): ImportResult {
        val displayName = withContext(Dispatchers.IO) { displayName(resolver, uri) } ?: DEFAULT_NAME
        return importFrom(displayName, profileId) { resolver.openInputStream(uri) }
    }

    /** Imports a package made by the app itself (the user's offline voice), named [name] and linked to its voice. */
    suspend fun importFile(file: File, name: String, profileId: Long): ImportResult =
        importFrom(name, profileId) { file.inputStream() }

    private suspend fun importFrom(displayName: String, profileId: Long?, open: () -> InputStream?): ImportResult {
        if (root.apply { mkdirs() }.usableSpace < MIN_FREE_BYTES) return ImportResult.Problem(ImportProblem.NOT_ENOUGH_SPACE)
        val folderName = UUID.randomUUID().toString()
        val target = File(root, folderName)
        try {
            val extracted = withContext(Dispatchers.IO) {
                val input = open() ?: return@withContext null
                input.use { extract(BufferedInputStream(it), target) }
            } ?: return fail(target, ImportProblem.FAILED)
            if (extracted.isEmpty()) return fail(target, ImportProblem.NOT_AN_ARCHIVE)

            val layout = when (val result = VoicePackDetector.detect(extracted)) {
                is LayoutResult.Found -> result.layout
                LayoutResult.NoModel -> return fail(target, ImportProblem.NO_MODEL)
                LayoutResult.SeveralModels -> return fail(target, ImportProblem.SEVERAL_MODELS)
                LayoutResult.NoTokens -> return fail(target, ImportProblem.NO_TOKENS)
            }
            val files = VoiceFiles(
                model = File(target, layout.model),
                tokens = File(target, layout.tokens),
                lexicon = layout.lexicon?.let { File(target, it) },
                espeakData = layout.espeakDataDir?.let { File(target, it) },
            )
            val info = try {
                engine.probe(files)
            } catch (e: EngineException) {
                return fail(target, ImportProblem.CANNOT_LOAD)
            }
            val pack = VoicePackEntity(
                name = if (profileId != null) displayName.trim().take(NAME_MAX) else cleanName(displayName),
                folder = folderName,
                modelPath = layout.model,
                tokensPath = layout.tokens,
                lexiconPath = layout.lexicon,
                espeakDataPath = layout.espeakDataDir,
                sampleRate = info.sampleRate,
                numSpeakers = info.numSpeakers,
                sizeBytes = withContext(Dispatchers.IO) { target.walkBottomUp().filter { it.isFile }.sumOf { it.length() } },
                voiceProfileId = profileId,
                importedAt = now(),
            )
            val id = dao.insertVoicePack(pack)
            return ImportResult.Imported(pack.copy(id = id))
        } catch (e: TooLargeException) {
            return fail(target, ImportProblem.TOO_LARGE)
        } catch (e: IOException) {
            return fail(target, if (root.usableSpace < MIN_FREE_BYTES) ImportProblem.NOT_ENOUGH_SPACE else ImportProblem.NOT_AN_ARCHIVE)
        }
    }

    suspend fun rename(id: Long, name: String) = dao.renameVoicePack(id, name.trim().take(NAME_MAX).ifEmpty { DEFAULT_NAME })

    suspend fun delete(pack: VoicePackEntity) {
        engine.unload()
        languageCache.remove(pack.id)
        dao.deleteVoicePack(pack.id)
        withContext(Dispatchers.IO) { File(root, pack.folder).deleteRecursively() }
    }

    private suspend fun fail(target: File, problem: ImportProblem): ImportResult {
        withContext(Dispatchers.IO) { target.deleteRecursively() }
        return ImportResult.Problem(problem)
    }

    /** Extracts the archive safely and returns the relative paths of the extracted files. */
    private fun extract(input: BufferedInputStream, target: File): List<String> {
        input.mark(MAGIC_BYTES)
        val magic = ByteArray(MAGIC_BYTES)
        val read = input.read(magic)
        input.reset()
        if (read < 3) return emptyList()
        val written = mutableListOf<String>()
        val budget = Budget()
        when {
            magic[0] == 'P'.code.toByte() && magic[1] == 'K'.code.toByte() -> ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (!entry.isDirectory) write(zip, entry.name, target, budget, written)
                }
            }
            magic[0] == 'B'.code.toByte() && magic[1] == 'Z'.code.toByte() && magic[2] == 'h'.code.toByte() ->
                readTar(BZip2CompressorInputStream(input), target, budget, written)
            (magic[0].toInt() and 0xFF) == GZIP_1 && (magic[1].toInt() and 0xFF) == GZIP_2 -> readTar(GZIPInputStream(input), target, budget, written)
            else -> return emptyList()
        }
        return written
    }

    private fun readTar(stream: InputStream, target: File, budget: Budget, written: MutableList<String>) {
        TarArchiveInputStream(stream).use { tar ->
            while (true) {
                val entry = tar.nextEntry ?: break
                if (entry.isFile) write(tar, entry.name, target, budget, written)
            }
        }
    }

    private fun write(input: InputStream, name: String, target: File, budget: Budget, written: MutableList<String>) {
        val relative = ArchivePaths.safeRelative(name) ?: return
        val file = File(target, relative)
        // Second guard against path tricks: the canonical path must stay inside the target folder.
        if (!file.canonicalPath.startsWith(target.canonicalPath + File.separator)) return
        if (++budget.files > MAX_FILES) throw TooLargeException()
        file.parentFile?.mkdirs()
        file.outputStream().use { out ->
            val buffer = ByteArray(BUFFER)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                budget.bytes += n
                if (budget.bytes > MAX_BYTES) throw TooLargeException()
                out.write(buffer, 0, n)
            }
        }
        written += relative
    }

    private fun displayName(resolver: ContentResolver, uri: Uri): String? =
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    private class Budget(var files: Int = 0, var bytes: Long = 0)

    private class TooLargeException : IOException()

    companion object {
        const val ROOT = "voice-packs"
        const val DEFAULT_NAME = "Voice"
        const val NAME_MAX = 60
        private const val MAGIC_BYTES = 4
        private const val GZIP_1 = 0x1f
        private const val GZIP_2 = 0x8b
        private const val BUFFER = 64 * 1024
        private const val MAX_FILES = 20_000
        private const val MAX_BYTES = 1_500L * 1024 * 1024
        private const val MIN_FREE_BYTES = 300L * 1024 * 1024

        /** "vits-piper-en_US-amy-low.tar.bz2" → "vits-piper-en_US-amy-low". */
        fun cleanName(fileName: String): String {
            val lower = fileName.lowercase()
            val suffix = listOf(".tar.bz2", ".tar.gz", ".tgz", ".zip").firstOrNull { lower.endsWith(it) }
            val base = if (suffix != null) fileName.dropLast(suffix.length) else fileName
            return base.trim().take(NAME_MAX).ifEmpty { DEFAULT_NAME }
        }
    }
}
