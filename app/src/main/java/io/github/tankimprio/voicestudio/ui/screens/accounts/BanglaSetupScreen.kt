package io.github.tankimprio.voicestudio.ui.screens.accounts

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
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ai.BanglaSetupRun
import io.github.tankimprio.voicestudio.ai.HuggingFaceAccountStore
import io.github.tankimprio.voicestudio.ai.HuggingFaceClient
import io.github.tankimprio.voicestudio.ai.SetupStage
import io.github.tankimprio.voicestudio.audio.AudioPlayer
import io.github.tankimprio.voicestudio.domain.accounts.BanglaSetup
import io.github.tankimprio.voicestudio.domain.accounts.HuggingFace
import io.github.tankimprio.voicestudio.ui.appContainer
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.NoteTone
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.screens.generate.messageRes
import io.github.tankimprio.voicestudio.ui.screens.record.minutesSeconds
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
) : ViewModel() {
    val player = AudioPlayer()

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
    val model = vokalViewModel { BanglaSetupViewModel(it.huggingFaceAccounts, it.huggingFaceClient) }
    val run by container.banglaSetup.state.collectAsStateWithLifecycle()
    val kaggle by container.kaggleAccounts.account.collectAsStateWithLifecycle()
    val huggingFace by container.huggingFaceAccounts.account.collectAsStateWithLifecycle()
    val access by model.access.collectAsStateWithLifecycle()
    val playing by model.player.playing.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Re-check the "Agree" pages each time the user comes back from them.
    LifecycleResumeEffect(huggingFace) {
        if (run !is BanglaSetupRun.Working) model.checkAccess()
        onPauseOrDispose { }
    }

    when (val state = run) {
        is BanglaSetupRun.Working -> Progress(state, onStop = container.banglaSetup::stop)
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
            PrimaryButton(stringResource(R.string.kaggle_try_again), container.banglaSetup::start, modifier = Modifier.fillMaxWidth())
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
            val ready = kaggle != null && huggingFace != null && access.values.none { it == false }
            PrimaryButton(
                stringResource(R.string.bs_start),
                container.banglaSetup::start,
                icon = VokalIcons.Sparkle,
                enabled = ready,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                stringResource(R.string.bs_free_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

@Composable
private fun Progress(state: BanglaSetupRun.Working, onStop: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.startedAt) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val steps = listOf(
        stringResource(R.string.bs_stage_send),
        stringResource(R.string.bs_stage_gpu),
        stringResource(R.string.bs_stage_work),
        stringResource(R.string.bs_stage_finish),
    )
    val current = when (state.stage) {
        SetupStage.SENDING -> 0
        SetupStage.WAITING_FOR_GPU -> 1
        SetupStage.WORKING -> 2
        SetupStage.FINISHING -> 3
    }
    VokalPage(
        title = stringResource(R.string.bs_running_title),
        description = stringResource(R.string.bs_elapsed, minutesSeconds((now - state.startedAt).coerceAtLeast(0))),
    ) {
        StepBar(steps.size, current)
        StepList(steps, current)
        if (current == 2) {
            Text(stringResource(R.string.bs_stage_work_detail), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.offline) InfoNote(stringResource(R.string.kaggle_offline), tone = NoteTone.Warning)
        InfoNote(stringResource(R.string.bs_leave))
        SecondaryButton(stringResource(R.string.bs_stop), onStop, modifier = Modifier.fillMaxWidth())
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
