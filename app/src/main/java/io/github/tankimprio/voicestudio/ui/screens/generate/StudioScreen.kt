package io.github.tankimprio.voicestudio.ui.screens.generate

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.domain.tts.DeliveryScript
import io.github.tankimprio.voicestudio.domain.tts.StudioFile
import io.github.tankimprio.voicestudio.domain.tts.StudioJob
import io.github.tankimprio.voicestudio.domain.tts.StudioTags
import io.github.tankimprio.voicestudio.domain.tts.StudioVoice
import io.github.tankimprio.voicestudio.domain.tts.TextLanguage
import io.github.tankimprio.voicestudio.domain.tts.VoiceLanguage
import io.github.tankimprio.voicestudio.ui.components.ButtonPair
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.LinkButton
import io.github.tankimprio.voicestudio.ui.components.NoteTone
import io.github.tankimprio.voicestudio.ui.components.OptionCard
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** The Colab notebook. It lives in the public repository, so opening it needs no set-up in the app. */
const val STUDIO_NOTEBOOK_URL =
    "https://colab.research.google.com/github/tankim-prio/Vokal-TTS/blob/main/studio/Vokal_Studio.ipynb"

/** Colab's start page, for uploading the notebook copy the app carries (no GitHub needed). */
const val COLAB_HOME_URL = "https://colab.research.google.com/"

/** The notebook copy inside the APK (written by studio/build_notebook.py). */
private const val NOTEBOOK_ASSET = "studio/Vokal_Studio.ipynb"
private const val NOTEBOOK_FILE_NAME = "Vokal_Studio.ipynb"
private const val NOTEBOOK_MIME = "application/x-ipynb+json"

private const val STEPS = 4

/** Generate: the user first picks how the voice is made, then gets that mode's own screen. */
@Composable
fun GenerateChoiceScreen(onOpen: (String) -> Unit) {
    VokalPage(
        title = stringResource(R.string.screen_tts_title),
        description = stringResource(R.string.generate_choice_description),
    ) {
        ChoiceCard(
            title = stringResource(R.string.engine_phone),
            detail = stringResource(R.string.engine_phone_detail),
            points = listOf(R.string.choice_phone_point_1, R.string.choice_phone_point_2, R.string.choice_phone_point_3),
            button = stringResource(R.string.choice_phone_open),
            primary = false,
            onClick = { onOpen(Routes.GENERATE_PHONE) },
        )
        ChoiceCard(
            title = stringResource(R.string.engine_studio),
            detail = stringResource(R.string.engine_studio_detail),
            points = listOf(R.string.choice_studio_point_1, R.string.choice_studio_point_2, R.string.choice_studio_point_3),
            button = stringResource(R.string.choice_studio_open),
            primary = true,
            onClick = { onOpen(Routes.GENERATE_STUDIO) },
        )
    }
}

@Composable
private fun ChoiceCard(title: String, detail: String, points: List<Int>, button: String, primary: Boolean, onClick: () -> Unit) {
    VokalCard(title = title) {
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        points.forEach { Text("✓  " + stringResource(it), style = MaterialTheme.typography.bodyMedium) }
        if (primary) {
            PrimaryButton(button, onClick, icon = VokalIcons.Sparkle, modifier = Modifier.fillMaxWidth())
        } else {
            SecondaryButton(button, onClick, icon = VokalIcons.Waveform, modifier = Modifier.fillMaxWidth())
        }
    }
}

/**
 * Studio in four steps: write, choose a voice, make the audio in the user's own free Colab session
 * (the app saves a small Studio file the notebook reads), and import the result. The app itself sends
 * nothing over the internet.
 */
