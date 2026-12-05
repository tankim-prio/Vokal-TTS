package io.github.tankimprio.voicestudio.ui.screens.manage

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.data.EngineCatalog
import io.github.tankimprio.voicestudio.domain.text.InputRules
import io.github.tankimprio.voicestudio.ui.appVersionName
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.OptionCard
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.StatusKind
import io.github.tankimprio.voicestudio.ui.components.StatusRow
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.vokalViewModel

private enum class IssueType(val labelRes: Int) {
    TECHNICAL(R.string.report_type_technical),
    CONTENT(R.string.report_type_content),
    SUGGESTION(R.string.report_type_suggestion),
    OTHER(R.string.report_type_other),
}

/**
 * Problem report. The app has no server, so the report is handed to an app the user picks
 * (for example email) through Android's share sheet. Nothing is sent automatically and
 * no voice data is ever attached.
 */
@Composable
fun ReportProblemScreen() {
    val context = LocalContext.current
    var type by rememberSaveable { mutableStateOf(IssueType.TECHNICAL) }
    var description by rememberSaveable { mutableStateOf("") }
    var includeDevice by rememberSaveable { mutableStateOf(true) }
    var noShareApp by rememberSaveable { mutableStateOf(false) }
    val subject = stringResource(R.string.report_subject, stringResource(R.string.app_name), stringResource(type.labelRes))
    val chooserTitle = stringResource(R.string.report_share_title)

    VokalPage(
        title = stringResource(R.string.screen_report_title),
        description = stringResource(R.string.report_description),
    ) {
        VokalCard(title = stringResource(R.string.report_form_title)) {
            Text(stringResource(R.string.report_type_label), style = MaterialTheme.typography.labelLarge)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IssueType.entries.forEach { option ->
                    OptionCard(
                        title = stringResource(option.labelRes),
                        subtitle = null,
                        selected = type == option,
                        onSelect = { type = option },
                    )
                }
            }
            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= InputRules.REPORT_MAX_CHARS) description = it },
                label = { Text(stringResource(R.string.report_description_label)) },
                placeholder = { Text(stringResource(R.string.report_description_placeholder)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(value = includeDevice, role = Role.Checkbox, onValueChange = { includeDevice = it }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = includeDevice, onCheckedChange = null)
                Text(stringResource(R.string.report_include_device), style = MaterialTheme.typography.bodyMedium)
            }
            InfoNote(stringResource(R.string.report_how_it_works))
            PrimaryButton(
                text = stringResource(R.string.report_share),
                icon = VokalIcons.Share,
                enabled = description.isNotBlank(),
                onClick = {
                    val body = buildString {
                        append(description.trim())
                        if (includeDevice) {
                            append("\n\n---\n")
                            append(context.deviceSummary())
                        }
                    }
                    noShareApp = !context.shareText(subject, body, chooserTitle)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (noShareApp) {
                InfoNote(stringResource(R.string.report_no_app))
            }
        }
    }
}

/** Non-personal technical facts only: app version, phone model, Android version. */
private fun Context.deviceSummary(): String =
    "App ${appVersionName()} · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

private fun Context.shareText(subject: String, body: String, chooserTitle: String): Boolean {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    return try {
        startActivity(Intent.createChooser(send, chooserTitle))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

/** Truthful implementation and device status. No invented scores. */
@Composable
fun DiagnosticsScreen() {
    val viewModel = vokalViewModel { DeviceViewModel(it.deviceInfo) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val version = remember(context) { context.appVersionName() }
    val available = stringResource(R.string.diag_available)
    val notYet = stringResource(R.string.diag_not_yet)
    val notInstalled = stringResource(R.string.diag_not_installed)

    VokalPage(
        title = stringResource(R.string.screen_diagnostics_title),
        description = stringResource(R.string.diag_description),
    ) {
        VokalCard(title = stringResource(R.string.diag_device_title)) {
            StatusRow(stringResource(R.string.diag_app_version), version, StatusKind.Neutral)
            state.device?.let { device ->
                StatusRow(stringResource(R.string.diag_phone), "${device.manufacturer} ${device.model}", StatusKind.Neutral)
                StatusRow(stringResource(R.string.diag_android), "${device.androidRelease} (API ${device.sdkInt})", StatusKind.Neutral)
                StatusRow(stringResource(R.string.diag_ram), Formatter.formatShortFileSize(context, device.totalRamBytes), StatusKind.Neutral)
                StatusRow(stringResource(R.string.diag_free_storage), Formatter.formatShortFileSize(context, device.freeStorageBytes), StatusKind.Neutral)
                StatusRow(stringResource(R.string.diag_abi), device.supportedAbis.firstOrNull().orEmpty(), StatusKind.Neutral)
            }
        }

        VokalCard(title = stringResource(R.string.diag_features_title)) {
            StatusRow(stringResource(R.string.diag_interface), available, StatusKind.Ok)
            StatusRow(stringResource(R.string.diag_database), available, StatusKind.Ok)
            StatusRow(stringResource(R.string.diag_microphone), available, StatusKind.Ok)
            StatusRow(stringResource(R.string.diag_speech_engine), available, StatusKind.Ok)
            EngineCatalog.candidates.forEach { engine ->
                StatusRow(
                    stringResource(R.string.models_engine_title, stringResource(engine.language), engine.name),
                    if (engine.installed) available else notInstalled,
                    if (engine.installed) StatusKind.Ok else StatusKind.Warning,
                )
            }
            StatusRow(stringResource(R.string.diag_finetuning), notYet, StatusKind.Warning)
            StatusRow(stringResource(R.string.diag_export_wav), available, StatusKind.Ok)
            StatusRow(stringResource(R.string.diag_export_mp3), notYet, StatusKind.Warning)
            StatusRow(stringResource(R.string.diag_internet), stringResource(R.string.diag_not_used), StatusKind.Ok)
        }
        InfoNote(stringResource(R.string.diag_honesty_note))
    }
}
