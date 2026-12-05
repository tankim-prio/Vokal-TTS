package io.github.tankimprio.voicestudio.ui.screens.generate

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.domain.text.InputRules
import io.github.tankimprio.voicestudio.domain.tts.DeliveryScript
import io.github.tankimprio.voicestudio.domain.tts.StudioTags
import io.github.tankimprio.voicestudio.domain.tts.TextLanguage
import io.github.tankimprio.voicestudio.ui.components.ConfirmDialog
import io.github.tankimprio.voicestudio.ui.components.LinkButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.vokalViewModel

/** Text to Speech: script, voice settings and generation. Only real engine controls are shown. */
@Composable
fun TextToSpeechScreen(onOpen: (String) -> Unit) {
    val viewModel = vokalViewModel { TextToSpeechViewModel(it.userPreferences, it.database.projectDao()) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var studio by rememberSaveable { mutableStateOf(false) }
    val defaultProjectName = stringResource(R.string.tts_default_project_name)

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.import(context.contentResolver, uri)
    }

    val messageText = state.message?.let { stringResource(it.textRes()) }
    LaunchedEffect(state.message) {
        if (messageText != null) {
            snackbar.showSnackbar(messageText)
            viewModel.messageShown()
        }
    }

    Box(Modifier.fillMaxSize()) {
        VokalPage(
            title = stringResource(R.string.screen_tts_title),
            description = stringResource(R.string.tts_description),
        ) {
            EngineChoice(studio = studio, onChange = { studio = it })

            VokalCard(title = stringResource(R.string.tts_script_title)) {
                // Local editor state keeps the cursor, so tag buttons insert where the user is typing.
                var field by remember { mutableStateOf(TextFieldValue(state.script)) }
                LaunchedEffect(state.script) {
                    if (state.script != field.text) field = TextFieldValue(state.script, TextRange(state.script.length))
                }
                OutlinedTextField(
                    value = field,
                    onValueChange = {
                        // Over-long text is refused by the view model (which shows a message), so keep the old text.
                        if (InputRules.script(it.text) == null) field = it
                        viewModel.onScriptChange(it.text)
                    },
                    enabled = state.loaded,
                    placeholder = { Text(stringResource(R.string.tts_script_placeholder)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp),
                    shape = MaterialTheme.shapes.medium,
                )
                val studioTags = if (studio) {
                    StudioTags.buttonsFor(TextLanguage.detect(DeliveryScript.plainText(field.text)))
                } else {
                    emptyList()
                }
                DeliveryTagRow(studioTags) { tag ->
                    val updated = insertTag(field, tag)
                    field = updated
                    viewModel.onScriptChange(updated.text)
                }
                val minutes = state.stats.estimatedSeconds / 60
                val seconds = state.stats.estimatedSeconds % 60
                Text(
                    text = pluralStringResource(R.plurals.tts_word_count, state.stats.words, state.stats.words) + " · " +
                        pluralStringResource(R.plurals.tts_char_count, state.stats.characters, state.stats.characters) + " · " +
                        stringResource(R.string.tts_estimated_duration, minutes, seconds),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SecondaryButton(
                        text = stringResource(R.string.tts_import_txt),
                        onClick = { importLauncher.launch(arrayOf("text/plain")) },
                        icon = VokalIcons.File,
                    )
                    if (state.script.isNotEmpty()) {
                        LinkButton(stringResource(R.string.tts_clear_script), { confirmClear = true })
                    }
                }
            }

            if (studio) StudioPanel(script = state.script) else SpeechPanel(script = state.script, onOpen = onOpen)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(
                    text = stringResource(R.string.tts_save_to_project),
                    onClick = { viewModel.saveToProject(defaultProjectName) },
                    icon = VokalIcons.Folder,
                    enabled = state.script.isNotBlank(),
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = stringResource(R.string.screen_pronunciation_title),
                    onClick = { onOpen(Routes.PRONUNCIATION) },
                    icon = VokalIcons.Book,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }

    if (confirmClear) {
        ConfirmDialog(
            title = stringResource(R.string.tts_clear_title),
            message = stringResource(R.string.tts_clear_message),
            confirmText = stringResource(R.string.tts_clear_script),
            onConfirm = {
                viewModel.clear()
                confirmClear = false
            },
            onDismiss = { confirmClear = false },
        )
    }
}

private fun ScriptMessage.textRes(): Int = when (this) {
    ScriptMessage.IMPORTED -> R.string.tts_msg_imported
    ScriptMessage.IMPORT_TOO_LARGE -> R.string.tts_msg_too_large
    ScriptMessage.IMPORT_NOT_TEXT -> R.string.tts_msg_not_text
    ScriptMessage.IMPORT_FAILED -> R.string.tts_msg_import_failed
    ScriptMessage.SAVED_TO_PROJECT -> R.string.tts_msg_saved_project
    ScriptMessage.TOO_LONG -> R.string.tts_msg_too_long
}

/** The tags the on-phone voices can really perform. */
private val DELIVERY_TAGS = listOf(
    "[pause]" to R.string.tag_pause,
    "[slow]" to R.string.tag_slow,
    "[fast]" to R.string.tag_fast,
    "[soft]" to R.string.tag_soft,
    "[loud]" to R.string.tag_loud,
    "[normal]" to R.string.tag_normal,
)

/** Expression tags for the Studio voices (see StudioTags). */
private val STUDIO_TAG_LABELS = mapOf(
    "happy" to R.string.studio_tag_happy,
    "sad" to R.string.studio_tag_sad,
    "angry" to R.string.studio_tag_angry,
    "fear" to R.string.studio_tag_fear,
    "surprised" to R.string.studio_tag_surprised,
    "clear" to R.string.studio_tag_clear,
    "whisper" to R.string.studio_tag_whisper,
    "laugh" to R.string.studio_tag_laugh,
    "chuckle" to R.string.studio_tag_chuckle,
    "sigh" to R.string.studio_tag_sigh,
    "gasp" to R.string.studio_tag_gasp,
)

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun DeliveryTagRow(studioTags: List<String>, onTag: (String) -> Unit) {
    Text(
        stringResource(if (studioTags.isEmpty()) R.string.tags_title else R.string.tags_title_studio),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DELIVERY_TAGS.forEach { (tag, label) ->
            androidx.compose.material3.AssistChip(
                onClick = { onTag(tag) },
                label = { Text(stringResource(label)) },
            )
        }
        studioTags.forEach { tag ->
            val label = STUDIO_TAG_LABELS[tag] ?: return@forEach
            androidx.compose.material3.AssistChip(
                onClick = { onTag("[$tag]") },
                label = { Text(stringResource(label)) },
            )
        }
    }
}

/** Inserts a tag at the cursor (or replaces the selection), with spaces around it. */
private fun insertTag(field: TextFieldValue, tag: String): TextFieldValue {
    val text = field.text
    val start = field.selection.min.coerceIn(0, text.length)
    val end = field.selection.max.coerceIn(0, text.length)
    val before = text.substring(0, start)
    val after = text.substring(end)
    val insert = (if (before.isNotEmpty() && !before.last().isWhitespace()) " " else "") + tag +
        (if (after.isNotEmpty() && !after.first().isWhitespace()) " " else " ")
    val newText = before + insert + after
    return TextFieldValue(newText, TextRange(before.length + insert.length))
}
