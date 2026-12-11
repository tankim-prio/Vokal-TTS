package io.github.tankimprio.voicestudio.domain.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomSoundTest {
    private fun m(total: Long = 15_000, voiced: Long = 0, floor: Double = -58.0, clipped: Double = 0.0) =
        AudioMeasurements(48_000, total, voiced, voiced, voiced, 0, -40.0, floor, -30.0, clipped)

    private val hour = 60 * 60 * 1000L

    @Test
    fun quietRoomIsGood() {
        assertEquals(RoomSoundResult.GOOD, RoomSound.evaluate(m()))
        assertEquals(RoomSoundResult.GOOD, RoomSound.evaluate(m(voiced = 1_500)))
    }

    @Test
    fun talkingIsRefused() {
        assertEquals(RoomSoundResult.SPEECH_HEARD, RoomSound.evaluate(m(voiced = 4_000)))
    }

    @Test
    fun stoppingEarlyIsRefused() {
        assertEquals(RoomSoundResult.TOO_SHORT, RoomSound.evaluate(m(total = 6_000)))
    }

    @Test
    fun distortionIsRefused() {
        assertEquals(RoomSoundResult.DISTORTED, RoomSound.evaluate(m(clipped = 0.01)))
    }

    @Test
    fun levelInPlainWords() {
        assertEquals(RoomLevel.VERY_QUIET, RoomSound.level(m(floor = -70.0)))
        assertEquals(RoomLevel.SOME_SOUND, RoomSound.level(m(floor = -52.0)))
        assertEquals(RoomLevel.LOUD, RoomSound.level(m(floor = -40.0)))
    }

    @Test
    fun firstSittingNeedsASample() {
        assertTrue(RoomSound.needed(lastRoomAt = null, lastSessionAt = null, now = 10 * hour))
        assertTrue(RoomSound.needed(lastRoomAt = null, lastSessionAt = 9 * hour, now = 10 * hour))
    }

    @Test
    fun sameSittingKeepsItsSample() {
        assertFalse(RoomSound.needed(lastRoomAt = 9 * hour, lastSessionAt = null, now = 9 * hour + 1_000))
        // Sessions keep the sitting alive even past an hour after the sample.
        assertFalse(RoomSound.needed(lastRoomAt = 8 * hour, lastSessionAt = 9 * hour + 30 * 60_000, now = 10 * hour))
    }

    @Test
    fun aLongBreakStartsANewSitting() {
        assertTrue(RoomSound.needed(lastRoomAt = 8 * hour, lastSessionAt = 8 * hour + 60_000, now = 10 * hour))
    }

    @Test
    fun clockGoingBackwardsAsksAgain() {
        assertTrue(RoomSound.needed(lastRoomAt = 10 * hour, lastSessionAt = null, now = 9 * hour))
    }

    @Test
    fun sessionsUseTheNewestEarlierSample() {
        val samples = listOf(100L, 500L, 900L)
        assertEquals(500L, RoomSound.sampleFor(600L, samples))
        assertEquals(900L, RoomSound.sampleFor(900L, samples))
        // Recorded before any sample (a voice from before this feature): the earliest sample.
        assertEquals(100L, RoomSound.sampleFor(50L, samples))
        assertNull(RoomSound.sampleFor(50L, emptyList()))
    }
}
