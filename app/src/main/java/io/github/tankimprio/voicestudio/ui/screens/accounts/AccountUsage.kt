package io.github.tankimprio.voicestudio.ui.screens.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.domain.accounts.ColabLimit
import io.github.tankimprio.voicestudio.domain.tts.KaggleQuota
import io.github.tankimprio.voicestudio.ui.appContainer
import io.github.tankimprio.voicestudio.ui.components.LinkButton
import io.github.tankimprio.voicestudio.ui.theme.VokalTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Kaggle row: this week's GPU time ("GPU: 18 h left this week"), from Kaggle itself. Tap for used,
 * left and when it comes back. Shows "unknown" rather than a guess when Kaggle does not answer.
 */
@Composable
fun KaggleGpuLine() {
    val store = appContainer().kaggleQuota
    val quota by store.quota.collectAsStateWithLifecycle()
    val checked by store.checked.collectAsStateWithLifecycle()
    var details by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { store.refresh() }
    val current = quota
    val text = when {
        current != null -> stringResource(R.string.gpu_left_week, current.hoursLeft.toInt())
        checked -> stringResource(R.string.gpu_unknown)
        else -> stringResource(R.string.gpu_checking)
    }
    if (current != null) {
        // A button (48 dp), so the details are easy to open.
        LinkButton(text, { details = true })
        if (current.tooLowForSetup) {
            Text(stringResource(R.string.gpu_low), style = MaterialTheme.typography.bodySmall, color = VokalTheme.extraColors.warning)
        }
    } else {
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (details && current != null) QuotaDialog(current, onRefresh = { store.refresh(force = true) }) { details = false }
}

@Composable
private fun QuotaDialog(quota: KaggleQuota, onRefresh: () -> Unit, onDismiss: () -> Unit) {
    val resets = remember(quota) {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withZone(ZoneId.systemDefault())
            .format(quota.resetsAt(Instant.now()))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.gpu_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.gpu_used, quota.hoursUsed.toInt(), quota.hoursAllowed.toInt()), style = MaterialTheme.typography.bodyLarge)
                LinearProgressIndicator(progress = { quota.usedFraction }, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.gpu_left, quota.hoursLeft.toInt()), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.gpu_resets, resets), style = MaterialTheme.typography.bodyMedium)
                if (quota.tooLowForSetup) {
                    Text(stringResource(R.string.gpu_low), style = MaterialTheme.typography.bodySmall, color = VokalTheme.extraColors.warning)
                }
                Text(stringResource(R.string.gpu_source), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_done)) } },
        dismissButton = { TextButton(onClick = onRefresh) { Text(stringResource(R.string.gpu_refresh)) } },
    )
}

/**
 * Colab row: Colab shares no usage numbers, so the owner marks "GPU limit reached" with one tap when
 * Colab says so; the mark shows for a day (ColabLimit) or until "Available again".
 */
@Composable
fun ColabGpuLine() {
    val colab = appContainer().colabAccount
    val markedAt by colab.gpuLimitAt.collectAsStateWithLifecycle()
    val now = System.currentTimeMillis()
    if (ColabLimit.isActive(markedAt, now)) {
        val time = remember(markedAt) {
            DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault())
                .format(Instant.ofEpochMilli(markedAt ?: now))
        }
        Pill(stringResource(R.string.colab_limit_reached, time), good = false, inProgress = true)
        Text(stringResource(R.string.colab_limit_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LinkButton(stringResource(R.string.colab_limit_clear), colab::clearGpuLimit)
    } else {
        LinkButton(stringResource(R.string.colab_limit_mark), { colab.markGpuLimit() })
    }
}

/** True while the owner's "Colab GPU limit reached" mark applies (for warnings on the Colab ways). */
@Composable
fun colabLimitActive(): Boolean {
    val markedAt by appContainer().colabAccount.gpuLimitAt.collectAsStateWithLifecycle()
    return ColabLimit.isActive(markedAt, System.currentTimeMillis())
}
