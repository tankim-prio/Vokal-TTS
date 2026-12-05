package io.github.tankimprio.voicestudio.domain.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingProgressTest {

    private fun rec(
        id: String,
        seconds: Long,
        kind: RecordingKind = RecordingKind.TRAINING_SESSION,
        outcome: QualityOutcome = QualityOutcome.ACCEPTED,
        duplicate: Boolean = false,
    ) = CountableRecording(id, kind, outcome, seconds * 1000L, duplicate)

    @Test
    fun `only accepted training speech counts`() {
        val recordings = listOf(
            rec("a", 45),
            rec("b", 50),
            rec("rejected", 40, outcome = QualityOutcome.RETAKE_REQUIRED),
            rec("review", 40, outcome = QualityOutcome.REVIEW_REQUIRED),
            rec("consent", 10, kind = RecordingKind.CONSENT),
            rec("mic", 10, kind = RecordingKind.MICROPHONE_TEST),
            rec("ref", 15, kind = RecordingKind.REFERENCE_ENROLLMENT),
            rec("dup", 45, duplicate = true),
        )
        val progress = RecordingProgress.calculate(RecordingPackage.GAMMA, recordings)
        assertEquals(95_000L, progress.acceptedMillis)
    }

    @Test
    fun `the same recording is never counted twice`() {
        val progress = RecordingProgress.calculate(
            RecordingPackage.GAMMA,
            listOf(rec("a", 45), rec("a", 45)),
        )
        assertEquals(45_000L, progress.acceptedMillis)
    }

    @Test
    fun `percentage and remaining time are measured from accepted duration`() {
        // 10 minutes accepted out of Alpha's 20.
        val progress = RecordingProgress(RecordingPackage.GAMMA, acceptedMillis = 600_000L)
        assertEquals(50, progress.percent)
        assertEquals(600_000L, progress.remainingMillis)
        assertEquals(14, progress.estimatedRemainingSessions(45)) // 600 / 45 = 13.3 -> 14
        assertFalse(progress.isComplete)
    }

    @Test
    fun `progress never exceeds 100 percent`() {
        val progress = RecordingProgress(RecordingPackage.GAMMA, acceptedMillis = 1_500_000L)
        assertEquals(100, progress.percent)
        assertEquals(0L, progress.remainingMillis)
        assertEquals(0, progress.estimatedRemainingSessions(45))
        assertTrue(progress.isComplete)
    }

    @Test
    fun `empty progress starts at zero`() {
        val progress = RecordingProgress.calculate(RecordingPackage.EPSILON, emptyList())
        assertEquals(0, progress.percent)
        assertEquals(60, progress.estimatedRemainingSessions(45))
    }
}
