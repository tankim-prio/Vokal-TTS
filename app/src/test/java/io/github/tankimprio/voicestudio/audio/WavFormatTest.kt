package io.github.tankimprio.voicestudio.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class WavFormatTest {
    private fun ByteArray.intAt(i: Int) =
        (this[i].toInt() and 0xFF) or ((this[i + 1].toInt() and 0xFF) shl 8) or
            ((this[i + 2].toInt() and 0xFF) shl 16) or ((this[i + 3].toInt() and 0xFF) shl 24)

    private fun ByteArray.shortAt(i: Int) = (this[i].toInt() and 0xFF) or ((this[i + 1].toInt() and 0xFF) shl 8)

    @Test
    fun headerDescribes16BitMonoPcm() {
        val header = WavFormat.header(sampleRate = 48_000, dataBytes = 96_000)
        assertEquals(WavFormat.HEADER_BYTES, header.size)
        assertEquals("RIFF", String(header, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(header, 8, 4, Charsets.US_ASCII))
        assertEquals("data", String(header, 36, 4, Charsets.US_ASCII))
        assertEquals(36 + 96_000, header.intAt(4))
        assertEquals(1, header.shortAt(20))
        assertEquals(1, header.shortAt(22))
        assertEquals(48_000, header.intAt(24))
        assertEquals(96_000, header.intAt(28))
        assertEquals(2, header.shortAt(32))
        assertEquals(16, header.shortAt(34))
        assertEquals(96_000, header.intAt(40))
    }
}
