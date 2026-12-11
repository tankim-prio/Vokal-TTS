package io.github.tankimprio.voicestudio.ui.screens.record

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.data.VoiceRepository
import io.github.tankimprio.voicestudio.data.VoiceSummary
import io.github.tankimprio.voicestudio.domain.recording.RecordingPackage
import io.github.tankimprio.voicestudio.ui.components.ButtonPair
import io.github.tankimprio.voicestudio.ui.components.ConfirmDialog
import io.github.tankimprio.voicestudio.ui.components.DangerButton
import io.github.tankimprio.voicestudio.ui.components.DividedColumn
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.StatusKind
import io.github.tankimprio.voicestudio.ui.components.StatusRow
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Number of reference clips recorded before the guided sessions. */
const val REFERENCE_CLIPS = 2

/**
 * Where "Resume recording" continues: microphone test, reference clips, the room-sound sample
 * of this sitting, then sessions.
 */
fun VoiceSummary.resumeRoute(now: Long = System.currentTimeMillis()): String = when {
    !microphoneChecked -> Routes.voiceMicrophone(id)
    referenceCount < REFERENCE_CLIPS -> Routes.voiceReference(id)
    roomSoundNeeded(now) -> Routes.voiceRoom(id)
    else -> Routes.voiceSession(id)
}

class VoiceProgressViewModel(private val voiceId: Long, private val voices: VoiceRepository) : ViewModel() {
    /** null while loading. */
    val voice: StateFlow<VoiceSummary?> =
        voices.observeVoice(voiceId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _deleted = MutableStateFlow(false)
    val deleted: StateFlow<Boolean> = _deleted.asStateFlow()

    fun delete() {
        viewModelScope.launch {
            voices.deleteVoice(voiceId)
            _deleted.value = true
        }
    }
}

/** Design 10: saved progress; resume another day. Rejected takes never count. */
@Composable
fun VoiceProgressScreen(voiceId: Long, onOpen: (String) -> Unit, onHome: () -> Unit, onDeleted: () -> Unit) {
    val viewModel = vokalViewModel(key = "voice-$voiceId") { VoiceProgressViewModel(voiceId, it.voices) }
    val voice by viewModel.voice.collectAsStateWithLifecycle()
    val deleted by viewModel.deleted.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(deleted) { if (deleted) onDeleted() }

    VokalPage(
        title = stringResource(R.string.screen_voice_progress_title),
        description = stringResource(R.string.voice_progress_description),
    ) {
        val summary = voice
        if (summary != null) {
            VokalCard {
                Text(summary.name.ifBlank { voiceTitle(summary.recordingPackage, summary.language) }, style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(
                        R.string.progress_big,
                        minutesSeconds(summary.progress.acceptedMillis),
                        summary.recordingPackage.targetMinutes,
                    ),
                    style = MaterialTheme.typography.headlineMedium,
                )
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { summary.progress.percent / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    if (summary.progress.isComplete) {
                        stringResource(R.string.progress_complete)
                    } else {
                        stringResource(R.string.progress_next_session, summary.sessionCount + 1)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                ButtonPair(
                    secondaryText = stringResource(R.string.action_return_home),
                    onSecondary = onHome,
                    primaryText = stringResource(R.string.action_resume_recording),
                    onPrimary = { onOpen(summary.resumeRoute()) },
                    primaryIcon = VokalIcons.Mic,
                    primaryEnabled = !summary.progress.isComplete,
                )
            }

            VokalCard(title = stringResource(R.string.voice_details_title)) {
                val remaining = summary.progress.estimatedRemainingSessions(RecordingPackage.TYPICAL_SESSION_SECONDS)
                val rows = listOf(
                    Triple(R.string.detail_sessions, summary.sessionCount.toString(), StatusKind.Neutral),
                    Triple(
                        R.string.detail_remaining,
                        stringResource(
                            R.string.detail_remaining_value,
                            minutesSeconds(summary.progress.remainingMillis),
                            pluralStringResource(R.plurals.package_sessions_short, remaining, remaining),
                        ),
                        StatusKind.Neutral,
                    ),
                    Triple(
                        R.string.detail_reference,
                        stringResource(R.string.detail_of, summary.referenceCount, REFERENCE_CLIPS),
                        if (summary.referenceCount >= REFERENCE_CLIPS) StatusKind.Ok else StatusKind.Warning,
                    ),
                    Triple(
                        R.string.detail_microphone,
                        stringResource(if (summary.microphoneChecked) R.string.value_done else R.string.value_not_tested),
                        if (summary.microphoneChecked) StatusKind.Ok else StatusKind.Warning,
                    ),
                    Triple(
                        R.string.detail_room,
                        stringResource(if (summary.lastRoomSoundAt != null) R.string.value_recorded else R.string.value_not_recorded),
                        if (summary.lastRoomSoundAt != null) StatusKind.Ok else StatusKind.Warning,
                    ),
                    Triple(R.string.detail_consent, stringResource(R.string.value_saved_separately), StatusKind.Ok),
                )
                DividedColumn(rows) { (label, value, kind) -> StatusRow(stringResource(label), value, kind) }
            }

            // Voices recorded before room sound existed (or finished without one) can add it now.
            if (summary.progress.isComplete && summary.lastRoomSoundAt == null) {
                VokalCard(title = stringResource(R.string.room_missing_title)) {
                    Text(stringResource(R.string.room_missing_body), style = MaterialTheme.typography.bodyMedium)
                    PrimaryButton(
                        text = stringResource(R.string.room_missing_action),
                        onClick = { onOpen(Routes.voiceRoom(summary.id)) },
                        icon = VokalIcons.Mic,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (summary.progress.isComplete) {
                // Step 4 of the setup: clean the recordings and make the voice (Bangla for now).
                VokalCard(title = stringResource(R.string.cv_title)) {
                    Text(stringResource(R.string.cv_card_body), style = MaterialTheme.typography.bodyMedium)
                    PrimaryButton(
                        text = stringResource(R.string.cv_open),
                        onClick = { onOpen(Routes.voiceCreate(summary.id)) },
                        icon = VokalIcons.Sparkle,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                InfoNote(stringResource(R.string.voice_creation_not_available))
            }

            VokalCard(title = stringResource(R.string.voice_delete_title)) {
                Text(
                    stringResource(R.string.voice_delete_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                DangerButton(
                    text = stringResource(R.string.voice_delete_action),
                    icon = VokalIcons.Trash,
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.voice_delete_confirm_title),
            message = stringResource(R.string.voice_delete_confirm_body),
            confirmText = stringResource(R.string.voice_delete_action),
            onConfirm = {
                confirmDelete = false
                viewModel.delete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
