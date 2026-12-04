package io.github.tankimprio.voicestudio.ui.screens.voices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import io.github.tankimprio.voicestudio.data.EngineCatalog
import io.github.tankimprio.voicestudio.domain.recording.RecordingPackage
import io.github.tankimprio.voicestudio.ui.components.DividedColumn
import io.github.tankimprio.voicestudio.ui.components.EmptyState
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.LinkButton
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes

internal fun RecordingPackage.nameRes(): Int = when (this) {
    RecordingPackage.ALPHA -> R.string.package_alpha
    RecordingPackage.BETA -> R.string.package_beta
    RecordingPackage.GAMMA -> R.string.package_gamma
    RecordingPackage.DELTA -> R.string.package_delta
}

internal fun RecordingPackage.descriptionRes(): Int = when (this) {
    RecordingPackage.ALPHA -> R.string.package_alpha_desc
    RecordingPackage.BETA -> R.string.package_beta_desc
    RecordingPackage.GAMMA -> R.string.package_gamma_desc
    RecordingPackage.DELTA -> R.string.package_delta_desc
}

/** Voice library. Empty until the guided recording feature creates real voices. */
@Composable
fun MyVoicesScreen(onOpen: (String) -> Unit) {
    val sessionSeconds = RecordingPackage.TYPICAL_SESSION_SECONDS
    VokalPage(
        title = stringResource(R.string.nav_my_voices),
        description = stringResource(R.string.voices_description),
    ) {
        EmptyState(
            icon = VokalIcons.Mic,
            title = stringResource(R.string.voices_empty_title),
            body = stringResource(R.string.voices_empty_body),
        ) {
            SecondaryButton(
                text = stringResource(R.string.home_designer_action),
                icon = VokalIcons.Sparkle,
                onClick = { onOpen(Routes.VOICE_DESIGNER) },
            )
        }

        VokalCard(title = stringResource(R.string.voices_packages_title)) {
            Text(
                stringResource(R.string.voices_packages_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DividedColumn(RecordingPackage.ordered) { pkg ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        pkg.symbol,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(40.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.package_title, stringResource(pkg.nameRes()), pkg.targetMinutes),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        val sessions = pkg.estimatedSessions(sessionSeconds)
                        Text(
                            stringResource(pkg.descriptionRes()) + " · " +
                                pluralStringResource(R.plurals.package_sessions_short, sessions, sessions),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            InfoNote(stringResource(R.string.voices_packages_note))
        }
        InfoNote(stringResource(R.string.voices_recording_coming))
    }
}

/**
 * Voice Designer. Voice type, accent and style controls are shown only when an installed
 * engine actually supports them, so for now only the description and sample text exist.
 */
@Composable
fun VoiceDesignerScreen(onOpen: (String) -> Unit) {
    var description by rememberSaveable { mutableStateOf("") }
    var sample by rememberSaveable { mutableStateOf("") }
    val descriptionHint = stringResource(R.string.designer_description_placeholder)
    val sampleHint = stringResource(R.string.designer_sample_placeholder)

    VokalPage(
        title = stringResource(R.string.screen_designer_title),
        description = stringResource(R.string.designer_description),
    ) {
        VokalCard(title = stringResource(R.string.designer_characteristics_title)) {
            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= DESIGN_TEXT_MAX) description = it },
                label = { Text(stringResource(R.string.designer_describe_label)) },
                placeholder = { Text(descriptionHint) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp),
            )
        }
        VokalCard(title = stringResource(R.string.designer_sample_title)) {
            OutlinedTextField(
                value = sample,
                onValueChange = { if (it.length <= DESIGN_TEXT_MAX) sample = it },
                label = { Text(stringResource(R.string.designer_sample_label)) },
                placeholder = { Text(sampleHint) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp),
            )
            PrimaryButton(
                text = stringResource(R.string.designer_generate),
                icon = VokalIcons.Sparkle,
                onClick = {},
                enabled = EngineCatalog.anyInstalled,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!EngineCatalog.anyInstalled) {
                InfoNote(stringResource(R.string.designer_engine_missing))
                LinkButton(stringResource(R.string.action_open_model_manager), { onOpen(Routes.MODEL_MANAGER) })
            }
        }
    }
}

private const val DESIGN_TEXT_MAX = 1_000
