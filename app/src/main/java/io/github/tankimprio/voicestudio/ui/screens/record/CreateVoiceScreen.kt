package io.github.tankimprio.voicestudio.ui.screens.record

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ai.BanglaSetupRun
import io.github.tankimprio.voicestudio.ai.OwnVoiceStore
import io.github.tankimprio.voicestudio.ai.VoiceCreationRun
import io.github.tankimprio.voicestudio.ai.VoiceCreationRunner
import io.github.tankimprio.voicestudio.ai.VoiceTask
import io.github.tankimprio.voicestudio.domain.voice.OfflineVoice
import io.github.tankimprio.voicestudio.audio.AudioPlayer
import io.github.tankimprio.voicestudio.data.VoiceRepository
import io.github.tankimprio.voicestudio.data.VoiceSummary
import io.github.tankimprio.voicestudio.domain.script.RecordingLanguage
import io.github.tankimprio.voicestudio.ui.appContainer
import io.github.tankimprio.voicestudio.ui.components.ConfirmDialog
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.LinkButton
import io.github.tankimprio.voicestudio.ui.components.NoteTone
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.StatusKind
import io.github.tankimprio.voicestudio.ui.components.StatusRow
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.screens.accounts.Need
import io.github.tankimprio.voicestudio.ui.screens.accounts.SetupProblemCard
import io.github.tankimprio.voicestudio.ui.screens.accounts.StepBar
import io.github.tankimprio.voicestudio.ui.screens.accounts.StepList
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class CreateVoiceViewModel(
    voiceId: Long,
    voices: VoiceRepository,
    private val runner: VoiceCreationRunner,
    private val own: OwnVoiceStore,
) : ViewModel() {
    val voice: StateFlow<VoiceSummary?> = voices.observeVoice(voiceId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val player = AudioPlayer()

    /** Bumped when files or the saved mark change, so the screen reads them again. */
    var version by mutableIntStateOf(0)
        private set
    var deleting by mutableStateOf(false)
        private set
    var deleteFailed by mutableStateOf(false)
        private set

    fun save(voiceId: Long) {
        own.save(voiceId)
        version++
    }

    fun deleteOnline(voiceId: Long) {
        player.stop()
        deleting = true
        viewModelScope.launch {
            deleteFailed = !runner.deleteOnline(voiceId)
            deleting = false
            version++
        }
    }

    override fun onCleared() {
        player.stop()
    }
}

/**
 * "Create my voice" (owner decision 2026-12-11): send the recordings to the user's own private
 * space, clean them on Kaggle with the room sound and DeepFilterNet, and listen to a quick clone.
 */
@Composable
fun CreateVoiceScreen(voiceId: Long, onOpen: (String) -> Unit, onBack: () -> Unit) {
    val container = appContainer()
    val runner = container.voiceCreation
    val model = vokalViewModel(key = "create-$voiceId") { CreateVoiceViewModel(voiceId, it.voices, it.voiceCreation, it.ownVoices) }
    val run by runner.state.collectAsStateWithLifecycle()
    val voice by model.voice.collectAsStateWithLifecycle()
    val kaggle by container.kaggleAccounts.account.collectAsStateWithLifecycle()
    val huggingFace by container.huggingFaceAccounts.account.collectAsStateWithLifecycle()
    val playing by model.player.playing.collectAsStateWithLifecycle()
    val results = remember(run, model.version) { runner.results(voiceId) }
    val saved = remember(model.version) { container.ownVoices.isSaved(voiceId) }

    val state = run
    when {
        state is VoiceCreationRun.Working && state.voiceId == voiceId -> Progress(state, onStop = runner::stop)
        state is VoiceCreationRun.Failed && state.voiceId == voiceId ->
            VokalPage(title = stringResource(R.string.cv_title), description = stringResource(R.string.cv_failed)) {
                SetupProblemCard(BanglaSetupRun.Failed(state.problem, state.detail, state.stage))
                PrimaryButton(stringResource(R.string.kaggle_try_again), {
                    if (state.task == VoiceTask.OFFLINE) runner.train(voiceId) else runner.start(voiceId)
                }, modifier = Modifier.fillMaxWidth())
                SecondaryButton(stringResource(R.string.action_back), {
                    runner.dismiss()
                    onBack()
                }, modifier = Modifier.fillMaxWidth())
            }
        results.isNotEmpty() -> VokalPage(title = stringResource(R.string.cv_title), description = stringResource(R.string.cv_done)) {
            VokalCard(title = stringResource(R.string.cv_listen_title)) {
                listOf(
                    "before.wav" to R.string.cv_before,
                    "after.wav" to R.string.cv_after,
                    "sample.wav" to R.string.cv_sample,
                ).forEach { (name, label) ->
                    results[name]?.let { file -> Clip(stringResource(label), file, playing == file) { model.player.toggle(file) } }
                }
                val report = remember(model.version) { runner.reportOf(voiceId) }
                if (report != null && !report.first) InfoNote(stringResource(R.string.cv_no_deepfilter), tone = NoteTone.Warning)
                InfoNote(stringResource(R.string.cv_quick_clone_note))
            }
            if (saved) {
                StatusRow(stringResource(R.string.cv_my_voice), stringResource(R.string.cv_saved), StatusKind.Ok)
                PrimaryButton(stringResource(R.string.cv_open_studio), {
                    model.player.stop()
                    runner.dismiss()
                    onOpen(Routes.GENERATE_STUDIO)
                }, icon = VokalIcons.Waveform, modifier = Modifier.fillMaxWidth())
            } else {
                PrimaryButton(stringResource(R.string.cv_save), { model.save(voiceId) }, icon = VokalIcons.Check, modifier = Modifier.fillMaxWidth())
            }
            SecondaryButton(stringResource(R.string.cv_make_again), {
                model.player.stop()
                runner.start(voiceId)
            }, enabled = run !is VoiceCreationRun.Working, modifier = Modifier.fillMaxWidth())
            OfflineVoiceCard(
                voice = voice,
                justAdded = state is VoiceCreationRun.Done && state.voiceId == voiceId && state.task == VoiceTask.OFFLINE,
                busy = run is VoiceCreationRun.Working,
                onTrain = {
                    model.player.stop()
                    runner.train(voiceId)
                },
                onOpenPhone = {
                    runner.dismiss()
                    onOpen(Routes.GENERATE_PHONE)
                },
            )
            DeleteOnline(model, voiceId)
        }
        else -> VokalPage(title = stringResource(R.string.cv_title), description = stringResource(R.string.cv_subtitle)) {
            VokalCard(title = stringResource(R.string.cv_what_title)) {
                Text(stringResource(R.string.cv_what_body), style = MaterialTheme.typography.bodyMedium)
            }
            VokalCard(title = stringResource(R.string.bs_before)) {
                Need(stringResource(R.string.bs_need_kaggle), kaggle != null) {
                    SecondaryButton(stringResource(R.string.account_connect), { onOpen(Routes.CONNECT_KAGGLE) })
                }
                Need(stringResource(R.string.bs_need_hf), huggingFace != null) {
                    SecondaryButton(stringResource(R.string.account_connect), { onOpen(Routes.CONNECT_HUGGING_FACE) })
                }
            }
            val bangla = voice?.language == RecordingLanguage.BANGLA
            if (voice != null && !bangla) InfoNote(stringResource(R.string.cv_bangla_only), tone = NoteTone.Warning)
            if (voice?.lastRoomSoundAt == null) InfoNote(stringResource(R.string.cv_no_room), tone = NoteTone.Warning)
            InfoNote(stringResource(R.string.cv_privacy))
            val busyElsewhere = run is VoiceCreationRun.Working
            if (busyElsewhere) InfoNote(stringResource(R.string.cv_busy), tone = NoteTone.Warning)
            PrimaryButton(
                stringResource(R.string.cv_start),
                { runner.start(voiceId) },
                icon = VokalIcons.Sparkle,
                enabled = bangla && voice?.progress?.isComplete == true && kaggle != null && huggingFace != null && !busyElsewhere,
                modifier = Modifier.fillMaxWidth(),
            )
            SecondaryButton(stringResource(R.string.action_back), onBack, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** The offline voice: trained on Kaggle, then it works in "In this phone" without internet. */
@Composable
private fun OfflineVoiceCard(voice: VoiceSummary?, justAdded: Boolean, busy: Boolean, onTrain: () -> Unit, onOpenPhone: () -> Unit) {
    VokalCard(title = stringResource(R.string.ov_title)) {
        if (justAdded) {
            StatusRow(stringResource(R.string.ov_title), stringResource(R.string.ov_added), StatusKind.Ok)
            val pieces = voice?.let { appContainer().ownVoices.trainedPieces(it.id) } ?: 0
            if (pieces > 0) Text(stringResource(R.string.ov_pieces, pieces), style = MaterialTheme.typography.bodySmall)
            PrimaryButton(stringResource(R.string.ov_open_phone), onOpenPhone, icon = VokalIcons.Waveform, modifier = Modifier.fillMaxWidth())
            return@VokalCard
        }
        Text(stringResource(R.string.ov_body), style = MaterialTheme.typography.bodyMedium)
        voice?.let {
            val minutes = OfflineVoice.trainMinutes(it.recordingPackage)
            Text(
                stringResource(R.string.ov_time, minutes / 60f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (it.recordingPackage.targetMinutes < 20) InfoNote(stringResource(R.string.ov_small_package), tone = NoteTone.Warning)
        }
        SecondaryButton(stringResource(R.string.ov_start), onTrain, icon = VokalIcons.Sparkle, enabled = !busy, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Progress(state: VoiceCreationRun.Working, onStop: () -> Unit) {
    var confirmStop by rememberSaveable { mutableStateOf(false) }
    val offline = state.task == VoiceTask.OFFLINE
    val steps = listOf(
        stringResource(if (offline) R.string.ov_step_send else R.string.cv_step_upload),
        stringResource(R.string.bs_stage_gpu),
        stringResource(if (offline) R.string.ov_step_train else R.string.cv_step_work),
        stringResource(if (offline) R.string.ov_step_phone else R.string.bs_stage_finish),
    )
    val current = (state.step - 1).coerceIn(0, steps.size - 1)
    VokalPage(
        title = stringResource(if (offline) R.string.ov_running_title else R.string.cv_running_title),
        description = stringResource(R.string.bs_step_of, current + 1, steps.size, steps[current]),
    ) {
        StepBar(steps.size, current)
        // Kaggle reports no percentage while it works, so the bar only shows it is alive.
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        StepList(steps, current)
        if (state.step == 1 && state.total > 0) {
            Text(stringResource(R.string.cv_uploaded, state.uploaded, state.total), style = MaterialTheme.typography.bodyMedium)
        }
        if (state.step == 2) {
            Text(stringResource(R.string.bs_stage_gpu_detail), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.step == 3) {
            Text(stringResource(if (offline) R.string.ov_step_train_detail else R.string.cv_step_work_detail), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.offline) InfoNote(stringResource(R.string.kaggle_offline), tone = NoteTone.Warning)
        InfoNote(stringResource(if (state.step == 1 && !offline) R.string.cv_stay_upload else R.string.bs_leave))
        SecondaryButton(stringResource(R.string.cv_stop), { confirmStop = true }, modifier = Modifier.fillMaxWidth())
    }
    if (confirmStop) {
        ConfirmDialog(
            title = stringResource(R.string.cv_stop_title),
            message = stringResource(R.string.cv_stop_body),
            confirmText = stringResource(R.string.cv_stop),
            onConfirm = {
                confirmStop = false
                onStop()
            },
            onDismiss = { confirmStop = false },
        )
    }
}

@Composable
private fun DeleteOnline(model: CreateVoiceViewModel, voiceId: Long) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    if (model.deleteFailed) InfoNote(stringResource(R.string.cv_delete_failed), tone = NoteTone.Warning)
    LinkButton(stringResource(R.string.cv_delete_online), { confirm = true })
    if (confirm) {
        ConfirmDialog(
            title = stringResource(R.string.cv_delete_title),
            message = stringResource(R.string.cv_delete_body),
            confirmText = stringResource(R.string.cv_delete_online),
            onConfirm = {
                confirm = false
                model.deleteOnline(voiceId)
            },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
private fun Clip(label: String, file: File, playing: Boolean, onToggle: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledIconButton(onClick = onToggle, modifier = Modifier.size(48.dp)) {
            Icon(
                if (playing) VokalIcons.Stop else VokalIcons.Play,
                contentDescription = stringResource(if (playing) R.string.action_stop_listening else R.string.action_listen) + ": " + label,
            )
        }
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
