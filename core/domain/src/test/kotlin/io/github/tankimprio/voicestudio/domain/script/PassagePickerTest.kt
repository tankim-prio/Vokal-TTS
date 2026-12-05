package io.github.tankimprio.voicestudio.domain.script

import io.github.tankimprio.voicestudio.domain.recording.RecordingPackage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PassagePickerTest {
    private fun p(id: String, category: PassageCategory, difficulty: Int = 1, use: PassageUse = PassageUse.SESSION) =
        Passage(id, RecordingLanguage.ENGLISH, category, use, difficulty, "Read naturally.", "word ".repeat(100), 1)

    private val library = listOf(
        p("e1", PassageCategory.EVERYDAY, 2),
        p("e2", PassageCategory.EVERYDAY, 1),
        p("s1", PassageCategory.STORY),
        p("n1", PassageCategory.NUMBERS),
        p("r1", PassageCategory.EVERYDAY, use = PassageUse.REFERENCE),
    )

    @Test
    fun categoryTargetsAddUpToThePackageLength() {
        RecordingPackage.entries.forEach { pkg ->
            assertEquals(pkg.targetMinutes, PassageCategory.entries.sumOf { it.targetMinutes(pkg) })
        }
    }

    @Test
    fun startsWithTheLargestCategoryAndTheEasiestPassage() {
        val next = PassagePicker.next(library, RecordingPackage.GAMMA, emptyMap(), emptySet())
        assertEquals("e2", next?.id)
    }

    @Test
    fun movesToTheCategoryFurthestBehind() {
        val accepted = mapOf(PassageCategory.EVERYDAY to 5 * 60_000L)
        val next = PassagePicker.next(library, RecordingPackage.GAMMA, accepted, emptySet())
        assertEquals("s1", next?.id)
    }

    @Test
    fun neverOffersUsedOrReferencePassages() {
        val used = setOf("e1", "e2", "s1", "n1")
        assertNull(PassagePicker.next(library, RecordingPackage.GAMMA, emptyMap(), used))
    }

    @Test
    fun referencePassagesAreSeparate() {
        assertEquals(listOf("r1"), PassagePicker.referencePassages(library, RecordingLanguage.ENGLISH).map { it.id })
        assertEquals(emptyList<Passage>(), PassagePicker.referencePassages(library, RecordingLanguage.BANGLA))
    }

    @Test
    fun estimatedReadingTimeUsesTheLanguagePace() {
        assertEquals(40_000L, p("x", PassageCategory.STORY).estimatedMillis)
    }
}
