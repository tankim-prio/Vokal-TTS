package io.github.tankimprio.voicestudio.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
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

/**
 * Like [vokalViewModel], with a [SavedStateHandle] that survives the app being closed in the
 * background but starts empty each time the screen is opened anew.
 */
@Composable
inline fun <reified VM : ViewModel> vokalSavedViewModel(
    key: String? = null,
    crossinline create: (AppContainer, SavedStateHandle) -> VM,
): VM {
    val container = (LocalContext.current.applicationContext as VokalApplication).container
    return viewModel(
        key = key,
        factory = viewModelFactory { initializer { create(container, createSavedStateHandle()) } },
    )
}

/** The app's shared objects, for screens that use one directly (no view model of their own). */
@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as VokalApplication).container
