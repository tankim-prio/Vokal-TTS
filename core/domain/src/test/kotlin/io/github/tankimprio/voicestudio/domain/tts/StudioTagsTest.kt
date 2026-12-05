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
        assertEquals(listOf("[laugh]"), StudioTags.unsupported(script, VoiceLanguage.BANGLA))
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
        assertEquals(keys("SVARA_TAGS"), StudioTags.BANGLA.toSet())
        assertEquals(keys("TURBO_TAGS"), StudioTags.ENGLISH.toSet())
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
    fun `voice keys match the notebook`() {
        val python = File("../../studio/vokal_studio.py").readText()
        val keys = Regex("""Voice\("([a-z_]+)"""").findAll(python).map { it.groupValues[1] }.toList()
        assertEquals(6, keys.size)
        keys.forEach { assertTrue(it, StudioFile.voiceName("x-$it.wav") != "Studio") }
    }
}
