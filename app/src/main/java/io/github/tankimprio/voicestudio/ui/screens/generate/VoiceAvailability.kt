package io.github.tankimprio.voicestudio.ui.screens.generate

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.ai.VoicePackStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class VoiceAvailabilityViewModel(store: VoicePackStore) : ViewModel() {
    /** null while loading, so screens never flash a wrong message. */
    val hasVoices: StateFlow<Boolean?> =
        store.observe().map { it.isNotEmpty() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** Whether at least one voice file is installed (null while loading). */
@Composable
fun rememberHasVoices(): State<Boolean?> =
    io.github.tankimprio.voicestudio.ui.vokalViewModel(key = "voice-availability") {
        VoiceAvailabilityViewModel(it.voicePacks)
    }.hasVoices.collectAsStateWithLifecycle()
