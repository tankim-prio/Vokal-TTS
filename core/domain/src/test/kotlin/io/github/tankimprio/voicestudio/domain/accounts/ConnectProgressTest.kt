package io.github.tankimprio.voicestudio.domain.accounts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ConnectProgressTest {
    @Test
    fun encodesAndDecodes() {
        val progress = ConnectProgress(step = 1, total = 4)
        assertEquals("1/4/s", progress.encode())
        assertEquals(progress, ConnectProgress.decode(progress.encode()))
        assertEquals(ConnectProgress(1, 2, tokenMode = true), ConnectProgress.decode("1/2/t"))
        assertEquals(2, progress.shownStep)
    }

    @Test
    fun damagedValuesStartFromTheBeginning() {
        listOf(null, "", "1/4", "x/4/s", "1/x/s", "1/4/q", "4/4/s", "-1/4/s", "0/0/s", "0/11/s", "1/4/s/extra")
            .forEach { assertNull("decode($it)", ConnectProgress.decode(it)) }
    }

    @Test
    fun rejectsStepsOutsideTheWizard() {
        assertThrows(IllegalArgumentException::class.java) { ConnectProgress(step = 4, total = 4) }
        assertThrows(IllegalArgumentException::class.java) { ConnectProgress(step = 0, total = 0) }
    }

    @Test
    fun resumesOnlyTheSameSetOfSteps() {
        val saved = ConnectProgress(2, 4)
        assertEquals(2, ConnectProgress.resumeStep(saved, total = 4))
        assertEquals(0, ConnectProgress.resumeStep(null, total = 4))
        assertEquals(0, ConnectProgress.resumeStep(saved, total = 3))
        assertEquals(0, ConnectProgress.resumeStep(ConnectProgress(1, 2, tokenMode = false), total = 2, tokenMode = true))
        assertEquals(1, ConnectProgress.resumeStep(ConnectProgress(1, 2, tokenMode = true), total = 2, tokenMode = true))
    }
}
