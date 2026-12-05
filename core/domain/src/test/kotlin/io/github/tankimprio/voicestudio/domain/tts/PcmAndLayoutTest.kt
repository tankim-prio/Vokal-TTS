package io.github.tankimprio.voicestudio.domain.tts

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PcmAndLayoutTest {
    @Test
    fun floatsAreClippedAndScaled() {
        val pcm = Pcm.toPcm16(floatArrayOf(0f, 1f, -1f, 2f, -3f, 0.5f))
        assertArrayEquals(shortArrayOf(0, 32767, -32767, 32767, -32767, 16384), pcm)
        assertArrayEquals(byteArrayOf(0x01, 0x00, 0xFF.toByte(), 0x7F), Pcm.toLittleEndianBytes(shortArrayOf(1, 32767)))
        assertEquals(500L, Pcm.durationMillis(11_025, 22_050))
    }

    @Test
    fun detectsAWrappedPiperPackage() {
        val files = listOf(
            "vits-piper-en_US-amy-low/en_US-amy-low.onnx",
            "vits-piper-en_US-amy-low/tokens.txt",
            "vits-piper-en_US-amy-low/espeak-ng-data/phontab",
            "vits-piper-en_US-amy-low/espeak-ng-data/voices/!v/f1",
            "vits-piper-en_US-amy-low/MODEL_CARD",
        )
        val found = VoicePackDetector.detect(files) as LayoutResult.Found
        assertEquals("vits-piper-en_US-amy-low/en_US-amy-low.onnx", found.layout.model)
        assertEquals("vits-piper-en_US-amy-low/tokens.txt", found.layout.tokens)
        assertEquals("vits-piper-en_US-amy-low/espeak-ng-data", found.layout.espeakDataDir)
        assertNull(found.layout.lexicon)
    }

    @Test
    fun detectsACharacterBasedPackageWithLexicon() {
        val found = VoicePackDetector.detect(listOf("model.onnx", "tokens.txt", "lexicon.txt")) as LayoutResult.Found
        assertEquals("lexicon.txt", found.layout.lexicon)
        assertNull(found.layout.espeakDataDir)
    }

    @Test
    fun reportsMissingOrAmbiguousParts() {
        assertEquals(LayoutResult.NoModel, VoicePackDetector.detect(listOf("tokens.txt")))
        assertEquals(LayoutResult.NoTokens, VoicePackDetector.detect(listOf("a.onnx")))
        assertEquals(LayoutResult.SeveralModels, VoicePackDetector.detect(listOf("a.onnx", "b.onnx", "tokens.txt")))
    }

    @Test
    fun unsafeArchiveEntriesAreRejected() {
        assertNull(ArchivePaths.safeRelative("../../etc/passwd"))
        assertNull(ArchivePaths.safeRelative("a/../../b"))
        assertNull(ArchivePaths.safeRelative("folder/"))
        assertNull(ArchivePaths.safeRelative("C:\\\\evil.onnx"))
        assertNull(ArchivePaths.safeRelative("__MACOSX/x.onnx"))
        assertEquals("a/b.onnx", ArchivePaths.safeRelative("./a//b.onnx"))
        assertEquals("etc/x", ArchivePaths.safeRelative("/etc/x"))
    }
}
