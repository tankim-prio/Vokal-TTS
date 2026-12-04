package io.github.tankimprio.voicestudio.domain.text

/** Validation results the UI turns into friendly, translated messages. */
enum class InputProblem { EMPTY, TOO_LONG, DUPLICATE }

/** Limits that keep user input safe to store and fast to display. */
object InputRules {
    const val PROJECT_NAME_MAX = 80
    const val SCRIPT_MAX_CHARS = 200_000
    const val PRONUNCIATION_TERM_MAX = 60
    const val PRONUNCIATION_READING_MAX = 120
    const val REPORT_MAX_CHARS = 4_000

    /** Largest text file accepted by "Import TXT" (1 MiB). */
    const val IMPORT_MAX_BYTES = 1_048_576L

    fun projectName(name: String): InputProblem? = required(name, PROJECT_NAME_MAX)

    fun script(text: String): InputProblem? =
        if (text.length > SCRIPT_MAX_CHARS) InputProblem.TOO_LONG else null

    /**
     * A pronunciation entry needs a term and a reading. Terms are matched
     * case-insensitively, so "NASA" and "nasa" count as the same word.
     */
    fun pronunciation(term: String, reading: String, existingTerms: Collection<String>): Pair<InputProblem?, InputProblem?> {
        val termProblem = required(term, PRONUNCIATION_TERM_MAX)
            ?: if (existingTerms.any { normalizeTerm(it) == normalizeTerm(term) }) InputProblem.DUPLICATE else null
        val readingProblem = required(reading, PRONUNCIATION_READING_MAX)
        return termProblem to readingProblem
    }

    fun normalizeTerm(term: String): String = term.trim().lowercase()

    private fun required(value: String, max: Int): InputProblem? = when {
        value.isBlank() -> InputProblem.EMPTY
        value.trim().length > max -> InputProblem.TOO_LONG
        else -> null
    }
}
