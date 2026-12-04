package io.github.tankimprio.voicestudio.domain.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingPackageTest {

    @Test
    fun `package durations match the specification`() {
        assertEquals(20, RecordingPackage.ALPHA.targetMinutes)
        assertEquals(30, RecordingPackage.BETA.targetMinutes)
        assertEquals(45, RecordingPackage.GAMMA.targetMinutes)
        assertEquals(60, RecordingPackage.DELTA.targetMinutes)
        assertEquals(1200L, RecordingPackage.ALPHA.targetSeconds)
    }

    @Test
    fun `greek symbols are used`() {
        assertEquals(listOf("α", "β", "γ", "δ"), RecordingPackage.ordered.map { it.symbol })
    }

    @Test
    fun `session estimates match the specification table`() {
        // Spec section 19: 30 s / 45 s / 60 s sessions.
        val expected = mapOf(
            RecordingPackage.ALPHA to Triple(40, 27, 20),
            RecordingPackage.BETA to Triple(60, 40, 30),
            RecordingPackage.GAMMA to Triple(90, 60, 45),
            RecordingPackage.DELTA to Triple(120, 80, 60),
        )
        expected.forEach { (pkg, sessions) ->
            assertEquals("$pkg at 30 s", sessions.first, pkg.estimatedSessions(30))
            assertEquals("$pkg at 45 s", sessions.second, pkg.estimatedSessions(45))
            assertEquals("$pkg at 60 s", sessions.third, pkg.estimatedSessions(60))
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `session length must be positive`() {
        RecordingPackage.ALPHA.estimatedSessions(0)
    }

    @Test
    fun `upgrade minutes match the specification table`() {
        // Spec section 41.
        assertEquals(10, RecordingPackage.additionalMinutesForUpgrade(RecordingPackage.ALPHA, RecordingPackage.BETA))
        assertEquals(25, RecordingPackage.additionalMinutesForUpgrade(RecordingPackage.ALPHA, RecordingPackage.GAMMA))
        assertEquals(40, RecordingPackage.additionalMinutesForUpgrade(RecordingPackage.ALPHA, RecordingPackage.DELTA))
        assertEquals(15, RecordingPackage.additionalMinutesForUpgrade(RecordingPackage.BETA, RecordingPackage.GAMMA))
        assertEquals(30, RecordingPackage.additionalMinutesForUpgrade(RecordingPackage.BETA, RecordingPackage.DELTA))
        assertEquals(15, RecordingPackage.additionalMinutesForUpgrade(RecordingPackage.GAMMA, RecordingPackage.DELTA))
    }

    @Test
    fun `downgrades and same-package upgrades are not allowed`() {
        assertNull(RecordingPackage.additionalMinutesForUpgrade(RecordingPackage.BETA, RecordingPackage.ALPHA))
        assertNull(RecordingPackage.additionalMinutesForUpgrade(RecordingPackage.DELTA, RecordingPackage.DELTA))
        assertFalse(RecordingPackage.ALPHA.isUpgradeFrom(RecordingPackage.ALPHA))
        assertTrue(RecordingPackage.DELTA.isUpgradeFrom(RecordingPackage.ALPHA))
    }
}
