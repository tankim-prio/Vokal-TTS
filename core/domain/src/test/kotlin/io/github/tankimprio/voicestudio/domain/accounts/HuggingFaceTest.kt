package io.github.tankimprio.voicestudio.domain.accounts

import io.github.tankimprio.voicestudio.domain.tts.KaggleStudio
import io.github.tankimprio.voicestudio.domain.tts.StudioJob
import io.github.tankimprio.voicestudio.domain.tts.StudioVoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HuggingFaceTest {
    @Test
    fun `pkce challenge matches the RFC 7636 example`() {
        // Appendix B of RFC 7636.
        assertEquals(
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
            HuggingFace.challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"),
        )
        val verifier = HuggingFace.verifier(ByteArray(32) { it.toByte() })
        assertEquals(43, verifier.length)
        assertFalse(verifier.contains('=') || verifier.contains('+') || verifier.contains('/'))
    }

    @Test
    fun `authorize address carries pkce, state and the least scopes`() {
        val url = HuggingFace.authorizeUrl("abc-123", "st", "ch")
        assertTrue(url.startsWith("https://huggingface.co/oauth/authorize?client_id=abc-123"))
        assertTrue(url.contains("redirect_uri=io.github.tankimprio.voicestudio%3A%2Foauth%2Fhuggingface"))
        assertTrue(url.contains("response_type=code"))
        assertTrue(url.contains("scope=openid%20profile%20gated-repos%20contribute-repos"))
        assertTrue(url.contains("state=st") && url.contains("code_challenge=ch") && url.contains("code_challenge_method=S256"))
        assertFalse("never asks for write access to other repositories", url.contains("write-repos") || url.contains("manage-repos"))
        val body = HuggingFace.tokenRequestBody("abc", "the code", "v")
        assertEquals(
            "grant_type=authorization_code&code=the%20code&redirect_uri=io.github.tankimprio.voicestudio%3A%2Foauth%2Fhuggingface&client_id=abc&code_verifier=v",
            body,
        )
    }

    @Test
    fun `only our own redirect with the right state finishes a sign-in`() {
        val base = HuggingFace.REDIRECT_URI
        assertEquals(HuggingFace.Redirect.Code("c1"), HuggingFace.readRedirect("$base?code=c1&state=s1", "s1"))
        assertEquals(HuggingFace.Redirect.Invalid, HuggingFace.readRedirect("$base?code=c1&state=evil", "s1"))
        assertEquals(HuggingFace.Redirect.Invalid, HuggingFace.readRedirect("$base?code=c1", "s1"))
        assertEquals(HuggingFace.Redirect.Invalid, HuggingFace.readRedirect("$base?code=c1&state=s1", null))
        assertEquals(HuggingFace.Redirect.Invalid, HuggingFace.readRedirect("https://evil.example/?code=c1&state=s1", "s1"))
        assertEquals(HuggingFace.Redirect.Denied("access_denied"), HuggingFace.readRedirect("$base?error=access_denied&state=s1", "s1"))
        assertEquals(HuggingFace.Redirect.Invalid, HuggingFace.readRedirect("$base?code=&state=s1", "s1"))
    }

    @Test
    fun `tokens, names and repository ids are checked`() {
        assertTrue(HuggingFace.looksLikeToken(" hf_abcdefghijklmnopqrstuvwxyz123456 "))
        assertFalse(HuggingFace.looksLikeToken("KGAT_abcdefghijklmnopqrstuvwxyz"))
        assertTrue(HuggingFace.isRepoId("tankimprio/vokal-bangla"))
        assertFalse(HuggingFace.isRepoId("tankimprio/vokal bangla"))
        assertFalse(HuggingFace.isRepoId("a/b/c"))
        assertFalse(HuggingFace.isRepoId("../etc"))
        assertFalse(HuggingFace.isRepoId(null))
        assertEquals("me/vokal-bangla", HuggingFace.copyRepo(" me "))
        assertEquals("https://huggingface.co/ai4bharat/IndicF5/resolve/main/config.json", HuggingFace.accessCheckUrl(HuggingFace.VOICE_MODEL))
    }

    @Test
    fun `studio jobs carry the bangla copy only for bangla voices`() {
        val bangla = StudioJob.toJson("আজ", StudioVoice.BANGLA_FEMALE, banglaRepo = "me/vokal-bangla")
        assertTrue(bangla.contains("\"bangla_repo\":\"me/vokal-bangla\""))
        assertFalse(StudioJob.toJson("Hi", StudioVoice.ENGLISH_US, banglaRepo = "me/vokal-bangla").contains("bangla_repo"))
        assertFalse(StudioJob.toJson("আজ", StudioVoice.BANGLA_MALE, banglaRepo = "bad repo").contains("bangla_repo"))
    }

    @Test
    fun `setup job and kaggle bodies`() {
        assertEquals(
            "{\"app\":\"vokal-tts\",\"kind\":\"bangla-setup\",\"version\":1,\"job_id\":\"j\",\"hf_token\":\"hf_x\"}",
            BanglaSetup.toJson(" hf_x ", "j"),
        )
        assertTrue(BanglaSetup.isTestFile("vokal-test-female-happy.wav"))
        assertFalse(BanglaSetup.isTestFile("vokal-test-../x.wav"))
        assertEquals(
            "{\"userName\":\"me\",\"kernelSlug\":\"vokal-bangla-setup\"}",
            KaggleStudio.deleteBody("me", BanglaSetup.KERNEL_SLUG),
        )
        assertTrue(KaggleStudio.saveKernelBody("me", "x", BanglaSetup.KERNEL_SLUG, BanglaSetup.KERNEL_TITLE).contains("\"slug\":\"me/vokal-bangla-setup\""))
        assertTrue(KaggleStudio.sendsKey("https://www.kaggle.com/api/x"))
        assertTrue(KaggleStudio.sendsKey("https://kaggle.com/x"))
        assertFalse(KaggleStudio.sendsKey("https://storage.googleapis.com/kaggle.com/x"))
        assertFalse(KaggleStudio.sendsKey("https://evilkaggle.com/x"))
        assertFalse(KaggleStudio.isSafeDownload("http://www.kaggle.com/x"))
    }
}
