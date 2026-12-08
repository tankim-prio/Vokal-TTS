package io.github.tankimprio.voicestudio.domain.accounts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BanglaSetupTimingTest {
    private val minute = 60_000L
    private val sent = 1_000_000L

    @Test
    fun waitingInLineDoesNotCountAgainstTheWorkLimit() {
        // Two hours in Kaggle's line, work not started yet: keep following.
        assertNull(BanglaSetup.overdue(sent, workStartedAt = 0, now = sent + 120 * minute))
    }

    @Test
    fun workHasItsOwnLimit() {
        val work = sent + 60 * minute
        assertNull(BanglaSetup.overdue(sent, work, now = work + 70 * minute))
        assertEquals(BanglaSetup.Overdue.WORK_TOO_LONG, BanglaSetup.overdue(sent, work, now = work + 76 * minute))
    }

    @Test
    fun followingStopsAfterTwelveHours() {
        assertEquals(BanglaSetup.Overdue.WAITED_TOO_LONG, BanglaSetup.overdue(sent, 0, now = sent + 12 * 60 * minute + 1))
    }

    @Test
    fun longQueueAfterThirtyMinutes() {
        assertFalse(BanglaSetup.isLongQueue(sent, sent + 29 * minute))
        assertTrue(BanglaSetup.isLongQueue(sent, sent + 30 * minute))
    }

    @Test
    fun kagglePageNamesTheOwnersScript() {
        assertEquals(
            "https://www.kaggle.com/code/someone/vokal-bangla-setup",
            BanglaSetup.kagglePage(" someone "),
        )
    }
}
