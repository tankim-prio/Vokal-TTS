package io.github.tankimprio.voicestudio.domain.text

import org.junit.Assert.assertEquals
import org.junit.Test

class ScriptStatsTest {

    @Test
    fun `empty and blank scripts have no words and no duration`() {
        assertEquals(ScriptStats(0, 0, 0), ScriptStats.of(""))
        assertEquals(ScriptStats(0, 3, 0), ScriptStats.of("   "))
    }

    @Test
    fun `words are split on any whitespace`() {
        val stats = ScriptStats.of("Every great story\nbegins  with\ta moment.")
        assertEquals(7, stats.words)
    }

    @Test
    fun `bangla words are counted`() {
        assertEquals(4, ScriptStats.of("আজ সকালে ঘুম থেকে").words)
    }

    @Test
    fun `duration estimate uses the narration pace and rounds up`() {
        assertEquals(60, ScriptStats.of(List(150) { "word" }.joinToString(" ")).estimatedSeconds)
        assertEquals(1, ScriptStats.of("one").estimatedSeconds) // 0.4 s -> 1 s
    }

    @Test
    fun `characters include whitespace`() {
        assertEquals(5, ScriptStats.of("a b c").characters)
    }
}
