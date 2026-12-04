package io.github.tankimprio.voicestudio.domain.audio

import io.github.tankimprio.voicestudio.domain.recording.QualityOutcome
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordingQualityTest {
    private fun m(
        countable: Long = 40_000,
        voiced: Long = 30_000,
        speech: Double = -22.0,
        noise: Double = -60.0,
        clipped: Double = 0.0,
        pause: Long = 800,
    ) = AudioMeasurements(48_000, countable + 2_000, countable, countable, voiced, pause, speech, noise, -3.0, clipped)

    @Test
    fun cleanReadingIsAccepted() {
        val report = RecordingQuality.evaluate(m(), expectedMillis = 45_000)
        assertEquals(QualityOutcome.ACCEPTED, report.outcome)
    }

    @Test
    fun noSpeechNeedsRetake() {
        val report = RecordingQuality.evaluate(m(voiced = 200), expectedMillis = 45_000)
        assertEquals(QualityOutcome.RETAKE_REQUIRED, report.outcome)
        assertEquals(CheckReason.NO_SPEECH, report.checks.single().reason)
    }

    @Test
    fun quietSpeechIsReviewedThenRejected() {
        assertEquals(QualityOutcome.REVIEW_REQUIRED, RecordingQuality.evaluate(m(speech = -40.0), null).outcome)
        assertEquals(QualityOutcome.RETAKE_REQUIRED, RecordingQuality.evaluate(m(speech = -50.0), null).outcome)
    }

    @Test
    fun noiseUsesTheSpeechToNoiseDistance() {
        assertEquals(CheckStatus.WARN, RecordingQuality.noise(m(speech = -25.0, noise = -40.0)).status)
        assertEquals(CheckStatus.FAIL, RecordingQuality.noise(m(speech = -25.0, noise = -30.0)).status)
        assertEquals(CheckStatus.PASS, RecordingQuality.noise(m(speech = -25.0, noise = -55.0)).status)
    }

    @Test
    fun clippingThresholds() {
        assertEquals(CheckStatus.PASS, RecordingQuality.clipping(m(clipped = 0.0001)).status)
        assertEquals(CheckStatus.WARN, RecordingQuality.clipping(m(clipped = 0.001)).status)
        assertEquals(CheckStatus.FAIL, RecordingQuality.clipping(m(clipped = 0.01)).status)
    }

    @Test
    fun completenessComparesWithTheExpectedReadingTime() {
        assertEquals(CheckReason.TOO_SHORT, RecordingQuality.completeness(m(countable = 4_000), 10_000).reason)
        assertEquals(CheckReason.TOO_SHORT, RecordingQuality.completeness(m(countable = 12_000), 45_000).reason)
        assertEquals(CheckReason.MAYBE_INCOMPLETE, RecordingQuality.completeness(m(countable = 20_000), 45_000).reason)
        assertEquals(CheckStatus.PASS, RecordingQuality.completeness(m(countable = 30_000), 45_000).status)
        assertEquals(
            CheckReason.MUCH_LONGER_THAN_EXPECTED,
            RecordingQuality.completeness(m(countable = 150_000), 45_000).reason,
        )
    }

    @Test
    fun longPauseAsksForReview() {
        val report = RecordingQuality.evaluate(m(pause = 7_000), expectedMillis = 45_000)
        assertEquals(QualityOutcome.REVIEW_REQUIRED, report.outcome)
    }

    @Test
    fun microphoneAdviceIsPlainLanguage() {
        fun advice(x: AudioMeasurements) = MicrophoneCheck.advice(RecordingQuality.evaluate(x, null))
        assertEquals(MicrophoneAdvice.WORKING, advice(m()))
        assertEquals(MicrophoneAdvice.NO_SPEECH, advice(m(voiced = 0)))
        assertEquals(MicrophoneAdvice.MOVE_CLOSER, advice(m(speech = -50.0)))
        assertEquals(MicrophoneAdvice.MOVE_CLOSER, advice(m(speech = -40.0)))
        assertEquals(MicrophoneAdvice.TOO_NOISY, advice(m(speech = -25.0, noise = -30.0)))
        assertEquals(MicrophoneAdvice.DISTORTED, advice(m(clipped = 0.02)))
        assertEquals(MicrophoneAdvice.TOO_LOUD, advice(m(speech = -2.0, noise = -60.0)))
    }

    @Test
    fun speakerAndReadingChecksAreReportedAsUnavailable() {
        val report = RecordingQuality.evaluate(m(), expectedMillis = 45_000)
        assertEquals(UnavailableCheck.entries.toList(), report.unavailable)
    }
}
