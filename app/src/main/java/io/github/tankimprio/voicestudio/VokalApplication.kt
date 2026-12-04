package io.github.tankimprio.voicestudio

import android.app.Application
import io.github.tankimprio.voicestudio.data.AppContainer

/** Application entry point. Owns the manual dependency container (see ARCHITECTURE.md). */
class VokalApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Nothing heavy here: AI models are never loaded at startup (spec section 12).
    }
}
