package io.github.tankimprio.voicestudio.ui.screens.accounts

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ai.BanglaSetupRun
import io.github.tankimprio.voicestudio.domain.accounts.SetupFailure
import io.github.tankimprio.voicestudio.domain.accounts.SetupFailure.Reason
import io.github.tankimprio.voicestudio.domain.accounts.SetupFailure.Step
import io.github.tankimprio.voicestudio.ui.components.LinkButton
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.screens.generate.messageRes

/**
 * A stopped setup, in the app's error colour: where it stopped, the likely reason, what to do, and
 * (on request) the last lines of the real error. [compact] shows only the first two, for Home.
 */
@Composable
fun SetupProblemCard(failed: BanglaSetupRun.Failed, compact: Boolean = false) {
    val error = MaterialTheme.colorScheme.error
    val step = SetupFailure.step(failed.stage)
    val reason = if (failed.detail.isBlank()) null else SetupFailure.reason(failed.detail)
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.5.dp, error),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(error),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(VokalIcons.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onError, modifier = Modifier.size(18.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.fail_title), style = MaterialTheme.typography.titleMedium, color = error, fontWeight = FontWeight.Bold)
                    if (step != Step.UNKNOWN) {
                        Text(
                            stringResource(R.string.fail_where, stringResource(step.label())),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            if (compact) return@Column

            Labelled(
                stringResource(R.string.fail_reason_label),
                reason?.let { stringResource(it.text()) } ?: stringResource(failed.problem.messageRes()),
            )
            Labelled(stringResource(R.string.fail_todo_label), stringResource((reason ?: Reason.OTHER).todo()))
            if (failed.detail.isNotBlank()) Details(SetupFailure.lastLines(failed.detail))
        }
    }
}

@Composable
private fun Labelled(label: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/** The real error's last lines, hidden until asked for, with a copy button. */
@Composable
private fun Details(lines: String) {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    LinkButton(stringResource(if (open) R.string.fail_details_hide else R.string.fail_details_show), { open = !open })
    if (!open) return
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            lines,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall,
            softWrap = false,
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(12.dp),
        )
    }
    LinkButton(stringResource(R.string.fail_copy), { copyPlain(context, lines) })
}

private fun copyPlain(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("details", text))
}

private fun Step.label(): Int = when (this) {
    Step.START -> R.string.fail_step_start
    Step.CHECK -> R.string.fail_step_check
    Step.PREPARE -> R.string.fail_step_prepare
    Step.COPY -> R.string.fail_step_copy
    Step.LISTENER -> R.string.fail_step_listener
    Step.SAMPLES -> R.string.fail_step_samples
    Step.TEST -> R.string.fail_step_test
    Step.UPLOAD -> R.string.fail_step_upload
    Step.UNKNOWN -> R.string.fail_step_start
}

private fun Reason.text(): Int = when (this) {
    Reason.NOT_AGREED -> R.string.fail_reason_agree
    Reason.WRONG_TOKEN -> R.string.fail_reason_token
    Reason.NO_GPU -> R.string.fail_reason_gpu
    Reason.GPU_MEMORY -> R.string.fail_reason_memory
    Reason.NEEDS_UPDATE -> R.string.fail_reason_update
    Reason.INSTALL -> R.string.fail_reason_install
    Reason.NETWORK -> R.string.fail_reason_network
    Reason.OTHER -> R.string.fail_reason_other
}

private fun Reason.todo(): Int = when (this) {
    Reason.NOT_AGREED -> R.string.fail_todo_agree
    Reason.WRONG_TOKEN -> R.string.fail_todo_token
    Reason.NO_GPU -> R.string.fail_todo_gpu
    Reason.GPU_MEMORY, Reason.NETWORK -> R.string.fail_todo_retry
    Reason.INSTALL -> R.string.fail_todo_install
    Reason.NEEDS_UPDATE, Reason.OTHER -> R.string.fail_todo_other
}
