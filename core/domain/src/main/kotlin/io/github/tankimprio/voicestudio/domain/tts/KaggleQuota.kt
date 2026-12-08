package io.github.tankimprio.voicestudio.domain.tts

/**
 * The user's weekly Kaggle GPU time, from Kaggle's GetAcceleratorQuotaStatistics answer.
 * Durations arrive as "12345s" or "12345.5s"; a missing value is zero (Kaggle leaves defaults out).
 */
data class KaggleQuota(val usedMs: Long, val reservedMs: Long, val allowedMs: Long) {

    /** GPU time still free this week, never below zero. */
    val leftMs: Long get() = (allowedMs - usedMs - reservedMs).coerceAtLeast(0)

    /** Whole hours left, rounded down ("12 hours left"). */
    val hoursLeft: Long get() = leftMs / HOUR_MS

    /** Less than [MIN_FOR_SETUP_MS] left: the setup (about 25 minutes of work) would likely not finish. */
    val tooLowForSetup: Boolean get() = leftMs < MIN_FOR_SETUP_MS

    companion object {
        const val HOUR_MS = 60 * 60_000L
        const val MIN_FOR_SETUP_MS = 45 * 60_000L

        /** "1234.5s" → 1 234 500 ms; blank or missing → 0; anything else → null. */
        fun durationMs(value: String?): Long? {
            val text = value?.trim().orEmpty()
            if (text.isEmpty()) return 0
            if (!text.endsWith('s')) return null
            val seconds = text.dropLast(1).toDoubleOrNull() ?: return null
            if (seconds < 0 || seconds.isNaN() || seconds.isInfinite()) return null
            return (seconds * 1000).toLong()
        }

        /** Null when Kaggle gave no total (the answer cannot be trusted). */
        fun of(used: String?, reserved: String?, allowed: String?): KaggleQuota? {
            val total = durationMs(allowed) ?: return null
            if (total <= 0) return null
            return KaggleQuota(durationMs(used) ?: return null, durationMs(reserved) ?: return null, total)
        }
    }
}
