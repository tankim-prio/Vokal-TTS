package io.github.tankimprio.voicestudio.domain.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InputRulesTest {

    @Test
    fun `project name is required and limited`() {
        assertEquals(InputProblem.EMPTY, InputRules.projectName("  "))
        assertEquals(InputProblem.TOO_LONG, InputRules.projectName("x".repeat(InputRules.PROJECT_NAME_MAX + 1)))
        assertNull(InputRules.projectName("History documentary"))
    }

    @Test
    fun `script length is limited`() {
        assertNull(InputRules.script(""))
        assertEquals(InputProblem.TOO_LONG, InputRules.script("x".repeat(InputRules.SCRIPT_MAX_CHARS + 1)))
    }

    @Test
    fun `pronunciation needs term and reading`() {
        val (term, reading) = InputRules.pronunciation("", "", emptyList())
        assertEquals(InputProblem.EMPTY, term)
        assertEquals(InputProblem.EMPTY, reading)
    }

    @Test
    fun `pronunciation terms are unique ignoring case and spaces`() {
        val (term, reading) = InputRules.pronunciation(" nasa ", "Nassa", listOf("NASA"))
        assertEquals(InputProblem.DUPLICATE, term)
        assertNull(reading)
    }

    @Test
    fun `valid pronunciation passes`() {
        val (term, reading) = InputRules.pronunciation("Dhaka", "DHAA-ka", listOf("NASA"))
        assertNull(term)
        assertNull(reading)
    }
}
