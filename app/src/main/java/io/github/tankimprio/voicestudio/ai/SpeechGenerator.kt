package io.github.tankimprio.voicestudio.ai

import io.github.tankimprio.voicestudio.audio.WavFormat
import io.github.tankimprio.voicestudio.data.db.GenerationEntity
import io.github.tankimprio.voicestudio.data.db.SpeechDao
import io.github.tankimprio.voicestudio.data.db.VoicePackEntity
import io.github.tankimprio.voicestudio.domain.tts.DeliveryScript
import io.github.tankimprio.voicestudio.domain.tts.Pcm
import io.github.tankimprio.voicestudio.domain.tts.TextChunker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID

/** A finished, saved generation, plus any tags the voice could not perform. */
data class GeneratedSpeech(val generation: GenerationEntity, val file: File, val ignoredTags: List<String> = emptyList())

/**
 * Turns a script into a WAV file with a chosen voice, piece by piece (real progress), then saves
 * it to files/outputs and records it in the history. Nothing leaves the phone.
 */
class SpeechGenerator(
    private val filesDir: File,
    private val cacheDir: File,
    private val engine: SpeechEngine,
    private val voices: VoicePackStore,
    private val dao: SpeechDao,
    private val now: () -> Long = System::currentTimeMillis,
) {
    val outputDir: File get() = File(filesDir, OUTPUTS)

    fun observeHistory(): Flow<List<GenerationEntity>> = dao.observeGenerations()

    fun fileOf(generation: GenerationEntity) = File(outputDir, generation.fileName)

    suspend fun find(id: Long): GenerationEntity? = dao.generation(id)

    /**
     * @param onProgress pieces finished and total pieces.
     * @throws EngineException when the voice cannot be used.
     */
    suspend fun generate(
        pack: VoicePackEntity,
        text: String,
        speakerId: Int,
        speed: Float,
        expressiveness: Float,
        onProgress: (done: Int, total: Int) -> Unit,
    ): GeneratedSpeech {
        val parsed = DeliveryScript.parse(text)
        // Each piece: text, speed factor, volume and the silence before it.
        val pieces = parsed.segments.flatMap { segment ->
            val parts = TextChunker.split(segment.text)
            if (parts.isEmpty()) {
                listOf(Piece("", segment.speedFactor, segment.volume, segment.pauseBeforeMs))
            } else {
                parts.mapIndexed { i, part ->
                    Piece(part, segment.speedFactor, segment.volume, if (i == 0) segment.pauseBeforeMs else 0)
                }
            }
        }
        require(pieces.any { it.text.isNotEmpty() }) { "Nothing to read" }
        val files = voices.files(pack)
        val temp = File(cacheDir, "generating-${UUID.randomUUID()}.wav")
        var sampleRate = pack.sampleRate
        var samples = 0L
        try {
            withContext(Dispatchers.IO) {
                RandomAccessFile(temp, "rw").use { out ->
                    out.setLength(0)
                    out.write(ByteArray(WavFormat.HEADER_BYTES))
                    onProgress(0, pieces.size)
                    pieces.forEachIndexed { index, piece ->
                        ensureActive()
                        val gapMs = piece.pauseBeforeMs + if (index > 0) PAUSE_MS else 0
                        if (gapMs > 0 && samples > 0) {
                            val gap = Pcm.toLittleEndianBytes(Pcm.toPcm16(Pcm.silence(sampleRate, gapMs)))
                            out.write(gap)
                            samples += gap.size / 2
                        }
                        if (piece.text.isNotEmpty()) {
                            val pieceSpeed = (speed * piece.speedFactor).coerceIn(0.3f, 3f)
                            val (audio, rate) = engine.generate(
                                pack.id.toString(), files, piece.text, speakerId, pieceSpeed, expressiveness,
                            )
                            sampleRate = rate
                            if (piece.volume != 1f) for (i in audio.indices) audio[i] *= piece.volume
                            out.write(Pcm.toLittleEndianBytes(Pcm.toPcm16(audio)))
                            samples += audio.size
                        }
                        onProgress(index + 1, pieces.size)
                    }
                    out.seek(0)
                    out.write(WavFormat.header(sampleRate, samples * 2))
                }
            }
            val fileName = "${UUID.randomUUID()}.wav"
            val target = File(outputDir.apply { mkdirs() }, fileName)
            withContext(Dispatchers.IO) {
                if (!temp.renameTo(target)) {
                    temp.copyTo(target)
                    temp.delete()
                }
            }
            val generation = GenerationEntity(
                text = text.take(HISTORY_TEXT_MAX),
                voicePackId = pack.id,
                voiceName = pack.name,
                speakerId = speakerId,
                speed = speed,
                fileName = fileName,
                durationMs = Pcm.durationMillis(samples, sampleRate),
                sampleRate = sampleRate,
                createdAt = now(),
            )
            val id = dao.insertGeneration(generation)
            return GeneratedSpeech(generation.copy(id = id), target, parsed.unsupportedTags)
        } catch (e: Throwable) {
            // Cancelled or failed: never leave half-written audio behind.
            temp.delete()
            throw e
        }
    }

    suspend fun delete(generation: GenerationEntity) {
        dao.deleteGeneration(generation.id)
        withContext(Dispatchers.IO) { fileOf(generation).delete() }
    }

    private data class Piece(val text: String, val speedFactor: Float, val volume: Float, val pauseBeforeMs: Int)

    companion object {
        const val OUTPUTS = "outputs"
        const val PAUSE_MS = 250
        const val HISTORY_TEXT_MAX = 20_000
    }
}
