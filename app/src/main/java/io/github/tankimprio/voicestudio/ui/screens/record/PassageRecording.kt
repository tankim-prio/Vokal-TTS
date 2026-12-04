package io.github.tankimprio.voicestudio.ui.screens.record

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.data.SaveResult
import io.github.tankimprio.voicestudio.domain.recording.QualityOutcome
import io.github.tankimprio.voicestudio.domain.script.Passage
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.NoteTone
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import java.io.File

/** The passage to read, with its category, instruction and text-size control (design 07/08). */
@Composable
fun PassageCard(
    passage: Passage,
    eyebrow: String,
    scale: Float,
    onScaleChange: (Float) -> Unit,
) {
    VokalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                eyebrow.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextSizeButtons(scale, onScaleChange)
        }
        Text(
            stringResource(R.string.passage_read_below),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        PassageText(passage.text, scale)
        Text(
            passage.instruction,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Result of a finished take with Listen, Retake and Save actions (design 09). */
@Composable
fun TakeReview(
    done: TakeState.Done,
    playingFile: File?,
    saving: Boolean,
    onListen: () -> Unit,
    onRetake: () -> Unit,
    onSave: (acceptedAfterReview: Boolean) -> Unit,
    saveLabel: String,
) {
    QualityResultCard(done.report)
    VokalCard(title = stringResource(R.string.your_recording_title)) {
        ListenButton(playing = playingFile == done.take.file, onClick = onListen, modifier = Modifier.fillMaxWidth())
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        SecondaryButton(
            text = stringResource(R.string.action_retake),
            icon = VokalIcons.Retake,
            onClick = onRetake,
            modifier = Modifier.weight(1f),
        )
        when (done.report.outcome) {
            QualityOutcome.ACCEPTED -> PrimaryButton(
                text = saveLabel,
                icon = VokalIcons.ArrowRight,
                onClick = { onSave(false) },
                enabled = !saving,
                modifier = Modifier.weight(1f),
            )
            QualityOutcome.REVIEW_REQUIRED -> PrimaryButton(
                text = stringResource(R.string.action_keep_anyway),
                icon = VokalIcons.ArrowRight,
                onClick = { onSave(true) },
                enabled = !saving,
                modifier = Modifier.weight(1f),
            )
            QualityOutcome.RETAKE_REQUIRED -> PrimaryButton(
                text = saveLabel,
                onClick = {},
                enabled = false,
                modifier = Modifier.weight(1f),
            )
        }
    }
    if (done.report.outcome == QualityOutcome.REVIEW_REQUIRED) {
        Text(
            stringResource(R.string.review_keep_explanation),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** What happened to the last save, shown once under the passage. */
enum class SaveNotice { SAVED, DUPLICATE, FILE_MISSING, FAILED }

fun SaveResult.toNotice(): SaveNotice = when (this) {
    SaveResult.SAVED -> SaveNotice.SAVED
    SaveResult.DUPLICATE -> SaveNotice.DUPLICATE
    SaveResult.FILE_MISSING -> SaveNotice.FILE_MISSING
}

@Composable
fun SaveNoticeNote(notice: SaveNotice?) {
    when (notice) {
        SaveNotice.SAVED -> InfoNote(stringResource(R.string.saved_note))
        SaveNotice.DUPLICATE -> InfoNote(stringResource(R.string.duplicate_note), tone = NoteTone.Warning)
        SaveNotice.FILE_MISSING -> InfoNote(stringResource(R.string.file_missing_note), tone = NoteTone.Warning)
        SaveNotice.FAILED -> InfoNote(stringResource(R.string.problem_storage_full), tone = NoteTone.Warning)
        null -> Unit
    }
}
