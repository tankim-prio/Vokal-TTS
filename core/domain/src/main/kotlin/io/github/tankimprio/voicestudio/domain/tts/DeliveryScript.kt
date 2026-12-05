package io.github.tankimprio.voicestudio.domain.tts

/**
 * Simple delivery tags the on-phone engine can really perform:
 * `[pause]`, `[pause 2s]`, `[slow]`, `[fast]`, `[normal]`, `[soft]`, `[loud]`.
 * A tag changes everything after it until the next tag. Unknown tags (for example `[laughs]`) are
 * removed from the spoken text and reported, because the small voices cannot perform them.
 */
object DeliveryScript {
    const val DEFAULT_PAUSE_MS = 700
    const val MAX_PAUSE_MS = 5_000
    const val SLOW = 0.8f
    const val FAST = 1.25f
    const val SOFT = 0.55f
    const val LOUD = 1.35f

    data class Segment(
        val text: String,
        /** Multiplies the chosen speed. */
        val speedFactor: Float = 1f,
        /** Multiplies the loudness (clipped later). */
        val volume: Float = 1f,
        /** Silence inserted before this segment. */
        val pauseBeforeMs: Int = 0,
    )

    data class Parsed(val segments: List<Segment>, val unsupportedTags: List<String>)

    private val TAG = Regex("""\[([^\[\]]{1,24})]""")
    private val WHITESPACE = Regex("""\s+""")
    private val PAUSE = Regex("""pause(?:\s+(\d+(?:\.\d+)?)\s*(s|ms)?)?""")

    fun parse(text: String): Parsed {
        val segments = mutableListOf<Segment>()
        val unsupported = mutableListOf<String>()
        var speed = 1f
        var volume = 1f
        var pending = 0
        var last = 0
        val buffer = StringBuilder()
        fun flush() {
            val piece = buffer.toString().replace(WHITESPACE, " ").trim()
            if (piece.any { it.isLetterOrDigit() }) {
                segments += Segment(piece, speed, volume, pending)
                pending = 0
            }
            buffer.clear()
        }
        for (match in TAG.findAll(text)) {
            buffer.append(text, last, match.range.first)
            last = match.range.last + 1
            val tag = match.groupValues[1].trim().lowercase()
            val pause = PAUSE.matchEntire(tag)
            when {
                pause != null -> {
                    flush()
                    pending += pauseMillis(pause.groupValues[1], pause.groupValues[2])
                }
                tag == "slow" || tag == "fast" || tag == "soft" || tag == "loud" || tag == "normal" -> {
                    flush()
                    when (tag) {
                        "slow" -> speed = SLOW
                        "fast" -> speed = FAST
                        "soft" -> volume = SOFT
                        "loud" -> volume = LOUD
                        else -> {
                            speed = 1f
                            volume = 1f
                        }
                    }
                }
                // Unknown tags are dropped without splitting the sentence.
                else -> unsupported += "[${match.groupValues[1].trim()}]"
            }
        }
        buffer.append(text, last, text.length)
        flush()
        if (pending > 0 && segments.isNotEmpty()) segments += Segment("", pauseBeforeMs = pending)
        return Parsed(segments, unsupported.distinct())
    }

    /** Text without any tags, for counting words and detecting the language. */
    fun plainText(text: String): String = TAG.replace(text, " ").replace(WHITESPACE, " ").trim()

    private fun pauseMillis(amount: String, unit: String): Int {
        if (amount.isEmpty()) return DEFAULT_PAUSE_MS
        val value = amount.toDoubleOrNull() ?: return DEFAULT_PAUSE_MS
        val millis = if (unit == "ms") value else value * 1000
        return millis.toInt().coerceIn(0, MAX_PAUSE_MS)
    }
}
