package io.github.tankimprio.voicestudio.ui.screens.record

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.domain.audio.CheckReason
import io.github.tankimprio.voicestudio.domain.audio.CheckResult
import io.github.tankimprio.voicestudio.domain.audio.CheckStatus
import io.github.tankimprio.voicestudio.domain.audio.QualityCheck
import io.github.tankimprio.voicestudio.domain.audio.QualityReport
import io.github.tankimprio.voicestudio.domain.audio.UnavailableCheck
import io.github.tankimprio.voicestudio.domain.recording.QualityOutcome
import io.github.tankimprio.voicestudio.domain.recording.RecordingPackage
import io.github.tankimprio.voicestudio.domain.recording.RecordingProgress
import io.github.tankimprio.voicestudio.domain.script.PassageCategory
import io.github.tankimprio.voicestudio.domain.script.RecordingLanguage
import io.github.tankimprio.voicestudio.ui.components.DividedColumn
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.NoteTone
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.StatusKind
import io.github.tankimprio.voicestudio.ui.components.StatusRow
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.screens.voices.nameRes
import io.github.tankimprio.voicestudio.ui.theme.VokalTheme

// ---------------------------------------------------------------------------------------------
// Labels
// ---------------------------------------------------------------------------------------------

fun RecordingLanguage.labelRes(): Int = when (this) {
    RecordingLanguage.BANGLA -> R.string.language_bangla
    RecordingLanguage.ENGLISH -> R.string.language_english
}

fun PassageCategory.labelRes(): Int = when (this) {
    PassageCategory.EVERYDAY -> R.string.category_everyday
    PassageCategory.STORY -> R.string.category_story
    PassageCategory.PRONUNCIATION -> R.string.category_pronunciation
    PassageCategory.EMOTION -> R.string.category_emotion
    PassageCategory.CONVERSATION -> R.string.category_conversation
    PassageCategory.NUMBERS -> R.string.category_numbers
    PassageCategory.SOFT_ENERGETIC -> R.string.category_soft_energetic
}

/** "Alpha · বাংলা" */
@Composable
fun voiceTitle(pkg: RecordingPackage, language: RecordingLanguage): String =
    stringResource(R.string.voice_title, stringResource(pkg.nameRes()), stringResource(language.labelRes()))

/** m:ss, formatted with the interface locale. */
@Composable
fun minutesSeconds(millis: Long): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    return stringResource(R.string.duration_min_sec, totalSeconds / 60, totalSeconds % 60)
}

// ---------------------------------------------------------------------------------------------
// Page frame with the persistent bottom toolbar (design 08)
// ---------------------------------------------------------------------------------------------

/** Scrolling page with an optional toolbar fixed to the bottom of the screen. */
@Composable
fun RecordingPage(
    title: String,
    description: String,
    step: Int,
    toolbar: (@Composable () -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            io.github.tankimprio.voicestudio.ui.components.VokalPage(title = title, description = description) {
                SetupStepper(current = step)
                content()
            }
        }
        if (toolbar != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Surface(color = MaterialTheme.colorScheme.surface) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) { toolbar() }
            }
        }
    }
}

/** 1 Setup · 2 Consent · 3 Record · 4 Create · 5 Save. Steps 4 and 5 arrive with AI voice creation. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupStepper(current: Int) {
    val labels = listOf(
        R.string.step_setup,
        R.string.step_consent,
        R.string.step_record,
        R.string.step_create,
        R.string.step_save,
    )
    val description = stringResource(R.string.cd_step_of, current, labels.size, stringResource(labels[current - 1]))
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val number = index + 1
            val reached = number <= current
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        number.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (reached) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (number == current) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Microphone level and record controls
// ---------------------------------------------------------------------------------------------

private const val METER_FLOOR_DBFS = -60.0
private const val METER_QUIET_DBFS = -50.0
private const val METER_LOUD_DBFS = -6.0

private const val ROOM_QUIET_DBFS = -50.0
private const val ROOM_LOUD_DBFS = -35.0

/**
 * Live input meter. The level is also given in words, never by colour alone.
 * [room] = true while recording the room sound, where quiet is good and loud means someone spoke.
 */
