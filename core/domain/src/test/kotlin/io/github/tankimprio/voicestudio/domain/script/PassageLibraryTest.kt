package io.github.tankimprio.voicestudio.domain.script

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Validates the real passage files shipped in the app, so a broken edit fails the cloud build. */
class PassageLibraryTest {
    private fun load(language: RecordingLanguage): List<Passage> {
        val file = File("../../app/src/main/assets/passages/${language.code}.txt")
        assertTrue("Missing ${file.path}", file.isFile)
        return PassageFormat.parse(language, file.readText())
    }

    @Test
    fun everyLanguageHasSessionPassagesInEveryCategoryAndTwoReferences() {
        RecordingLanguage.entries.forEach { language ->
            val passages = load(language)
            val sessions = passages.filter { it.use == PassageUse.SESSION }
            PassageCategory.entries.forEach { category ->
                assertTrue("$language has no $category passage", sessions.any { it.category == category })
            }
            assertEquals(2, PassagePicker.referencePassages(passages, language).size)
            assertTrue("$language: only ${sessions.size} session passages", sessions.size >= 40)
        }
    }

    @Test
    fun idsMatchTheirLanguageAndTextsAreUnique() {
        RecordingLanguage.entries.forEach { language ->
            val passages = load(language)
            passages.forEach { assertTrue(it.id, it.id.startsWith(language.code + "-")) }
            assertEquals(passages.size, passages.map { it.text }.toSet().size)
        }
    }

    /** Estimates use a brisk pace; real reading with natural pauses usually takes longer. */
    @Test
    fun sessionPassagesFitTheSessionLength() {
        RecordingLanguage.entries.forEach { language ->
            load(language).filter { it.use == PassageUse.SESSION }.forEach {
                assertTrue("${it.id} is ${it.estimatedMillis} ms", it.estimatedMillis in 20_000L..60_000L)
            }
        }
    }
}
