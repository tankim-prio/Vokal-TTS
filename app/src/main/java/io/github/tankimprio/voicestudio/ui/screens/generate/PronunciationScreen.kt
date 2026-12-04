package io.github.tankimprio.voicestudio.ui.screens.generate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.data.db.PronunciationDao
import io.github.tankimprio.voicestudio.data.db.PronunciationEntity
import io.github.tankimprio.voicestudio.domain.text.InputProblem
import io.github.tankimprio.voicestudio.domain.text.InputRules
import io.github.tankimprio.voicestudio.ui.components.DividedColumn
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PronunciationViewModel(private val dao: PronunciationDao) : ViewModel() {

    val entries: StateFlow<List<PronunciationEntity>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Returns validation problems; saves only when both are null. */
    fun add(term: String, reading: String): Pair<InputProblem?, InputProblem?> {
        val problems = InputRules.pronunciation(term, reading, entries.value.map { it.term })
        if (problems.first == null && problems.second == null) {
            viewModelScope.launch {
                dao.insert(
                    PronunciationEntity(
                        term = term.trim(),
                        termKey = InputRules.normalizeTerm(term),
                        reading = reading.trim(),
                        createdAt = System.currentTimeMillis(),
                    ),
                )
            }
        }
        return problems
    }

    fun remove(id: Long) {
        viewModelScope.launch { dao.delete(id) }
    }
}

/** Saved readings for difficult names and words. */
@Composable
fun PronunciationScreen() {
    val viewModel = vokalViewModel { PronunciationViewModel(it.database.pronunciationDao()) }
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    var term by rememberSaveable { mutableStateOf("") }
    var reading by rememberSaveable { mutableStateOf("") }
    var termError by rememberSaveable { mutableStateOf<InputProblem?>(null) }
    var readingError by rememberSaveable { mutableStateOf<InputProblem?>(null) }

    VokalPage(
        title = stringResource(R.string.screen_pronunciation_title),
        description = stringResource(R.string.pron_description),
    ) {
        VokalCard(title = stringResource(R.string.pron_add_title)) {
            OutlinedTextField(
                value = term,
                onValueChange = { term = it; termError = null },
                label = { Text(stringResource(R.string.pron_term_label)) },
                placeholder = { Text(stringResource(R.string.pron_term_placeholder)) },
                isError = termError != null,
                supportingText = termError?.let { { Text(stringResource(it.termMessage())) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = reading,
                onValueChange = { reading = it; readingError = null },
                label = { Text(stringResource(R.string.pron_reading_label)) },
                placeholder = { Text(stringResource(R.string.pron_reading_placeholder)) },
                isError = readingError != null,
                supportingText = readingError?.let { { Text(stringResource(it.readingMessage())) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            PrimaryButton(
                text = stringResource(R.string.pron_add_action),
                icon = VokalIcons.Plus,
                onClick = {
                    val (t, r) = viewModel.add(term, reading)
                    termError = t
                    readingError = r
                    if (t == null && r == null) {
                        term = ""
                        reading = ""
                    }
                },
            )
        }

        VokalCard(title = stringResource(R.string.pron_saved_title)) {
            if (entries.isEmpty()) {
                Text(
                    stringResource(R.string.pron_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                DividedColumn(entries) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(entry.term, style = MaterialTheme.typography.titleSmall)
                            Text(
                                entry.reading,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SecondaryButton(
                            text = stringResource(R.string.action_remove),
                            onClick = { viewModel.remove(entry.id) },
                        )
                    }
                }
            }
        }

        InfoNote(stringResource(R.string.pron_engine_note))
    }
}

private fun InputProblem.termMessage(): Int = when (this) {
    InputProblem.EMPTY -> R.string.error_required
    InputProblem.TOO_LONG -> R.string.error_too_long
    InputProblem.DUPLICATE -> R.string.pron_error_duplicate
}

private fun InputProblem.readingMessage(): Int = when (this) {
    InputProblem.EMPTY -> R.string.error_required
    InputProblem.TOO_LONG -> R.string.error_too_long
    InputProblem.DUPLICATE -> R.string.pron_error_duplicate
}
