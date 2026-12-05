package io.github.tankimprio.voicestudio.ui.screens.projects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.data.UserPreferencesRepository
import io.github.tankimprio.voicestudio.data.db.ProjectDao
import io.github.tankimprio.voicestudio.data.db.ProjectEntity
import io.github.tankimprio.voicestudio.domain.text.InputProblem
import io.github.tankimprio.voicestudio.domain.text.InputRules
import io.github.tankimprio.voicestudio.ui.components.ConfirmDialog
import io.github.tankimprio.voicestudio.ui.components.DangerButton
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.StatusKind
import io.github.tankimprio.voicestudio.ui.components.StatusRow
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SaveStatus { IDLE, SAVING, SAVED }

data class ProjectEditorState(
    val id: Long = 0,
    val name: String = "",
    val script: String = "",
    val loaded: Boolean = false,
    val nameProblem: InputProblem? = null,
    val saveStatus: SaveStatus = SaveStatus.IDLE,
    val deleted: Boolean = false,
)

/** Edits one project. Changes are saved automatically a moment after typing stops. */
class ProjectEditorViewModel(
    projectId: Long,
    private val dao: ProjectDao,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ProjectEditorState(id = projectId))
    val state: StateFlow<ProjectEditorState> = _state.asStateFlow()
    private var saveJob: Job? = null

    init {
        viewModelScope.launch {
            val existing = if (projectId > 0) dao.get(projectId) else null
            _state.update {
                if (existing != null) {
                    it.copy(id = existing.id, name = existing.name, script = existing.script, loaded = true)
                } else {
                    it.copy(id = 0, loaded = true)
                }
            }
        }
    }

    fun onNameChange(value: String) = edit { it.copy(name = value, nameProblem = null) }

    fun onScriptChange(value: String) {
        if (InputRules.script(value) != null) return
        edit { it.copy(script = value) }
    }

    private fun edit(change: (ProjectEditorState) -> ProjectEditorState) {
        _state.update(change)
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(AUTOSAVE_DELAY_MS)
            save()
        }
    }

    /** Saves now. A project needs a valid name before it is stored. */
    suspend fun save(): Boolean {
        val current = _state.value
        val problem = InputRules.projectName(current.name)
        if (problem != null) {
            _state.update { it.copy(nameProblem = problem, saveStatus = SaveStatus.IDLE) }
            return false
        }
        _state.update { it.copy(saveStatus = SaveStatus.SAVING) }
        val now = System.currentTimeMillis()
        val name = current.name.trim()
        if (current.id == 0L) {
            val id = dao.insert(ProjectEntity(name = name, script = current.script, createdAt = now, updatedAt = now))
            _state.update { it.copy(id = id, saveStatus = SaveStatus.SAVED) }
        } else {
            val existing = dao.get(current.id) ?: return false
            dao.update(existing.copy(name = name, script = current.script, updatedAt = now))
            _state.update { it.copy(saveStatus = SaveStatus.SAVED) }
        }
        return true
    }

    fun saveNow() {
        saveJob?.cancel()
        viewModelScope.launch { save() }
    }

    /** Copies the script into the generator and saves the project first. */
    fun sendToGenerator(onDone: () -> Unit) {
        saveJob?.cancel()
        viewModelScope.launch {
            save()
            // Both modes get the project's text, so it is there whichever the user picks.
            preferences.setScriptDraft(_state.value.script)
            preferences.setStudioDraft(_state.value.script)
            onDone()
        }
    }

    fun delete() {
        saveJob?.cancel()
        viewModelScope.launch {
            val id = _state.value.id
            if (id > 0) dao.delete(id)
            _state.update { it.copy(deleted = true) }
        }
    }

    private companion object {
        const val AUTOSAVE_DELAY_MS = 800L
    }
}

@Composable
fun ProjectEditorScreen(projectId: Long, onOpen: (String) -> Unit, onClose: () -> Unit) {
    val viewModel = vokalViewModel(key = "project-$projectId") {
        ProjectEditorViewModel(projectId, it.database.projectDao(), it.userPreferences)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.deleted) { if (state.deleted) onClose() }

    VokalPage(
        title = stringResource(R.string.editor_title),
        description = stringResource(R.string.editor_description),
    ) {
        VokalCard(title = stringResource(R.string.editor_details_title)) {
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::onNameChange,
                enabled = state.loaded,
                label = { Text(stringResource(R.string.editor_name_label)) },
                isError = state.nameProblem != null,
                supportingText = state.nameProblem?.let { problem ->
                    {
                        Text(
                            stringResource(
                                if (problem == InputProblem.TOO_LONG) R.string.error_too_long else R.string.error_required,
                            ),
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.script,
                onValueChange = viewModel::onScriptChange,
                enabled = state.loaded,
                label = { Text(stringResource(R.string.tts_script_title)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp),
            )
            StatusRow(
                label = stringResource(R.string.editor_voice_label),
                value = stringResource(R.string.tts_no_voices),
                kind = StatusKind.Warning,
            )
            Text(
                text = stringResource(
                    when (state.saveStatus) {
                        SaveStatus.IDLE -> R.string.editor_autosave_hint
                        SaveStatus.SAVING -> R.string.editor_saving
                        SaveStatus.SAVED -> R.string.editor_saved
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    text = stringResource(R.string.action_save),
                    icon = VokalIcons.Check,
                    onClick = viewModel::saveNow,
                    modifier = Modifier.weight(1f),
                )
                PrimaryButton(
                    text = stringResource(R.string.editor_open_generator),
                    icon = VokalIcons.Waveform,
                    onClick = { viewModel.sendToGenerator { onOpen(Routes.GENERATE) } },
                    enabled = state.script.isNotBlank(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (state.id > 0) {
            DangerButton(
                text = stringResource(R.string.editor_delete),
                icon = VokalIcons.Trash,
                onClick = { confirmDelete = true },
            )
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.editor_delete_title),
            message = stringResource(R.string.editor_delete_message),
            confirmText = stringResource(R.string.action_delete),
            onConfirm = {
                confirmDelete = false
                viewModel.delete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
