package io.github.tankimprio.voicestudio.ui.screens.record

import android.text.format.Formatter
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.audio.WavRecorder
import io.github.tankimprio.voicestudio.data.DeviceInfoProvider
import io.github.tankimprio.voicestudio.data.VoiceRepository
import io.github.tankimprio.voicestudio.data.VoiceStorage
import io.github.tankimprio.voicestudio.data.VoiceSummary
import io.github.tankimprio.voicestudio.domain.audio.CheckReason
import io.github.tankimprio.voicestudio.domain.audio.CheckStatus
import io.github.tankimprio.voicestudio.domain.audio.MicrophoneAdvice
import io.github.tankimprio.voicestudio.domain.audio.MicrophoneCheck
import io.github.tankimprio.voicestudio.domain.audio.QualityCheck
import io.github.tankimprio.voicestudio.domain.recording.RecordingPackage
import io.github.tankimprio.voicestudio.ui.components.ButtonPair
import io.github.tankimprio.voicestudio.ui.components.DividedColumn
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.NoteTone
import io.github.tankimprio.voicestudio.ui.components.StatusKind
import io.github.tankimprio.voicestudio.ui.components.StatusRow
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MicrophoneTestViewModel(
    private val voiceId: Long,
    private val voices: VoiceRepository,
    deviceInfo: DeviceInfoProvider,
    recorder: WavRecorder,
    storage: VoiceStorage,
) : ViewModel() {
    /** The test take is measured and then deleted; it never counts toward a package. */
    val take = TakeController(
        scope = viewModelScope,
        recorder = recorder,
        storage = storage,
        maxMillis = MicrophoneCheck.MAX_MILLIS,
        countdownSeconds = 0,
        expectedMillis = { null },
    )

    val voice: StateFlow<VoiceSummary?> =
        voices.observeVoice(voiceId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _freeBytes = MutableStateFlow<Long?>(null)
    val freeBytes: StateFlow<Long?> = _freeBytes.asStateFlow()

    private val _finished = MutableStateFlow(false)
    val finished: StateFlow<Boolean> = _finished.asStateFlow()

    init {
        viewModelScope.launch { _freeBytes.value = deviceInfo.snapshot().freeStorageBytes }
    }

    fun finish() {
        viewModelScope.launch {
            voices.markMicrophoneChecked(voiceId)
            take.reset()
            _finished.value = true
        }
    }

    override fun onCleared() {
        take.release()
    }

    companion object {
        /** Space for the package's accepted audio at 48 kHz 16-bit mono, plus room for retakes. */
        fun requiredBytes(pkg: RecordingPackage): Long = pkg.targetSeconds * 48_000L * 2L * 3L / 2L
    }
}

/** Design 06: real microphone, noise, clipping and storage checks with plain advice. */
@Composable
fun MicrophoneTestScreen(voiceId: Long, onBack: () -> Unit, onContinue: () -> Unit) {
    val viewModel = vokalViewModel(key = "microphone-$voiceId") {
        MicrophoneTestViewModel(voiceId, it.voices, it.deviceInfo, it.newRecorder(), it.voiceStorage)
    }
    val state by viewModel.take.state.collectAsStateWithLifecycle()
    val voice by viewModel.voice.collectAsStateWithLifecycle()
    val freeBytes by viewModel.freeBytes.collectAsStateWithLifecycle()
    val finished by viewModel.finished.collectAsStateWithLifecycle()
    val playing by viewModel.take.player.playing.collectAsStateWithLifecycle()
    val permission = rememberMicrophonePermission(viewModel.take::hasPermission)
    val context = LocalContext.current

    LaunchedEffect(finished) { if (finished) onContinue() }
    OnHidden(viewModel.take::interrupt)

    val done = state as? TakeState.Done
    val advice = done?.let { MicrophoneCheck.advice(it.report) }

    RecordingPage(
        title = stringResource(R.string.screen_microphone_title),
        description = stringResource(R.string.microphone_description),
        step = 2,
        toolbar = if (permission.granted) {
            {
                RecorderToolbar(
                    state = state,
                    onRecord = viewModel.take::start,
                    onStop = viewModel.take::stop,
                    recordEnabled = true,
                )
            }
        } else {
            null
        },
    ) {
        if (!permission.granted) MicrophonePermissionCard(permission)
        VokalCard(title = stringResource(R.string.microphone_check_title)) {
            InfoNote(stringResource(R.string.microphone_instructions))
            LiveRecordingCard(state)
            (state as? TakeState.Failed)?.let { TakeProblemNote(it.problem) }

            val report = done?.report
            val rows = listOf(QualityCheck.VOLUME, QualityCheck.BACKGROUND_NOISE, QualityCheck.CLIPPING)
            DividedColumn(rows) { check ->
                val label = when (check) {
                    QualityCheck.VOLUME -> R.string.check_volume
                    QualityCheck.BACKGROUND_NOISE -> R.string.check_noise
                    else -> R.string.check_clipping
                }
                val result = report?.result(check)
                if (report == null || !report.measurements.hasSpeech || result == null) {
                    StatusRow(stringResource(label), stringResource(R.string.value_not_tested), StatusKind.Neutral)
                } else {
                    StatusRow(
                        label = stringResource(label),
                        value = stringResource(microphoneValue(result.reason, check)),
                        kind = when (result.status) {
                            CheckStatus.PASS -> StatusKind.Ok
                            CheckStatus.WARN -> StatusKind.Warning
                            CheckStatus.FAIL -> StatusKind.Error
                        },
                    )
                }
            }
            val free = freeBytes
            val pkg = voice?.recordingPackage
            if (free != null && pkg != null) {
                val enough = free >= MicrophoneTestViewModel.requiredBytes(pkg)
                StatusRow(
                    label = stringResource(R.string.check_storage),
                    value = stringResource(
                        if (enough) R.string.value_storage_ok else R.string.value_storage_low,
                        Formatter.formatShortFileSize(context, free),
                    ),
                    kind = if (enough) StatusKind.Ok else StatusKind.Warning,
                )
            }

            if (advice != null && done != null) {
                InfoNote(
                    stringResource(adviceText(advice)),
                    tone = if (advice == MicrophoneAdvice.WORKING) NoteTone.Info else NoteTone.Warning,
                )
                ListenButton(
                    playing = playing == done.take.file,
                    onClick = { viewModel.take.togglePlayback(done.take.file) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                stringResource(R.string.microphone_not_counted),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val canContinue = done != null && done.report.measurements.hasSpeech
        ButtonPair(
            secondaryText = stringResource(R.string.action_back),
            onSecondary = onBack,
            primaryText = stringResource(
                if (advice == null || advice == MicrophoneAdvice.WORKING) {
                    R.string.microphone_continue
                } else {
                    R.string.microphone_continue_anyway
                },
            ),
            onPrimary = viewModel::finish,
            primaryIcon = VokalIcons.ArrowRight,
            primaryEnabled = canContinue,
        )
    }
}

private fun microphoneValue(reason: CheckReason, check: QualityCheck): Int = when (reason) {
    CheckReason.NONE -> when (check) {
        QualityCheck.VOLUME -> R.string.value_good
        QualityCheck.BACKGROUND_NOISE -> R.string.value_low
        else -> R.string.value_not_detected
    }
    CheckReason.TOO_QUIET -> R.string.value_too_quiet
    CheckReason.A_LITTLE_QUIET -> R.string.value_a_little_quiet
    CheckReason.TOO_LOUD -> R.string.value_too_loud
    CheckReason.NOISE_HIGH -> R.string.value_high
    CheckReason.NOISE_NOTICEABLE -> R.string.value_noticeable
    CheckReason.CLIPPING_SEVERE -> R.string.value_distorted
    CheckReason.CLIPPING_SLIGHT -> R.string.value_slight
    else -> R.string.value_not_tested
}

private fun adviceText(advice: MicrophoneAdvice): Int = when (advice) {
    MicrophoneAdvice.WORKING -> R.string.mic_advice_working
    MicrophoneAdvice.NO_SPEECH -> R.string.advice_no_speech
    MicrophoneAdvice.MOVE_CLOSER -> R.string.advice_move_closer
    MicrophoneAdvice.TOO_LOUD -> R.string.advice_too_loud
    MicrophoneAdvice.TOO_NOISY -> R.string.advice_noise
    MicrophoneAdvice.DISTORTED -> R.string.advice_distorted
}
