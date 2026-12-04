package io.github.tankimprio.voicestudio.ui.screens.manage

import android.text.format.Formatter
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ui.components.ConfirmDialog
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.StatusKind
import io.github.tankimprio.voicestudio.ui.components.StatusRow
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.vokalViewModel

/** Real space usage measured on this phone. Only temporary files can be cleared here. */
@Composable
fun StorageScreen() {
    val viewModel = vokalViewModel { DeviceViewModel(it.deviceInfo) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmClean by rememberSaveable { mutableStateOf(false) }
    fun size(bytes: Long) = Formatter.formatShortFileSize(context, bytes)

    VokalPage(
        title = stringResource(R.string.screen_storage_title),
        description = stringResource(R.string.storage_description),
    ) {
        val usage = state.usage
        VokalCard(title = stringResource(R.string.storage_overview)) {
            if (usage == null) {
                Text(stringResource(R.string.storage_measuring), style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(size(usage.total), style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.storage_used_by_app),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StatusRow(stringResource(R.string.storage_recordings), size(usage.recordings), StatusKind.Neutral)
                StatusRow(stringResource(R.string.storage_models), size(usage.models), StatusKind.Neutral)
                StatusRow(stringResource(R.string.storage_generated), size(usage.generatedAudio), StatusKind.Neutral)
                StatusRow(stringResource(R.string.storage_projects), size(usage.projectsAndSettings), StatusKind.Neutral)
                StatusRow(stringResource(R.string.storage_temporary), size(usage.temporaryFiles), StatusKind.Neutral)
                state.device?.let {
                    StatusRow(stringResource(R.string.diag_free_storage), size(it.freeStorageBytes), StatusKind.Neutral)
                }
            }
        }

        InfoNote(stringResource(R.string.storage_protect_note))
        SecondaryButton(
            text = stringResource(R.string.storage_clear_temp),
            icon = VokalIcons.Trash,
            onClick = { confirmClean = true },
            enabled = !state.cleaning && (usage?.temporaryFiles ?: 0L) > 0L,
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.cleaned) {
            Text(
                stringResource(R.string.storage_cleaned),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (confirmClean) {
        ConfirmDialog(
            title = stringResource(R.string.storage_clear_title),
            message = stringResource(R.string.storage_clear_message),
            confirmText = stringResource(R.string.storage_clear_confirm),
            onConfirm = {
                confirmClean = false
                viewModel.clearTemporaryFiles()
            },
            onDismiss = { confirmClean = false },
        )
    }
}
