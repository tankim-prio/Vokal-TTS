package io.github.tankimprio.voicestudio.domain.text

import kotlin.math.ceil

/**
 * Basic facts about a script shown next to the text box.
 * The duration is an ESTIMATE from a typical narration pace, labelled as such in the UI;
 * the real length is only known after audio is generated.
 */
data class ScriptStats(
    val words: Int,
    val characters: Int,
    val estimatedSeconds: Int,
) {
    companion object {
        /** Typical calm narration pace, used only for the "about N min" hint. */
        const val NARRATION_WORDS_PER_MINUTE = 150

        private val whitespace = Regex("\\s+")

        fun of(text: String): ScriptStats {
            val trimmed = text.trim()
            val words = if (trimmed.isEmpty()) 0 else trimmed.split(whitespace).size
            val seconds = if (words == 0) 0 else ceil(words * 60.0 / NARRATION_WORDS_PER_MINUTE).toInt()
            return ScriptStats(words = words, characters = text.length, estimatedSeconds = seconds)
        }
    }
}
