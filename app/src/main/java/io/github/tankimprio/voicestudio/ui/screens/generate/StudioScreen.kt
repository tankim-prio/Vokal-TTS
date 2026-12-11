package io.github.tankimprio.voicestudio.ui.screens.generate

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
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
import androidx.lifecycle.compose.LifecycleResumeEffect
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
import io.github.tankimprio.voicestudio.ui.appContainer
import io.github.tankimprio.voicestudio.ui.vokalSavedViewModel
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import io.github.tankimprio.voicestudio.ai.KaggleRun
import io.github.tankimprio.voicestudio.ai.KaggleStage
import io.github.tankimprio.voicestudio.ui.screens.accounts.Pill
import io.github.tankimprio.voicestudio.ui.components.ConfirmDialog
import io.github.tankimprio.voicestudio.ui.screens.accounts.colabLimitActive

/** The Colab notebook. It lives in the public repository, so opening it needs no set-up in the app. */
const val STUDIO_NOTEBOOK_URL =
    "https://colab.research.google.com/github/tankim-prio/Vokal-TTS/blob/main/studio/Vokal_Studio.ipynb"

/** Colab's start page, for uploading the notebook copy the app carries (no GitHub needed). */
const val COLAB_HOME_URL = "https://colab.research.google.com/"

/** The notebook copy inside the APK (written by studio/build_notebook.py). */
private const val NOTEBOOK_ASSET = "studio/Vokal_Studio.ipynb"

private const val STEPS = 4

/** Generate: the user first picks how the voice is made, then gets that mode's own screen. */
@Composable
fun GenerateChoiceScreen(onOpen: (String) -> Unit) {
    VokalPage(title = stringResource(R.string.screen_tts_title)) {
        ChoiceCard(
            title = stringResource(R.string.engine_phone),
            detail = stringResource(R.string.engine_phone_detail),
            button = stringResource(R.string.choice_phone_open),
            primary = false,
            onClick = { onOpen(Routes.GENERATE_PHONE) },
        )
        StudioChoiceCard(onOpen)
    }
}

/**
 * The Studio choice. While a job runs it says so in the card itself ("In progress · Step 3 of 4")
 * with Continue (back to the job's screen) and Cancel; a finished or stopped job is one tap away
 * too. Leaving the screen or closing the app does not hide it.
 */
