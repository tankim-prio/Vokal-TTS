package io.github.tankimprio.voicestudio.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import io.github.tankimprio.voicestudio.domain.audio.AudioAnalyzer
import io.github.tankimprio.voicestudio.domain.audio.AudioMeasurements
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest

/** Microphone settings this phone actually accepted. */
data class CaptureConfig(val sampleRate: Int, val audioSource: Int, val bufferBytes: Int)

/** A finished recording, measured while it was captured. */
data class RecordedTake(
    val file: File,
    val sampleRate: Int,
    val measurements: AudioMeasurements,
    /** SHA-256 of the PCM samples, hex encoded. */
    val sha256: String,
)

class RecordingException(val reason: Reason, cause: Throwable? = null) : Exception(reason.name, cause) {
    enum class Reason { NO_PERMISSION, MICROPHONE_UNAVAILABLE, STORAGE_FULL, FAILED }
}

/**
 * Records uncompressed 16-bit mono PCM into a WAV file (spec section 26).
 *
 * Uses the VOICE_RECOGNITION source, which Android requires to deliver audio without
 * automatic gain control or noise suppression, and falls back to the default microphone.
 * The sample rate is the first of 48, 44.1 or 16 kHz that the phone really supports.
 * One instance records one take at a time.
 */
class WavRecorder(private val context: Context) {
    @Volatile
    private var stopRequested = false

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    /** Ends the current take; [record] then returns normally with what was captured. */
    fun requestStop() {
        stopRequested = true
    }

    /**
     * Records into [target] until [requestStop] is called or [maxMillis] is reached.
     * Cancelling the calling coroutine discards the take and deletes the file.
     *
     * @param onProgress called about ten times a second with elapsed time and the current level.
     */
    suspend fun record(
        target: File,
        maxMillis: Long,
        onProgress: (elapsedMillis: Long, levelDbfs: Double) -> Unit,
    ): RecordedTake = withContext(Dispatchers.IO) {
        if (!hasPermission()) throw RecordingException(RecordingException.Reason.NO_PERMISSION)
        target.parentFile?.mkdirs()
        val coroutine = currentCoroutineContext()
        val take = try {
            capture(target, maxMillis, onProgress) { !coroutine.isActive }
        } catch (e: RecordingException) {
            target.delete()
            throw e
        } catch (e: IOException) {
            target.delete()
            throw RecordingException(RecordingException.Reason.STORAGE_FULL, e)
        } catch (e: SecurityException) {
            target.delete()
            throw RecordingException(RecordingException.Reason.NO_PERMISSION, e)
        } finally {
            // Ready for the next take; a stop tapped before this take began still ends it.
            stopRequested = false
        }
        if (!coroutine.isActive) target.delete()
        coroutine.ensureActive()
        take
    }

    // Permission is checked in record() before this is called.
    @SuppressLint("MissingPermission")
    private fun capture(
        target: File,
        maxMillis: Long,
        onProgress: (Long, Double) -> Unit,
        isCancelled: () -> Boolean,
    ): RecordedTake {
        val config = findConfig() ?: throw RecordingException(RecordingException.Reason.MICROPHONE_UNAVAILABLE)
        val record = AudioRecord(
            config.audioSource,
            config.sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            config.bufferBytes,
        )
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            throw RecordingException(RecordingException.Reason.MICROPHONE_UNAVAILABLE)
        }
        val analyzer = AudioAnalyzer(config.sampleRate)
        val digest = MessageDigest.getInstance("SHA-256")
        val samples = ShortArray(config.sampleRate / READS_PER_SECOND)
        val bytes = ByteArray(samples.size * 2)
        val maxSamples = maxMillis * config.sampleRate / 1000
        var written = 0L
        var lastReport = 0L

        RandomAccessFile(target, "rw").use { file ->
            file.setLength(0)
            file.write(ByteArray(WavFormat.HEADER_BYTES))
            try {
                record.startRecording()
                if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    throw RecordingException(RecordingException.Reason.MICROPHONE_UNAVAILABLE)
                }
                while (!stopRequested && !isCancelled() && written < maxSamples) {
                    val count = record.read(samples, 0, samples.size)
                    if (count < 0) throw RecordingException(RecordingException.Reason.FAILED)
                    if (count == 0) continue
                    analyzer.accept(samples, count)
                    for (i in 0 until count) {
                        val s = samples[i].toInt()
                        bytes[2 * i] = (s and 0xFF).toByte()
                        bytes[2 * i + 1] = (s shr 8 and 0xFF).toByte()
                    }
                    digest.update(bytes, 0, count * 2)
                    file.write(bytes, 0, count * 2)
                    written += count
                    val elapsed = written * 1000 / config.sampleRate
                    if (elapsed - lastReport >= PROGRESS_INTERVAL_MS) {
                        lastReport = elapsed
                        onProgress(elapsed, AudioAnalyzer.levelDbfs(samples, count))
                    }
                }
            } finally {
                runCatching { record.stop() }
                record.release()
            }
            file.seek(0)
            file.write(WavFormat.header(config.sampleRate, written * 2))
        }
        return RecordedTake(
            file = target,
            sampleRate = config.sampleRate,
            measurements = analyzer.result(),
            sha256 = digest.digest().toHex(),
        )
    }

    @SuppressLint("MissingPermission")
    private fun findConfig(): CaptureConfig? {
        for (source in SOURCES) {
            for (rate in SAMPLE_RATES) {
                val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                if (min <= 0) continue
                val buffer = maxOf(min, rate / READS_PER_SECOND * 2) * 2
                val probe = runCatching {
                    AudioRecord(source, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, buffer)
                }.getOrNull() ?: continue
                val ok = probe.state == AudioRecord.STATE_INITIALIZED
                probe.release()
                if (ok) return CaptureConfig(rate, source, buffer)
            }
        }
        return null
    }

    private companion object {
        val SOURCES = intArrayOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC)
        val SAMPLE_RATES = intArrayOf(48_000, 44_100, 16_000)
        const val READS_PER_SECOND = 20
        const val PROGRESS_INTERVAL_MS = 100L
    }
}

private fun ByteArray.toHex(): String {
    val digits = "0123456789abcdef"
    val out = StringBuilder(size * 2)
    for (b in this) {
        val v = b.toInt() and 0xFF
        out.append(digits[v shr 4]).append(digits[v and 0x0F])
    }
    return out.toString()
}

/** Minimal PCM WAV header writer (RIFF, 16-bit mono). */
object WavFormat {
    const val HEADER_BYTES = 44

    fun header(sampleRate: Int, dataBytes: Long): ByteArray {
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val out = ByteArray(HEADER_BYTES)
        fun text(at: Int, value: String) = value.forEachIndexed { i, c -> out[at + i] = c.code.toByte() }
        fun int(at: Int, value: Long) {
            for (i in 0 until 4) out[at + i] = (value shr (8 * i) and 0xFF).toByte()
        }
        fun short(at: Int, value: Int) {
            out[at] = (value and 0xFF).toByte()
            out[at + 1] = (value shr 8 and 0xFF).toByte()
        }
        text(0, "RIFF")
        int(4, 36 + dataBytes)
        text(8, "WAVE")
        text(12, "fmt ")
        int(16, 16)
        short(20, 1)
        short(22, channels)
        int(24, sampleRate.toLong())
        int(28, byteRate.toLong())
        short(32, channels * bitsPerSample / 8)
        short(34, bitsPerSample)
        text(36, "data")
        int(40, dataBytes)
        return out
    }
}