@Composable
fun StudioScreen(onOpen: (String) -> Unit) {
    val scriptModel = vokalViewModel(key = "studio_script") { TextToSpeechViewModel(it.userPreferences, it.database.projectDao()) }
    val script by scriptModel.state.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(1) }
    var voiceKey by rememberSaveable { mutableStateOf<String?>(null) }
    var ownVoiceConfirmed by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    val language = TextLanguage.detect(DeliveryScript.plainText(script.script))
    val voice = StudioVoice.fromKey(voiceKey) ?: StudioVoice.suggestedFor(language)

    BackHandler(enabled = step > 1) { step-- }
    val messageText = script.message?.let { stringResource(it.textRes()) }
    LaunchedEffect(script.message) {
        if (messageText != null) {
            snackbar.showSnackbar(messageText)
            scriptModel.messageShown()
        }
    }

    val stepName = stringResource(
        when (step) {
            1 -> R.string.studio_step1_name
            2 -> R.string.studio_step2_name
            3 -> R.string.studio_step3_name
            else -> R.string.studio_step4_name
        },
    )
    Box(Modifier.fillMaxSize()) {
        VokalPage(
            title = stringResource(R.string.engine_studio),
            description = stringResource(R.string.studio_step_of, step, STEPS, stepName),
        ) {
            val progressLabel = stringResource(R.string.studio_step_of, step, STEPS, stepName)
            LinearProgressIndicator(
                progress = { step / STEPS.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = progressLabel },
            )
            when (step) {
                1 -> WriteStep(scriptModel, script, language, onNext = { step = 2 })
                2 -> VoiceStep(
                    script = script.script,
                    language = language,
                    voice = voice,
                    ownVoiceConfirmed = ownVoiceConfirmed,
                    onVoice = {
                        voiceKey = it.key
                        if (it != StudioVoice.ENGLISH_US_MINE) ownVoiceConfirmed = false
                    },
                    onConfirmOwnVoice = { ownVoiceConfirmed = it },
                    onBack = { step = 1 },
                    onNext = { step = 3 },
                )
                3 -> ColabStep(script.script, voice, ownVoiceConfirmed, onBack = { step = 2 }, onNext = { step = 4 })
                else -> ImportStep(script.script, onBack = { step = 3 }, onAgain = { step = 1 }, onOpen = onOpen)
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun WriteStep(
    model: TextToSpeechViewModel,
    state: TextToSpeechState,
    language: VoiceLanguage,
    onNext: () -> Unit,
) {
    InfoNote(stringResource(R.string.studio_step1_hint))
    ScriptEditorSection(model, state, studioTags = StudioTags.buttonsFor(language))
    PrimaryButton(
        text = stringResource(R.string.action_continue),
        onClick = onNext,
        icon = VokalIcons.ArrowRight,
        enabled = state.script.any { it.isLetterOrDigit() },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun VoiceStep(
    script: String,
    language: VoiceLanguage,
    voice: StudioVoice,
    ownVoiceConfirmed: Boolean,
    onVoice: (StudioVoice) -> Unit,
    onConfirmOwnVoice: (Boolean) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    VokalCard(title = stringResource(R.string.studio_voice_title)) {
        StudioVoice.entries.forEach { item ->
            val recommended = item == StudioVoice.suggestedFor(language) && language != VoiceLanguage.OTHER
            OptionCard(
                title = stringResource(item.labelRes()) + if (recommended) " · " + stringResource(R.string.studio_recommended) else "",
                subtitle = stringResource(item.detailRes()),
                selected = item == voice,
                onSelect = { onVoice(item) },
            )
        }
        if (language != VoiceLanguage.OTHER && voice.language != language) {
            InfoNote(stringResource(R.string.studio_voice_language_mismatch), tone = NoteTone.Warning)
        }
        val skipped = StudioTags.unsupported(script, voice)
        if (skipped.isNotEmpty()) {
            InfoNote(stringResource(R.string.studio_tags_unsupported, skipped.joinToString(" ")), tone = NoteTone.Warning)
        }
        if (voice == StudioVoice.ENGLISH_US_MINE) {
            InfoNote(stringResource(R.string.studio_own_voice_explained))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(value = ownVoiceConfirmed, role = Role.Checkbox, onValueChange = onConfirmOwnVoice),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = ownVoiceConfirmed, onCheckedChange = null)
                Text(stringResource(R.string.studio_own_voice_confirm), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    ButtonPair(
        secondaryText = stringResource(R.string.action_back),
        onSecondary = onBack,
        primaryText = stringResource(R.string.action_continue),
        onPrimary = onNext,
        primaryEnabled = voice != StudioVoice.ENGLISH_US_MINE || ownVoiceConfirmed,
    )
}

@Composable
private fun ColabStep(script: String, voice: StudioVoice, ownVoiceConfirmed: Boolean, onBack: () -> Unit, onNext: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var saved by rememberSaveable { mutableStateOf(false) }
    var saveFailed by rememberSaveable { mutableStateOf(false) }
    var openFailed by rememberSaveable { mutableStateOf(false) }
    var copied by rememberSaveable { mutableStateOf(false) }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var notebookSaved by rememberSaveable { mutableStateOf(false) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(StudioJob.MIME)) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = writeBytes(context, uri, StudioJob.toJson(script, voice, ownVoiceConfirmed).toByteArray(Charsets.UTF_8))
                saved = ok
                saveFailed = !ok
            }
        }
    }
    val notebookSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(NOTEBOOK_MIME)) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    try {
                        context.assets.open(NOTEBOOK_ASSET).use { it.readBytes() }
                    } catch (e: IOException) {
                        null
                    }
                }
                val ok = bytes != null && writeBytes(context, uri, bytes)
                notebookSaved = ok
                saveFailed = !ok
            }
        }
    }

    VokalCard(title = stringResource(R.string.studio_colab_title)) {
        Text(stringResource(R.string.studio_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.studio_a_save), style = MaterialTheme.typography.titleSmall)
        PrimaryButton(
            text = stringResource(if (saved) R.string.studio_saved else R.string.studio_save_file),
            icon = if (saved) VokalIcons.Check else VokalIcons.Download,
            onClick = { saver.launch(StudioJob.FILE_NAME) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (saveFailed) InfoNote(stringResource(R.string.problem_storage_full), tone = NoteTone.Warning)
        Text(stringResource(R.string.studio_b_open), style = MaterialTheme.typography.titleSmall)
        SecondaryButton(
            text = stringResource(R.string.studio_open),
            icon = VokalIcons.ArrowRight,
            onClick = { openFailed = !openLink(context, STUDIO_NOTEBOOK_URL) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (openFailed) InfoNote(stringResource(R.string.studio_open_failed, STUDIO_NOTEBOOK_URL), tone = NoteTone.Warning)
        Text(stringResource(R.string.studio_c_colab), style = MaterialTheme.typography.titleSmall)
        NumberedSteps(
            listOf(
                R.string.studio_colab_step_1,
                R.string.studio_colab_step_2,
                R.string.studio_colab_step_3,
                R.string.studio_colab_step_4,
            ),
        )
        LinkButton(
            text = stringResource(if (showHelp) R.string.studio_help_hide else R.string.studio_help_toggle),
            onClick = { showHelp = !showHelp },
        )
        if (showHelp) {
            HelpItem(R.string.studio_help_github_title, R.string.studio_help_github_body)
            SecondaryButton(
                text = stringResource(if (notebookSaved) R.string.studio_notebook_saved else R.string.studio_save_notebook),
                icon = if (notebookSaved) VokalIcons.Check else VokalIcons.Download,
                onClick = { notebookSaver.launch(NOTEBOOK_FILE_NAME) },
                modifier = Modifier.fillMaxWidth(),
            )
            NumberedSteps(listOf(R.string.studio_upload_step_1, R.string.studio_upload_step_2, R.string.studio_upload_step_3))
            SecondaryButton(
                text = stringResource(R.string.studio_open_colab_home),
                icon = VokalIcons.ArrowRight,
                onClick = { openFailed = !openLink(context, COLAB_HOME_URL) },
                modifier = Modifier.fillMaxWidth(),
            )
            HelpItem(R.string.studio_help_gpu_title, R.string.studio_help_gpu_body)
            HelpItem(R.string.studio_help_choose_title, R.string.studio_help_choose_body)
            HelpItem(R.string.studio_help_download_title, R.string.studio_help_download_body)
            LinkButton(
                text = stringResource(if (copied) R.string.studio_copied else R.string.studio_copy_instead),
                onClick = { copied = copyText(context, script) },
            )
        }
        InfoNote(stringResource(R.string.studio_privacy))
    }
    ButtonPair(
        secondaryText = stringResource(R.string.action_back),
        onSecondary = onBack,
        primaryText = stringResource(R.string.studio_have_audio),
        onPrimary = onNext,
    )
}

@Composable
private fun NumberedSteps(steps: List<Int>) {
    steps.forEachIndexed { index, step ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "${index + 1}.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(stringResource(step), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun HelpItem(title: Int, body: Int) {
    Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
    Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ImportStep(script: String, onBack: () -> Unit, onAgain: () -> Unit, onOpen: (String) -> Unit) {
    val viewModel = generationViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playing by viewModel.player.playing.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var imported by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            imported = true
            viewModel.importStudioAudio(context.contentResolver, uri, script)
        }
    }

    VokalCard(title = stringResource(R.string.studio_import_title)) {
        Text(stringResource(R.string.studio_import_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val working = state is GenerationState.Working
        PrimaryButton(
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
            if (imported) InfoNote(stringResource(it.problem.messageRes()), tone = NoteTone.Warning)
        }
    }

    (state as? GenerationState.Done)?.takeIf { imported }?.let { done ->
        InfoNote(stringResource(R.string.studio_import_done))
        LinkButton(stringResource(R.string.studio_open_history), { onOpen(Routes.HISTORY) })
        GeneratedAudioCard(
            file = done.speech.file,
            durationMillis = done.speech.generation.durationMs,
            createdAt = done.speech.generation.createdAt,
            playing = playing == done.speech.file,
            onPlay = { viewModel.togglePlayback(done.speech.file) },
        )
    }
    ButtonPair(
        secondaryText = stringResource(R.string.action_back),
        onSecondary = onBack,
        primaryText = stringResource(R.string.studio_make_another),
        onPrimary = onAgain,
    )
}

private fun StudioVoice.labelRes(): Int = when (this) {
    StudioVoice.BANGLA_FEMALE -> R.string.studio_voice_bn_female
    StudioVoice.BANGLA_MALE -> R.string.studio_voice_bn_male
    StudioVoice.ENGLISH_US -> R.string.studio_voice_en_us
    StudioVoice.ENGLISH_US_MINE -> R.string.studio_voice_en_us_mine
    StudioVoice.ENGLISH_INDIAN_FEMALE -> R.string.studio_voice_en_in_female
    StudioVoice.ENGLISH_INDIAN_MALE -> R.string.studio_voice_en_in_male
}

private fun StudioVoice.detailRes(): Int = when (this) {
    StudioVoice.BANGLA_FEMALE, StudioVoice.BANGLA_MALE -> R.string.studio_voice_detail_bangla
    StudioVoice.ENGLISH_US -> R.string.studio_voice_detail_en_us
    StudioVoice.ENGLISH_US_MINE -> R.string.studio_voice_detail_en_us_mine
    StudioVoice.ENGLISH_INDIAN_FEMALE, StudioVoice.ENGLISH_INDIAN_MALE -> R.string.studio_voice_detail_en_in
}

private suspend fun writeBytes(context: Context, uri: Uri, bytes: ByteArray): Boolean = withContext(Dispatchers.IO) {
    try {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } != null
    } catch (e: IOException) {
        false
    } catch (e: SecurityException) {
        false
    } catch (e: IllegalArgumentException) {
        false
    }
}

private fun copyText(context: Context, text: String): Boolean {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
    clipboard.setPrimaryClip(ClipData.newPlainText("Vokal TTS", text))
    return true
}

private fun openLink(context: Context, url: String): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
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
