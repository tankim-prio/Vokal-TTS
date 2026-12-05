package io.github.tankimprio.voicestudio.domain.consent

import io.github.tankimprio.voicestudio.domain.script.RecordingLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ConsentStatementTest {
    @Test
    fun englishStatementContainsTheSpokenCode() {
        val statement = ConsentStatement.create(RecordingLanguage.ENGLISH, Random(7))
        assertEquals(ConsentStatement.CODE_LENGTH, statement.code.length)
        assertTrue(statement.text.contains(statement.code.toList().joinToString(" ")))
        assertEquals(ConsentStatement.REVISION, statement.revision)
    }

    @Test
    fun banglaStatementUsesBanglaDigits() {
        val statement = ConsentStatement.create(RecordingLanguage.BANGLA, Random(7))
        assertTrue(statement.text.none { it in '0'..'9' })
        assertTrue(statement.text.any { it in '০'..'৯' })
    }

    @Test
    fun statementsAreRandomised() {
        val codes = (1..20).map { ConsentStatement.create(RecordingLanguage.ENGLISH, Random(it)).code }.toSet()
        assertNotEquals(1, codes.size)
    }
}
