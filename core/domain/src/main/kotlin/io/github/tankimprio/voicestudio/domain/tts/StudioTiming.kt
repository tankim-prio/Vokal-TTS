package io.github.tankimprio.voicestudio.domain.tts

/**
 * Rough time for a Studio job on a free Kaggle GPU, from the script's length. Shown as an estimate
 * ("about 25–45 minutes"), never as progress. Waiting in Kaggle's line for a GPU is not included:
 * nobody knows it in advance.
 */
object StudioTiming {
    /** A fresh Kaggle machine first installs the voice and downloads its models. */
    const val PREPARE_MIN = 5
    const val PREPARE_MAX = 12

    /** Minutes per 100 words: "best" makes several takes and listens to each; "fast" makes one. */
    private const val BEST_PER_100_MIN = 2.5
    private const val BEST_PER_100_MAX = 4.0
    private const val FAST_PER_100_MIN = 1.0
    private const val FAST_PER_100_MAX = 2.0

    const val MIN_LIMIT_MS = 45 * 60_000L
    const val MAX_LIMIT_MS = 3 * 60 * 60_000L

    /** The app stops following after this long in all (line included); Kaggle's own limit is 12 hours. */
    const val MAX_TOTAL_MS = 12 * 60 * 60_000L

    private val TAG = Regex("""\[[^\[\]]{1,24}]""")
    private val SPACE = Regex("""\s+""")

    /** Spoken words: expression tags such as [happy] are not counted. */
    fun words(script: String): Int = script.replace(TAG, " ").trim().split(SPACE).count { it.any(Char::isLetterOrDigit) }

    /** Estimated working minutes, low to high. */
    fun estimateMinutes(words: Int, best: Boolean): IntRange {
        val hundreds = words.coerceAtLeast(0) / 100.0
        val low = PREPARE_MIN + hundreds * (if (best) BEST_PER_100_MIN else FAST_PER_100_MIN)
        val high = PREPARE_MAX + hundreds * (if (best) BEST_PER_100_MAX else FAST_PER_100_MAX)
        return Math.round(low).toInt()..Math.round(high).toInt()
    }

    /** How long the work itself may take before the app gives up: three times the high estimate. */
    fun workLimitMs(words: Int, best: Boolean): Long =
        (estimateMinutes(words, best).last * 3 * 60_000L).coerceIn(MIN_LIMIT_MS, MAX_LIMIT_MS)

    enum class Overdue { WORK_TOO_LONG, WAITED_TOO_LONG }

    /**
     * Why to stop following, or null. Only working time ([workStartedAt] is 0 until Kaggle starts the
     * script) counts against the work limit; time in line counts only against the 12-hour cap.
     */
    fun overdue(sentAt: Long, workStartedAt: Long, now: Long, words: Int, best: Boolean): Overdue? = when {
        workStartedAt > 0 && now - workStartedAt > workLimitMs(words, best) -> Overdue.WORK_TOO_LONG
        now - sentAt > MAX_TOTAL_MS -> Overdue.WAITED_TOO_LONG
        else -> null
    }
}
