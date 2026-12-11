package io.github.tankimprio.voicestudio.domain.accounts

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ColabLimitTest {
    @Test
    fun aMarkLastsOneDay() {
        val at = 1_000_000L
        assertFalse(ColabLimit.isActive(null, at))
        assertTrue(ColabLimit.isActive(at, at))
        assertTrue(ColabLimit.isActive(at, at + ColabLimit.SHOWN_FOR_MS - 1))
        assertFalse(ColabLimit.isActive(at, at + ColabLimit.SHOWN_FOR_MS))
        assertFalse(ColabLimit.isActive(at, at - 1)) // a clock set back does not keep it forever
    }
}
