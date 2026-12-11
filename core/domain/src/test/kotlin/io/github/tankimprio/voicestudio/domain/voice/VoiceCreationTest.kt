package io.github.tankimprio.voicestudio.domain.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCreationTest {
    private fun rec(path: String, at: Long, text: String = "কথা।", matches: Boolean = true) =
        CreationRecording(path, text, matches, at)

    @Test
    fun datasetIsPerVoiceInTheUsersAccount() {
        assertEquals("tankim/vokal-my-voice-7", VoiceCreation.datasetRepo(" tankim ", 7))
    }

    @Test
    fun eachSessionGetsTheRoomSampleOfItsSitting() {
        val json = VoiceCreation.manifest(
            "bn",
            sessions = listOf(rec("sessions/a.wav", 50), rec("sessions/b.wav", 600), rec("sessions/c.wav", 950)),
            rooms = listOf(rec("room/r1.wav", 100), rec("room/r2.wav", 900)),
        )
        // Before any sample: the earliest; then the newest earlier one.
        assertTrue(json.contains("{\"file\":\"sessions/a.wav\",\"text\":\"কথা।\",\"text_matches\":true,\"room\":\"room/r1.wav\"}"))
        assertTrue(json.contains("\"file\":\"sessions/b.wav\",\"text\":\"কথা।\",\"text_matches\":true,\"room\":\"room/r1.wav\""))
        assertTrue(json.contains("\"file\":\"sessions/c.wav\",\"text\":\"কথা।\",\"text_matches\":true,\"room\":\"room/r2.wav\""))
        assertTrue(json.endsWith("\"rooms\":[\"room/r1.wav\",\"room/r2.wav\"]}"))
    }

    @Test
    fun noRoomSampleIsWrittenAsNull() {
        val json = VoiceCreation.manifest("bn", listOf(rec("sessions/a.wav", 1, matches = false)), emptyList())
        assertTrue(json.contains("\"text_matches\":false,\"room\":null"))
    }

    @Test
    fun jobCarriesWhatTheNotebookNeeds() {
        val json = VoiceCreation.jobJson("j1", "me/vokal-my-voice-1", "hf_x\"y", "me/vokal-bangla")
        assertTrue(json.startsWith("{\"app\":\"vokal-tts\",\"kind\":\"create_voice\""))
        assertTrue(json.contains("\"hf_token\":\"hf_x\\\"y\""))
        assertTrue(json.contains("\"bangla_repo\":\"me/vokal-bangla\""))
        assertFalse(VoiceCreation.jobJson("j1", "d/s", "t", null).contains("bangla_repo"))
    }

    @Test
    fun stagesMapToFourSteps() {
        assertEquals(1, VoiceCreation.stageStep("download"))
        assertEquals(2, VoiceCreation.stageStep("clean"))
        assertEquals(3, VoiceCreation.stageStep("sample"))
        assertEquals(4, VoiceCreation.stageStep("upload"))
    }
}

class OwnBanglaJobTest {
    private val base = io.github.tankimprio.voicestudio.domain.tts.StudioJob.toJson("কথা", io.github.tankimprio.voicestudio.domain.tts.StudioVoice.BANGLA_FEMALE)

    @Test
    fun ownVoiceIsAddedForBanglaOnly() {
        val job = io.github.tankimprio.voicestudio.domain.tts.StudioJob
        val bangla = io.github.tankimprio.voicestudio.domain.tts.StudioVoice.BANGLA_FEMALE
        val english = io.github.tankimprio.voicestudio.domain.tts.StudioVoice.ENGLISH_US
        assertTrue(job.withOwnBangla(base, bangla, "me/vokal-my-voice-1", " hf_t ").endsWith(",\"own_bangla\":{\"repo\":\"me/vokal-my-voice-1\",\"token\":\"hf_t\"}}"))
        assertEquals(base, job.withOwnBangla(base, english, "me/vokal-my-voice-1", "hf_t"))
        assertEquals(base, job.withOwnBangla(base, bangla, null, "hf_t"))
        assertEquals(base, job.withOwnBangla(base, bangla, "me/vokal-my-voice-1", null))
    }
}

class OfflineVoiceTest {
    @Test
    fun biggerPackagesTrainLongerWithinKagglesLimit() {
        val minutes = io.github.tankimprio.voicestudio.domain.recording.RecordingPackage.entries.map { OfflineVoice.trainMinutes(it) }
        assertEquals(minutes.sorted(), minutes)
        assertTrue(minutes.all { it in 60..300 })
        assertTrue(OfflineVoice.giveUpAfterMs(300) < 12 * 60 * 60_000L)
    }

    @Test
    fun versionsAreNamed() {
        assertEquals("আমার কণ্ঠ ১ · v2", OfflineVoice.packName(" আমার কণ্ঠ ১ ", 2))
    }

    @Test
    fun jobCarriesTheTrainingTime() {
        val json = OfflineVoice.jobJson("j", "me/vokal-my-voice-1", "t", 90)
        assertTrue(json.contains("\"kind\":\"train_offline\"") && json.endsWith("\"train_minutes\":90}"))
    }
}
