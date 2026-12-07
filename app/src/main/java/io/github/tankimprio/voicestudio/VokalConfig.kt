package io.github.tankimprio.voicestudio

/**
 * Public, non-secret settings that the owner fills in once (docs/ACCOUNTS.md). Nothing here is a
 * password or key: a public OAuth client id and a public model name are safe in the APK.
 */
object VokalConfig {
    /**
     * Client id of the owner's free Hugging Face OAuth app (public, no secret; PKCE). Empty: the app
     * offers "paste a token" instead of "Sign in with Hugging Face".
     */
    const val HF_CLIENT_ID = ""

    /** The owner's public copy of the Bangla voice ("owner/vokal-bangla"), used by every user's Studio. */
    const val BANGLA_VOICE_REPO = ""
}
