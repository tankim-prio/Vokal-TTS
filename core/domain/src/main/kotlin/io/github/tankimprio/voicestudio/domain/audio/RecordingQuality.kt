package io.github.tankimprio.voicestudio.domain.audio

import io.github.tankimprio.voicestudio.domain.recording.QualityOutcome

/** The checks the app can really perform today, from measured signal values. */
enum class QualityCheck {
    SPEECH_PRESENT,
    VOLUME,
    BACKGROUND_NOISE,
    CLIPPING,
    COMPLETENESS,
    LONG_PAUSES,
}

/** Checks that need an AI model which is not installed yet. Shown as "not checked", never faked. */
enum class UnavailableCheck { SPEAKER_CONSISTENCY, READING_ACCURACY }

enum class CheckStatus { PASS, WARN, FAIL }

/** Why a check did not pass, so the UI can explain it in ordinary words. */
enum class CheckReason {
    NONE,
    NO_SPEECH,
    TOO_QUIET,
    A_LITTLE_QUIET,
    TOO_LOUD,
    NOISE_HIGH,
    NOISE_NOTICEABLE,
    CLIPPING_SEVERE,
    CLIPPING_SLIGHT,
    TOO_SHORT,
    MAYBE_INCOMPLETE,
    MUCH_LONGER_THAN_EXPECTED,
    LONG_PAUSE,
}

data class CheckResult(val check: QualityCheck, val status: CheckStatus, val reason: CheckReason = CheckReason.NONE)

data class QualityReport(
    val outcome: QualityOutcome,
    val checks: List<CheckResult>,
    val measurements: AudioMeasurements,
) {
    val unavailable: List<UnavailableCheck> get() = UnavailableCheck.entries
    fun result(check: QualityCheck): CheckResult? = checks.firstOrNull { it.check == check }
}

/**
 * Turns measurements into Accepted / Review required / Retake required (spec section 31).
 *
 * Thresholds are deliberately lenient: a phone microphone in a normal room must pass.
 * Any FAIL means retake; any WARN means the user listens and decides.
 */
object RecordingQuality {
    // Volume of the loud end of speech (95th percentile frame RMS).
    const val TOO_QUIET_DBFS = -45.0
    const val A_LITTLE_QUIET_DBFS = -38.0
    const val TOO_LOUD_DBFS = -4.0

    // Speech-to-noise distance.
    const val NOISE_FAIL_DB = 10.0
    const val NOISE_WARN_DB = 18.0

    // Share of clipped samples.
    const val CLIPPING_FAIL_RATIO = 0.005
    const val CLIPPING_WARN_RATIO = 0.0005

    // Reading length compared with the passage's estimated reading time.
    const val INCOMPLETE_FAIL_RATIO = 0.35
    const val INCOMPLETE_WARN_RATIO = 0.55
    const val TOO_LONG_WARN_RATIO = 3.0
    const val MIN_SESSION_SPEECH_MS = 5_000L

    const val LONG_PAUSE_WARN_MS = 6_000L

    /**
     * @param expectedMillis estimated reading time of the displayed passage, or null when
     * there is no passage (for example the microphone test).
     */
    fun evaluate(m: AudioMeasurements, expectedMillis: Long?): QualityReport {
        if (!m.hasSpeech) {
            val checks = listOf(CheckResult(QualityCheck.SPEECH_PRESENT, CheckStatus.FAIL, CheckReason.NO_SPEECH))
            return QualityReport(QualityOutcome.RETAKE_REQUIRED, checks, m)
        }
        val checks = buildList {
            add(CheckResult(QualityCheck.SPEECH_PRESENT, CheckStatus.PASS))
            add(volume(m))
            add(noise(m))
            add(clipping(m))
            if (expectedMillis != null) add(completeness(m, expectedMillis))
            add(pauses(m))
        }
        return QualityReport(outcomeOf(checks), checks, m)
    }

    fun outcomeOf(checks: List<CheckResult>): QualityOutcome = when {
        checks.any { it.status == CheckStatus.FAIL } -> QualityOutcome.RETAKE_REQUIRED
        checks.any { it.status == CheckStatus.WARN } -> QualityOutcome.REVIEW_REQUIRED
        else -> QualityOutcome.ACCEPTED
    }

    internal fun volume(m: AudioMeasurements): CheckResult = when {
        m.speechLevelDbfs < TOO_QUIET_DBFS -> CheckResult(QualityCheck.VOLUME, CheckStatus.FAIL, CheckReason.TOO_QUIET)
        m.speechLevelDbfs < A_LITTLE_QUIET_DBFS ->
            CheckResult(QualityCheck.VOLUME, CheckStatus.WARN, CheckReason.A_LITTLE_QUIET)
        m.speechLevelDbfs > TOO_LOUD_DBFS -> CheckResult(QualityCheck.VOLUME, CheckStatus.WARN, CheckReason.TOO_LOUD)
        else -> CheckResult(QualityCheck.VOLUME, CheckStatus.PASS)
    }

