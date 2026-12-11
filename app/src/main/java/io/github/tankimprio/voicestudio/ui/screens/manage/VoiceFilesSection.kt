package io.github.tankimprio.voicestudio.ui.screens.manage

import android.content.ContentResolver
import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ai.ImportProblem
import io.github.tankimprio.voicestudio.ai.ImportResult
import io.github.tankimprio.voicestudio.ai.VoiceItem
import io.github.tankimprio.voicestudio.ai.VoicePackStore
import io.github.tankimprio.voicestudio.domain.tts.VoiceNaming
import io.github.tankimprio.voicestudio.ui.screens.generate.labelRes
import io.github.tankimprio.voicestudio.data.db.VoicePackEntity
import io.github.tankimprio.voicestudio.ui.components.ConfirmDialog
import io.github.tankimprio.voicestudio.ui.components.DividedColumn
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.NoteTone
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ImportStatus {
    data object Idle : ImportStatus
    data object Working : ImportStatus
    data class Imported(val name: String) : ImportStatus
    data class Failed(val problem: ImportProblem) : ImportStatus
}

class VoiceFilesViewModel(private val store: VoicePackStore) : ViewModel() {
    val voices: StateFlow<List<VoiceItem>?> =
        store.observeItems().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _status = MutableStateFlow<ImportStatus>(ImportStatus.Idle)
    val status: StateFlow<ImportStatus> = _status.asStateFlow()

    fun import(resolver: ContentResolver, uri: Uri) {
        if (_status.value == ImportStatus.Working) return
        _status.value = ImportStatus.Working
        viewModelScope.launch {
            val result = store.import(resolver, uri)
            _status.value = when (result) {
                is ImportResult.Imported -> ImportStatus.Imported(VoiceNaming.describe(result.pack.name).displayName)
                is ImportResult.Problem -> ImportStatus.Failed(result.problem)
            }
            // The message is shown for a while, then the card returns to normal.
            delay(MESSAGE_MILLIS)
            if (_status.value !is ImportStatus.Working) _status.value = ImportStatus.Idle
        }
    }

    fun delete(pack: VoicePackEntity) {
        viewModelScope.launch { store.delete(pack) }
    }

    fun rename(pack: VoicePackEntity, name: String) {
        viewModelScope.launch { store.rename(pack.id, name) }
    }

    private companion object {
        const val MESSAGE_MILLIS = 6_000L
    }
}

/** "Your voices": import any compatible voice file and remove it again. Everything stays offline. */
@Composable
fun VoiceFilesCard() {
    val viewModel = vokalViewModel { VoiceFilesViewModel(it.voicePacks) }
    val voices by viewModel.voices.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var toDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    var toRename by rememberSaveable { mutableStateOf<Long?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.import(context.contentResolver, uri)
    }

    VokalCard(title = stringResource(R.string.voice_files_title)) {
        Text(
            stringResource(R.string.voice_files_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val list = voices.orEmpty()
        if (list.isNotEmpty()) {
            DividedColumn(list) { item ->
                val pack = item.pack
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.voice_title_language, item.title, stringResource(item.language.labelRes())),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            stringResource(
                                R.string.voice_file_details,
                                Formatter.formatShortFileSize(context, pack.sizeBytes),
                                pack.sampleRate / 1000f,
                                pack.numSpeakers,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    SecondaryButton(
                        text = stringResource(R.string.action_rename),
                        onClick = { toRename = pack.id },
                        modifier = Modifier.weight(1f),
                    )
                    SecondaryButton(
                        text = stringResource(R.string.action_delete),
                        icon = VokalIcons.Trash,
                        onClick = { toDelete = pack.id },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        when (val s = status) {
            ImportStatus.Working -> {
                Text(stringResource(R.string.voice_import_working), style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            is ImportStatus.Imported -> InfoNote(stringResource(R.string.voice_import_done, s.name))
            is ImportStatus.Failed -> InfoNote(stringResource(s.problem.textRes()), tone = NoteTone.Warning)
            ImportStatus.Idle -> Unit
        }
        PrimaryButton(
            text = stringResource(R.string.voice_import_action),
            icon = VokalIcons.Download,
            onClick = { picker.launch(arrayOf("*/*")) },
            enabled = status != ImportStatus.Working,
            modifier = Modifier.fillMaxWidth(),
        )
        InfoNote(stringResource(R.string.voice_files_licence_note))
    }

    val renaming = voices?.firstOrNull { it.pack.id == toRename }
    if (renaming != null) {
        RenameVoiceDialog(
            current = renaming.title,
            onRename = {
                viewModel.rename(renaming.pack, it)
                toRename = null
            },
            onDismiss = { toRename = null },
        )
    }

    val pending = voices?.firstOrNull { it.pack.id == toDelete }
    if (pending != null) {
        ConfirmDialog(
            title = stringResource(R.string.voice_file_delete_title),
            message = stringResource(R.string.voice_file_delete_body, pending.title),
            confirmText = stringResource(R.string.action_delete),
            onConfirm = {
                viewModel.delete(pending.pack)
                toDelete = null
            },
            onDismiss = { toDelete = null },
        )
    }
}

@Composable
internal fun RenameVoiceDialog(current: String, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(current) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.voice_rename_title)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.voice_rename_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                androidx.compose.material3.OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= VoicePackStore.NAME_MAX) text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { onRename(text) }, enabled = text.isNotBlank()) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

private fun ImportProblem.textRes(): Int = when (this) {
    ImportProblem.NOT_AN_ARCHIVE -> R.string.import_problem_not_archive
    ImportProblem.TOO_LARGE -> R.string.import_problem_too_large
    ImportProblem.NOT_ENOUGH_SPACE -> R.string.import_problem_space
    ImportProblem.NO_MODEL -> R.string.import_problem_no_model
    ImportProblem.SEVERAL_MODELS -> R.string.import_problem_several_models
    ImportProblem.NO_TOKENS -> R.string.import_problem_no_tokens
    ImportProblem.CANNOT_LOAD -> R.string.import_problem_cannot_load
    ImportProblem.FAILED -> R.string.import_problem_failed
}
