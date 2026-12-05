package io.github.tankimprio.voicestudio.domain.tts

import org.junit.Assert.assertEquals
import org.junit.Test

class DeliveryScriptTest {
    @Test
    fun plainTextIsOneNormalSegment() {
        val parsed = DeliveryScript.parse("Hello world.")
        assertEquals(listOf(DeliveryScript.Segment("Hello world.")), parsed.segments)
        assertEquals(emptyList<String>(), parsed.unsupportedTags)
    }

    @Test
    fun tagsChangeTheFollowingText() {
        val parsed = DeliveryScript.parse("Hi. [pause] [slow] Take a breath. [loud][fast] Go! [normal] Done.")
        val s = parsed.segments
        assertEquals(4, s.size)
        assertEquals("Hi.", s[0].text)
        assertEquals(DeliveryScript.DEFAULT_PAUSE_MS, s[1].pauseBeforeMs)
        assertEquals(DeliveryScript.SLOW, s[1].speedFactor)
        assertEquals(DeliveryScript.FAST, s[2].speedFactor)
        assertEquals(DeliveryScript.LOUD, s[2].volume)
        assertEquals(1f, s[3].speedFactor)
        assertEquals(1f, s[3].volume)
    }

    @Test
    fun pauseLengthsAreReadAndLimited() {
        assertEquals(2_000, DeliveryScript.parse("a [pause 2s] b").segments[1].pauseBeforeMs)
        assertEquals(300, DeliveryScript.parse("a [pause 300ms] b").segments[1].pauseBeforeMs)
        assertEquals(DeliveryScript.MAX_PAUSE_MS, DeliveryScript.parse("a [pause 60s] b").segments[1].pauseBeforeMs)
    }

    @Test
    fun unsupportedTagsAreRemovedAndReported() {
        val parsed = DeliveryScript.parse("আমি [laughs] খুশি [laughs]।")
        assertEquals(listOf("[laughs]"), parsed.unsupportedTags)
        assertEquals(listOf("আমি খুশি ।"), parsed.segments.map { it.text })
    }

    @Test
    fun plainTextDropsTags() {
        assertEquals("Hi there", DeliveryScript.plainText("Hi [pause] there"))
    }
}
