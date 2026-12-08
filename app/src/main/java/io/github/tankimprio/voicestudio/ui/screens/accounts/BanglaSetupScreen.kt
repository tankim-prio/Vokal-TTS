package io.github.tankimprio.voicestudio.ui.screens.accounts

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ai.BanglaSetupRun
import io.github.tankimprio.voicestudio.ai.BanglaSetupRunner
import io.github.tankimprio.voicestudio.ai.ConnectProgressStore
import io.github.tankimprio.voicestudio.ai.HuggingFaceAccountStore
import io.github.tankimprio.voicestudio.ai.HuggingFaceClient
import io.github.tankimprio.voicestudio.ai.KaggleAccountStore
import io.github.tankimprio.voicestudio.ai.KaggleClient
import io.github.tankimprio.voicestudio.ai.SetupStage
import io.github.tankimprio.voicestudio.audio.AudioPlayer
import io.github.tankimprio.voicestudio.domain.accounts.BanglaSetup
import io.github.tankimprio.voicestudio.domain.accounts.HuggingFace
import io.github.tankimprio.voicestudio.domain.tts.KaggleQuota
import io.github.tankimprio.voicestudio.ui.appContainer
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.LinkButton
import io.github.tankimprio.voicestudio.ui.components.NoteTone
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.screens.generate.messageRes
import io.github.tankimprio.voicestudio.ui.theme.VokalTheme
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BanglaSetupViewModel(
    private val accounts: HuggingFaceAccountStore,
    private val client: HuggingFaceClient,
    private val kaggleAccounts: KaggleAccountStore,
    private val kaggleClient: KaggleClient,
) : ViewModel() {
    val player = AudioPlayer()

    /** This week's Kaggle GPU time, or null when unknown (then nothing is shown). */
    private val _quota = MutableStateFlow<KaggleQuota?>(null)
    val quota: StateFlow<KaggleQuota?> = _quota.asStateFlow()

    fun checkQuota() {
        val account = kaggleAccounts.account.value ?: return
        viewModelScope.launch { _quota.value = kaggleClient.quota(account) }
    }

    /** For each gated model: true (agreed), false (not yet), null (could not tell). */
    private val _access = MutableStateFlow<Map<String, Boolean?>>(emptyMap())
    val access: StateFlow<Map<String, Boolean?>> = _access.asStateFlow()

    fun checkAccess() {
        val token = accounts.account.value?.token ?: return
        viewModelScope.launch {
            _access.value = MODELS.associateWith { client.hasAccess(token, it) }
        }
    }

    override fun onCleared() {
        player.stop()
    }

    companion object {
        val MODELS = listOf(HuggingFace.VOICE_MODEL, HuggingFace.SAMPLE_MODEL)
    }
}

