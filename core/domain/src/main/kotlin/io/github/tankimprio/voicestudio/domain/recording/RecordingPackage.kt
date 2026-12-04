package io.github.tankimprio.voicestudio.domain.recording

/**
 * The four free personal-voice recording packages (spec sections 18, 19 and 41).
 *
 * Names are Greek letters on purpose — never call them V1/V2/V3/V4 in the UI.
 * [targetSeconds] is the amount of ACCEPTED speech the package needs.
 */
enum class RecordingPackage(
    val symbol: String,
    val targetMinutes: Int,
) {
    ALPHA(symbol = "α", targetMinutes = 20),
    BETA(symbol = "β", targetMinutes = 30),
    GAMMA(symbol = "γ", targetMinutes = 45),
    DELTA(symbol = "δ", targetMinutes = 60);

    val targetSeconds: Long get() = targetMinutes * 60L

    /**
     * Approximate number of recording sessions needed if each accepted session
     * contains [secondsPerSession] seconds of speech. Rounded up, because a user
     * cannot record a fraction of a session.
     */
    fun estimatedSessions(secondsPerSession: Int): Int {
        require(secondsPerSession > 0) { "secondsPerSession must be positive" }
        return ceilDiv(targetSeconds, secondsPerSession.toLong()).toInt()
    }

    /** True if this package is larger than [other], i.e. a valid upgrade target. */
    fun isUpgradeFrom(other: RecordingPackage): Boolean = targetMinutes > other.targetMinutes

    companion object {
        /** Recommended spoken length of one session (spec: 30–60 seconds). */
        const val MIN_SESSION_SECONDS = 30
        const val MAX_SESSION_SECONDS = 60
        const val TYPICAL_SESSION_SECONDS = 45

        /** Packages ordered from smallest to largest. */
        val ordered: List<RecordingPackage> = entries.sortedBy { it.targetMinutes }

        /**
         * Extra accepted recording minutes needed to upgrade an existing voice
         * from [from] to [to], reusing everything already accepted.
         * Returns null when [to] is not larger than [from].
         */
        fun additionalMinutesForUpgrade(from: RecordingPackage, to: RecordingPackage): Int? =
            if (to.isUpgradeFrom(from)) to.targetMinutes - from.targetMinutes else null

        private fun ceilDiv(a: Long, b: Long): Long = (a + b - 1) / b
    }
}
