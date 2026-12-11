package io.github.tankimprio.voicestudio.ui.screens.record

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.audio.WavRecorder
import io.github.tankimprio.voicestudio.data.SaveResult
import io.github.tankimprio.voicestudio.data.VoiceRepository
import io.github.tankimprio.voicestudio.data.VoiceStorage
import io.github.tankimprio.voicestudio.data.VoiceSummary
import io.github.tankimprio.voicestudio.domain.audio.RoomLevel
import io.github.tankimprio.voicestudio.domain.audio.RoomSound
import io.github.tankimprio.voicestudio.domain.audio.RoomSoundResult
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.NoteTone
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.StatusKind
import io.github.tankimprio.voicestudio.ui.components.StatusRow
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the room-sound screen shows after a recording. */
sealed interface RoomOutcome {
    data object None : RoomOutcome
    data object Saving : RoomOutcome
    data class Saved(val level: RoomLevel) : RoomOutcome
    data class Refused(val result: RoomSoundResult) : RoomOutcome
    data object SaveFailed : RoomOutcome
}

class RoomSoundViewModel(
    private val voiceId: Long,
    private val voices: VoiceRepository,
    recorder: WavRecorder,
    storage: VoiceStorage,
) : ViewModel() {
    /** Stops by itself after 15 seconds; the countdown keeps the tap of the button out of the sample. */
    val take = TakeController(
        scope = viewModelScope,
        recorder = recorder,
        storage = storage,
        maxMillis = RoomSound.CAPTURE_MILLIS,
        countdownSeconds = COUNTDOWN_SECONDS,
        expectedMillis = { null },
    )

    val voice: StateFlow<VoiceSummary?> =
        voices.observeVoice(voiceId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _outcome = MutableStateFlow<RoomOutcome>(RoomOutcome.None)
    val outcome: StateFlow<RoomOutcome> = _outcome.asStateFlow()

    init {
        viewModelScope.launch {
            take.state.collect { state ->
                if (state is TakeState.Done && _outcome.value == RoomOutcome.None) judge(state)
            }
        }
    }

    fun start() {
        _outcome.value = RoomOutcome.None
        take.start()
    }

    private suspend fun judge(done: TakeState.Done) {
        val measured = done.take.measurements
        val result = RoomSound.evaluate(measured)
        if (result != RoomSoundResult.GOOD) {
            take.reset()
            _outcome.value = RoomOutcome.Refused(result)
            return
        }
        _outcome.value = RoomOutcome.Saving
        _outcome.value = try {
            when (voices.saveRoomSound(voiceId, done.take)) {
                SaveResult.SAVED -> {
                    take.markSaved()
                    RoomOutcome.Saved(RoomSound.level(measured))
                }
                else -> {
                    take.reset()
                    RoomOutcome.SaveFailed
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            take.reset()
            RoomOutcome.SaveFailed
        }
    }

    override fun onCleared() {
        take.release()
    }

    private companion object {
        const val COUNTDOWN_SECONDS = 3
    }
}

/**
 * Room sound (owner decision 2026-12-11): 15 quiet seconds before each sitting, saved so the
 * cleaning step can remove the room's own sound from that sitting's sessions.
 */
@Composable
fun RoomSoundScreen(voiceId: Long, onBack: () -> Unit, onContinue: (voiceComplete: Boolean) -> Unit) {
    val viewModel = vokalViewModel(key = "room-$voiceId") {
        RoomSoundViewModel(voiceId, it.voices, it.newRecorder(), it.voiceStorage)
    }
    val state by viewModel.take.state.collectAsStateWithLifecycle()
    val outcome by viewModel.outcome.collectAsStateWithLifecycle()
    val voice by viewModel.voice.collectAsStateWithLifecycle()
    val permission = rememberMicrophonePermission(viewModel.take::hasPermission)
    OnHidden(viewModel.take::interrupt)

    val busy = state is TakeState.Countdown || state is TakeState.Recording
    val complete = voice?.progress?.isComplete == true

    RecordingPage(
        title = stringResource(R.string.screen_room_title),
        description = stringResource(R.string.room_description),
        step = 3,
        toolbar = null,
    ) {
        if (!permission.granted) MicrophonePermissionCard(permission)

        when (val current = state) {
            is TakeState.Countdown -> VokalCard {
                Text(stringResource(R.string.room_get_ready, current.secondsLeft), style = MaterialTheme.typography.titleMedium)
                SecondaryButton(
                    text = stringResource(R.string.room_cancel),
                    onClick = viewModel.take::stop,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            is TakeState.Recording -> VokalCard {
                Text(stringResource(R.string.room_listening), style = MaterialTheme.typography.titleMedium)
                LevelMeter(current.levelDbfs, room = true)
                // Real elapsed time of the recording, not an estimate.
                LinearProgressIndicator(
                    progress = { (current.elapsedMillis.toFloat() / RoomSound.CAPTURE_MILLIS).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(
                        R.string.room_time,
                        minutesSeconds(current.elapsedMillis),
                        minutesSeconds(RoomSound.CAPTURE_MILLIS),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            else -> Unit
        }
        (state as? TakeState.Failed)?.let { TakeProblemNote(it.problem) }

        when (val result = outcome) {
            is RoomOutcome.Saved -> VokalCard(title = stringResource(R.string.room_saved_title)) {
                StatusRow(stringResource(R.string.detail_room), stringResource(R.string.value_recorded), StatusKind.Ok)
                Text(
                    stringResource(
                        when (result.level) {
                            RoomLevel.VERY_QUIET -> R.string.room_level_very_quiet
                            RoomLevel.SOME_SOUND -> R.string.room_level_some
                            RoomLevel.LOUD -> R.string.room_level_loud
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                InfoNote(stringResource(R.string.room_saved_note))
                PrimaryButton(
                    text = stringResource(if (complete) R.string.action_done else R.string.room_continue_sessions),
                    onClick = { onContinue(complete) },
                    icon = VokalIcons.ArrowRight,
                    modifier = Modifier.fillMaxWidth(),
                )
                SecondaryButton(
                    text = stringResource(R.string.room_record_again),
                    onClick = viewModel::start,
                    enabled = permission.granted,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            is RoomOutcome.Refused -> {
                InfoNote(
                    stringResource(
                        when (result.result) {
                            RoomSoundResult.SPEECH_HEARD -> R.string.room_problem_speech
                            RoomSoundResult.DISTORTED -> R.string.room_problem_distorted
                            else -> R.string.room_problem_short
                        },
                    ),
                    tone = NoteTone.Warning,
                )
            }
            RoomOutcome.SaveFailed -> InfoNote(stringResource(R.string.problem_failed), tone = NoteTone.Warning)
            else -> Unit
        }

        if (!busy && outcome !is RoomOutcome.Saved) {
            VokalCard(title = stringResource(R.string.room_why_title)) {
                Text(stringResource(R.string.room_why_body), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.room_steps), style = MaterialTheme.typography.bodyMedium)
                PrimaryButton(
                    text = stringResource(
                        if (outcome is RoomOutcome.Refused || outcome == RoomOutcome.SaveFailed) {
                            R.string.room_try_again
                        } else {
                            R.string.room_start
                        },
                    ),
                    onClick = viewModel::start,
                    icon = VokalIcons.Mic,
                    enabled = permission.granted && outcome != RoomOutcome.Saving,
                    modifier = Modifier.fillMaxWidth(),
                )
                SecondaryButton(
                    text = stringResource(R.string.action_back),
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.room_not_counted),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