@Composable
fun LevelMeter(levelDbfs: Double, modifier: Modifier = Modifier, room: Boolean = false) {
    val extra = VokalTheme.extraColors
    val fraction = ((levelDbfs - METER_FLOOR_DBFS) / -METER_FLOOR_DBFS).coerceIn(0.0, 1.0).toFloat()
    val (label, color) = when {
        room && levelDbfs > ROOM_LOUD_DBFS -> R.string.room_meter_loud to extra.recording
        room && levelDbfs > ROOM_QUIET_DBFS -> R.string.room_meter_some to extra.warning
        room -> R.string.room_meter_quiet to extra.success
        levelDbfs > METER_LOUD_DBFS -> R.string.meter_too_loud to extra.recording
        levelDbfs < METER_QUIET_DBFS -> R.string.meter_quiet to extra.warning
        else -> R.string.meter_good to extra.success
    }
    val labelText = stringResource(label)
    Column(
        modifier = modifier.semantics(mergeDescendants = true) { stateDescription = labelText },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .clip(RoundedCornerShape(5.dp))
                    .background(color),
            )
        }
        Text(
            stringResource(R.string.meter_label, labelText),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Round red record / stop button (48 dp minimum, labelled for screen readers). */
@Composable
fun RecordButton(recording: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(if (recording) R.string.cd_stop_recording else R.string.cd_start_recording)
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .size(56.dp)
            .semantics { contentDescription = description },
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = VokalTheme.extraColors.recording,
            contentColor = Color.White,
        ),
    ) {
        Icon(if (recording) VokalIcons.Stop else VokalIcons.Mic, contentDescription = null, modifier = Modifier.size(26.dp))
    }
}

/**
 * Bottom recording toolbar: record button, timer with a one-line status, and an optional
 * trailing action such as "Save & exit".
 */
