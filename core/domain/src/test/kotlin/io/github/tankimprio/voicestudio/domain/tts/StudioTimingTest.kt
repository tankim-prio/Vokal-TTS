package io.github.tankimprio.voicestudio.domain.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StudioTimingTest {
    private val minute = 60_000L

    @Test
    fun countsSpokenWordsWithoutTags() {
        assertEquals(5, StudioTiming.words("[happy] কী দারুণ খবর! [laugh] আমি পারলাম"))
        assertEquals(3, StudioTiming.words("  Hello [sigh]   there, friend.  "))
        assertEquals(0, StudioTiming.words("[breath] [hmm]"))
    }

    @Test
    fun longerScriptsTakeLonger() {
        assertEquals(9..18, StudioTiming.estimateMinutes(150, best = true))
        assertEquals(30..52, StudioTiming.estimateMinutes(1000, best = true))
        assertEquals(15..32, StudioTiming.estimateMinutes(1000, best = false))
    }

    @Test
    fun workLimitGrowsWithTheScriptWithinBounds() {
        assertEquals(StudioTiming.MIN_LIMIT_MS, StudioTiming.workLimitMs(50, best = true))
        assertEquals(156 * minute, StudioTiming.workLimitMs(1000, best = true))
        assertEquals(StudioTiming.MAX_LIMIT_MS, StudioTiming.workLimitMs(5000, best = true))
    }

    @Test
    fun waitingInLineDoesNotCount() {
        val sent = 1_000_000L
        // Seven hours in line (the owner's case): still following.
        assertNull(StudioTiming.overdue(sent, workStartedAt = 0, now = sent + 7 * 60 * minute, words = 1000, best = true))
        val work = sent + 60 * minute
        assertNull(StudioTiming.overdue(sent, work, now = work + 150 * minute, words = 1000, best = true))
        assertEquals(
            StudioTiming.Overdue.WORK_TOO_LONG,
            StudioTiming.overdue(sent, work, now = work + 157 * minute, words = 1000, best = true),
        )
        assertEquals(
            StudioTiming.Overdue.WAITED_TOO_LONG,
            StudioTiming.overdue(sent, 0, now = sent + 12 * 60 * minute + 1, words = 10, best = true),
        )
    }
}
