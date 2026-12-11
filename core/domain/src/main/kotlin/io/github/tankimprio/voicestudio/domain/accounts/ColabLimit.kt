package io.github.tankimprio.voicestudio.domain.accounts

/**
 * Colab tells no app how much free GPU time is left, only shows "Cannot connect to GPU backend" in
 * the browser. The owner marks that with one tap; the mark is shown for a day, then it goes away by
 * itself (Colab's free limits usually come back within hours to a day).
 */
object ColabLimit {
    const val SHOWN_FOR_MS = 24 * 60 * 60_000L

    /** True while a mark made at [markedAt] still applies. */
    fun isActive(markedAt: Long?, now: Long): Boolean = markedAt != null && now >= markedAt && now - markedAt < SHOWN_FOR_MS
}
