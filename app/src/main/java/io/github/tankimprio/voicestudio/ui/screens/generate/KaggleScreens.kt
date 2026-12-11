package io.github.tankimprio.voicestudio.ui.screens.generate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.domain.tts.StudioTiming
import io.github.tankimprio.voicestudio.ai.KaggleAccount
import io.github.tankimprio.voicestudio.ai.KaggleAccountStore
import io.github.tankimprio.voicestudio.ai.KaggleClient
import io.github.tankimprio.voicestudio.ai.KaggleException
import io.github.tankimprio.voicestudio.ai.KaggleProblem
import io.github.tankimprio.voicestudio.ai.KaggleRun
import io.github.tankimprio.voicestudio.ai.KaggleRunner
import io.github.tankimprio.voicestudio.ai.KaggleStage
import io.github.tankimprio.voicestudio.ai.StudioReport
import io.github.tankimprio.voicestudio.audio.AudioPlayer
import io.github.tankimprio.voicestudio.domain.tts.KaggleStudio
import io.github.tankimprio.voicestudio.ui.components.ButtonPair
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.NoteTone
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.screens.record.minutesSeconds
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface KaggleCheck {
    data object Idle : KaggleCheck
    data object Checking : KaggleCheck
    data object Connected : KaggleCheck
    data class Failed(val problem: KaggleProblem) : KaggleCheck
}

class KaggleSetupViewModel(
    private val accounts: KaggleAccountStore,
    private val client: KaggleClient,
    private val runner: KaggleRunner,
) : ViewModel() {
    val account: StateFlow<KaggleAccount?> = accounts.account
    private val _check = MutableStateFlow<KaggleCheck>(KaggleCheck.Idle)
    val check: StateFlow<KaggleCheck> = _check.asStateFlow()
    val hasWaitingJob: Boolean get() = runner.hasPrepared

    /** Tries the key with a real Kaggle call before keeping it. */
    fun connect(username: String, key: String) {
        if (!KaggleStudio.looksValid(username, key)) {
            _check.value = KaggleCheck.Failed(KaggleProblem.WRONG_KEY)
            return
        }
        viewModelScope.launch {
            _check.value = KaggleCheck.Checking
            val account = KaggleAccount(username.trim(), key.trim())
            _check.value = try {
                client.check(account)
                accounts.save(account)
                KaggleCheck.Connected
            } catch (e: CancellationException) {
                throw e
            } catch (e: KaggleException) {
                KaggleCheck.Failed(e.problem)
            } catch (e: Exception) {
                KaggleCheck.Failed(KaggleProblem.KAGGLE_ERROR)
            }
        }
    }

    fun remove() = accounts.remove()

    fun startWaitingJob() = runner.startPrepared()
}

class KaggleRunViewModel(val runner: KaggleRunner) : ViewModel() {
    val player = AudioPlayer()

    fun toggle(file: File): Boolean = player.toggle(file)

    override fun onCleared() {
        player.stop()
    }
}