@Composable
private fun StudioChoiceCard(onOpen: (String) -> Unit) {
    val runner = appContainer().kaggleRunner
    val run by runner.state.collectAsStateWithLifecycle()
    var confirmCancel by remember { mutableStateOf(false) }
    val state = run
    val openJob = { onOpen(Routes.GENERATE_KAGGLE_RUN) }
    VokalCard(title = stringResource(R.string.engine_studio)) {
        Text(stringResource(R.string.engine_studio_detail), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        when (state) {
            is KaggleRun.Working -> {
                Pill(stringResource(R.string.gen_studio_running, state.stage.ordinal + 1, KaggleStage.entries.size), good = false, inProgress = true)
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SecondaryButton(stringResource(R.string.gen_studio_cancel), { confirmCancel = true }, modifier = Modifier.weight(1f))
                    PrimaryButton(stringResource(R.string.account_continue), openJob, icon = VokalIcons.ArrowRight, modifier = Modifier.weight(1f))
                }
            }
            is KaggleRun.Done -> {
                Pill(stringResource(R.string.gen_studio_ready), good = true)
                PrimaryButton(stringResource(R.string.gen_studio_listen), openJob, icon = VokalIcons.Play, modifier = Modifier.fillMaxWidth())
            }
            is KaggleRun.Failed -> {
                InfoNote(stringResource(R.string.gen_studio_stopped), tone = NoteTone.Warning)
                SecondaryButton(stringResource(R.string.bs_home_open), openJob, modifier = Modifier.fillMaxWidth())
            }
            KaggleRun.Idle -> PrimaryButton(
                stringResource(R.string.choice_studio_open),
                { onOpen(Routes.GENERATE_STUDIO) },
                icon = VokalIcons.Sparkle,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    if (confirmCancel) {
        ConfirmDialog(
            title = stringResource(R.string.gen_studio_cancel_title),
            message = stringResource(R.string.gen_studio_cancel_text),
            confirmText = stringResource(R.string.gen_studio_cancel),
            onConfirm = {
                confirmCancel = false
                runner.cancel()
            },
            onDismiss = { confirmCancel = false },
        )
    }
}

@Composable
private fun ChoiceCard(title: String, detail: String, button: String, primary: Boolean, onClick: () -> Unit) {
    VokalCard(title = title) {
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (primary) {
            PrimaryButton(button, onClick, icon = VokalIcons.Sparkle, modifier = Modifier.fillMaxWidth())
        } else {
            SecondaryButton(button, onClick, icon = VokalIcons.Waveform, modifier = Modifier.fillMaxWidth())
        }
    }
}

/**
 * Studio in three steps: write, choose a voice, make the audio. Step 3 saves the Studio file into
 * Downloads, opens the user's own free Colab in an in-app browser tab, and picks up the audio Colab
 * downloads when the user comes back. The app itself sends nothing over the internet.
 */
@Composable
fun StudioScreen(onOpen: (String) -> Unit) {
    val scriptModel = vokalSavedViewModel(key = "studio_script") { app, saved ->
        TextToSpeechViewModel(app.userPreferences, app.database.projectDao(), saved, studio = true)
    }
    val script by scriptModel.state.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(1) }
    var voiceKey by rememberSaveable { mutableStateOf<String?>(null) }
    var ownVoiceConfirmed by rememberSaveable { mutableStateOf(false) }
    var useKaggle by rememberSaveable { mutableStateOf(true) }
    var quality by rememberSaveable { mutableStateOf(StudioJob.QUALITY_BEST) }
    val snackbar = remember { SnackbarHostState() }
    val container = appContainer()
    val account by container.kaggleAccounts.account.collectAsStateWithLifecycle()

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
            3 -> R.string.studio_step_where_name
            else -> R.string.studio_step3_name
        },
    )
    val progressLabel = stringResource(R.string.studio_step_of, step, STEPS, stepName)
    Box(Modifier.fillMaxSize()) {
        VokalPage(title = stringResource(R.string.engine_studio), description = progressLabel) {
            LinearProgressIndicator(
                progress = { step / STEPS.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = progressLabel },
            )
            when (step) {
                1 -> {
                    ScriptEditorSection(scriptModel, script, studioTags = StudioTags.buttonsFor(language))
                    PrimaryButton(
                        text = stringResource(R.string.action_continue),
                        onClick = { step = 2 },
                        icon = VokalIcons.ArrowRight,
                        enabled = script.script.any { it.isLetterOrDigit() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                2 -> VoiceStep(
                    onOpen = onOpen,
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
                3 -> WhereStep(
                    voice = voice,
                    useKaggle = useKaggle && voice != StudioVoice.ENGLISH_US_MINE,
                    quality = quality,
                    connected = account != null,
                    onKaggle = { useKaggle = it },
                    onQuality = { quality = it },
                    onBack = { step = 2 },
                    onStart = {
                        if (useKaggle && voice != StudioVoice.ENGLISH_US_MINE) {
                            val runner = container.kaggleRunner
                            runner.prepare(script.script, voice, quality)
                            if (account == null) {
                                onOpen(Routes.GENERATE_KAGGLE_SETUP)
                            } else {
                                runner.startPrepared()
                                onOpen(Routes.GENERATE_KAGGLE_RUN)
                            }
                        } else {
                            step = 4
                        }
                    },
                )
                else -> MakeStep(
                    script = script.script,
                    voice = voice,
                    ownVoiceConfirmed = ownVoiceConfirmed,
                    quality = quality,
                    onBack = { step = 3 },
                    onAgain = {
                        scriptModel.clear()
                        step = 1
                    },
                    onOpen = onOpen,
                )
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/** Says before sending whether Studio will use the owner's Bangla voice or the older backup voice. */
@Composable
private fun BanglaVoiceStatus(onOpen: (String) -> Unit) {
    val banglaVoice = appContainer().banglaVoice
    val local by banglaVoice.localRepo.collectAsStateWithLifecycle()
    val repo = local ?: banglaVoice.repo
    OwnBanglaToggle()
    if (repo != null) {
        Pill(stringResource(R.string.studio_bangla_ready, repo), good = true)
    } else {
        InfoNote(stringResource(R.string.studio_bangla_backup), tone = NoteTone.Warning)
        LinkButton(stringResource(R.string.bs_home_setup), { onOpen(Routes.BANGLA_SETUP) })
    }
}

/** When the user saved their own voice ("Create my voice"), Bangla can speak with it (Kaggle only). */
@Composable
private fun OwnBanglaToggle() {
    val own = appContainer().ownVoices
    val dataset by own.studioDataset.collectAsStateWithLifecycle()
    val use by own.useInStudio.collectAsStateWithLifecycle()
    if (dataset == null) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = use, role = Role.Checkbox, onValueChange = own::setUseInStudio),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = use, onCheckedChange = null)
        Text(stringResource(R.string.studio_use_my_voice), style = MaterialTheme.typography.bodyMedium)
    }
    if (use) InfoNote(stringResource(R.string.studio_my_voice_note))
}

@Composable
private fun VoiceStep(
    onOpen: (String) -> Unit,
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
        if (voice == StudioVoice.BANGLA_FEMALE || voice == StudioVoice.BANGLA_MALE) BanglaVoiceStatus(onOpen)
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
private fun WhereStep(
    voice: StudioVoice,
    useKaggle: Boolean,
    quality: String,
    connected: Boolean,
    onKaggle: (Boolean) -> Unit,
    onQuality: (String) -> Unit,
    onBack: () -> Unit,
    onStart: () -> Unit,
) {
    val kaggleAllowed = voice != StudioVoice.ENGLISH_US_MINE
    VokalCard(title = stringResource(R.string.studio_where_title)) {
        OptionCard(
            title = stringResource(R.string.studio_where_kaggle),
            subtitle = stringResource(if (connected) R.string.studio_where_kaggle_detail else R.string.studio_where_kaggle_setup),
            selected = useKaggle,
            onSelect = { onKaggle(true) },
            enabled = kaggleAllowed,
        )
        OptionCard(
            title = stringResource(R.string.studio_where_colab),
            subtitle = stringResource(R.string.studio_where_colab_detail),
            selected = !useKaggle,
            onSelect = { onKaggle(false) },
        )
        if (!kaggleAllowed) InfoNote(stringResource(R.string.studio_where_own_voice_colab))
        if (!useKaggle && colabLimitActive()) InfoNote(stringResource(R.string.colab_limit_warning), tone = NoteTone.Warning)
    }
    VokalCard(title = stringResource(R.string.studio_quality_title)) {
        OptionCard(
            title = stringResource(R.string.studio_quality_best),
            subtitle = stringResource(R.string.studio_quality_best_detail),
            selected = quality == StudioJob.QUALITY_BEST,
            onSelect = { onQuality(StudioJob.QUALITY_BEST) },
        )
        OptionCard(
            title = stringResource(R.string.studio_quality_fast),
            subtitle = stringResource(R.string.studio_quality_fast_detail),
            selected = quality == StudioJob.QUALITY_FAST,
            onSelect = { onQuality(StudioJob.QUALITY_FAST) },
        )
    }
    ButtonPair(
        secondaryText = stringResource(R.string.action_back),
        onSecondary = onBack,
        primaryText = stringResource(R.string.studio_start_short),
        onPrimary = onStart,
        primaryIcon = VokalIcons.Sparkle,
    )
}

@Composable
private fun MakeStep(
    script: String,
    voice: StudioVoice,
    ownVoiceConfirmed: Boolean,
    quality: String,
    onBack: () -> Unit,
    onAgain: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val model = vokalViewModel(key = "studio") { StudioViewModel(it.studioExchange, it.studio) }
    val state by model.state.collectAsStateWithLifecycle()
    val playing by model.player.playing.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var canFind by remember { mutableStateOf(model.canFindAudio()) }
    val banglaRepo = appContainer().banglaVoice.repo
    val json = StudioJob.toJson(script, voice, ownVoiceConfirmed, quality = quality, banglaRepo = banglaRepo)

    fun openColab(url: String) {
        if (!openInApp(context, url)) model.report(StudioProblem.OPEN_FAILED)
    }

    // Android 8–9: no direct save into Downloads, so the system picker saves the Studio file.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(StudioJob.MIME)) { uri ->
        if (uri != null) {
            scope.launch {
                if (writeBytes(context, uri, json.toByteArray(Charsets.UTF_8))) {
                    model.startedWithPicker()
                    openColab(STUDIO_NOTEBOOK_URL)
                } else {
                    model.report(StudioProblem.SAVE_FAILED)
                }
            }
        }
    }
    val chooseAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.importUri(context.contentResolver, uri, script)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        canFind = granted
        if (granted) model.findAudio(context.contentResolver, script, quiet = false) else chooseAudio.launch(StudioFile.PICKER_TYPES)
    }

    // Coming back from Colab: look for the downloaded audio by itself.
    LifecycleResumeEffect(state.started, state.result) {
        canFind = model.canFindAudio()
        if (state.started && state.result == null && canFind) model.findAudio(context.contentResolver, script, quiet = true)
        onPauseOrDispose { }
    }

    VokalCard(title = stringResource(R.string.studio_make_title)) {
        NumberedSteps(listOf(R.string.studio_colab_step_1, R.string.studio_colab_step_2, R.string.studio_colab_step_3))
        PrimaryButton(
            text = stringResource(R.string.studio_start),
            icon = VokalIcons.Sparkle,
            enabled = !state.busy,
            onClick = {
                if (model.canSaveToDownloads) {
                    model.start(json) { openColab(STUDIO_NOTEBOOK_URL) }
                } else {
                    picker.launch(StudioJob.FILE_NAME)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.started) InfoNote(stringResource(R.string.studio_file_ready))
        LinkButton(
            text = stringResource(if (showHelp) R.string.studio_help_hide else R.string.studio_help_toggle),
            onClick = { showHelp = !showHelp },
        )
        if (showHelp) {
            HelpItem(R.string.studio_help_github_title, R.string.studio_help_github_body)
            SecondaryButton(
                text = stringResource(if (state.notebookSaved) R.string.studio_notebook_saved else R.string.studio_save_notebook),
                icon = if (state.notebookSaved) VokalIcons.Check else VokalIcons.Download,
                onClick = {
                    scope.launch {
                        val bytes = withContext(Dispatchers.IO) {
                            try {
                                context.assets.open(NOTEBOOK_ASSET).use { it.readBytes() }
                            } catch (e: IOException) {
                                null
                            }
                        }
                        model.saveNotebook(bytes)
                        if (bytes != null) openColab(COLAB_HOME_URL)
                    }
                },
                enabled = model.canSaveToDownloads,
                modifier = Modifier.fillMaxWidth(),
            )
            HelpItem(R.string.studio_help_gpu_title, R.string.studio_help_gpu_body)
            HelpItem(R.string.studio_help_download_title, R.string.studio_help_download_body)
            Text(stringResource(R.string.studio_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    VokalCard(title = stringResource(R.string.studio_result_title)) {
        val result = state.result
        when {
            state.busy -> {
                val label = stringResource(R.string.studio_importing)
                Text(label, style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(Modifier.fillMaxWidth().semantics { contentDescription = label })
            }
            result != null -> {
                InfoNote(stringResource(R.string.studio_import_done))
                LinkButton(stringResource(R.string.studio_open_history), { onOpen(Routes.HISTORY) })
            }
            else -> {
                Text(
                    stringResource(if (state.started) R.string.studio_waiting else R.string.studio_not_started),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (canFind) {
                    SecondaryButton(
                        text = stringResource(R.string.studio_check_again),
                        icon = VokalIcons.Retake,
                        onClick = { model.findAudio(context.contentResolver, script, quiet = false) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    SecondaryButton(
                        text = stringResource(R.string.studio_find_auto),
                        icon = VokalIcons.Download,
                        onClick = { permission.launch(model.audioPermission) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                LinkButton(stringResource(R.string.studio_choose_myself), { chooseAudio.launch(StudioFile.PICKER_TYPES) })
            }
        }
        state.problem?.let { InfoNote(stringResource(it.messageRes()), tone = NoteTone.Warning) }
    }

    state.result?.let { done ->
        GeneratedAudioCard(
            file = done.file,
            durationMillis = done.generation.durationMs,
            createdAt = done.generation.createdAt,
            playing = playing == done.file,
            onPlay = { model.togglePlayback(done.file) },
        )
    }
    ButtonPair(
        secondaryText = stringResource(R.string.action_back),
        onSecondary = onBack,
        primaryText = stringResource(R.string.studio_make_another),
        onPrimary = {
            model.reset()
            onAgain()
        },
    )
}

@Composable
private fun NumberedSteps(steps: List<Int>) {
    steps.forEachIndexed { index, step ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${index + 1}.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            Text(stringResource(step), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun HelpItem(title: Int, body: Int) {
    Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
    Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

/** Opens [url] in an in-app browser tab (Chrome Custom Tabs), or any browser as a fallback. */
private fun openInApp(context: Context, url: String): Boolean {
    val uri = Uri.parse(url)
    return try {
        CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, uri)
        true
    } catch (e: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }
}

fun GenerationProblem.messageRes(): Int = when (this) {
    GenerationProblem.NO_TEXT -> R.string.speech_problem_no_text
    GenerationProblem.ENGINE -> R.string.speech_problem_engine
    GenerationProblem.STORAGE -> R.string.problem_storage_full
}

private fun StudioProblem.messageRes(): Int = when (this) {
    StudioProblem.SAVE_FAILED -> R.string.problem_storage_full
    StudioProblem.OPEN_FAILED -> R.string.studio_open_failed
    StudioProblem.NOT_FOUND -> R.string.studio_not_found
    StudioProblem.NOT_AUDIO -> R.string.studio_problem_not_audio
    StudioProblem.TOO_LARGE -> R.string.studio_problem_too_large
    StudioProblem.STORAGE -> R.string.problem_storage_full
}