@Composable
fun RecorderToolbar(
    state: TakeState,
    onRecord: () -> Unit,
    onStop: () -> Unit,
    recordEnabled: Boolean,
    trailing: (@Composable () -> Unit)? = null,
) {
    val recording = state is TakeState.Recording || state is TakeState.Countdown
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RecordButton(
            recording = recording,
            enabled = recordEnabled || recording,
            onClick = { if (recording) onStop() else onRecord() },
        )
        Column(Modifier.weight(1f)) {
            val time = when (state) {
                is TakeState.Recording -> minutesSeconds(state.elapsedMillis)
                is TakeState.Done -> minutesSeconds(state.take.measurements.totalMillis)
                else -> minutesSeconds(0)
            }
            Text(time, style = MaterialTheme.typography.titleLarge)
            Text(
                when (state) {
                    is TakeState.Countdown -> stringResource(R.string.record_starting_in, state.secondsLeft)
                    is TakeState.Recording -> stringResource(R.string.record_recording)
                    is TakeState.Done -> stringResource(R.string.record_finished)
                    else -> stringResource(R.string.record_tap_to_start)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!recording) trailing?.invoke()
    }
}

/** Countdown or live level, shown in the page while a take is in progress. */
@Composable
fun LiveRecordingCard(state: TakeState) {
    when (state) {
        is TakeState.Countdown -> VokalCard {
            Text(
                stringResource(R.string.record_get_ready, state.secondsLeft),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        is TakeState.Recording -> VokalCard {
            Text(stringResource(R.string.record_recording), style = MaterialTheme.typography.titleMedium)
            LevelMeter(state.levelDbfs)
            Text(
                stringResource(R.string.record_no_rush),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        else -> Unit
    }
}

@Composable
fun TakeProblemNote(problem: TakeProblem) {
    val text = when (problem) {
        TakeProblem.NO_PERMISSION -> R.string.problem_no_permission
        TakeProblem.MICROPHONE_UNAVAILABLE -> R.string.problem_microphone_busy
        TakeProblem.STORAGE_FULL -> R.string.problem_storage_full
        TakeProblem.FAILED -> R.string.problem_failed
        TakeProblem.INTERRUPTED -> R.string.problem_interrupted
    }
    InfoNote(stringResource(text), tone = NoteTone.Warning)
}

// ---------------------------------------------------------------------------------------------
// Quality result (designs 09 and the retake variant)
// ---------------------------------------------------------------------------------------------

@Composable
fun QualityResultCard(report: QualityReport, showCompleteness: Boolean = true) {
    VokalCard(title = stringResource(R.string.quality_title)) {
        OutcomeBanner(report.outcome)
        val checks = report.checks.filter { showCompleteness || it.check != QualityCheck.COMPLETENESS }
        DividedColumn(checks) { CheckRow(it) }
        DividedColumn(report.unavailable) { check ->
            StatusRow(
                label = stringResource(
                    when (check) {
                        UnavailableCheck.SPEAKER_CONSISTENCY -> R.string.check_speaker
                        UnavailableCheck.READING_ACCURACY -> R.string.check_reading
                    },
                ),
                value = stringResource(R.string.check_not_available),
                kind = StatusKind.Neutral,
            )
        }
        report.checks.firstOrNull { it.status != CheckStatus.PASS }?.let { worst ->
            InfoNote(stringResource(adviceRes(worst.reason)), tone = NoteTone.Warning)
        }
        InfoNote(stringResource(R.string.quality_honesty_note))
    }
}

@Composable
private fun OutcomeBanner(outcome: QualityOutcome) {
    val extra = VokalTheme.extraColors
    val (title, body, color) = when (outcome) {
        QualityOutcome.ACCEPTED -> Triple(R.string.outcome_accepted, R.string.outcome_accepted_body, extra.success)
        QualityOutcome.REVIEW_REQUIRED -> Triple(R.string.outcome_review, R.string.outcome_review_body, extra.warning)
        QualityOutcome.RETAKE_REQUIRED -> Triple(R.string.outcome_retake, R.string.outcome_retake_body, extra.recording)
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(2.dp, color),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (outcome == QualityOutcome.ACCEPTED) VokalIcons.Check else VokalIcons.Warning,
                contentDescription = null,
                tint = color,
            )
            Column {
                Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CheckRow(result: CheckResult) {
    val label = when (result.check) {
        QualityCheck.SPEECH_PRESENT -> R.string.check_speech
        QualityCheck.VOLUME -> R.string.check_volume
        QualityCheck.BACKGROUND_NOISE -> R.string.check_noise
        QualityCheck.CLIPPING -> R.string.check_clipping
        QualityCheck.COMPLETENESS -> R.string.check_completeness
        QualityCheck.LONG_PAUSES -> R.string.check_pauses
    }
    val value = when (result.reason) {
        CheckReason.NONE -> when (result.check) {
            QualityCheck.SPEECH_PRESENT -> R.string.value_detected
            QualityCheck.VOLUME -> R.string.value_good
            QualityCheck.BACKGROUND_NOISE -> R.string.value_low
            QualityCheck.CLIPPING -> R.string.value_not_detected
            QualityCheck.COMPLETENESS -> R.string.value_complete
            QualityCheck.LONG_PAUSES -> R.string.value_none
        }
        CheckReason.NO_SPEECH -> R.string.value_no_speech
        CheckReason.TOO_QUIET -> R.string.value_too_quiet
        CheckReason.A_LITTLE_QUIET -> R.string.value_a_little_quiet
        CheckReason.TOO_LOUD -> R.string.value_too_loud
        CheckReason.NOISE_HIGH -> R.string.value_high
        CheckReason.NOISE_NOTICEABLE -> R.string.value_noticeable
        CheckReason.CLIPPING_SEVERE -> R.string.value_distorted
        CheckReason.CLIPPING_SLIGHT -> R.string.value_slight
        CheckReason.TOO_SHORT -> R.string.value_too_short
        CheckReason.MAYBE_INCOMPLETE -> R.string.value_maybe_incomplete
        CheckReason.MUCH_LONGER_THAN_EXPECTED -> R.string.value_longer
        CheckReason.LONG_PAUSE -> R.string.value_long_pause
    }
    StatusRow(
        label = stringResource(label),
        value = stringResource(value),
        kind = when (result.status) {
            CheckStatus.PASS -> StatusKind.Ok
            CheckStatus.WARN -> StatusKind.Warning
            CheckStatus.FAIL -> StatusKind.Error
        },
    )
}

private fun adviceRes(reason: CheckReason): Int = when (reason) {
    CheckReason.NO_SPEECH -> R.string.advice_no_speech
    CheckReason.TOO_QUIET, CheckReason.A_LITTLE_QUIET -> R.string.advice_move_closer
    CheckReason.TOO_LOUD -> R.string.advice_too_loud
    CheckReason.NOISE_HIGH, CheckReason.NOISE_NOTICEABLE -> R.string.advice_noise
    CheckReason.CLIPPING_SEVERE, CheckReason.CLIPPING_SLIGHT -> R.string.advice_distorted
    CheckReason.TOO_SHORT, CheckReason.MAYBE_INCOMPLETE -> R.string.advice_incomplete
    CheckReason.MUCH_LONGER_THAN_EXPECTED -> R.string.advice_longer
    CheckReason.LONG_PAUSE -> R.string.advice_long_pause
    CheckReason.NONE -> R.string.outcome_accepted_body
}

/** Listen / stop button for a finished take. */
@Composable
fun ListenButton(playing: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    SecondaryButton(
        text = stringResource(if (playing) R.string.action_stop_listening else R.string.action_listen),
        icon = if (playing) VokalIcons.Stop else VokalIcons.Play,
        onClick = onClick,
        modifier = modifier,
    )
}

// ---------------------------------------------------------------------------------------------
// Progress
// ---------------------------------------------------------------------------------------------

/** "Alpha · 20 min" with a bar measured from accepted speech only (design 08/10). */
@Composable
fun PackageProgressCard(progress: RecordingProgress, sessionNumber: Int, language: RecordingLanguage) {
    VokalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                voiceTitle(progress.recordingPackage, language),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            io.github.tankimprio.voicestudio.ui.components.Badge(
                stringResource(R.string.percent_value, progress.percent),
            )
        }
        val accepted = minutesSeconds(progress.acceptedMillis)
        val progressText = stringResource(R.string.progress_accepted_of, accepted, progress.recordingPackage.targetMinutes)
        LinearProgressIndicator(
            progress = { progress.percent / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .semantics { contentDescription = progressText },
        )
        Row {
            Text(
                progressText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(R.string.session_number, sessionNumber),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Microphone permission (requested in context, spec section 56)
// ---------------------------------------------------------------------------------------------

class MicrophonePermission(
    val granted: Boolean,
    val wasDenied: Boolean,
    val request: () -> Unit,
)

@Composable
fun rememberMicrophonePermission(isGranted: () -> Boolean): MicrophonePermission {
    var granted by remember { mutableStateOf(isGranted()) }
    var denied by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { result ->
        granted = result
        denied = !result
    }
    // The user may grant the permission in system settings and come back.
    OnResume { granted = isGranted() }
    return MicrophonePermission(granted, denied) {
        launcher.launch(android.Manifest.permission.RECORD_AUDIO)
    }
}

/** Explains why the microphone is needed, with a way to the system settings after a refusal. */
@Composable
fun MicrophonePermissionCard(permission: MicrophonePermission) {
    val context = LocalContext.current
    VokalCard(title = stringResource(R.string.permission_title)) {
        Text(stringResource(R.string.permission_body), style = MaterialTheme.typography.bodyMedium)
        PrimaryButton(
            text = stringResource(R.string.permission_allow),
            icon = VokalIcons.Mic,
            onClick = permission.request,
            modifier = Modifier.fillMaxWidth(),
        )
        if (permission.wasDenied) {
            InfoNote(stringResource(R.string.permission_denied), tone = NoteTone.Warning)
            SecondaryButton(
                text = stringResource(R.string.permission_open_settings),
                onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.fromParts("package", context.packageName, null))
                    context.startActivity(intent)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Lifecycle helpers
// ---------------------------------------------------------------------------------------------

/** Runs [action] whenever the screen comes back to the foreground. */
@Composable
fun OnResume(action: () -> Unit) = OnLifecycleEvent(Lifecycle.Event.ON_RESUME, action)

/** Runs [action] when the app goes to the background, e.g. to stop recording safely. */
@Composable
fun OnHidden(action: () -> Unit) = OnLifecycleEvent(Lifecycle.Event.ON_STOP, action)

@Composable
private fun OnLifecycleEvent(event: Lifecycle.Event, action: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val current by rememberUpdatedState(action)
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, e -> if (e == event) current() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

/** Large passage text with an adjustable size (A− / A+), as in the design. */
@Composable
fun PassageText(text: String, scale: Float, modifier: Modifier = Modifier) {
    val base = MaterialTheme.typography.bodyLarge
    Text(
        text,
        style = base.copy(fontSize = base.fontSize * scale, lineHeight = base.lineHeight * scale),
        modifier = modifier,
    )
}

@Composable
fun TextSizeButtons(scale: Float, onChange: (Float) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryButton(
            text = stringResource(R.string.text_smaller),
            onClick = { onChange((scale - TEXT_STEP).coerceAtLeast(TEXT_MIN)) },
            enabled = scale > TEXT_MIN,
            modifier = Modifier
                .width(64.dp)
                .heightIn(min = 48.dp),
        )
        SecondaryButton(
            text = stringResource(R.string.text_larger),
            onClick = { onChange((scale + TEXT_STEP).coerceAtMost(TEXT_MAX)) },
            enabled = scale < TEXT_MAX,
            modifier = Modifier
                .width(64.dp)
                .heightIn(min = 48.dp),
        )
    }
}

const val TEXT_MIN = 1.0f
const val TEXT_MAX = 1.6f
private const val TEXT_STEP = 0.15f
