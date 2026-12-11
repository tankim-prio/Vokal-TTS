package io.github.tankimprio.voicestudio.ui.screens.record

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.audio.WavRecorder
import io.github.tankimprio.voicestudio.data.PassageLibrary
import io.github.tankimprio.voicestudio.data.RecordedPassages
import io.github.tankimprio.voicestudio.data.VoiceRepository
import io.github.tankimprio.voicestudio.data.VoiceStorage
import io.github.tankimprio.voicestudio.data.VoiceSummary
import io.github.tankimprio.voicestudio.domain.recording.QualityOutcome
import io.github.tankimprio.voicestudio.domain.script.Passage
import io.github.tankimprio.voicestudio.domain.script.PassagePicker
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.LinkButton
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SessionUi(
    val loading: Boolean = true,
    val passage: Passage? = null,
    val libraryExhausted: Boolean = false,
    val savedThisSitting: Int = 0,
    val saving: Boolean = false,
    val notice: SaveNotice? = null,
    val exit: Boolean = false,
)

class SessionViewModel(
    private val voiceId: Long,
    private val voices: VoiceRepository,
    private val library: PassageLibrary,
    recorder: WavRecorder,
    storage: VoiceStorage,
) : ViewModel() {
    private val _ui = MutableStateFlow(SessionUi())
    val ui: StateFlow<SessionUi> = _ui.asStateFlow()

    val voice: StateFlow<VoiceSummary?> =
        voices.observeVoice(voiceId).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Passages skipped in this sitting; they come back next time. */
    private val skipped = mutableSetOf<String>()

    val take = TakeController(
        scope = viewModelScope,
        recorder = recorder,
        storage = storage,
        maxMillis = MAX_TAKE_MILLIS,
        countdownSeconds = COUNTDOWN_SECONDS,
        expectedMillis = { _ui.value.passage?.estimatedMillis },
    )

    init {
        viewModelScope.launch { pickNext() }
    }

    private suspend fun pickNext() {
        val summary = voices.observeVoice(voiceId).filterNotNull().first()
        val passages = library.passages(summary.language)
        val recorded: RecordedPassages = voices.recordedPassages(voiceId)
        val next = PassagePicker.next(
            library = passages,
            pkg = summary.recordingPackage,
            acceptedMillisByCategory = recorded.acceptedMillisByCategory,
            usedIds = recorded.sessionIds + skipped,
        ) ?: if (skipped.isNotEmpty()) {
            skipped.clear()
            PassagePicker.next(passages, summary.recordingPackage, recorded.acceptedMillisByCategory, recorded.sessionIds)
        } else {
            null
        }
        _ui.value = _ui.value.copy(loading = false, passage = next, libraryExhausted = next == null)
    }

    fun skip() {
        val current = _ui.value.passage ?: return
        if (take.isBusy || _ui.value.saving) return
        take.reset()
        skipped += current.id
        _ui.value = _ui.value.copy(notice = null)
        viewModelScope.launch { pickNext() }
    }

    fun save(acceptedAfterReview: Boolean, thenExit: Boolean = false) {
        val done = take.state.value as? TakeState.Done ?: return
        val passage = _ui.value.passage ?: return
        if (_ui.value.saving || done.report.outcome == QualityOutcome.RETAKE_REQUIRED) return
        _ui.value = _ui.value.copy(saving = true, notice = null)
        viewModelScope.launch {
            val notice = try {
                voices.saveRecording(voiceId, reference = false, passage, done.take, acceptedAfterReview).toNotice()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SaveNotice.FAILED
            }
            val saved = notice == SaveNotice.SAVED
            if (saved) take.markSaved() else take.reset()
            _ui.value = _ui.value.copy(
                saving = false,
                notice = notice,
                savedThisSitting = _ui.value.savedThisSitting + if (saved) 1 else 0,
                exit = thenExit && saved,
            )
            if (saved) pickNext()
        }
    }

    /** "Save & exit": keeps a take that passed (or was reviewed), otherwise just leaves. */
    fun saveAndExit() {
        val done = take.state.value as? TakeState.Done
        if (done != null && done.report.outcome != QualityOutcome.RETAKE_REQUIRED) {
            save(acceptedAfterReview = done.report.outcome == QualityOutcome.REVIEW_REQUIRED, thenExit = true)
        } else {
            take.reset()
            _ui.value = _ui.value.copy(exit = true)
        }
    }

    override fun onCleared() {
        take.release()
    }

    companion object {
        /** Safety limit only; normal readings take 30–60 seconds and are never cut short. */
        const val MAX_TAKE_MILLIS = 5 * 60_000L
        const val COUNTDOWN_SECONDS = 3
        const val BREAK_EVERY = 10
    }
}

