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

    @Test
    fun showsUsedTimeAndWhenItComesBack() {
        val quota = KaggleQuota.of(used = "43200s", reserved = "0s", allowed = "108000s", refresh = "2026-12-12T00:00:00Z")!!
        assertEquals(12L, quota.hoursUsed)
        assertEquals(30L, quota.hoursAllowed)
        assertEquals(0.4f, quota.usedFraction, 0.001f)
        val now = java.time.Instant.parse("2026-12-10T18:30:00Z")
        assertEquals(java.time.Instant.parse("2026-12-12T00:00:00Z"), quota.resetsAt(now))
    }

    @Test
    fun withoutKagglesTimeTheResetIsTheNextSaturday() {
        val quota = KaggleQuota.of(used = "0s", reserved = null, allowed = "108000s", refresh = "not a time")!!
        // Thursday evening UTC: Saturday 00:00 UTC comes next.
        assertEquals(
            java.time.Instant.parse("2026-12-12T00:00:00Z"),
            quota.resetsAt(java.time.Instant.parse("2026-12-10T18:30:00Z")),
        )
        // Exactly Saturday 00:00: the next one, a week later.
        assertEquals(
            java.time.Instant.parse("2026-12-19T00:00:00Z"),
            KaggleQuota.nextSaturdayUtc(java.time.Instant.parse("2026-12-12T00:00:00Z")),
        )
    }
}
