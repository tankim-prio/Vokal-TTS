package io.github.tankimprio.voicestudio.domain.recording

/**
 * The free personal-voice recording packages, smallest first (four offered, see [offered]).
 *
 * The owner changed the set on 2026-12-05: 5, 10, 20, 30 and 45 minutes (the 60-minute package
 * was removed). Names are Greek letters in size order — never V1/V2/... in the UI.
 * [targetSeconds] is the amount of ACCEPTED speech the package needs.
 *
 * [storageId] is what the database keeps. It never changes, even if a package is renamed.
 */
enum class RecordingPackage(
    val storageId: String,
    val symbol: String,
    val targetMinutes: Int,
) {
    ALPHA(storageId = "min5", symbol = "α", targetMinutes = 5),
    BETA(storageId = "min10", symbol = "β", targetMinutes = 10),
    GAMMA(storageId = "min20", symbol = "γ", targetMinutes = 20),
    DELTA(storageId = "min30", symbol = "δ", targetMinutes = 30),
    EPSILON(storageId = "min45", symbol = "ε", targetMinutes = 45);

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
         * The packages a new voice can start with. The owner removed Epsilon (45 min) from the choice on
         * 2026-12-11; it stays in the enum so voices already recorded with it (and old 60-minute rows
         * mapped to it) keep working.
         */
        val offered: List<RecordingPackage> = ordered.filter { it != EPSILON }

        /**
         * Extra accepted recording minutes needed to upgrade an existing voice
         * from [from] to [to], reusing everything already accepted.
         * Returns null when [to] is not larger than [from].
         */
        fun additionalMinutesForUpgrade(from: RecordingPackage, to: RecordingPackage): Int? =
            if (to.isUpgradeFrom(from)) to.targetMinutes - from.targetMinutes else null

        /** Finds a package from the database, including values written before the 2026-12-05 change. */
        fun fromStorageId(id: String?): RecordingPackage? =
            entries.firstOrNull { it.storageId == id } ?: LEGACY_IDS[id]

        /**
         * Version 0.3.0 stored enum names, when Alpha meant 20 minutes. Each maps to the package
         * with the same length; the removed 60-minute package maps to the largest one (45 minutes),
         * so no recording is lost.
         */
        private val LEGACY_IDS = mapOf(
            "ALPHA" to GAMMA,
            "BETA" to DELTA,
            "GAMMA" to EPSILON,
            "DELTA" to EPSILON,
        )

        private fun ceilDiv(a: Long, b: Long): Long = (a + b - 1) / b
    }
}
