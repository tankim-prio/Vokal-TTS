package io.github.tankimprio.voicestudio

import android.app.Application
import io.github.tankimprio.voicestudio.data.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Application entry point. Owns the manual dependency container (see ARCHITECTURE.md). */
class VokalApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Nothing heavy here: AI models are never loaded at startup (spec section 12).
        // Unsaved takes left by a closed or crashed app were never saved; remove them in the background.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { container.voiceStorage.clearTakes() }
    }
}
