package io.github.tankimprio.voicestudio.domain.recording

/** Why a recording did or did not count toward a package (spec section 19 and 31). */
enum class RecordingKind {
    /** A normal guided reading session. Counts only if accepted. */
    TRAINING_SESSION,
    /** The spoken consent statement — never counts. */
    CONSENT,
    /** The microphone / environment test — never counts. */
    MICROPHONE_TEST,
    /** Reference enrolment clips — kept separately, never counted toward the package. */
    REFERENCE_ENROLLMENT,
}

enum class QualityOutcome { ACCEPTED, REVIEW_REQUIRED, RETAKE_REQUIRED }

/**
 * One finished recording as seen by the progress calculator.
 * [speechMillis] is the measured speech duration after conservative silence trimming.
 */
data class CountableRecording(
    val id: String,
    val kind: RecordingKind,
    val outcome: QualityOutcome,
    val speechMillis: Long,
    val isDuplicate: Boolean = false,
)

/** Progress toward a package, based ONLY on accepted, non-duplicate training speech. */
data class RecordingProgress(
    val recordingPackage: RecordingPackage,
    val acceptedMillis: Long,
) {
    val targetMillis: Long get() = recordingPackage.targetSeconds * 1000L

    val remainingMillis: Long get() = (targetMillis - acceptedMillis).coerceAtLeast(0L)

    val isComplete: Boolean get() = acceptedMillis >= targetMillis

    /** Whole-number percentage 0..100, measured from real accepted duration. */
    val percent: Int
        get() = if (targetMillis == 0L) 100
        else ((acceptedMillis.coerceAtMost(targetMillis) * 100L) / targetMillis).toInt()

    /** Sessions still needed at a given session length (approximate, rounded up). */
    fun estimatedRemainingSessions(secondsPerSession: Int): Int {
        require(secondsPerSession > 0) { "secondsPerSession must be positive" }
        val perSession = secondsPerSession * 1000L
        return ((remainingMillis + perSession - 1) / perSession).toInt()
    }

    companion object {
        fun calculate(
            recordingPackage: RecordingPackage,
            recordings: List<CountableRecording>,
        ): RecordingProgress {
            val accepted = recordings
                .asSequence()
                .filter { it.kind == RecordingKind.TRAINING_SESSION }
                .filter { it.outcome == QualityOutcome.ACCEPTED }
                .filterNot { it.isDuplicate }
                .distinctBy { it.id }
                .sumOf { it.speechMillis.coerceAtLeast(0L) }
            return RecordingProgress(recordingPackage, accepted)
        }
    }
}