/** Design 08: guided reading with accepted-duration progress and a persistent recording toolbar. */
@Composable
fun SessionScreen(voiceId: Long, onExit: () -> Unit, onCreate: () -> Unit) {
    val viewModel = vokalViewModel(key = "session-$voiceId") {
        SessionViewModel(voiceId, it.voices, it.passages, it.newRecorder(), it.voiceStorage)
    }
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val voice by viewModel.voice.collectAsStateWithLifecycle()
    val state by viewModel.take.state.collectAsStateWithLifecycle()
    val playing by viewModel.take.player.playing.collectAsStateWithLifecycle()
    val permission = rememberMicrophonePermission(viewModel.take::hasPermission)
    var scale by rememberSaveable { mutableFloatStateOf(TEXT_MIN) }

    LaunchedEffect(ui.exit) { if (ui.exit) onExit() }
    OnHidden(viewModel.take::interrupt)

    val summary = voice
    val complete = summary?.progress?.isComplete == true
    val passage = ui.passage

    RecordingPage(
        title = stringResource(R.string.screen_session_title),
        description = stringResource(R.string.session_description),
        step = 3,
        toolbar = if (permission.granted && passage != null && !complete) {
            {
                RecorderToolbar(
                    state = state,
                    onRecord = viewModel.take::start,
                    onStop = viewModel.take::stop,
                    recordEnabled = !ui.saving,
                    trailing = {
                        SecondaryButton(
                            text = stringResource(R.string.action_save_exit),
                            onClick = viewModel::saveAndExit,
                            enabled = !ui.saving,
                        )
                    },
                )
            }
        } else {
            null
        },
    ) {
        if (summary != null) {
            PackageProgressCard(summary.progress, sessionNumber = summary.sessionCount + 1, language = summary.language)
        }
        if (!permission.granted && !complete) MicrophonePermissionCard(permission)
        // "Here is your next passage" only makes sense while there is a next passage.
        if (passage != null && !complete) SaveNoticeNote(ui.notice)
        if (ui.savedThisSitting > 0 && ui.savedThisSitting % SessionViewModel.BREAK_EVERY == 0 && state is TakeState.Idle) {
            InfoNote(stringResource(R.string.break_reminder))
        }

        when {
            complete -> VokalCard(title = stringResource(R.string.session_complete_title)) {
                Text(
                    stringResource(R.string.session_complete_body, voiceTitle(summary.recordingPackage, summary.language)),
                    style = MaterialTheme.typography.bodyMedium,
                )
                PrimaryButton(
                    text = stringResource(R.string.cv_open),
                    onClick = onCreate,
                    icon = io.github.tankimprio.voicestudio.ui.icons.VokalIcons.Sparkle,
                    modifier = Modifier.fillMaxWidth(),
                )
                SecondaryButton(
                    text = stringResource(R.string.action_later),
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            ui.libraryExhausted -> VokalCard(title = stringResource(R.string.session_exhausted_title)) {
                Text(stringResource(R.string.session_exhausted_body), style = MaterialTheme.typography.bodyMedium)
                PrimaryButton(
                    text = stringResource(R.string.action_done),
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            passage != null -> {
                PassageCard(
                    passage = passage,
                    eyebrow = stringResource(passage.category.labelRes()),
                    scale = scale,
                    onScaleChange = { scale = it },
                )
                LiveRecordingCard(state)
                (state as? TakeState.Failed)?.let { TakeProblemNote(it.problem) }
                val done = state as? TakeState.Done
                if (done != null) {
                    TakeReview(
                        done = done,
                        playingFile = playing,
                        saving = ui.saving,
                        onListen = { viewModel.take.togglePlayback(done.take.file) },
                        onRetake = viewModel.take::start,
                        onSave = { reviewed -> viewModel.save(reviewed) },
                        saveLabel = stringResource(R.string.action_save_next),
                    )
                } else if (state is TakeState.Idle || state is TakeState.Failed) {
                    Text(
                        stringResource(R.string.session_how_to),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LinkButton(text = stringResource(R.string.action_skip_passage), onClick = viewModel::skip)
                }
            }
        }
    }
}
