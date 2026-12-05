package io.github.tankimprio.voicestudio.ui.screens.manage

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.data.EngineCatalog
import io.github.tankimprio.voicestudio.data.FactStatus
import io.github.tankimprio.voicestudio.ui.components.DividedColumn
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.LinkRow
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.StatusKind
import io.github.tankimprio.voicestudio.ui.components.StatusRow
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.vokalViewModel

/** Lists engine candidates with their true status and this phone's real capacity. */
@Composable
fun ModelManagerScreen(onOpen: (String) -> Unit) {
    val viewModel = vokalViewModel { DeviceViewModel(it.deviceInfo) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    VokalPage(
        title = stringResource(R.string.screen_models_title),
        description = stringResource(R.string.models_description),
    ) {
        VoiceFilesCard()

        VokalCard(title = stringResource(R.string.models_candidates_title)) {
            DividedColumn(EngineCatalog.candidates) { engine ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.models_engine_title, stringResource(engine.language), engine.name),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            stringResource(if (engine.installed) R.string.models_installed else R.string.models_not_installed),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    SecondaryButton(
                        text = stringResource(R.string.action_details),
                        onClick = { onOpen(Routes.modelDetails(engine.id)) },
                    )
                }
            }
            InfoNote(stringResource(R.string.models_note))
        }

        VokalCard(title = stringResource(R.string.models_this_phone)) {
            val device = state.device
            if (device != null) {
                StatusRow(
                    stringResource(R.string.diag_ram),
                    Formatter.formatShortFileSize(context, device.totalRamBytes),
                    StatusKind.Neutral,
                )
                StatusRow(
                    stringResource(R.string.diag_free_storage),
                    Formatter.formatShortFileSize(context, device.freeStorageBytes),
                    StatusKind.Neutral,
                )
                StatusRow(stringResource(R.string.diag_android), device.androidRelease, StatusKind.Neutral)
            }
        }

        LinkRow(
            icon = VokalIcons.Chip,
            title = stringResource(R.string.screen_diagnostics_title),
            subtitle = stringResource(R.string.menu_diagnostics_subtitle),
            onClick = { onOpen(Routes.DIAGNOSTICS) },
        )
    }
}

@Composable
fun ModelDetailsScreen(engineId: String?, onBack: () -> Unit) {
    val engine = EngineCatalog.find(engineId)
    VokalPage(
        title = stringResource(R.string.models_details_title),
        description = stringResource(R.string.models_details_description),
    ) {
        if (engine == null) {
            InfoNote(stringResource(R.string.models_not_found))
            SecondaryButton(stringResource(R.string.models_back), onBack)
            return@VokalPage
        }
        VokalCard(title = stringResource(R.string.models_engine_title, stringResource(engine.language), engine.name)) {
            Text(
                stringResource(engine.purpose),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DividedColumn(engine.facts) { fact ->
                val value = fact.value?.let { stringResource(it) }
                val statusText = stringResource(fact.status.labelRes())
                StatusRow(
                    label = stringResource(fact.label),
                    value = if (value != null) "$value · $statusText" else statusText,
                    kind = if (fact.status == FactStatus.VERIFIED) StatusKind.Ok else StatusKind.Warning,
                )
            }
            InfoNote(stringResource(R.string.models_install_note))
            PrimaryButton(
                text = stringResource(R.string.models_install),
                icon = VokalIcons.Download,
                onClick = {},
                enabled = false,
                modifier = Modifier.fillMaxWidth(),
            )
            SecondaryButton(stringResource(R.string.models_back), onBack, modifier = Modifier.fillMaxWidth())
        }
    }
}

private fun FactStatus.labelRes(): Int = when (this) {
    FactStatus.VERIFIED -> R.string.fact_status_verified
    FactStatus.NOT_VERIFIED -> R.string.fact_status_not_verified
    FactStatus.NOT_TESTED -> R.string.fact_status_not_tested
    FactStatus.NOT_AVAILABLE -> R.string.fact_status_not_available
}
