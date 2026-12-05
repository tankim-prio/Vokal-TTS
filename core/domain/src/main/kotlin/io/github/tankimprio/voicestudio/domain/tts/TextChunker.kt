package io.github.tankimprio.voicestudio.domain.tts

/**
 * Splits a script into sentence-sized pieces so speech is generated step by step.
 * This gives a real progress value (pieces done / total) and keeps memory low on small phones.
 * Understands English punctuation and the Bangla danda (।).
 */
object TextChunker {
    const val DEFAULT_MAX_CHARS = 280

    private val SENTENCE_END = setOf('.', '!', '?', '।', '॥', '\n')
    private val SOFT_BREAK = setOf(',', ';', ':', '—', '–')

    fun split(text: String, maxChars: Int = DEFAULT_MAX_CHARS): List<String> {
        require(maxChars >= 20) { "maxChars too small" }
        val sentences = mutableListOf<String>()
        val current = StringBuilder()
        for (c in text) {
            current.append(c)
            if (c in SENTENCE_END) {
                flush(current, sentences)
            }
        }
        flush(current, sentences)

        // Join very short sentences so the voice keeps a natural rhythm, and break long ones.
        val pieces = mutableListOf<String>()
        val buffer = StringBuilder()
        for (sentence in sentences.flatMap { breakLong(it, maxChars) }) {
            if (buffer.isNotEmpty() && buffer.length + 1 + sentence.length > maxChars) {
                pieces += buffer.toString()
                buffer.clear()
            }
            if (buffer.isNotEmpty()) buffer.append(' ')
            buffer.append(sentence)
        }
        if (buffer.isNotEmpty()) pieces += buffer.toString()
        return pieces
    }

    private fun flush(current: StringBuilder, out: MutableList<String>) {
        val sentence = current.toString().replace(Regex("\\s+"), " ").trim()
        if (sentence.any { it.isLetterOrDigit() }) out += sentence
        current.clear()
    }

    /** Splits a sentence longer than [maxChars] at a comma, or failing that at a space. */
    internal fun breakLong(sentence: String, maxChars: Int): List<String> {
        if (sentence.length <= maxChars) return listOf(sentence)
        val result = mutableListOf<String>()
        var rest = sentence
        while (rest.length > maxChars) {
            val window = rest.substring(0, maxChars)
            val cut = window.indexOfLast { it in SOFT_BREAK }.takeIf { it >= maxChars / 3 }
                ?: window.lastIndexOf(' ').takeIf { it >= maxChars / 3 }
                ?: (maxChars - 1)
            result += rest.substring(0, cut + 1).trim()
            rest = rest.substring(cut + 1).trim()
        }
        if (rest.isNotEmpty()) result += rest
        return result
    }
}
