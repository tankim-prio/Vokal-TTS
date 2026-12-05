package io.github.tankimprio.voicestudio.domain.audio

import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Real measurements of a 16-bit mono PCM recording.
 *
 * Every value is computed from the recorded samples with plain signal arithmetic.
 * Nothing here is an AI estimate: speech is found with an adaptive energy threshold,
 * which is reliable for "is anybody speaking, how loud, how noisy" but cannot tell
 * WHO is speaking or WHAT was said.
 */
data class AudioMeasurements(
    val sampleRate: Int,
    /** Length of the whole recording. */
    val totalMillis: Long,
    /** From the first to the last detected speech, natural pauses included. */
    val speechSpanMillis: Long,
    /** Speech span with every pause longer than [AudioAnalyzer.COUNTED_PAUSE_MAX_MS] capped. */
    val countableSpeechMillis: Long,
    /** Sum of frames classified as speech. */
    val voicedMillis: Long,
    /** Longest silence inside the speech span. */
    val longestPauseMillis: Long,
    /** Loud end of the speech frames (95th percentile of frame RMS), in dBFS. */
    val speechLevelDbfs: Double,
    /** Quiet end of all frames (10th percentile of frame RMS), in dBFS. */
    val noiseFloorDbfs: Double,
    /** Highest absolute sample value, in dBFS. */
    val peakDbfs: Double,
    /** Share of samples at or above [AudioAnalyzer.CLIP_THRESHOLD]. */
    val clippedRatio: Double,
) {
    /** Distance between speech and background noise. */
    val signalToNoiseDb: Double get() = speechLevelDbfs - noiseFloorDbfs

    val hasSpeech: Boolean get() = voicedMillis >= AudioAnalyzer.MIN_VOICED_MS
}

/**
 * Streaming analyser: feed it the sample buffers while recording, then call [result].
 * Memory use is one float per 20 ms frame (about 60 KB for five minutes).
 */
class AudioAnalyzer(val sampleRate: Int) {
    init {
        require(sampleRate > 0) { "sampleRate must be positive" }
    }

    private val frameSize = sampleRate * FRAME_MS / 1000
    private var frameEnergy = 0.0
    private var frameFill = 0
    private var frameLevels = FloatArray(INITIAL_FRAMES)
    private var frameCount = 0
    private var totalSamples = 0L
    private var clippedSamples = 0L
    private var peak = 0

    fun accept(samples: ShortArray, count: Int = samples.size) {
        require(count in 0..samples.size) { "count out of range" }
        for (i in 0 until count) {
            val s = samples[i].toInt()
            val magnitude = if (s < 0) -s else s
            if (magnitude > peak) peak = magnitude
            if (magnitude >= CLIP_THRESHOLD) clippedSamples++
            frameEnergy += s.toDouble() * s
            frameFill++
            if (frameFill == frameSize) closeFrame()
        }
        totalSamples += count
    }

    private fun closeFrame() {
        if (frameCount == frameLevels.size) frameLevels = frameLevels.copyOf(frameLevels.size * 2)
        frameLevels[frameCount++] = rmsToDbfs(sqrt(frameEnergy / frameFill)).toFloat()
        frameEnergy = 0.0
        frameFill = 0
    }

