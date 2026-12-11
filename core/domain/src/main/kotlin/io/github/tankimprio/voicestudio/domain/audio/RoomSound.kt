package io.github.tankimprio.voicestudio.domain.audio

/** What a room-sound recording showed. */
enum class RoomSoundResult {
    /** Usable: nobody spoke and the microphone did not distort. */
    GOOD,

    /** Speech or other loud sound was heard while the user should have been quiet. */
    SPEECH_HEARD,

    /** The microphone distorted, so the sample does not describe the room. */
    DISTORTED,

    /** Stopped too early to describe the room. */
    TOO_SHORT,
}

/** How loud the room itself is, shown to the user in plain words. */
enum class RoomLevel { VERY_QUIET, SOME_SOUND, LOUD }

/**
 * The room-sound sample (owner decision 2026-12-11): before each sitting the user stays quiet
 * for [CAPTURE_MILLIS] so the room's own sound (fan, air conditioner, hum) is recorded.
 * The cleaning step uses it later to remove that sound from the sessions of the same sitting.
 *
 * It never counts toward a recording package.
 */
object RoomSound {
    const val CAPTURE_MILLIS = 15_000L
    const val MIN_MILLIS = 10_000L

    /** More detected "speech" than this means somebody talked or something loud happened. */
    const val MAX_VOICED_MILLIS = 1_500L
    const val MAX_CLIPPED_RATIO = 0.001

    /** A new sitting starts when nothing was recorded for this long; it then needs its own sample. */
    const val SITTING_GAP_MILLIS = 60 * 60 * 1000L

    const val VERY_QUIET_BELOW_DBFS = -60.0
    const val LOUD_FROM_DBFS = -45.0

    fun evaluate(m: AudioMeasurements): RoomSoundResult = when {
        m.totalMillis < MIN_MILLIS -> RoomSoundResult.TOO_SHORT
        m.clippedRatio > MAX_CLIPPED_RATIO -> RoomSoundResult.DISTORTED
        m.voicedMillis > MAX_VOICED_MILLIS -> RoomSoundResult.SPEECH_HEARD
        else -> RoomSoundResult.GOOD
    }

    fun level(m: AudioMeasurements): RoomLevel = when {
        m.noiseFloorDbfs < VERY_QUIET_BELOW_DBFS -> RoomLevel.VERY_QUIET
        m.noiseFloorDbfs < LOUD_FROM_DBFS -> RoomLevel.SOME_SOUND
        else -> RoomLevel.LOUD
    }

    /**
     * Whether a fresh sample is needed before recording sessions now.
     * [lastRoomAt] is the newest sample, [lastSessionAt] the newest saved session (null when none).
     */
    fun needed(lastRoomAt: Long?, lastSessionAt: Long?, now: Long): Boolean {
        if (lastRoomAt == null) return true
        val lastActivity = maxOf(lastRoomAt, lastSessionAt ?: lastRoomAt)
        return now - lastActivity > SITTING_GAP_MILLIS || now < lastRoomAt
    }

    /**
     * The sample that belongs to a session recorded at [sessionAt]: the newest one taken at or
     * before it. Sessions recorded before any sample (older voices) use the earliest sample.
     */
    fun sampleFor(sessionAt: Long, sampleTimes: List<Long>): Long? {
        if (sampleTimes.isEmpty()) return null
        return sampleTimes.filter { it <= sessionAt }.maxOrNull() ?: sampleTimes.min()
    }
}
