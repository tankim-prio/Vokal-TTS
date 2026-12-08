package io.github.tankimprio.voicestudio.domain.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KaggleQuotaTest {
    @Test
    fun readsKaggleDurations() {
        assertEquals(1_234_500L, KaggleQuota.durationMs("1234.5s"))
        assertEquals(108_000_000L, KaggleQuota.durationMs("108000s"))
        assertEquals(0L, KaggleQuota.durationMs(null))
        assertEquals(0L, KaggleQuota.durationMs(""))
        assertNull(KaggleQuota.durationMs("12h"))
        assertNull(KaggleQuota.durationMs("-5s"))
    }

    @Test
    fun hoursLeftCountsUsedAndReservedTime() {
        // 30 h allowed, 17.5 h used, 0.5 h held by a running session: 12 h left.
        val quota = KaggleQuota.of(used = "63000s", reserved = "1800s", allowed = "108000s")!!
        assertEquals(12L, quota.hoursLeft)
        assertFalse(quota.tooLowForSetup)
    }

    @Test
    fun usedUpQuotaIsTooLow() {
        val quota = KaggleQuota.of(used = "108000s", reserved = null, allowed = "108000s")!!
        assertEquals(0L, quota.leftMs)
        assertTrue(quota.tooLowForSetup)
        assertTrue(KaggleQuota.of(used = "106000s", reserved = null, allowed = "108000s")!!.tooLowForSetup)
    }

    @Test
    fun noTotalMeansUnknown() {
        assertNull(KaggleQuota.of(used = "10s", reserved = null, allowed = null))
        assertNull(KaggleQuota.of(used = "bad", reserved = null, allowed = "100s"))
    }
}