/** The owner's one-time Bangla voice setup: what happens, checks, progress, then the test clips. */
@Composable
fun BanglaSetupScreen(onOpen: (String) -> Unit, onDone: () -> Unit) {
    val container = appContainer()
    val model = vokalViewModel { BanglaSetupViewModel(it.huggingFaceAccounts, it.huggingFaceClient, it.kaggleAccounts, it.kaggleClient) }
    val quota by model.quota.collectAsStateWithLifecycle()
    val run by container.banglaSetup.state.collectAsStateWithLifecycle()
    val kaggle by container.kaggleAccounts.account.collectAsStateWithLifecycle()
    val huggingFace by container.huggingFaceAccounts.account.collectAsStateWithLifecycle()
    val access by model.access.collectAsStateWithLifecycle()
    val playing by model.player.playing.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val startSetup = rememberStartSetup()

    // Re-check the "Agree" pages each time the user comes back from them.
    LifecycleResumeEffect(huggingFace) {
        if (run !is BanglaSetupRun.Working) {
            model.checkAccess()
            model.checkQuota()
        }
        onPauseOrDispose { }
    }

    when (val state = run) {
        is BanglaSetupRun.Working -> {
            Progress(state, kaggle?.username, onStop = container.banglaSetup::stop, onColab = { switchToColab(container.banglaSetup, onOpen) })
            ColabOfferDialog(state, onOpen)
        }
        is BanglaSetupRun.Done -> VokalPage(title = stringResource(R.string.bs_title), description = stringResource(R.string.connect_all_done)) {
            DoneCard(
                title = stringResource(R.string.bs_ready),
                badge = stringResource(R.string.bs_copy_name, state.repo),
                lines = listOf(stringResource(R.string.bs_ready_sub)),
            )
            if (state.tests.isNotEmpty()) {
                VokalCard(title = stringResource(R.string.bs_listen)) {
                    state.tests.forEach { file -> TestClip(file, playing == file) { model.player.toggle(file) } }
                }
            }
            PrimaryButton(stringResource(R.string.bs_try), {
                model.player.stop()
                container.banglaSetup.dismiss()
                onOpen(Routes.GENERATE_STUDIO)
            }, icon = VokalIcons.Waveform, modifier = Modifier.fillMaxWidth())
            SecondaryButton(stringResource(R.string.action_done), {
                model.player.stop()
                container.banglaSetup.dismiss()
                onDone()
            }, modifier = Modifier.fillMaxWidth())
        }
        is BanglaSetupRun.Failed -> VokalPage(title = stringResource(R.string.bs_title), description = stringResource(R.string.bs_failed)) {
            VokalCard(title = stringResource(R.string.bs_failed)) {
                InfoNote(stringResource(state.problem.messageRes()), tone = NoteTone.Warning)
                if (state.detail.isNotBlank()) {
                    Text(state.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            PrimaryButton(stringResource(R.string.kaggle_try_again), startSetup, modifier = Modifier.fillMaxWidth())
            SecondaryButton(stringResource(R.string.bs_path_colab_start), {
                container.banglaSetup.dismiss()
                onOpen(Routes.BANGLA_COLAB)
            }, icon = VokalIcons.ArrowRight, modifier = Modifier.fillMaxWidth())
            SecondaryButton(stringResource(R.string.action_back), {
                container.banglaSetup.dismiss()
                onDone()
            }, modifier = Modifier.fillMaxWidth())
        }
        BanglaSetupRun.Idle -> VokalPage(title = stringResource(R.string.bs_title), description = stringResource(R.string.bs_subtitle)) {
            VokalCard(title = stringResource(R.string.bs_what)) {
                Numbered(1, R.string.bs_w1, R.string.bs_w1_detail)
                Numbered(2, R.string.bs_w2, R.string.bs_w2_detail)
                Numbered(3, R.string.bs_w3, R.string.bs_w3_detail)
            }
            VokalCard(title = stringResource(R.string.bs_before)) {
                Need(stringResource(R.string.bs_need_kaggle), kaggle != null) {
                    SecondaryButton(stringResource(R.string.account_connect), { onOpen(Routes.CONNECT_KAGGLE) })
                }
                Need(stringResource(R.string.bs_need_hf), huggingFace != null) {
                    SecondaryButton(stringResource(R.string.account_connect), { onOpen(Routes.CONNECT_HUGGING_FACE) })
                }
                listOf(HuggingFace.VOICE_MODEL to R.string.bs_agree_voice, HuggingFace.SAMPLE_MODEL to R.string.bs_agree_sampler)
                    .forEach { (repo, label) ->
                        val agreed = access[repo] == true
                        Need(stringResource(label), agreed) {
                            SecondaryButton(stringResource(R.string.bs_agree_button), { openPage(context, HuggingFace.modelPage(repo)) })
                        }
                        // What to do on the page, in small text; hidden once it is done.
                        if (!agreed) AgreeHowTo()
                    }
            }
            // Both ways need Hugging Face and the two "Agree" pages; Kaggle also needs Kaggle.
            val canStart = huggingFace != null && access.values.none { it == false }
            Text(stringResource(R.string.bs_choose_title), style = MaterialTheme.typography.titleMedium)
            VokalCard(title = stringResource(R.string.account_kaggle)) {
                Text(stringResource(R.string.bs_path_kaggle_text), style = MaterialTheme.typography.bodyMedium)
                quota?.let { left ->
                    if (left.tooLowForSetup) {
                        InfoNote(stringResource(R.string.bs_quota_low), tone = NoteTone.Warning)
                    } else {
                        Pill(stringResource(R.string.bs_quota_left, left.hoursLeft.toInt()), good = true)
                    }
                }
                PrimaryButton(
                    stringResource(R.string.bs_path_kaggle_start),
                    startSetup,
                    icon = VokalIcons.Sparkle,
                    enabled = canStart && kaggle != null && quota?.tooLowForSetup != true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            VokalCard(title = stringResource(R.string.account_colab)) {
                Text(stringResource(R.string.bs_path_colab_text), style = MaterialTheme.typography.bodyMedium)
                PrimaryButton(
                    stringResource(R.string.bs_path_colab_start),
                    { onOpen(Routes.BANGLA_COLAB) },
                    icon = VokalIcons.ArrowRight,
                    enabled = canStart,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** The four setup steps, in order, with the stage each one stands for. */
@Composable
private fun setupSteps(): List<String> = listOf(
    stringResource(R.string.bs_stage_send),
    stringResource(R.string.bs_stage_gpu),
    stringResource(R.string.bs_stage_work),
    stringResource(R.string.bs_stage_finish),
)

private fun SetupStage.index(): Int = when (this) {
    SetupStage.SENDING -> 0
    SetupStage.WAITING_FOR_GPU -> 1
    SetupStage.WORKING -> 2
    SetupStage.FINISHING -> 3
}

/**
 * Real progress only: which of the four steps is happening, plus a moving bar to show it is alive.
 * Kaggle does not report a percentage while it works, so none is shown.
 */
@Composable
private fun Progress(state: BanglaSetupRun.Working, kaggleUser: String?, onStop: () -> Unit, onColab: () -> Unit) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.stageSince) {
        while (true) {
            now = System.currentTimeMillis()
            delay(30_000)
        }
    }
    val steps = setupSteps()
    val current = state.stage.index()
    VokalPage(
        title = stringResource(R.string.bs_running_title),
        description = stringResource(R.string.bs_step_of, current + 1, steps.size, steps[current]),
    ) {
        StepBar(steps.size, current)
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        StepList(steps, current)
        when (state.stage) {
            SetupStage.WAITING_FOR_GPU -> {
                Text(stringResource(R.string.bs_stage_gpu_detail), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (BanglaSetup.isLongQueue(state.stageSince, now)) InfoNote(stringResource(R.string.bs_long_queue), tone = NoteTone.Warning)
                // Switching stays possible after "keep waiting".
                SecondaryButton(stringResource(R.string.bs_offer_colab), onColab, icon = VokalIcons.ArrowRight, modifier = Modifier.fillMaxWidth())
            }
            SetupStage.WORKING ->
                Text(stringResource(R.string.bs_stage_work_detail), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> Unit
        }
        if (state.offline) InfoNote(stringResource(R.string.kaggle_offline), tone = NoteTone.Warning)
        InfoNote(stringResource(R.string.bs_leave))
        if (kaggleUser != null) {
            SecondaryButton(
                stringResource(R.string.bs_open_kaggle),
                { openPage(context, BanglaSetup.kagglePage(kaggleUser)) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        SecondaryButton(stringResource(R.string.bs_stop), onStop, modifier = Modifier.fillMaxWidth())
    }
}

/** Stops the Kaggle setup (it had not started; its script is deleted) and opens the Colab steps. */
private fun switchToColab(runner: BanglaSetupRunner, onOpen: (String) -> Unit) {
    runner.stop()
    onOpen(Routes.BANGLA_COLAB)
}

/**
 * Ten minutes in Kaggle's line without starting: ask once whether to keep waiting or switch to Colab.
 * Shown on Home and on the setup screen, whichever is open.
 */
@Composable
fun ColabOfferDialog(state: BanglaSetupRun.Working, onOpen: (String) -> Unit) {
    val runner = appContainer().banglaSetup
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.stageSince, state.keepWaiting) {
        while (true) {
            now = System.currentTimeMillis()
            delay(15_000)
        }
    }
    val show = state.stage == SetupStage.WAITING_FOR_GPU && BanglaSetup.shouldOfferColab(state.stageSince, now, state.keepWaiting)
    if (!show) return
    AlertDialog(
        onDismissRequest = runner::keepWaiting,
        title = { Text(stringResource(R.string.bs_offer_title)) },
        text = { Text(stringResource(R.string.bs_offer_text)) },
        confirmButton = {
            TextButton(onClick = { switchToColab(runner, onOpen) }) { Text(stringResource(R.string.bs_offer_colab)) }
        },
        dismissButton = {
            TextButton(onClick = runner::keepWaiting) { Text(stringResource(R.string.bs_offer_wait)) }
        },
    )
}

/**
 * Starts the setup. On Android 13 and newer it first asks, once, to allow a notification for when
 * it ends; the setup starts whatever the answer.
 */
@Composable
private fun rememberStartSetup(): () -> Unit {
    val context = LocalContext.current
    val runner = appContainer().banglaSetup
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { runner.start() }
    return remember(runner) {
        {
            val needsAsking = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needsAsking) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else runner.start()
        }
    }
}

/**
 * Home: the Bangla voice under the accounts, in one small card that follows the setup: not set up,
 * running (step X of 4), stopped, or ready.
 */
@Composable
fun BanglaVoiceHomeCard(onOpen: (String) -> Unit) {
    val container = appContainer()
    val run by container.banglaSetup.state.collectAsStateWithLifecycle()
    val repo by container.banglaVoice.localRepo.collectAsStateWithLifecycle()
    val kaggle by container.kaggleAccounts.account.collectAsStateWithLifecycle()
    val huggingFace by container.huggingFaceAccounts.account.collectAsStateWithLifecycle()
    val progress by container.connectProgress.progress.collectAsStateWithLifecycle()
    val colabStep = progress[ConnectProgressStore.BANGLA_COLAB]
    val steps = setupSteps()
    val state = run
    val ready = state is BanglaSetupRun.Done || (repo != null && state !is BanglaSetupRun.Working && state !is BanglaSetupRun.Failed)
    VokalCard(title = stringResource(R.string.bs_home_title)) {
        when {
            state is BanglaSetupRun.Working -> {
                ColabOfferDialog(state, onOpen)
                val current = state.stage.index()
                Pill(stringResource(R.string.bs_step_of, current + 1, steps.size, steps[current]), good = false, inProgress = true)
                StepBar(steps.size, current)
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                SecondaryButton(stringResource(R.string.bs_home_open), { onOpen(Routes.BANGLA_SETUP) }, modifier = Modifier.fillMaxWidth())
            }
            state is BanglaSetupRun.Failed -> {
                InfoNote(stringResource(R.string.bs_failed), tone = NoteTone.Warning)
                PrimaryButton(stringResource(R.string.kaggle_try_again), { onOpen(Routes.BANGLA_SETUP) }, modifier = Modifier.fillMaxWidth())
            }
            !ready && colabStep != null -> {
                // Running in Colab: Home keeps looking for the finished copy, so Ready appears by itself.
                ColabWatcher(started = true, onCheck = container.banglaColab::checkNow)
                Pill(stringResource(R.string.bs_home_colab_running), good = false, inProgress = true)
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                SecondaryButton(stringResource(R.string.bs_home_open), { onOpen(Routes.BANGLA_COLAB) }, modifier = Modifier.fillMaxWidth())
                LinkButton(stringResource(R.string.account_start_over), container.banglaColab::startOver)
            }
            ready -> {
                Pill(stringResource(R.string.account_ready), good = true)
                val name = (state as? BanglaSetupRun.Done)?.repo ?: repo
                if (name != null) {
                    Text(stringResource(R.string.bs_copy_name, name), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (state is BanglaSetupRun.Done) {
                    SecondaryButton(stringResource(R.string.bs_listen), { onOpen(Routes.BANGLA_SETUP) }, modifier = Modifier.fillMaxWidth())
                }
                PrimaryButton(stringResource(R.string.bs_try), {
                    container.banglaSetup.dismiss()
                    onOpen(Routes.GENERATE_STUDIO)
                }, icon = VokalIcons.Waveform, modifier = Modifier.fillMaxWidth())
            }
            else -> {
                Pill(stringResource(R.string.bs_home_not_set), good = false)
                Numbered(1, R.string.bs_w1, R.string.bs_w1_detail)
                Numbered(2, R.string.bs_w2, R.string.bs_w2_detail)
                Numbered(3, R.string.bs_w3, R.string.bs_w3_detail)
                if (kaggle == null || huggingFace == null) InfoNote(stringResource(R.string.bs_home_need_accounts))
                PrimaryButton(
                    stringResource(R.string.bs_home_setup),
                    { onOpen(Routes.BANGLA_SETUP) },
                    icon = VokalIcons.Sparkle,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun Numbered(number: Int, title: Int, detail: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text("$number", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Column {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(detail), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The four short steps for an "Agree" page, shown under its row. */
@Composable
private fun AgreeHowTo() {
    Column(
        modifier = Modifier.padding(start = 30.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(R.string.bs_how_1, R.string.bs_how_2, R.string.bs_how_3, R.string.bs_how_4).forEachIndexed { index, line ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "${index + 1}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(line),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** A requirement: green check when met, else the button that fixes it. */
@Composable
private fun Need(label: String, met: Boolean, fix: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            if (met) VokalIcons.Check else VokalIcons.Info,
            contentDescription = null,
            tint = if (met) VokalTheme.extraColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (met) Pill(stringResource(R.string.connect_step_done), good = true) else fix()
    }
}

@Composable
private fun TestClip(file: File, playing: Boolean, onToggle: () -> Unit) {
    val label = when (file.name.removePrefix(BanglaSetup.TEST_PREFIX).removeSuffix(".wav")) {
        "female-happy" -> R.string.bs_test_female_happy
        "female-sad" -> R.string.bs_test_female_sad
        "male-happy" -> R.string.bs_test_male_happy
        else -> R.string.bs_test_male_sad
    }
    val text = stringResource(label)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledIconButton(onClick = onToggle, modifier = Modifier.size(48.dp)) {
            Icon(
                if (playing) VokalIcons.Stop else VokalIcons.Play,
                contentDescription = stringResource(if (playing) R.string.action_stop_listening else R.string.action_listen) + ": " + text,
            )
        }
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}
