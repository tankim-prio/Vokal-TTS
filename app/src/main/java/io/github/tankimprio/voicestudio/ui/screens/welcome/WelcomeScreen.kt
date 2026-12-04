package io.github.tankimprio.voicestudio.ui.screens.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.VokalApplication
import io.github.tankimprio.voicestudio.data.AppLanguage
import io.github.tankimprio.voicestudio.data.AppSettings
import io.github.tankimprio.voicestudio.data.ThemePreference
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.OptionCard
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SectionLabel
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.BrandMark
import kotlinx.coroutines.launch

/** First launch: choose interface language and appearance. No account. */
@Composable
fun WelcomeScreen(settings: AppSettings, onGetStarted: () -> Unit) {
    val container = (LocalContext.current.applicationContext as VokalApplication).container
    val scope = rememberCoroutineScope()
    var language by remember { mutableStateOf(container.languageController.current()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            VokalCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BrandMark(size = 64)
                    Text(
                        stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        stringResource(R.string.tagline),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(R.string.welcome_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            SectionLabel(stringResource(R.string.welcome_language_title))
            OptionCard(
                title = stringResource(R.string.language_english),
                subtitle = stringResource(R.string.welcome_english_subtitle),
                selected = language == AppLanguage.ENGLISH,
                onSelect = {
                    language = AppLanguage.ENGLISH
                    container.languageController.set(AppLanguage.ENGLISH)
                },
            )
            OptionCard(
                title = stringResource(R.string.language_bangla),
                subtitle = stringResource(R.string.welcome_bangla_subtitle),
                selected = language == AppLanguage.BANGLA,
                onSelect = {
                    language = AppLanguage.BANGLA
                    container.languageController.set(AppLanguage.BANGLA)
                },
            )

            SectionLabel(stringResource(R.string.settings_theme))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    ThemePreference.LIGHT to R.string.theme_light,
                    ThemePreference.DARK to R.string.theme_dark,
                    ThemePreference.SYSTEM to R.string.theme_system_short,
                ).forEach { (option, label) ->
                    OptionCard(
                        title = stringResource(label),
                        subtitle = null,
                        selected = settings.theme == option,
                        onSelect = { scope.launch { container.userPreferences.setTheme(option) } },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            InfoNote(stringResource(R.string.welcome_privacy_note))

            PrimaryButton(
                text = stringResource(R.string.welcome_get_started),
                onClick = onGetStarted,
                icon = VokalIcons.ArrowRight,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                stringResource(R.string.welcome_free_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
