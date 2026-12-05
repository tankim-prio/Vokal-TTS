package io.github.tankimprio.voicestudio.domain.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextChunkerTest {
    @Test
    fun joinsShortSentencesUpToTheLimit() {
        val pieces = TextChunker.split("Hello there. How are you? I am fine!", maxChars = 280)
        assertEquals(listOf("Hello there. How are you? I am fine!"), pieces)
    }

    @Test
    fun splitsAtBanglaDanda() {
        val text = "আমি ভাত খাই। তুমি কী খাও? " + "অনেক কথা ".repeat(40)
        val pieces = TextChunker.split(text, maxChars = 60)
        assertTrue(pieces.first().startsWith("আমি ভাত খাই।"))
        assertTrue(pieces.all { it.length <= 60 })
    }

    @Test
    fun breaksVeryLongSentencesAtCommasOrSpaces() {
        val long = "one two three, four five six, seven eight nine ".repeat(10)
        val pieces = TextChunker.split(long, maxChars = 50)
        assertTrue(pieces.size > 1)
        assertTrue(pieces.all { it.length <= 50 && it.isNotBlank() })
        assertEquals(long.split(Regex("\\s+")).filter { it.isNotBlank() }.size, pieces.joinToString(" ").split(" ").size)
    }

    @Test
    fun ignoresEmptyAndPunctuationOnlyText() {
        assertEquals(emptyList<String>(), TextChunker.split("   \n ... !!  "))
    }

    @Test
    fun keepsLineBreaksAsSentenceEnds() {
        val pieces = TextChunker.split("Title\nBody text here.", maxChars = 20)
        assertEquals(listOf("Title", "Body text here."), pieces)
    }
}
