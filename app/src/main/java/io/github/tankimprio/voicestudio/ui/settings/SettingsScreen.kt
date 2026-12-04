package io.github.tankimprio.voicestudio.ui.settings

import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.data.AppLanguage
import io.github.tankimprio.voicestudio.data.ThemePreference
import io.github.tankimprio.voicestudio.ui.components.InfoCard
import io.github.tankimprio.voicestudio.ui.components.ScreenTitle

@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val versionName = remember(context) { context.appVersionName() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle(stringResource(R.string.nav_settings))

        SettingsGroup(title = stringResource(R.string.settings_language)) {
            listOf(
                AppLanguage.SYSTEM to stringResource(R.string.language_system),
                AppLanguage.ENGLISH to stringResource(R.string.language_english),
                AppLanguage.BANGLA to stringResource(R.string.language_bangla),
            ).forEach { (option, label) ->
                RadioRow(label = label, selected = language == option) { viewModel.setLanguage(option) }
            }
        }

        SettingsGroup(title = stringResource(R.string.settings_theme)) {
            listOf(
                ThemePreference.SYSTEM to stringResource(R.string.theme_system),
                ThemePreference.LIGHT to stringResource(R.string.theme_light),
                ThemePreference.DARK to stringResource(R.string.theme_dark),
            ).forEach { (option, label) ->
                RadioRow(label = label, selected = theme == option) { viewModel.setTheme(option) }
            }
        }

        InfoCard(
            title = stringResource(R.string.settings_about),
            body = stringResource(R.string.about_version, versionName),
        ) {
            Text(stringResource(R.string.about_ai_engines), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.about_privacy),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    InfoCard(title = title) {
        Column(modifier = Modifier.selectableGroup()) { content() }
    }
}

/** A full-width radio option with a 56 dp touch target (accessibility minimum is 48 dp). */
@Composable
private fun RadioRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // onClick = null: the whole row handles the tap and announces the state.
        RadioButton(selected = selected, onClick = null)
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun Context.appVersionName(): String {
    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packageManager.getPackageInfo(packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(packageName, 0)
    }
    return info.versionName ?: "?"
}
