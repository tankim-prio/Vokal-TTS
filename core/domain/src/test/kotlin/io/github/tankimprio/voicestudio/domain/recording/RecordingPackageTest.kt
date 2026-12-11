package io.github.tankimprio.voicestudio.domain.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingPackageTest {

    @Test
    fun `package durations are 5, 10, 20, 30 and 45 minutes`() {
        assertEquals(listOf(5, 10, 20, 30, 45), RecordingPackage.ordered.map { it.targetMinutes })
        assertEquals(300L, RecordingPackage.ALPHA.targetSeconds)
        assertEquals(2_700L, RecordingPackage.EPSILON.targetSeconds)
    }

    @Test
    fun `greek symbols are used in size order`() {
        assertEquals(listOf("α", "β", "γ", "δ", "ε"), RecordingPackage.ordered.map { it.symbol })
    }

    @Test
    fun `session estimates round up`() {
        val expected = mapOf(
            RecordingPackage.ALPHA to Triple(10, 7, 5),
            RecordingPackage.BETA to Triple(20, 14, 10),
            RecordingPackage.GAMMA to Triple(40, 27, 20),
            RecordingPackage.DELTA to Triple(60, 40, 30),
            RecordingPackage.EPSILON to Triple(90, 60, 45),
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
    fun `upgrades reuse accepted recordings`() {
        assertEquals(5, RecordingPackage.additionalMinutesForUpgrade(RecordingPackage.ALPHA, RecordingPackage.BETA))
        assertEquals(15, RecordingPackage.additionalMinutesForUpgrade(RecordingPackage.ALPHA, RecordingPackage.GAMMA))
        assertEquals(10, RecordingPackage.additionalMinutesForUpgrade(RecordingPackage.BETA, RecordingPackage.GAMMA))
        assertEquals(10, RecordingPackage.additionalMinutesForUpgrade(RecordingPackage.GAMMA, RecordingPackage.DELTA))
        assertEquals(25, RecordingPackage.additionalMinutesForUpgrade(RecordingPackage.GAMMA, RecordingPackage.EPSILON))
        assertEquals(15, RecordingPackage.additionalMinutesForUpgrade(RecordingPackage.DELTA, RecordingPackage.EPSILON))
    }

    @Test
    fun `downgrades and same package are not upgrades`() {
        assertNull(RecordingPackage.additionalMinutesForUpgrade(RecordingPackage.BETA, RecordingPackage.ALPHA))
        assertNull(RecordingPackage.additionalMinutesForUpgrade(RecordingPackage.EPSILON, RecordingPackage.EPSILON))
        assertFalse(RecordingPackage.ALPHA.isUpgradeFrom(RecordingPackage.ALPHA))
        assertTrue(RecordingPackage.EPSILON.isUpgradeFrom(RecordingPackage.ALPHA))
    }

    @Test
    fun `storage ids are unique and round-trip`() {
        assertEquals(RecordingPackage.entries.size, RecordingPackage.entries.map { it.storageId }.toSet().size)
        RecordingPackage.entries.forEach { assertEquals(it, RecordingPackage.fromStorageId(it.storageId)) }
        assertNull(RecordingPackage.fromStorageId("unknown"))
        assertNull(RecordingPackage.fromStorageId(null))
    }

    @Test
    fun `voices saved before the package change keep their length`() {
        assertEquals(20, RecordingPackage.fromStorageId("ALPHA")?.targetMinutes)
        assertEquals(30, RecordingPackage.fromStorageId("BETA")?.targetMinutes)
        assertEquals(45, RecordingPackage.fromStorageId("GAMMA")?.targetMinutes)
        assertEquals(45, RecordingPackage.fromStorageId("DELTA")?.targetMinutes)
    }

    @Test
    fun newVoicesChooseFromFourPackages() {
        // Owner decision 2026-12-11: Epsilon is no longer offered; old Epsilon voices still load.
        assertEquals(listOf(5, 10, 20, 30), RecordingPackage.offered.map { it.targetMinutes })
        assertEquals(RecordingPackage.EPSILON, RecordingPackage.fromStorageId("min45"))
    }
}
