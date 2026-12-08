package io.github.tankimprio.voicestudio.domain.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StudioTagsTest {
    @Test
    fun `aliases and case map to studio names`() {
        assertEquals("angry", StudioTags.canonical("[ANGER]"))
        assertEquals("laugh", StudioTags.canonical("laughs"))
        assertEquals("clear throat", StudioTags.canonical("clear   throat"))
        assertEquals("neutral", StudioTags.canonical("neutral"))
        assertNull(StudioTags.canonical("pause"))
        assertNull(StudioTags.canonical("wobble"))
        assertTrue(StudioTags.isStudioTag("whispering"))
        assertFalse(StudioTags.isStudioTag("slow"))
    }

    @Test
    fun `unsupported tags depend on the language`() {
        val script = "[happy] Hi [laugh] there. [sad] Bye. [pause] [slow] ok [wobble]"
        // The Bangla engine performs every emotion and sound (sounds in the same voice).
        assertEquals(emptyList<String>(), StudioTags.unsupported(script, VoiceLanguage.BANGLA))
        assertEquals(listOf("[sarcastic]"), StudioTags.unsupported("[sarcastic] hi [crying]", VoiceLanguage.BANGLA))
        assertEquals(listOf("[sad]"), StudioTags.unsupported(script, VoiceLanguage.ENGLISH))
    }

    @Test
    fun `buttons only offer tags the voice can perform`() {
        assertTrue(StudioTags.BANGLA.containsAll(StudioTags.buttonsFor(VoiceLanguage.BANGLA)))
        assertTrue(StudioTags.ENGLISH.containsAll(StudioTags.buttonsFor(VoiceLanguage.ENGLISH)))
    }

    @Test
    fun `tag lists match the Colab notebook engine`() {
        val python = File("../../studio/vokal_studio.py").readText()
        fun tuple(name: String): List<String> {
            val body = Regex("""$name = \(([^)]*)\)""").find(python)!!.groupValues[1]
            return Regex(""""([^"]+)"""").findAll(body).map { it.groupValues[1] }.toList()
        }
        fun keys(name: String): Set<String> {
            val body = Regex("""$name = \{(.*?)\n}""", RegexOption.DOT_MATCHES_ALL).find(python)!!.groupValues[1]
            return Regex(""""([^"]+)":""").findAll(body).map { it.groupValues[1] }.toSet()
        }
        assertEquals(tuple("EMOTIONS"), StudioTags.EMOTIONS)
        assertEquals(tuple("STYLES"), StudioTags.STYLES)
        assertEquals(tuple("SOUNDS"), StudioTags.SOUNDS)
        assertEquals(tuple("FILLERS"), StudioTags.FILLERS)
        assertEquals(keys("BANGLA_TAGS") + keys("BANGLA_SOUNDS") + StudioTags.FILLERS, StudioTags.BANGLA.toSet())
        assertEquals(keys("SVARA_TAGS") + StudioTags.FILLERS, StudioTags.SVARA.toSet())
        assertEquals(keys("TURBO_TAGS") + StudioTags.FILLERS, StudioTags.ENGLISH.toSet())
        val aliases = keys("ALIASES") - "neutral"
        aliases.forEach { assertTrue(it, StudioTags.isStudioTag(it)) }
    }
}

class StudioFileTest {
    @Test
    fun `audio extensions and mime types are recognised`() {
        assertEquals("wav", StudioFile.extensionOf("vokal-studio-20261206-012000-bn_female.WAV"))
        assertEquals("mp3", StudioFile.extensionOf("song.mp3"))
        assertNull(StudioFile.extensionOf("notes.txt"))
        assertNull(StudioFile.extensionOf(null))
        assertEquals("wav", StudioFile.extensionForMime("audio/x-wav"))
        assertNull(StudioFile.extensionForMime("video/mp4"))
        assertEquals("audio/mpeg", StudioFile.mimeOf("a.mp3"))
        assertEquals("audio/wav", StudioFile.mimeOf("x.wav"))
    }

    @Test
    fun `notebook file names give a readable voice name`() {
        assertEquals("Studio · Bangla female", StudioFile.voiceName("vokal-studio-20261206-012000-bn_female.wav"))
        assertEquals("Studio · English (US), my voice sample", StudioFile.voiceName("vokal-studio-1-en_us_mine.wav"))
        assertEquals("Studio · English (US)", StudioFile.voiceName("vokal-studio-1-en_us.wav"))
        assertEquals("Studio", StudioFile.voiceName("recording.m4a"))
    }

    @Test
    fun `output prefix matches the notebook file names`() {
        val python = File("../../studio/vokal_studio.py").readText()
        assertTrue(python.contains("strftime(\"${StudioFile.OUTPUT_PREFIX}%Y%m%d-%H%M%S\")"))
    }

    @Test
    fun `voice keys match the notebook`() {
        val python = File("../../studio/vokal_studio.py").readText()
        val keys = Regex("""Voice\("([a-z_]+)"""").findAll(python).map { it.groupValues[1] }.toList()
        assertEquals(6, keys.size)
        keys.forEach { assertTrue(it, StudioFile.voiceName("x-$it.wav") != "Studio") }
    }
}

class StudioJobTest {
    private val sampleText = "আজ বৃষ্টি। [happy] \"Yes!\" she said\\\\no.\nLine 2\ttab"

    @Test
    fun `studio file matches the fixture the notebook test reads`() {
        val fixture = File("../../studio/testdata/sample-job.json").readText()
        assertEquals(fixture, StudioJob.toJson(sampleText, StudioVoice.BANGLA_FEMALE))
    }

    @Test
    fun `own voice confirmation is only written for the own-voice sample`() {
        assertTrue(StudioJob.toJson("Hi", StudioVoice.ENGLISH_US_MINE, true).contains("\"own_voice_confirmed\":true"))
        assertTrue(StudioJob.toJson("Hi", StudioVoice.ENGLISH_US, true).contains("\"own_voice_confirmed\":false"))
    }

    @Test
    fun `control characters are escaped`() {
        assertEquals("\"a\\u0001b\"", StudioJob.quote("a\u0001b"))
    }

    @Test
    fun `voices match the notebook and suggest by language`() {
        val python = File("../../studio/vokal_studio.py").readText()
        val keys = Regex("""Voice\("([a-z_]+)"""").findAll(python).map { it.groupValues[1] }.toList()
        assertEquals(keys, StudioVoice.entries.map { it.key })
        assertEquals(StudioVoice.BANGLA_FEMALE, StudioVoice.suggestedFor(VoiceLanguage.BANGLA))
        assertEquals(StudioVoice.ENGLISH_US, StudioVoice.suggestedFor(VoiceLanguage.ENGLISH))
        assertEquals(StudioVoice.BANGLA_MALE, StudioVoice.fromKey("bn_male"))
        assertNull(StudioVoice.fromKey("x"))
        assertEquals(listOf("[laugh]"), StudioTags.unsupported("[happy] hi [laugh]", StudioVoice.ENGLISH_INDIAN_FEMALE))
        assertEquals(emptyList<String>(), StudioTags.unsupported("[whisper] hi [laugh]", StudioVoice.BANGLA_MALE))
        assertEquals(emptyList<String>(), StudioTags.unsupported("[happy] hi [laugh]", StudioVoice.ENGLISH_US))
    }
}

class KaggleStudioTest {
    @Test
    fun `status names with or without prefix`() {
        assertEquals(KaggleStudio.Status.RUNNING, KaggleStudio.status("RUNNING"))
        assertEquals(KaggleStudio.Status.COMPLETE, KaggleStudio.status("KERNEL_WORKER_STATUS_COMPLETE"))
        assertEquals(KaggleStudio.Status.QUEUED, KaggleStudio.status("queued"))
        assertEquals(KaggleStudio.Status.CANCELLED, KaggleStudio.status("CANCEL_ACKNOWLEDGED"))
        // Kaggle leaves out its default value, QUEUED, so no status means "waiting for a GPU".
        assertEquals(KaggleStudio.Status.QUEUED, KaggleStudio.status(null))
        assertEquals(KaggleStudio.Status.QUEUED, KaggleStudio.status(""))
        assertEquals(KaggleStudio.Status.UNKNOWN, KaggleStudio.status("SOMETHING_NEW"))
    }

    @Test
    fun `new tokens use Bearer and old keys use Basic`() {
        assertEquals("Bearer KGAT_abc", KaggleStudio.authorization("me", " KGAT_abc "))
        assertEquals("Basic bWU6a2V5", KaggleStudio.authorization("me", "key"))
        assertTrue(KaggleStudio.looksValid("tankim-prio", "0123456789abcdef0123456789abcdef"))
        assertFalse(KaggleStudio.looksValid("a b", "short"))
    }

    @Test
    fun `the script carries the Studio file in Base64`() {
        val job = StudioJob.toJson("আজ [happy] \"ok\"", StudioVoice.BANGLA_FEMALE, quality = "best", jobId = "j1")
        val script = KaggleStudio.script("A = \"__VOKAL_JOB__\"", job)
        val encoded = script.substringAfter("\"").substringBefore("\"")
        assertEquals(job, String(java.util.Base64.getDecoder().decode(encoded), Charsets.UTF_8))
        assertTrue(job.contains("\"quality\":\"best\"") && job.contains("\"job_id\":\"j1\""))
    }

    @Test
    fun `the shipped runner has exactly one placeholder`() {
        val runner = File("../../app/src/main/assets/studio/kaggle_runner.py").readText()
        assertEquals(2, runner.split(KaggleStudio.PLACEHOLDER).size)
        assertTrue(runner.contains("\"" + KaggleStudio.REPORT_FILE + "\""))
    }

    @Test
    fun `save request asks for a private GPU script with internet`() {
        val body = KaggleStudio.saveKernelBody("me", "print(1)\n")
        assertTrue(body.contains("\"slug\":\"me/vokal-studio\""))
        assertTrue(body.contains("\"enableGpu\":true") && body.contains("\"isPrivate\":true"))
        assertTrue(body.contains("\"text\":\"print(1)\\n\""))
    }
}
