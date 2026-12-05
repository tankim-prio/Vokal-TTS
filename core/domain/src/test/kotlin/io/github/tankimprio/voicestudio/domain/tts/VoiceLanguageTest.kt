package io.github.tankimprio.voicestudio.domain.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceLanguageTest {
    @Test
    fun describesPiperVoices() {
        val amy = VoiceNaming.describe("vits-piper-en_US-amy-low")
        assertEquals("Amy", amy.displayName)
        assertEquals(VoiceLanguage.ENGLISH, amy.language)
        assertEquals("US", amy.region)
        assertEquals("Libritts R", VoiceNaming.describe("vits-piper-en_US-libritts_r-medium").displayName)
    }

    @Test
    fun describesBanglaVoices() {
        val coqui = VoiceNaming.describe("vits-coqui-bn-custom_female")
        assertEquals("Female", coqui.displayName)
        assertEquals(VoiceLanguage.BANGLA, coqui.language)
        assertEquals(VoiceLanguage.BANGLA, VoiceNaming.describe("vits-mms-ben").language)
    }

    @Test
    fun unknownNamesStayAsTheyAre() {
        val own = VoiceNaming.describe("My voice 2026")
        assertEquals("My voice 2026", own.displayName)
        assertEquals(VoiceLanguage.OTHER, own.language)
    }

    @Test
    fun detectsTheTextScript() {
        assertEquals(VoiceLanguage.BANGLA, TextLanguage.detect("আমি আজ খুব খুশি।"))
        assertEquals(VoiceLanguage.ENGLISH, TextLanguage.detect("Hello there, friend."))
        assertEquals(VoiceLanguage.BANGLA, TextLanguage.detect("আমার ফোন Mi A3, খুব ভালো চলছে।"))
        assertEquals(VoiceLanguage.OTHER, TextLanguage.detect("123 !!"))
    }

    @Test
    fun detectsBanglaTokens() {
        assertTrue(TextLanguage.tokensAreBangla(sequenceOf("_ 0", "অ 1", "আ 2")))
        assertFalse(TextLanguage.tokensAreBangla(sequenceOf("_ 0", "a 1", "ə 2")))
    }

    @Test
    fun languageSurvivesRenaming() {
        assertEquals(
            VoiceLanguage.ENGLISH,
            VoiceNaming.languageFromNames("English 1", "vits-piper-en_US-amy-low", "vits-piper-en_US-amy-low/en_US-amy-low.onnx"),
        )
        assertEquals(
            VoiceLanguage.BANGLA,
            VoiceNaming.languageFromNames("Bangla 1", "vits-coqui-bn-custom_female", "vits-coqui-bn-custom_female/model.onnx"),
        )
        assertEquals(VoiceLanguage.OTHER, VoiceNaming.languageFromNames("My voice", null, "model.onnx"))
    }
}
