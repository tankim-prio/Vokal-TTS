package io.github.tankimprio.voicestudio.ui.screens.projects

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ai.SpeechGenerator
import io.github.tankimprio.voicestudio.audio.AudioPlayer
import io.github.tankimprio.voicestudio.data.db.GenerationEntity
import io.github.tankimprio.voicestudio.data.db.ProjectDao
import io.github.tankimprio.voicestudio.data.db.ProjectEntity
import io.github.tankimprio.voicestudio.domain.tts.VoiceNaming
import io.github.tankimprio.voicestudio.ui.components.ConfirmDialog
import io.github.tankimprio.voicestudio.ui.components.DividedColumn
import io.github.tankimprio.voicestudio.ui.components.EmptyState
import io.github.tankimprio.voicestudio.ui.components.LinkButton
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.screens.generate.GeneratedAudioCard
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class ProjectsViewModel(dao: ProjectDao) : ViewModel() {
    /** null while loading, so the empty state never flashes before data arrives. */
    val projects: StateFlow<List<ProjectEntity>?> = dao.observeAll()
        .map<List<ProjectEntity>, List<ProjectEntity>?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun ProjectsScreen(onOpen: (String) -> Unit) {
    val viewModel = vokalViewModel { ProjectsViewModel(it.database.projectDao()) }
    val projects by viewModel.projects.collectAsStateWithLifecycle()

    VokalPage(
        title = stringResource(R.string.nav_projects),
        description = stringResource(R.string.projects_description),
    ) {
        VokalCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.projects_list_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                PrimaryButton(
                    text = stringResource(R.string.projects_new),
                    icon = VokalIcons.Plus,
                    onClick = { onOpen(Routes.projectEditor(0L)) },
                )
            }
            val list = projects
            when {
                list == null -> Unit
                list.isEmpty() -> Text(
                    stringResource(R.string.projects_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> DividedColumn(list) { project ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(project.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.projects_updated, formatDate(project.updatedAt)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SecondaryButton(
                            text = stringResource(R.string.action_open),
                            onClick = { onOpen(Routes.projectEditor(project.id)) },
                        )
                    }
                }
            }
        }
        SecondaryButton(
            text = stringResource(R.string.screen_history_title),
            icon = VokalIcons.Clock,
            onClick = { onOpen(Routes.HISTORY) },
        )
    }
}

/** History of generated audio. No generation exists yet, so this is an honest empty state. */
@Composable
fun HistoryScreen(onOpen: (String) -> Unit) {
    val viewModel = vokalViewModel { HistoryViewModel(it.speech) }
    val items by viewModel.items.collectAsStateWithLifecycle()
    val playing by viewModel.player.playing.collectAsStateWithLifecycle()
    var toDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    VokalPage(
        title = stringResource(R.string.screen_history_title),
        description = stringResource(R.string.history_description),
    ) {
        val list = items
        if (list != null && list.isEmpty()) {
            EmptyState(
                icon = VokalIcons.Clock,
                title = stringResource(R.string.history_empty_title),
                body = stringResource(R.string.history_empty_body),
            ) {
                PrimaryButton(
                    text = stringResource(R.string.home_hero_action),
                    icon = VokalIcons.Waveform,
                    onClick = { onOpen(Routes.GENERATE) },
                )
            }
        }
        list.orEmpty().forEach { generation ->
            val file = viewModel.fileOf(generation)
            Text(
                VoiceNaming.describe(generation.voiceName).displayName + " · " + formatDate(generation.createdAt),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(generation.text, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            GeneratedAudioCard(
                file = file,
                durationMillis = generation.durationMs,
                createdAt = generation.createdAt,
                playing = playing == file,
                onPlay = { viewModel.player.toggle(file) },
            )
            LinkButton(stringResource(R.string.action_delete), { toDelete = generation.id })
        }
    }
    val pending = items?.firstOrNull { it.id == toDelete }
    if (pending != null) {
        ConfirmDialog(
            title = stringResource(R.string.history_delete_title),
            message = stringResource(R.string.history_delete_body),
            confirmText = stringResource(R.string.action_delete),
            onConfirm = {
                viewModel.delete(pending)
                toDelete = null
            },
            onDismiss = { toDelete = null },
        )
    }
}

class HistoryViewModel(private val speech: SpeechGenerator) : ViewModel() {
    val items: StateFlow<List<GenerationEntity>?> =
        speech.observeHistory().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val player = AudioPlayer()

    fun fileOf(generation: GenerationEntity) = speech.fileOf(generation)

    fun delete(generation: GenerationEntity) {
        player.stop()
        viewModelScope.launch { speech.delete(generation) }
    }

    override fun onCleared() {
        player.stop()
    }
}

internal fun formatDate(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))
