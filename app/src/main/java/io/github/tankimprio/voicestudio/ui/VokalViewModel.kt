package io.github.tankimprio.voicestudio.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.tankimprio.voicestudio.VokalApplication
import io.github.tankimprio.voicestudio.data.AppContainer

/** Creates a screen ViewModel with access to the app's shared objects. */
@Composable
inline fun <reified VM : ViewModel> vokalViewModel(
    key: String? = null,
    crossinline create: (AppContainer) -> VM,
): VM {
    val container = (LocalContext.current.applicationContext as VokalApplication).container
    return viewModel(
        key = key,
        factory = viewModelFactory { initializer { create(container) } },
    )
}
