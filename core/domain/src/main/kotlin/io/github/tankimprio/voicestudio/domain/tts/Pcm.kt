package io.github.tankimprio.voicestudio.domain.tts

import kotlin.math.roundToInt

/** Converts engine output (float samples in −1…1) to 16-bit PCM for WAV files and playback. */
object Pcm {
    fun toPcm16(samples: FloatArray): ShortArray = ShortArray(samples.size) { i ->
        val s = samples[i].coerceIn(-1f, 1f)
        (s * Short.MAX_VALUE).roundToInt().toShort()
    }

    /** Little-endian bytes of 16-bit PCM, as stored in a WAV data chunk. */
    fun toLittleEndianBytes(pcm: ShortArray): ByteArray {
        val out = ByteArray(pcm.size * 2)
        for (i in pcm.indices) {
            val v = pcm[i].toInt()
            out[2 * i] = (v and 0xFF).toByte()
            out[2 * i + 1] = (v shr 8 and 0xFF).toByte()
        }
        return out
    }

    /** Silence inserted between generated pieces so sentences do not run together. */
    fun silence(sampleRate: Int, millis: Int): FloatArray = FloatArray(sampleRate * millis / 1000)

    fun durationMillis(sampleCount: Long, sampleRate: Int): Long =
        if (sampleRate <= 0) 0 else sampleCount * 1000 / sampleRate
}