    internal fun noise(m: AudioMeasurements): CheckResult = when {
        m.signalToNoiseDb < NOISE_FAIL_DB ->
            CheckResult(QualityCheck.BACKGROUND_NOISE, CheckStatus.FAIL, CheckReason.NOISE_HIGH)
        m.signalToNoiseDb < NOISE_WARN_DB ->
            CheckResult(QualityCheck.BACKGROUND_NOISE, CheckStatus.WARN, CheckReason.NOISE_NOTICEABLE)
        else -> CheckResult(QualityCheck.BACKGROUND_NOISE, CheckStatus.PASS)
    }

    internal fun clipping(m: AudioMeasurements): CheckResult = when {
        m.clippedRatio >= CLIPPING_FAIL_RATIO ->
            CheckResult(QualityCheck.CLIPPING, CheckStatus.FAIL, CheckReason.CLIPPING_SEVERE)
        m.clippedRatio >= CLIPPING_WARN_RATIO ->
            CheckResult(QualityCheck.CLIPPING, CheckStatus.WARN, CheckReason.CLIPPING_SLIGHT)
        else -> CheckResult(QualityCheck.CLIPPING, CheckStatus.PASS)
    }

    internal fun completeness(m: AudioMeasurements, expectedMillis: Long): CheckResult {
        val spoken = m.countableSpeechMillis
        val ratio = if (expectedMillis <= 0) 1.0 else spoken.toDouble() / expectedMillis
        return when {
            spoken < MIN_SESSION_SPEECH_MS ->
                CheckResult(QualityCheck.COMPLETENESS, CheckStatus.FAIL, CheckReason.TOO_SHORT)
            ratio < INCOMPLETE_FAIL_RATIO ->
                CheckResult(QualityCheck.COMPLETENESS, CheckStatus.FAIL, CheckReason.TOO_SHORT)
            ratio < INCOMPLETE_WARN_RATIO ->
                CheckResult(QualityCheck.COMPLETENESS, CheckStatus.WARN, CheckReason.MAYBE_INCOMPLETE)
            ratio > TOO_LONG_WARN_RATIO ->
                CheckResult(QualityCheck.COMPLETENESS, CheckStatus.WARN, CheckReason.MUCH_LONGER_THAN_EXPECTED)
            else -> CheckResult(QualityCheck.COMPLETENESS, CheckStatus.PASS)
        }
    }

    internal fun pauses(m: AudioMeasurements): CheckResult =
        if (m.longestPauseMillis >= LONG_PAUSE_WARN_MS) {
            CheckResult(QualityCheck.LONG_PAUSES, CheckStatus.WARN, CheckReason.LONG_PAUSE)
        } else {
            CheckResult(QualityCheck.LONG_PAUSES, CheckStatus.PASS)
        }
}

/** Plain-language result of the microphone test (spec section 23). */
enum class MicrophoneAdvice { WORKING, NO_SPEECH, MOVE_CLOSER, TOO_LOUD, TOO_NOISY, DISTORTED }

object MicrophoneCheck {
    /** Maximum length of the test recording. The user can stop earlier. */
    const val MAX_MILLIS = 10_000L

    fun advice(report: QualityReport): MicrophoneAdvice {
        val m = report.measurements
        if (!m.hasSpeech) return MicrophoneAdvice.NO_SPEECH
        val clipping = report.result(QualityCheck.CLIPPING)?.status
        val volume = report.result(QualityCheck.VOLUME)
        val noise = report.result(QualityCheck.BACKGROUND_NOISE)?.status
        return when {
            clipping == CheckStatus.FAIL -> MicrophoneAdvice.DISTORTED
            volume?.status == CheckStatus.FAIL -> MicrophoneAdvice.MOVE_CLOSER
            noise == CheckStatus.FAIL -> MicrophoneAdvice.TOO_NOISY
            volume?.reason == CheckReason.TOO_LOUD || clipping == CheckStatus.WARN -> MicrophoneAdvice.TOO_LOUD
            volume?.reason == CheckReason.A_LITTLE_QUIET -> MicrophoneAdvice.MOVE_CLOSER
            noise == CheckStatus.WARN -> MicrophoneAdvice.TOO_NOISY
            else -> MicrophoneAdvice.WORKING
        }
    }
}
