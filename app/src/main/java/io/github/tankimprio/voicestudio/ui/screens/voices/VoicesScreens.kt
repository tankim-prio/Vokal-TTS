package io.github.tankimprio.voicestudio.ui.screens.voices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.data.EngineCatalog
import io.github.tankimprio.voicestudio.data.VoiceRepository
import io.github.tankimprio.voicestudio.data.VoiceSummary
import io.github.tankimprio.voicestudio.domain.recording.RecordingPackage
import io.github.tankimprio.voicestudio.ui.components.Badge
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
import io.github.tankimprio.voicestudio.ui.screens.manage.RenameVoiceDialog
import io.github.tankimprio.voicestudio.ui.screens.record.minutesSeconds
import io.github.tankimprio.voicestudio.ui.screens.record.resumeRoute
import io.github.tankimprio.voicestudio.ui.screens.record.voiceTitle
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import io.github.tankimprio.voicestudio.ui.components.ConfirmDialog
import kotlinx.coroutines.launch

internal fun RecordingPackage.nameRes(): Int = when (this) {
    RecordingPackage.ALPHA -> R.string.package_alpha
    RecordingPackage.BETA -> R.string.package_beta
    RecordingPackage.GAMMA -> R.string.package_gamma
    RecordingPackage.DELTA -> R.string.package_delta
    RecordingPackage.EPSILON -> R.string.package_epsilon
}

internal fun RecordingPackage.descriptionRes(): Int = when (this) {
    RecordingPackage.ALPHA -> R.string.package_alpha_desc
    RecordingPackage.BETA -> R.string.package_beta_desc
    RecordingPackage.GAMMA -> R.string.package_gamma_desc
    RecordingPackage.DELTA -> R.string.package_delta_desc
    RecordingPackage.EPSILON -> R.string.package_epsilon_desc
}

class MyVoicesViewModel(private val repository: VoiceRepository) : ViewModel() {
    /** null while loading. */
    val voices: StateFlow<List<VoiceSummary>?> =
        repository.observeVoices().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Removes the voice with every recording, its consent record and its audio. */
    fun delete(id: Long) {
        viewModelScope.launch { repository.deleteVoice(id) }
    }

    fun rename(id: Long, name: String) {
        viewModelScope.launch { repository.renameVoice(id, name) }
    }
}

/** Voice library: personal voices being recorded, plus the recording packages. */
@Composable
fun MyVoicesScreen(onOpen: (String) -> Unit) {
    val viewModel = vokalViewModel { MyVoicesViewModel(it.voices) }
    val voices by viewModel.voices.collectAsStateWithLifecycle()
    val sessionSeconds = RecordingPackage.TYPICAL_SESSION_SECONDS
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    var renaming by rememberSaveable { mutableStateOf<Long?>(null) }
    var starting by rememberSaveable { mutableStateOf<String?>(null) }
    val unfinished = voices.orEmpty().any { !it.progress.isComplete }
    VokalPage(
        title = stringResource(R.string.nav_my_voices),
        description = stringResource(R.string.voices_description),
    ) {
        PrimaryButton(
            text = stringResource(R.string.voices_create_action),
            icon = VokalIcons.Mic,
            onClick = { onOpen(Routes.VOICE_LANGUAGE) },
            modifier = Modifier.fillMaxWidth(),
        )
        val list = voices
        if (list != null && list.isEmpty()) {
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
        }
        list.orEmpty().forEach { voice ->
            VoiceInProgressCard(voice, onOpen, onDelete = { deleting = voice.id }, onRename = { renaming = voice.id })
        }
        voices.orEmpty().firstOrNull { it.id == renaming }?.let { voice ->
            RenameVoiceDialog(
                current = voice.name.ifBlank { voiceTitle(voice.recordingPackage, voice.language) },
                onRename = {
                    viewModel.rename(voice.id, it)
                    renaming = null
                },
                onDismiss = { renaming = null },
            )
        }

        VokalCard(title = stringResource(R.string.voices_packages_title)) {
            Text(
                stringResource(R.string.voices_packages_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DividedColumn(RecordingPackage.offered) { pkg ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        pkg.symbol,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(36.dp),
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
                    // Start a new voice with this package; asks first when another recording is unfinished.
                    SecondaryButton(
                        text = stringResource(R.string.package_start),
                        onClick = {
                            if (unfinished) starting = pkg.name else onOpen(Routes.voiceLanguageFor(pkg.name))
                        },
                    )
                }
            }
            InfoNote(stringResource(R.string.voices_packages_note))
        }
    }

    deleting?.let { id ->
        ConfirmDialog(
            title = stringResource(R.string.voice_delete_confirm_title),
            message = stringResource(R.string.voice_delete_confirm_body),
            confirmText = stringResource(R.string.action_delete),
            onConfirm = {
                viewModel.delete(id)
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
    starting?.let { name ->
        val pkg = RecordingPackage.entries.firstOrNull { it.name == name }
        ConfirmDialog(
            title = stringResource(R.string.package_start_title),
            message = stringResource(R.string.package_start_body),
            confirmText = stringResource(R.string.package_start),
            onConfirm = {
                starting = null
                pkg?.let { onOpen(Routes.voiceLanguageFor(it.name)) }
            },
            onDismiss = { starting = null },
            destructive = false,
        )
    }
}

@Composable
private fun VoiceInProgressCard(voice: VoiceSummary, onOpen: (String) -> Unit, onDelete: () -> Unit, onRename: () -> Unit) {
    VokalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    voice.name.ifBlank { voiceTitle(voice.recordingPackage, voice.language) },
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(
                        R.string.progress_accepted_of,
                        minutesSeconds(voice.progress.acceptedMillis),
                        voice.recordingPackage.targetMinutes,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Badge(
                stringResource(
                    if (voice.progress.isComplete) R.string.status_recorded else R.string.status_recording,
                ),
            )
            IconButton(onClick = onRename) {
                Icon(VokalIcons.Edit, contentDescription = stringResource(R.string.action_rename))
            }
            IconButton(onClick = onDelete) {
                Icon(VokalIcons.Trash, contentDescription = stringResource(R.string.voice_delete_action), tint = MaterialTheme.colorScheme.error)
            }
        }
        LinearProgressIndicator(
            progress = { voice.progress.percent / 100f },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            SecondaryButton(
                text = stringResource(R.string.action_details),
                onClick = { onOpen(Routes.voiceProgress(voice.id)) },
                modifier = Modifier.weight(1f),
            )
            if (voice.progress.isComplete) {
                PrimaryButton(
                    text = stringResource(R.string.cv_short),
                    icon = VokalIcons.Sparkle,
                    onClick = { onOpen(Routes.voiceCreate(voice.id)) },
                    modifier = Modifier.weight(1f),
                )
            } else {
                PrimaryButton(
                    text = stringResource(R.string.action_resume),
                    icon = VokalIcons.Mic,
                    onClick = { onOpen(voice.resumeRoute()) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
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
