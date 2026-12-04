package io.github.tankimprio.voicestudio.ui.screens.manage

import android.app.ActivityManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ui.components.ConfirmDialog
import io.github.tankimprio.voicestudio.ui.components.DangerButton
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.theme.VokalTheme

/** Explains what the app does with data and lets the user erase everything. */
@Composable
fun PrivacyScreen() {
    val context = LocalContext.current
    var confirmErase by rememberSaveable { mutableStateOf(false) }

    VokalPage(
        title = stringResource(R.string.screen_privacy_title),
        description = stringResource(R.string.privacy_description),
    ) {
        VokalCard(title = stringResource(R.string.privacy_default_title)) {
            listOf(
                R.string.privacy_point_local,
                R.string.privacy_point_account,
                R.string.privacy_point_internet,
                R.string.privacy_point_microphone,
                R.string.privacy_point_backup,
            ).forEach { CheckLine(stringResource(it)) }
        }

        VokalCard(title = stringResource(R.string.privacy_consent_title)) {
            Text(stringResource(R.string.privacy_consent_body), style = MaterialTheme.typography.bodyMedium)
            InfoNote(stringResource(R.string.privacy_cloud_note))
        }

        VokalCard(title = stringResource(R.string.privacy_delete_title)) {
            Text(stringResource(R.string.privacy_delete_body), style = MaterialTheme.typography.bodyMedium)
            DangerButton(
                text = stringResource(R.string.privacy_delete_action),
                icon = VokalIcons.Trash,
                onClick = { confirmErase = true },
            )
        }
    }

    if (confirmErase) {
        ConfirmDialog(
            title = stringResource(R.string.privacy_delete_confirm_title),
            message = stringResource(R.string.privacy_delete_confirm_message),
            confirmText = stringResource(R.string.privacy_delete_confirm),
            onConfirm = {
                confirmErase = false
                // Erases every file, database and setting of this app, then closes it.
                context.getSystemService(ActivityManager::class.java).clearApplicationUserData()
            },
            onDismiss = { confirmErase = false },
        )
    }
}

@Composable
private fun CheckLine(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Icon(
            VokalIcons.Check,
            contentDescription = null,
            tint = VokalTheme.extraColors.success,
            modifier = Modifier.size(20.dp),
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
