package io.github.tankimprio.voicestudio.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.tankimprio.voicestudio.data.AppContainer
import io.github.tankimprio.voicestudio.data.AppLanguage
import io.github.tankimprio.voicestudio.data.AppLanguageController
import io.github.tankimprio.voicestudio.data.ThemePreference
import io.github.tankimprio.voicestudio.data.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val preferences: UserPreferencesRepository,
    private val languageController: AppLanguageController,
) : ViewModel() {

    val theme: StateFlow<ThemePreference> = preferences.themePreference.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ThemePreference.SYSTEM,
    )

    private val _language = MutableStateFlow(languageController.current())
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { preferences.setThemePreference(theme) }
    }

    fun setLanguage(language: AppLanguage) {
        if (language == _language.value) return
        _language.value = language
        // AppCompat recreates the activity with the new language and remembers the choice.
        languageController.set(language)
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SettingsViewModel(container.userPreferencesRepository, container.languageController)
            }
        }
    }
}