    fun result(): AudioMeasurements {
        val levels = frameLevels.copyOf(frameCount)
        val totalMillis = totalSamples * 1000 / sampleRate
        val peakDbfs = rmsToDbfs(peak.toDouble())
        val clippedRatio = if (totalSamples == 0L) 0.0 else clippedSamples.toDouble() / totalSamples
        if (levels.isEmpty()) {
            return AudioMeasurements(
                sampleRate, totalMillis, 0, 0, 0, 0, SILENCE_DBFS, SILENCE_DBFS, peakDbfs, clippedRatio,
            )
        }

        val noiseFloor = percentile(levels, NOISE_PERCENTILE)
        val threshold = max(noiseFloor + SPEECH_ABOVE_NOISE_DB, ABSOLUTE_SPEECH_FLOOR_DBFS)
        val speech = BooleanArray(levels.size) { levels[it] >= threshold }
        fillShortGaps(speech, BRIDGE_GAP_MS / FRAME_MS)
        removeShortRuns(speech, MIN_SPEECH_RUN_MS / FRAME_MS)

        val first = speech.indexOfFirst { it }
        if (first < 0) {
            return AudioMeasurements(
                sampleRate, totalMillis, 0, 0, 0, 0, SILENCE_DBFS, noiseFloor, peakDbfs, clippedRatio,
            )
        }
        val last = speech.indexOfLast { it }

        var voicedFrames = 0
        var longestPause = 0
        var countedFrames = 0
        var pause = 0
        val countedPauseMax = COUNTED_PAUSE_MAX_MS / FRAME_MS
        for (i in first..last) {
            if (speech[i]) {
                if (pause > 0) {
                    countedFrames += minOf(pause, countedPauseMax)
                    if (pause > longestPause) longestPause = pause
                    pause = 0
                }
                voicedFrames++
                countedFrames++
            } else {
                pause++
            }
        }

        val speechLevels = FloatArray(voicedFrames)
        var k = 0
        for (i in first..last) if (speech[i]) speechLevels[k++] = levels[i]

        return AudioMeasurements(
            sampleRate = sampleRate,
            totalMillis = totalMillis,
            speechSpanMillis = (last - first + 1).toLong() * FRAME_MS,
            countableSpeechMillis = countedFrames.toLong() * FRAME_MS,
            voicedMillis = voicedFrames.toLong() * FRAME_MS,
            longestPauseMillis = longestPause.toLong() * FRAME_MS,
            speechLevelDbfs = percentile(speechLevels, SPEECH_PERCENTILE),
            noiseFloorDbfs = noiseFloor,
            peakDbfs = peakDbfs,
            clippedRatio = clippedRatio,
        )
    }

    companion object {
        const val FRAME_MS = 20
        const val FULL_SCALE = 32768.0
        const val CLIP_THRESHOLD = 32_700
        const val SILENCE_DBFS = -96.0
        const val MIN_VOICED_MS = 1_000L

        /** Pauses longer than this still count, but only up to this length (spec: exclude excessive silence). */
        const val COUNTED_PAUSE_MAX_MS = 1_500

        internal const val NOISE_PERCENTILE = 0.10
        internal const val SPEECH_PERCENTILE = 0.95
        internal const val SPEECH_ABOVE_NOISE_DB = 9.0
        internal const val ABSOLUTE_SPEECH_FLOOR_DBFS = -55.0
        internal const val BRIDGE_GAP_MS = 200
        internal const val MIN_SPEECH_RUN_MS = 80
        private const val INITIAL_FRAMES = 1_024

        /** Level of one buffer, for the live microphone meter. */
        fun levelDbfs(samples: ShortArray, count: Int = samples.size): Double {
            if (count <= 0) return SILENCE_DBFS
            var energy = 0.0
            for (i in 0 until count) {
                val s = samples[i].toDouble()
                energy += s * s
            }
            return rmsToDbfs(sqrt(energy / count))
        }

        fun rmsToDbfs(rms: Double): Double =
            if (rms <= 0.0) SILENCE_DBFS else max(SILENCE_DBFS, 20.0 * log10(rms / FULL_SCALE))

        internal fun percentile(values: FloatArray, p: Double): Double {
            if (values.isEmpty()) return SILENCE_DBFS
            val sorted = values.sortedArray()
            val index = ((sorted.size - 1) * p).toInt().coerceIn(0, sorted.size - 1)
            return sorted[index].toDouble()
        }

        /** Joins speech runs separated by very short gaps (the silence inside and between words). */
        internal fun fillShortGaps(flags: BooleanArray, maxGap: Int) {
            var i = 0
            while (i < flags.size) {
                if (!flags[i]) {
                    val start = i
                    while (i < flags.size && !flags[i]) i++
                    val bounded = start > 0 && i < flags.size
                    if (bounded && i - start <= maxGap) for (j in start until i) flags[j] = true
                } else {
                    i++
                }
            }
        }

        /** Drops isolated blips such as taps and clicks. */
        internal fun removeShortRuns(flags: BooleanArray, minRun: Int) {
            var i = 0
            while (i < flags.size) {
                if (flags[i]) {
                    val start = i
                    while (i < flags.size && flags[i]) i++
                    if (i - start < minRun) for (j in start until i) flags[j] = false
                } else {
                    i++
                }
            }
        }
    }
}
