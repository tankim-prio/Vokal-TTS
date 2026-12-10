package io.github.tankimprio.voicestudio.ui.screens.generate

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.domain.text.InputRules
import io.github.tankimprio.voicestudio.ui.components.ConfirmDialog
import io.github.tankimprio.voicestudio.ui.components.LinkButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons

/**
 * The script editor shared by "On this phone" and Studio: text box, tag buttons (delivery tags, plus
 * [studioTags] in Studio), counts, TXT import and clear.
 */
@Composable
fun ScriptEditorSection(viewModel: TextToSpeechViewModel, state: TextToSpeechState, studioTags: List<String>) {
    val context = LocalContext.current
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.import(context.contentResolver, uri)
    }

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
            // A fixed size: long scripts scroll inside the box, so the tag buttons and Continue stay close.
            modifier = Modifier
                .fillMaxWidth()
                .height(SCRIPT_BOX_HEIGHT),
            shape = MaterialTheme.shapes.medium,
        )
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
    "hmm" to R.string.studio_tag_hmm,
    "breath" to R.string.studio_tag_breath,
    "crying" to R.string.studio_tag_crying,
    "narration" to R.string.studio_tag_narration,
    "disgust" to R.string.studio_tag_disgust,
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

/** About nine lines of text: room to read and edit, small enough to keep the buttons in view. */
private val SCRIPT_BOX_HEIGHT = 240.dp
