package io.github.tankimprio.voicestudio.ui.screens.record

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.audio.WavRecorder
import io.github.tankimprio.voicestudio.data.VoiceRepository
import io.github.tankimprio.voicestudio.data.VoiceStorage
import io.github.tankimprio.voicestudio.domain.consent.ConsentStatement
import io.github.tankimprio.voicestudio.domain.recording.RecordingPackage
import io.github.tankimprio.voicestudio.domain.script.RecordingLanguage
import io.github.tankimprio.voicestudio.ui.components.ButtonPair
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.NoteTone
import io.github.tankimprio.voicestudio.ui.components.StatusKind
import io.github.tankimprio.voicestudio.ui.components.StatusRow
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ConsentViewModel(
    private val language: RecordingLanguage,
    private val pkg: RecordingPackage,
    private val voices: VoiceRepository,
    recorder: WavRecorder,
    storage: VoiceStorage,
) : ViewModel() {
    val statement: ConsentStatement = ConsentStatement.create(language)

    val take = TakeController(
        scope = viewModelScope,
        recorder = recorder,
        storage = storage,
        maxMillis = MAX_CONSENT_MILLIS,
        countdownSeconds = 0,
        expectedMillis = { null },
    )

    private val _confirmed = MutableStateFlow(false)
    val confirmed: StateFlow<Boolean> = _confirmed.asStateFlow()

    /** The voice's name; null until the suggested name is ready. */
    private val _name = MutableStateFlow<String?>(null)
    val name: StateFlow<String?> = _name.asStateFlow()

    fun setName(value: String) {
        _name.value = value.take(io.github.tankimprio.voicestudio.data.VOICE_NAME_MAX)
    }

    /** Suggests "My voice N" in the interface language. */
    fun suggestName(pattern: (Int) -> String) {
        if (_name.value != null) return
        viewModelScope.launch { if (_name.value == null) _name.value = pattern(voices.voiceCount() + 1) }
    }

    private val _createdVoiceId = MutableStateFlow<Long?>(null)
    val createdVoiceId: StateFlow<Long?> = _createdVoiceId.asStateFlow()

    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

    private var saving = false

    fun setConfirmed(value: Boolean) {
        _confirmed.value = value
    }

    fun agree() {
        val done = take.state.value as? TakeState.Done ?: return
        if (!_confirmed.value || !done.report.measurements.hasSpeech || saving) return
        saving = true
        viewModelScope.launch {
            try {
                val id = voices.createVoice(language, pkg, statement, done.take, _name.value.orEmpty())
                take.markSaved()
                _createdVoiceId.value = id
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _saveFailed.value = true
            } finally {
                saving = false
            }
        }
    }

    override fun onCleared() {
        take.release()
    }

    private companion object {
        const val MAX_CONSENT_MILLIS = 45_000L
    }
}

/** Design 05: explicit ownership consent plus a randomised spoken statement, stored separately. */
@Composable
fun ConsentScreen(
    language: RecordingLanguage,
    pkg: RecordingPackage,
    onBack: () -> Unit,
    onCreated: (Long) -> Unit,
) {
    val viewModel = vokalViewModel(key = "consent-${language.code}-${pkg.name}") {
        ConsentViewModel(language, pkg, it.voices, it.newRecorder(), it.voiceStorage)
    }
    val state by viewModel.take.state.collectAsStateWithLifecycle()
    val confirmed by viewModel.confirmed.collectAsStateWithLifecycle()
    val createdId by viewModel.createdVoiceId.collectAsStateWithLifecycle()
    val saveFailed by viewModel.saveFailed.collectAsStateWithLifecycle()
    val playing by viewModel.take.player.playing.collectAsStateWithLifecycle()
    val permission = rememberMicrophonePermission(viewModel.take::hasPermission)
    val name by viewModel.name.collectAsStateWithLifecycle()
    val namePattern = stringResource(R.string.voice_default_name)
    LaunchedEffect(Unit) { viewModel.suggestName { n -> namePattern.format(n) } }

    LaunchedEffect(createdId) { createdId?.let(onCreated) }
    OnHidden(viewModel.take::interrupt)

    val done = state as? TakeState.Done
    val speechRecorded = done?.report?.measurements?.hasSpeech == true

    RecordingPage(
        title = stringResource(R.string.screen_consent_title),
        description = stringResource(R.string.consent_description),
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
        VokalCard(title = stringResource(R.string.voice_name_title)) {
            OutlinedTextField(
                value = name.orEmpty(),
                onValueChange = viewModel::setName,
                label = { Text(stringResource(R.string.voice_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                stringResource(R.string.voice_name_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        VokalCard(title = stringResource(R.string.consent_before_title)) {
            Text(stringResource(R.string.consent_rule), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.consent_usage),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(value = confirmed, role = Role.Checkbox, onValueChange = viewModel::setConfirmed),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Checkbox(checked = confirmed, onCheckedChange = null)
                Text(stringResource(R.string.consent_checkbox), style = MaterialTheme.typography.bodyMedium)
            }
        }

        VokalCard(title = stringResource(R.string.consent_spoken_title)) {
            Text(
                stringResource(R.string.consent_spoken_instruction),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            InfoNote(viewModel.statement.text)
            if (!permission.granted) MicrophonePermissionCard(permission)
            LiveRecordingCard(state)
            (state as? TakeState.Failed)?.let { TakeProblemNote(it.problem) }
            if (done != null) {
                StatusRow(
                    label = stringResource(R.string.check_speech),
                    value = stringResource(if (speechRecorded) R.string.value_detected else R.string.value_no_speech),
                    kind = if (speechRecorded) StatusKind.Ok else StatusKind.Error,
                )
                ListenButton(
                    playing = playing == done.take.file,
                    onClick = { viewModel.take.togglePlayback(done.take.file) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!speechRecorded) InfoNote(stringResource(R.string.advice_no_speech), tone = NoteTone.Warning)
            }
            Text(
                stringResource(R.string.consent_storage_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (saveFailed) InfoNote(stringResource(R.string.problem_storage_full), tone = NoteTone.Warning)

        ButtonPair(
            secondaryText = stringResource(R.string.action_back),
            onSecondary = onBack,
            primaryText = stringResource(R.string.consent_agree),
            onPrimary = viewModel::agree,
            primaryIcon = VokalIcons.ArrowRight,
            primaryEnabled = confirmed && speechRecorded,
        )
        if (!(confirmed && speechRecorded)) {
            Text(
                stringResource(R.string.consent_requirements),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
