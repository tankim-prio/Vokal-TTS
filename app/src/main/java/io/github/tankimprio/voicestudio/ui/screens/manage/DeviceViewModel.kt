package io.github.tankimprio.voicestudio.ui.screens.manage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.data.AppStorageUsage
import io.github.tankimprio.voicestudio.data.DeviceInfoProvider
import io.github.tankimprio.voicestudio.data.DeviceSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DeviceState(
    val device: DeviceSnapshot? = null,
    val usage: AppStorageUsage? = null,
    val cleaning: Boolean = false,
    val cleaned: Boolean = false,
)

/** Loads real device and storage measurements off the main thread. */
class DeviceViewModel(private val provider: DeviceInfoProvider) : ViewModel() {

    private val _state = MutableStateFlow(DeviceState())
    val state: StateFlow<DeviceState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val device = provider.snapshot()
            val usage = provider.storageUsage()
            _state.update { it.copy(device = device, usage = usage) }
        }
    }

    fun clearTemporaryFiles() {
        viewModelScope.launch {
            _state.update { it.copy(cleaning = true) }
            provider.clearTemporaryFiles()
            val usage = provider.storageUsage()
            val device = provider.snapshot()
            _state.update { it.copy(cleaning = false, cleaned = true, usage = usage, device = device) }
        }
    }
}
