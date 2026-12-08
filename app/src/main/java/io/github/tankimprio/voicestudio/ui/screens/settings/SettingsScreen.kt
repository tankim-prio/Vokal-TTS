package io.github.tankimprio.voicestudio.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.data.AppLanguage
import io.github.tankimprio.voicestudio.data.AppLanguageController
import io.github.tankimprio.voicestudio.data.AppSettings
import io.github.tankimprio.voicestudio.data.ThemePreference
import io.github.tankimprio.voicestudio.data.UserPreferencesRepository
import io.github.tankimprio.voicestudio.ui.components.LinkRow
import io.github.tankimprio.voicestudio.ui.components.SectionLabel
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.navigation.ManageItems
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.screens.accounts.AccountsCard
import io.github.tankimprio.voicestudio.ui.screens.accounts.BanglaSetupCard
import io.github.tankimprio.voicestudio.ui.appVersionName
import io.github.tankimprio.voicestudio.ui.vokalViewModel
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

    val settings: StateFlow<AppSettings> = preferences.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _language = MutableStateFlow(languageController.current())
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { preferences.setTheme(theme) }
    }

    fun setLargeText(enabled: Boolean) {
        viewModelScope.launch { preferences.setLargeText(enabled) }
    }

    fun setLanguage(language: AppLanguage) {
        if (language == _language.value) return
        _language.value = language
        // AppCompat recreates the screen in the new language and remembers the choice.
        languageController.set(language)
    }
}

@Composable
fun SettingsScreen(onOpen: (String) -> Unit) {
    val viewModel = vokalViewModel { SettingsViewModel(it.userPreferences, it.languageController) }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val versionName = remember(context) { context.appVersionName() }

    VokalPage(
        title = stringResource(R.string.nav_settings),
        description = stringResource(R.string.settings_description),
    ) {
        // Language and appearance in one small card: one row of three choices each.
        VokalCard(title = stringResource(R.string.settings_look_title)) {
            val phone = stringResource(R.string.choice_phone)
            ChoiceRow(
                label = stringResource(R.string.settings_language),
                options = listOf(
                    AppLanguage.ENGLISH to stringResource(R.string.language_english),
                    AppLanguage.BANGLA to stringResource(R.string.language_bangla),
                    AppLanguage.SYSTEM to phone,
                ),
                selected = language,
                onSelect = viewModel::setLanguage,
            )
            ChoiceRow(
                label = stringResource(R.string.settings_theme),
                options = listOf(
                    ThemePreference.LIGHT to stringResource(R.string.theme_light),
                    ThemePreference.DARK to stringResource(R.string.theme_dark),
                    ThemePreference.SYSTEM to phone,
                ),
                selected = settings.theme,
                onSelect = viewModel::setTheme,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .toggleable(
                        value = settings.largeText,
                        role = Role.Switch,
                        onValueChange = viewModel::setLargeText,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_large_text), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.settings_large_text_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = settings.largeText, onCheckedChange = null)
            }
        }

        SectionLabel(stringResource(R.string.menu_group_manage))
        AccountsCard(onOpen, home = false)
        BanglaSetupCard(onOpen)
        ManageItems.filter { it.route != Routes.ACCOUNTS }.forEach { item ->
            LinkRow(
                icon = item.icon,
                title = stringResource(item.label),
                subtitle = item.subtitle?.let { stringResource(it) },
                onClick = { onOpen(item.route) },
            )
        }

        VokalCard(title = stringResource(R.string.settings_about_title, stringResource(R.string.app_name))) {
            Text(stringResource(R.string.about_version, versionName), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.about_free),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A label and one row of choices (for example English | বাংলা | Phone); the chosen one has a check. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> ChoiceRow(label: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, (value, text) ->
                SegmentedButton(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(text, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
