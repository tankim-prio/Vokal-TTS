package io.github.tankimprio.voicestudio.domain.script

import org.junit.Assert.assertEquals
import org.junit.Test

class PassageFormatTest {
    private val sample = """
        # Comment line
        id: en-everyday-01
        category: everyday
        use: session
        difficulty: 1
        revision: 1
        instruction: Read in a relaxed voice.
        text:
        First line of the passage,
        second line.
        ---
        id: en-reference-01
        category: everyday
        use: reference
        difficulty: 1
        revision: 2
        instruction: Speak normally.
        text: A short reference.
        ---
    """.trimIndent()

    @Test
    fun parsesRecordsAndJoinsTextLines() {
        val passages = PassageFormat.parse(RecordingLanguage.ENGLISH, sample)
        assertEquals(2, passages.size)
        assertEquals("First line of the passage, second line.", passages[0].text)
        assertEquals(PassageUse.REFERENCE, passages[1].use)
        assertEquals(2, passages[1].revision)
    }

    @Test(expected = PassageFormat.FormatException::class)
    fun rejectsDuplicateIds() {
        PassageFormat.parse(RecordingLanguage.ENGLISH, sample.replace("en-reference-01", "en-everyday-01"))
    }

    @Test(expected = PassageFormat.FormatException::class)
    fun rejectsUnknownCategories() {
        PassageFormat.parse(RecordingLanguage.ENGLISH, sample.replace("category: everyday", "category: songs"))
    }

    @Test(expected = PassageFormat.FormatException::class)
    fun rejectsMissingText() {
        PassageFormat.parse(RecordingLanguage.ENGLISH, "id: a\ncategory: story\nuse: session\ndifficulty: 1\nrevision: 1\ninstruction: x\ntext:\n---")
    }
}
