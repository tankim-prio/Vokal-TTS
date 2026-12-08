package io.github.tankimprio.voicestudio.domain.accounts

import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Base64

/**
 * Rules for connecting a Hugging Face account: "Sign in with Hugging Face" (OAuth 2.0 with PKCE, a
 * public app without a secret, as Hugging Face documents for apps) or a pasted access token.
 * Pure Kotlin, so every rule is unit-tested.
 */
object HuggingFace {
    const val AUTHORIZE_URL = "https://huggingface.co/oauth/authorize"
    const val TOKEN_URL = "https://huggingface.co/oauth/token"
    const val WHOAMI_URL = "https://huggingface.co/api/whoami-v2"
    const val SIGN_UP_URL = "https://huggingface.co/join"
    const val NEW_TOKEN_URL = "https://huggingface.co/settings/tokens/new?tokenType=write"

    /** A private-use URI scheme (RFC 8252) made from the app id, so no other app claims it. */
    const val REDIRECT_SCHEME = "io.github.tankimprio.voicestudio"
    const val REDIRECT_URI = "$REDIRECT_SCHEME:/oauth/huggingface"

    /**
     * Least access that works: the username, reading the two gated AI4Bharat models the user agreed
     * to, and creating the one repository this app makes. No access to the user's other repositories.
     */
    const val SCOPES = "openid profile gated-repos contribute-repos"

    /** The models the one-time Bangla voice setup reads (both gated: the owner taps "Agree" once). */
    const val VOICE_MODEL = "ai4bharat/IndicF5"
    const val SAMPLE_MODEL = "ai4bharat/indic-parler-tts"
    const val COPY_NAME = "vokal-bangla"

    fun modelPage(repo: String): String = "https://huggingface.co/$repo"

    /** A small file every model repository has; reading it proves the user may use the model. */
    fun accessCheckUrl(repo: String): String = "https://huggingface.co/$repo/resolve/main/config.json"

    fun copyRepo(username: String): String = "${username.trim()}/$COPY_NAME"

    private val TOKEN = Regex("hf_[A-Za-z0-9]{20,100}")
    private val NAME = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,95}")

    fun looksLikeToken(token: String): Boolean = TOKEN.matches(token.trim())

    fun isUsername(name: String): Boolean = NAME.matches(name.trim())

    /** "owner/name", the only shape the Studio accepts for the Bangla voice copy. */
    fun isRepoId(id: String?): Boolean {
        val parts = id?.split("/") ?: return false
        return parts.size == 2 && parts.all { NAME.matches(it) }
    }

    // ---- PKCE (RFC 7636): the app proves it started the sign-in, without any secret in the APK.

    private val url = Base64.getUrlEncoder().withoutPadding()

    /** A code verifier from 32 random bytes (43 characters). */
    fun verifier(randomBytes: ByteArray): String {
        require(randomBytes.size >= 32) { "Use at least 32 random bytes" }
        return url.encodeToString(randomBytes)
    }

    /** S256 code challenge for [verifier]. */
    fun challenge(verifier: String): String =
        url.encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

    /** A state value from random bytes; checked on the way back so no other page can finish a sign-in. */
    fun state(randomBytes: ByteArray): String = url.encodeToString(randomBytes)

    fun authorizeUrl(clientId: String, state: String, challenge: String): String = AUTHORIZE_URL + "?" + form(
        "client_id" to clientId,
        "redirect_uri" to REDIRECT_URI,
        "response_type" to "code",
        "scope" to SCOPES,
        "state" to state,
        "code_challenge" to challenge,
        "code_challenge_method" to "S256",
    )

    fun tokenRequestBody(clientId: String, code: String, verifier: String): String = form(
        "grant_type" to "authorization_code",
        "code" to code,
        "redirect_uri" to REDIRECT_URI,
        "client_id" to clientId,
        "code_verifier" to verifier,
    )

    sealed interface Redirect {
        data class Code(val code: String) : Redirect
        data class Denied(val reason: String) : Redirect
        /** Not ours: wrong address, missing or different state. Ignored. */
        data object Invalid : Redirect
    }

    /** Reads the address Hugging Face sends the user back to. */
    fun readRedirect(uri: String, expectedState: String?): Redirect {
        if (!uri.startsWith(REDIRECT_URI) || expectedState.isNullOrEmpty()) return Redirect.Invalid
        val query = uri.substringAfter('?', "").substringBefore('#')
        val values = query.split('&').filter { '=' in it }.associate {
            decode(it.substringBefore('=')) to decode(it.substringAfter('='))
        }
        if (!MessageDigest.isEqual(values["state"].orEmpty().toByteArray(), expectedState.toByteArray())) return Redirect.Invalid
        values["error"]?.let { return Redirect.Denied(it.take(100)) }
        val code = values["code"]?.takeIf { it.isNotBlank() && it.length <= 2048 } ?: return Redirect.Invalid
        return Redirect.Code(code)
    }

    private fun form(vararg pairs: Pair<String, String>): String =
        pairs.joinToString("&") { (k, v) -> encode(k) + "=" + encode(v) }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun decode(value: String): String = try {
        URLDecoder.decode(value, "UTF-8")
    } catch (e: IllegalArgumentException) {
        ""
    }
}
