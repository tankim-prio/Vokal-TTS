package io.github.tankimprio.voicestudio.ui.screens.record

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.domain.recording.RecordingPackage
import io.github.tankimprio.voicestudio.domain.script.RecordingLanguage
import io.github.tankimprio.voicestudio.ui.components.ButtonPair
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.OptionCard
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.screens.voices.descriptionRes
import io.github.tankimprio.voicestudio.ui.screens.voices.nameRes

/** Design 03: the language the user will actually speak. Independent of the interface language. */
@Composable
fun RecordingLanguageScreen(onBack: () -> Unit, onContinue: (RecordingLanguage) -> Unit) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    RecordingPage(
        title = stringResource(R.string.screen_recording_language_title),
        description = stringResource(R.string.recording_language_description),
        step = 1,
        toolbar = null,
    ) {
        VokalCard {
            RecordingLanguage.entries.forEach { language ->
                OptionCard(
                    title = stringResource(language.labelRes()),
                    subtitle = stringResource(
                        when (language) {
                            RecordingLanguage.BANGLA -> R.string.recording_language_bangla_hint
                            RecordingLanguage.ENGLISH -> R.string.recording_language_english_hint
                        },
                    ),
                    selected = selected == language.code,
                    onSelect = { selected = language.code },
                    leading = {
                        Text(
                            if (language == RecordingLanguage.BANGLA) "ব" else "En",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(40.dp),
                        )
                    },
                )
            }
            InfoNote(stringResource(R.string.recording_language_note))
        }
        ButtonPair(
            secondaryText = stringResource(R.string.action_back),
            onSecondary = onBack,
            primaryText = stringResource(R.string.action_continue),
            onPrimary = { RecordingLanguage.fromCode(selected)?.let(onContinue) },
            primaryIcon = VokalIcons.ArrowRight,
            primaryEnabled = selected != null,
        )
    }
}

/** Design 04: Alpha 20, Beta 30, Gamma 45, Delta 60 minutes, all with the same quality rules. */
@Composable
fun ChoosePackageScreen(onBack: () -> Unit, onContinue: (RecordingPackage) -> Unit) {
    var selected by rememberSaveable { mutableStateOf(RecordingPackage.ALPHA.name) }
    val sessionSeconds = RecordingPackage.TYPICAL_SESSION_SECONDS
    RecordingPage(
        title = stringResource(R.string.screen_choose_package_title),
        description = stringResource(R.string.choose_package_description),
        step = 1,
        toolbar = null,
    ) {
        VokalCard {
            RecordingPackage.ordered.forEach { pkg ->
                val sessions = pkg.estimatedSessions(sessionSeconds)
                OptionCard(
                    title = stringResource(R.string.package_title, stringResource(pkg.nameRes()), pkg.targetMinutes),
                    subtitle = stringResource(pkg.descriptionRes()) + " · " +
                        pluralStringResource(R.plurals.package_sessions_short, sessions, sessions),
                    selected = selected == pkg.name,
                    onSelect = { selected = pkg.name },
                    leading = {
                        Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) {
                            Text(
                                pkg.symbol,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                )
            }
            InfoNote(stringResource(R.string.voices_packages_note))
            InfoNote(stringResource(R.string.choose_package_small_note))
            InfoNote(stringResource(R.string.choose_package_upgrade_note))
        }
        ButtonPair(
            secondaryText = stringResource(R.string.action_back),
            onSecondary = onBack,
            primaryText = stringResource(R.string.action_continue),
            onPrimary = { RecordingPackage.entries.firstOrNull { it.name == selected }?.let(onContinue) },
            primaryIcon = VokalIcons.ArrowRight,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
