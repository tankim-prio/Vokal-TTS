package io.github.tankimprio.voicestudio.domain.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Synthetic signals with known properties stand in for speech; no recorded voices are used. */
class AudioAnalyzerTest {
    private val rate = 16_000

    private fun tone(millis: Int, amplitude: Double): ShortArray {
        val n = rate * millis / 1000
        return ShortArray(n) { i -> (amplitude * sin(2 * PI * 220 * i / rate)).toInt().toShort() }
    }

    private fun noise(millis: Int, amplitude: Int, seed: Int = 1): ShortArray {
        val random = Random(seed)
        val n = rate * millis / 1000
        return ShortArray(n) { random.nextInt(-amplitude, amplitude + 1).toShort() }
    }

    private fun analyze(vararg parts: ShortArray): AudioMeasurements {
        val analyzer = AudioAnalyzer(rate)
        parts.forEach { analyzer.accept(it) }
        return analyzer.result()
    }

    @Test
    fun silenceHasNoSpeech() {
        val m = analyze(ShortArray(rate * 3))
        assertFalse(m.hasSpeech)
        assertEquals(3_000L, m.totalMillis)
        assertEquals(0L, m.countableSpeechMillis)
    }

    @Test
    fun speechBetweenQuietPartsIsMeasuredWithoutLeadingAndTrailingSilence() {
        val m = analyze(noise(1_000, 30), tone(4_000, 6_000.0), noise(1_000, 30, seed = 2))
        assertTrue(m.hasSpeech)
        assertEquals(6_000L, m.totalMillis)
        assertTrue("span ${m.speechSpanMillis}", m.speechSpanMillis in 3_900L..4_100L)
        assertTrue(m.signalToNoiseDb > 30)
        assertEquals(0.0, m.clippedRatio, 0.0)
    }

    @Test
    fun longPausesAreCappedInCountableSpeech() {
        val m = analyze(tone(3_000, 6_000.0), noise(5_000, 30), tone(3_000, 6_000.0))
        assertTrue("pause ${m.longestPauseMillis}", m.longestPauseMillis in 4_900L..5_100L)
        val expected = 6_000L + AudioAnalyzer.COUNTED_PAUSE_MAX_MS
        assertTrue("countable ${m.countableSpeechMillis}", m.countableSpeechMillis in expected - 100..expected + 100)
        assertTrue(m.speechSpanMillis > m.countableSpeechMillis)
    }

    @Test
    fun clippingIsCounted() {
        val n = rate * 2
        val clipped = ShortArray(n) { i -> (40_000.0 * sin(2 * PI * 220 * i / rate)).toInt().coerceIn(-32_768, 32_767).toShort() }
        val m = analyze(clipped)
        assertTrue(m.clippedRatio > RecordingQuality.CLIPPING_FAIL_RATIO)
    }

    @Test
    fun shortClicksAreNotSpeech() {
        val click = tone(40, 10_000.0)
        val m = analyze(noise(1_000, 20), click, noise(1_000, 20, seed = 3))
        assertFalse(m.hasSpeech)
    }

    @Test
    fun levelOfFullScaleSquareIsZeroDbfs() {
        val buffer = ShortArray(100) { if (it % 2 == 0) 32_767 else -32_767 }
        assertEquals(0.0, AudioAnalyzer.levelDbfs(buffer), 0.01)
        assertEquals(AudioAnalyzer.SILENCE_DBFS, AudioAnalyzer.levelDbfs(ShortArray(10)), 0.0)
    }

    @Test
    fun gapFillingJoinsOnlyBoundedShortGaps() {
        val flags = booleanArrayOf(false, true, false, false, true, false, false, false, false)
        AudioAnalyzer.fillShortGaps(flags, maxGap = 2)
        assertTrue(flags[2] && flags[3])
        assertFalse(flags[0])
        assertFalse(flags[8])
    }
}
