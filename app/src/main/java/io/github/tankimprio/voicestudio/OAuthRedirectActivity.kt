package io.github.tankimprio.voicestudio

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Receives the address Hugging Face sends the user back to after "Sign in with Hugging Face". It
 * shows nothing: it hands the address to the sign-in (which ignores anything without the right
 * state value) and returns to the app.
 */
class OAuthRedirectActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            (application as VokalApplication).container.huggingFaceSignIn.complete(intent?.data?.toString())
        }
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        finish()
    }
}