/** The separate progress screen for an automatic Kaggle run, then the result. */
@Composable
fun KaggleRunScreen(onOpen: (String) -> Unit, onAnother: () -> Unit) {
    val model = vokalViewModel { KaggleRunViewModel(it.kaggleRunner) }
    val run by model.runner.state.collectAsStateWithLifecycle()
    val playing by model.player.playing.collectAsStateWithLifecycle()

    VokalPage(
        title = stringResource(if (run is KaggleRun.Done) R.string.kaggle_done_title else R.string.kaggle_run_title),
        description = stringResource(R.string.kaggle_run_description),
    ) {
        when (val state = run) {
            is KaggleRun.Working -> Progress(state, onStop = {
                model.runner.stop()
                onOpen(Routes.GENERATE)
            })
            is KaggleRun.Done -> {
                state.report?.let { Analysis(it) }
                GeneratedAudioCard(
                    file = state.speech.file,
                    durationMillis = state.speech.generation.durationMs,
                    createdAt = state.speech.generation.createdAt,
                    playing = playing == state.speech.file,
                    onPlay = { model.toggle(state.speech.file) },
                )
                ButtonPair(
                    secondaryText = stringResource(R.string.studio_make_another),
                    onSecondary = {
                        model.player.stop()
                        model.runner.dismiss()
                        onAnother()
                    },
                    primaryText = stringResource(R.string.action_done),
                    onPrimary = {
                        model.player.stop()
                        model.runner.dismiss()
                        onOpen(Routes.GENERATE)
                    },
                    primaryIcon = VokalIcons.Check,
                )
            }
            is KaggleRun.Failed -> {
                VokalCard(title = stringResource(R.string.kaggle_failed_title)) {
                    InfoNote(stringResource(state.problem.messageRes()), tone = NoteTone.Warning)
                    if (state.detail.isNotBlank()) {
                        Text(state.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (state.problem == KaggleProblem.WRONG_KEY || state.problem == KaggleProblem.NOT_VERIFIED) {
                        SecondaryButton(stringResource(R.string.kaggle_account_title), { onOpen(Routes.CONNECT_KAGGLE) }, modifier = Modifier.fillMaxWidth())
                    }
                }
                ButtonPair(
                    secondaryText = stringResource(R.string.action_back),
                    onSecondary = {
                        model.runner.dismiss()
                        onOpen(Routes.GENERATE)
                    },
                    primaryText = stringResource(R.string.kaggle_try_again),
                    onPrimary = { model.runner.retry() },
                    primaryEnabled = model.runner.canRetry,
                )
            }
            KaggleRun.Idle -> {
                Text(stringResource(R.string.kaggle_nothing_running), style = MaterialTheme.typography.bodyMedium)
                PrimaryButton(stringResource(R.string.action_done), { onOpen(Routes.GENERATE) }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Progress(state: KaggleRun.Working, onStop: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.startedAt) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    VokalCard(title = stringResource(R.string.kaggle_steps_progress)) {
        val stages = listOf(
            KaggleStage.SENDING to R.string.kaggle_stage_sending,
            KaggleStage.WAITING_FOR_GPU to R.string.kaggle_stage_gpu,
            KaggleStage.MAKING to R.string.kaggle_stage_making,
            KaggleStage.DOWNLOADING to R.string.kaggle_stage_download,
        )
        stages.forEach { (stage, label) ->
            val done = stage.ordinal < state.stage.ordinal
            val active = stage == state.stage
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    done -> Icon(VokalIcons.Check, contentDescription = stringResource(R.string.kaggle_stage_done), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    active -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    else -> Icon(VokalIcons.Clock, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
                }
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (done || active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // Real steps only. Waiting in line has no known length; the work has an estimate from the text.
        when (state.stage) {
            KaggleStage.WAITING_FOR_GPU -> Hint(stringResource(R.string.bs_stage_gpu_detail))
            KaggleStage.MAKING -> Hint(stringResource(R.string.kaggle_working_for, minutesSeconds((now - state.stageSince).coerceAtLeast(0))))
            else -> Unit
        }
        if (state.words > 0) {
            val estimate = StudioTiming.estimateMinutes(state.words, state.best)
            Hint(stringResource(R.string.kaggle_estimate, state.words, estimate.first, estimate.last))
        }
        if (state.offline) InfoNote(stringResource(R.string.kaggle_offline), tone = NoteTone.Warning)
        InfoNote(stringResource(R.string.kaggle_leave_ok))
    }
    SecondaryButton(stringResource(R.string.kaggle_stop), onStop, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Analysis(report: StudioReport) {
    VokalCard(title = stringResource(R.string.kaggle_analysis_title)) {
        Text(
            stringResource(R.string.kaggle_analysis_sentences, report.sentences, report.takes, report.retried),
            style = MaterialTheme.typography.bodyMedium,
        )
        report.match?.let {
            Text(stringResource(R.string.kaggle_analysis_match, Math.round(it * 100).toInt()), style = MaterialTheme.typography.bodyMedium)
        }
        if (report.tagsUsed.isNotEmpty()) {
            Text(stringResource(R.string.kaggle_analysis_tags, report.tagsUsed.joinToString(" ") { "[$it]" }), style = MaterialTheme.typography.bodyMedium)
        }
        if (report.tagsSkipped.isNotEmpty()) {
            Text(
                stringResource(R.string.studio_tags_unsupported, report.tagsSkipped.joinToString(" ") { "[$it]" }),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

fun KaggleProblem.messageRes(): Int = when (this) {
    KaggleProblem.NO_INTERNET -> R.string.kaggle_problem_internet
    KaggleProblem.WRONG_KEY -> R.string.kaggle_problem_key
    KaggleProblem.NOT_VERIFIED -> R.string.kaggle_problem_phone
    KaggleProblem.QUOTA -> R.string.kaggle_problem_quota
    KaggleProblem.BUSY -> R.string.kaggle_problem_busy
    KaggleProblem.KAGGLE_ERROR -> R.string.kaggle_problem_other
}
