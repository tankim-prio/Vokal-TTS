package io.github.tankimprio.voicestudio.ui.screens.generate

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.domain.tts.DeliveryScript
import io.github.tankimprio.voicestudio.domain.tts.StudioFile
import io.github.tankimprio.voicestudio.domain.tts.StudioTags
import io.github.tankimprio.voicestudio.domain.tts.TextLanguage
import io.github.tankimprio.voicestudio.domain.tts.VoiceLanguage
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.NoteTone
import io.github.tankimprio.voicestudio.ui.components.OptionCard
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons

/** The Colab notebook. It lives in the public repository, so opening it needs no account set-up here. */
const val STUDIO_NOTEBOOK_URL =
    "https://colab.research.google.com/github/tankim-prio/Vokal-TTS/blob/main/studio/Vokal_Studio.ipynb"

/** Choice between the small offline phone voices and the free Colab Studio voices. */
@Composable
fun EngineChoice(studio: Boolean, onChange: (Boolean) -> Unit) {
    VokalCard(title = stringResource(R.string.engine_title)) {
        OptionCard(
            title = stringResource(R.string.engine_phone),
            subtitle = stringResource(R.string.engine_phone_detail),
            selected = !studio,
            onSelect = { onChange(false) },
        )
        OptionCard(
            title = stringResource(R.string.engine_studio),
            subtitle = stringResource(R.string.engine_studio_detail),
            selected = studio,
            onSelect = { onChange(true) },
        )
    }
}

/**
 * Studio mode: the user copies the script, runs the free Colab notebook with their own Google
 * account, and imports the finished audio. The app itself sends nothing over the internet.
 */
@Composable
fun StudioPanel(script: String) {
    val viewModel = generationViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playing by viewModel.player.playing.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var copied by rememberSaveable { mutableStateOf(false) }
    var openFailed by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importStudioAudio(context.contentResolver, uri, script)
    }

    val language = TextLanguage.detect(DeliveryScript.plainText(script))
    VokalCard(title = stringResource(R.string.studio_title)) {
        Text(
            stringResource(R.string.studio_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (script.isNotBlank()) {
            InfoNote(
                stringResource(
                    if (language == VoiceLanguage.ENGLISH) R.string.studio_voice_hint_english else R.string.studio_voice_hint_bangla,
                ),
            )
            val skipped = StudioTags.unsupported(script, if (language == VoiceLanguage.ENGLISH) VoiceLanguage.ENGLISH else VoiceLanguage.BANGLA)
            if (skipped.isNotEmpty()) {
                InfoNote(stringResource(R.string.studio_tags_unsupported, skipped.joinToString(" ")), tone = NoteTone.Warning)
            }
        }

        StepLabel(stringResource(R.string.studio_step_copy))
        PrimaryButton(
            text = stringResource(if (copied) R.string.studio_copied else R.string.studio_copy),
            icon = if (copied) VokalIcons.Check else VokalIcons.File,
            onClick = { copied = copyText(context, script) },
            enabled = script.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        )

        StepLabel(stringResource(R.string.studio_step_open))
        SecondaryButton(
            text = stringResource(R.string.studio_open),
            icon = VokalIcons.ArrowRight,
            onClick = { openFailed = !openNotebook(context) },
            modifier = Modifier.fillMaxWidth(),
        )
        InfoNote(stringResource(R.string.studio_colab_steps))
        if (openFailed) InfoNote(stringResource(R.string.studio_open_failed, STUDIO_NOTEBOOK_URL), tone = NoteTone.Warning)

        StepLabel(stringResource(R.string.studio_step_import))
        val working = state is GenerationState.Working
        SecondaryButton(
            text = stringResource(R.string.studio_import),
            icon = VokalIcons.Download,
            onClick = { picker.launch(StudioFile.PICKER_TYPES) },
            enabled = !working,
            modifier = Modifier.fillMaxWidth(),
        )
        if (working) {
            val label = stringResource(R.string.studio_importing)
            Text(label, style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(Modifier.fillMaxWidth().semantics { contentDescription = label })
        }
        (state as? GenerationState.Failed)?.let {
            InfoNote(stringResource(it.problem.messageRes()), tone = NoteTone.Warning)
        }
        InfoNote(stringResource(R.string.studio_privacy))
    }

    (state as? GenerationState.Done)?.let { done ->
        GeneratedAudioCard(
            file = done.speech.file,
            durationMillis = done.speech.generation.durationMs,
            createdAt = done.speech.generation.createdAt,
            playing = playing == done.speech.file,
            onPlay = { viewModel.togglePlayback(done.speech.file) },
        )
    }
}

@Composable
private fun StepLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall)
}

private fun copyText(context: Context, text: String): Boolean {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
    clipboard.setPrimaryClip(ClipData.newPlainText("Vokal TTS", text))
    return true
}

private fun openNotebook(context: Context): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(STUDIO_NOTEBOOK_URL)))
    true
} catch (e: ActivityNotFoundException) {
    false
}

fun GenerationProblem.messageRes(): Int = when (this) {
    GenerationProblem.NO_TEXT -> R.string.speech_problem_no_text
    GenerationProblem.ENGINE -> R.string.speech_problem_engine
    GenerationProblem.STORAGE -> R.string.problem_storage_full
    GenerationProblem.NOT_AUDIO -> R.string.studio_problem_not_audio
    GenerationProblem.TOO_LARGE -> R.string.studio_problem_too_large
}
