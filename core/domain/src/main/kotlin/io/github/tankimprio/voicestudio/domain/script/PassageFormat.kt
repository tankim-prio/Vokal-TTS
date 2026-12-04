package io.github.tankimprio.voicestudio.domain.script

/**
 * Reads the passage library files (the `.txt` files in app/src/main/assets/passages).
 *
 * The format is plain text so passages can be reviewed and edited without tools:
 * ```
 * id: en-everyday-01
 * category: everyday
 * use: session
 * difficulty: 1
 * revision: 1
 * instruction: Read in a relaxed, natural voice.
 * text:
 * The passage itself, on one or more lines.
 * ---
 * ```
 * Lines starting with `#` before a record are comments.
 */
object PassageFormat {
    const val SEPARATOR = "---"

    class FormatException(message: String) : IllegalArgumentException(message)

    fun parse(language: RecordingLanguage, content: String): List<Passage> {
        val passages = mutableListOf<Passage>()
        val ids = mutableSetOf<String>()
        content.replace("\r\n", "\n").split("\n$SEPARATOR").forEachIndexed { index, block ->
            val lines = block.lines().dropWhile { it.isBlank() || it.trimStart().startsWith("#") }
            if (lines.all { it.isBlank() }) return@forEachIndexed
            val passage = parseRecord(language, lines, index + 1)
            if (!ids.add(passage.id)) throw FormatException("Duplicate passage id ${passage.id}")
            passages += passage
        }
        return passages
    }

    private fun parseRecord(language: RecordingLanguage, lines: List<String>, number: Int): Passage {
        val fields = mutableMapOf<String, String>()
        val textLines = mutableListOf<String>()
        var inText = false
        for (line in lines) {
            if (inText) {
                textLines += line.trim()
                continue
            }
            if (line.isBlank()) continue
            val colon = line.indexOf(':')
            if (colon <= 0) throw FormatException("Record $number: expected 'key: value' but found '$line'")
            val key = line.substring(0, colon).trim()
            val value = line.substring(colon + 1).trim()
            if (key == "text") {
                inText = true
                if (value.isNotEmpty()) textLines += value
            } else {
                fields[key] = value
            }
        }
        fun field(name: String): String =
            fields[name]?.takeIf { it.isNotEmpty() } ?: throw FormatException("Record $number: missing '$name'")

        val id = field("id")
        val text = textLines.filter { it.isNotEmpty() }.joinToString(" ")
        if (text.isEmpty()) throw FormatException("Passage $id has no text")
        val difficulty = field("difficulty").toIntOrNull()?.takeIf { it in 1..3 }
            ?: throw FormatException("Passage $id: difficulty must be 1, 2 or 3")
        return Passage(
            id = id,
            language = language,
            category = PassageCategory.fromKey(field("category"))
                ?: throw FormatException("Passage $id: unknown category '${fields["category"]}'"),
            use = PassageUse.fromKey(field("use"))
                ?: throw FormatException("Passage $id: unknown use '${fields["use"]}'"),
            difficulty = difficulty,
            instruction = field("instruction"),
            text = text,
            revision = field("revision").toIntOrNull() ?: throw FormatException("Passage $id: bad revision"),
        )
    }
}
