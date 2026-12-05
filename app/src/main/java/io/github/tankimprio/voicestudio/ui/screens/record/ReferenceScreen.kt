package io.github.tankimprio.voicestudio.ui.screens.record

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import io.github.tankimprio.voicestudio.data.VoiceRepository
import io.github.tankimprio.voicestudio.data.VoiceStorage
import io.github.tankimprio.voicestudio.domain.recording.QualityOutcome
import io.github.tankimprio.voicestudio.domain.script.Passage
import io.github.tankimprio.voicestudio.domain.script.PassagePicker
import io.github.tankimprio.voicestudio.domain.script.RecordingLanguage
import io.github.tankimprio.voicestudio.ui.components.ButtonPair
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

data class ReferenceUi(
    val loading: Boolean = true,
    val language: RecordingLanguage? = null,
    val passages: List<Passage> = emptyList(),
    val recordedIds: Set<String> = emptySet(),
    val saving: Boolean = false,
    val notice: SaveNotice? = null,
) {
    val current: Passage? get() = passages.firstOrNull { it.id !in recordedIds }
    val position: Int get() = (passages.indexOf(current) + 1).coerceAtLeast(1)
    val complete: Boolean get() = !loading && passages.isNotEmpty() && current == null
}

class ReferenceViewModel(
    private val voiceId: Long,
    private val voices: VoiceRepository,
    private val library: PassageLibrary,
    recorder: WavRecorder,
    storage: VoiceStorage,
) : ViewModel() {
    private val _ui = MutableStateFlow(ReferenceUi())
    val ui: StateFlow<ReferenceUi> = _ui.asStateFlow()

    val take = TakeController(
        scope = viewModelScope,
        recorder = recorder,
        storage = storage,
        maxMillis = MAX_TAKE_MILLIS,
        countdownSeconds = COUNTDOWN_SECONDS,
        expectedMillis = { _ui.value.current?.estimatedMillis },
    )

    init {
        viewModelScope.launch {
            val voice = voices.observeVoice(voiceId).filterNotNull().first()
            val passages = PassagePicker.referencePassages(library.passages(voice.language), voice.language)
            val recorded = voices.recordedPassages(voiceId).referenceIds
            _ui.value = ReferenceUi(loading = false, language = voice.language, passages = passages, recordedIds = recorded)
        }
    }

    fun save(acceptedAfterReview: Boolean) {
        val done = take.state.value as? TakeState.Done ?: return
        val passage = _ui.value.current ?: return
        if (_ui.value.saving || done.report.outcome == QualityOutcome.RETAKE_REQUIRED) return
        _ui.value = _ui.value.copy(saving = true, notice = null)
        viewModelScope.launch {
            val notice = try {
                voices.saveRecording(voiceId, reference = true, passage, done.take, acceptedAfterReview).toNotice()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SaveNotice.FAILED
            }
            if (notice == SaveNotice.SAVED) take.markSaved() else take.reset()
            val recorded = voices.recordedPassages(voiceId).referenceIds
            _ui.value = _ui.value.copy(saving = false, recordedIds = recorded, notice = notice)
        }
    }

    override fun onCleared() {
        take.release()
    }

    private companion object {
        const val MAX_TAKE_MILLIS = 3 * 60_000L
        const val COUNTDOWN_SECONDS = 3
    }
}

/** Design 07: short reference clips that help later checks recognise the same speaker. Never counted. */
@Composable
fun ReferenceScreen(voiceId: Long, onBack: () -> Unit, onContinue: () -> Unit) {
    val viewModel = vokalViewModel(key = "reference-$voiceId") {
        ReferenceViewModel(voiceId, it.voices, it.passages, it.newRecorder(), it.voiceStorage)
    }
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val state by viewModel.take.state.collectAsStateWithLifecycle()
    val playing by viewModel.take.player.playing.collectAsStateWithLifecycle()
    val permission = rememberMicrophonePermission(viewModel.take::hasPermission)
    var scale by rememberSaveable { mutableFloatStateOf(TEXT_MIN) }
    OnHidden(viewModel.take::interrupt)

    val passage = ui.current
    RecordingPage(
        title = stringResource(R.string.screen_reference_title),
        description = stringResource(R.string.reference_description),
        step = 3,
        toolbar = if (permission.granted && passage != null) {
            {
                RecorderToolbar(
                    state = state,
                    onRecord = viewModel.take::start,
                    onStop = viewModel.take::stop,
                    recordEnabled = !ui.saving,
                )
            }
        } else {
            null
        },
    ) {
        if (!permission.granted && !ui.complete) MicrophonePermissionCard(permission)
        if (passage != null) {
            SaveNoticeNote(ui.notice)
            PassageCard(
                passage = passage,
                eyebrow = stringResource(R.string.reference_position, ui.position, ui.passages.size),
                scale = scale,
                onScaleChange = { scale = it },
            )
            LiveRecordingCard(state)
            (state as? TakeState.Failed)?.let { TakeProblemNote(it.problem) }
            (state as? TakeState.Done)?.let { done ->
                TakeReview(
                    done = done,
                    playingFile = playing,
                    saving = ui.saving,
                    onListen = { viewModel.take.togglePlayback(done.take.file) },
                    onRetake = viewModel.take::start,
                    onSave = viewModel::save,
                    saveLabel = stringResource(R.string.action_save_next),
                )
            }
        }
        if (ui.complete) {
            VokalCard(title = stringResource(R.string.reference_done_title)) {
                Text(stringResource(R.string.reference_done_body), style = MaterialTheme.typography.bodyMedium)
            }
        }
        InfoNote(stringResource(R.string.reference_not_counted))
        ButtonPair(
            secondaryText = stringResource(R.string.action_back),
            onSecondary = onBack,
            primaryText = stringResource(R.string.reference_start_sessions),
            onPrimary = onContinue,
            primaryIcon = VokalIcons.ArrowRight,
            primaryEnabled = ui.complete,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
