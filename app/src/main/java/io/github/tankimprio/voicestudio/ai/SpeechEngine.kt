package io.github.tankimprio.voicestudio.ai

import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** The files of one voice on disk. */
data class VoiceFiles(val model: File, val tokens: File, val lexicon: File?, val espeakData: File?)

/** What loading a voice revealed about it. */
data class VoiceInfo(val sampleRate: Int, val numSpeakers: Int)

class EngineException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Runs VITS / Piper voices on the phone through sherpa-onnx and ONNX Runtime (CPU only, offline).
 * Keeps at most one voice in memory; all work happens off the main thread, one request at a time.
 */
class SpeechEngine {
    private val mutex = Mutex()
    private var loadedKey: String? = null
    private var loaded: OfflineTts? = null

    /** Loads a voice once to check it works and read its sample rate and speaker count. */
    suspend fun probe(files: VoiceFiles): VoiceInfo = mutex.withLock {
        withContext(Dispatchers.Default) {
            val tts = create(files)
            try {
                VoiceInfo(sampleRate = tts.sampleRate(), numSpeakers = tts.numSpeakers().coerceAtLeast(1))
            } finally {
                tts.release()
            }
        }
    }

    /**
     * Generates speech for one piece of text.
     * @return float samples in −1…1 and the sample rate.
     */
    suspend fun generate(key: String, files: VoiceFiles, text: String, speakerId: Int, speed: Float): Pair<FloatArray, Int> =
        mutex.withLock {
            withContext(Dispatchers.Default) {
                val tts = obtain(key, files)
                val audio = try {
                    tts.generate(text, speakerId, speed)
                } catch (e: Throwable) {
                    throw EngineException("Generation failed", e)
                }
                audio.samples to audio.sampleRate
            }
        }

    /** Frees the loaded voice, e.g. before deleting it or when memory is low. */
    suspend fun unload() = mutex.withLock { releaseLoaded() }

    private fun obtain(key: String, files: VoiceFiles): OfflineTts {
        loaded?.let { if (loadedKey == key) return it }
        releaseLoaded()
        return create(files).also {
            loaded = it
            loadedKey = key
        }
    }

    private fun releaseLoaded() {
        loaded?.release()
        loaded = null
        loadedKey = null
    }

    private fun create(files: VoiceFiles): OfflineTts {
        val config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = files.model.absolutePath,
                    lexicon = files.lexicon?.absolutePath ?: "",
                    tokens = files.tokens.absolutePath,
                    dataDir = files.espeakData?.absolutePath ?: "",
                ),
                numThreads = THREADS,
                debug = false,
                provider = "cpu",
            ),
        )
        return try {
            // A null AssetManager makes sherpa-onnx read the files from private storage.
            OfflineTts(null, config)
        } catch (e: Throwable) {
            // UnsatisfiedLinkError (unsupported processor) or IllegalArgumentException (invalid voice).
            throw EngineException("Voice could not be loaded", e)
        }
    }

    private companion object {
        /** Two threads keep older phones responsive while generating. */
        val THREADS = minOf(2, Runtime.getRuntime().availableProcessors()).coerceAtLeast(1)
    }
}
