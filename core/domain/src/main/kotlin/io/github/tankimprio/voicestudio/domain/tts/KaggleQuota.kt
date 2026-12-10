package io.github.tankimprio.voicestudio.domain.tts

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneOffset

/**
 * The user's weekly Kaggle GPU time, from Kaggle's GetAcceleratorQuotaStatistics answer.
 * Durations arrive as "12345s" or "12345.5s"; a missing value is zero (Kaggle leaves defaults out).
 */
data class KaggleQuota(
    val usedMs: Long,
    val reservedMs: Long,
    val allowedMs: Long,
    /** When the week's time comes back, as Kaggle says (null when it did not say). */
    val refreshAt: Instant? = null,
) {

    /** GPU time still free this week, never below zero. */
    val leftMs: Long get() = (allowedMs - usedMs - reservedMs).coerceAtLeast(0)

    /** Used (and held by a running session) out of the week's total, 0 to 1, for a bar. */
    val usedFraction: Float get() = ((usedMs + reservedMs).toDouble() / allowedMs).coerceIn(0.0, 1.0).toFloat()

    /** Whole hours used, rounded down, and the week's total in whole hours. */
    val hoursUsed: Long get() = (usedMs + reservedMs) / HOUR_MS
    val hoursAllowed: Long get() = allowedMs / HOUR_MS

    /** Kaggle's time if it gave one, else the usual weekly reset: Saturday 00:00 UTC. */
    fun resetsAt(now: Instant): Instant = refreshAt?.takeIf { it.isAfter(now) } ?: nextSaturdayUtc(now)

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
        fun of(used: String?, reserved: String?, allowed: String?, refresh: String? = null): KaggleQuota? {
            val total = durationMs(allowed) ?: return null
            if (total <= 0) return null
            val at = refresh?.takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it.trim()) }.getOrNull() }
            return KaggleQuota(durationMs(used) ?: return null, durationMs(reserved) ?: return null, total, at)
        }

        fun nextSaturdayUtc(now: Instant): Instant {
            val today = now.atZone(ZoneOffset.UTC).toLocalDate()
            val days = (DayOfWeek.SATURDAY.value - today.dayOfWeek.value + 7) % 7
            val candidate = today.plusDays(days.toLong()).atStartOfDay(ZoneOffset.UTC).toInstant()
            return if (candidate.isAfter(now)) candidate else candidate.plusSeconds(7 * 24 * 3600)
        }
    }
}
