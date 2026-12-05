package io.github.tankimprio.voicestudio.ui.screens.generate

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.R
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
import io.github.tankimprio.voicestudio.ui.components.LinkButton
import io.github.tankimprio.voicestudio.ui.components.NoteTone
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.screens.record.minutesSeconds
import io.github.tankimprio.voicestudio.ui.vokalViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface KaggleCheck {
    data object Idle : KaggleCheck
    data object Checking : KaggleCheck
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
                KaggleCheck.Idle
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

/** First-time Kaggle set-up (from Studio), and the account page in Settings. */
@Composable
fun KaggleSetupScreen(onOpen: (String) -> Unit, onContinue: () -> Unit) {
    val model = vokalViewModel { KaggleSetupViewModel(it.kaggleAccounts, it.kaggleClient, it.kaggleRunner) }
    val account by model.account.collectAsStateWithLifecycle()
    val check by model.check.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editing by rememberSaveable { mutableStateOf(false) }
    var username by rememberSaveable { mutableStateOf("") }
    var key by remember { mutableStateOf("") }

    VokalPage(
        title = stringResource(R.string.kaggle_account_title),
        description = stringResource(R.string.kaggle_setup_description),
    ) {
        val current = account
        if (current != null && !editing) {
            VokalCard(title = stringResource(R.string.kaggle_connected_title)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(VokalIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.kaggle_connected_as, current.username), style = MaterialTheme.typography.bodyLarge)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    SecondaryButton(stringResource(R.string.kaggle_change), { editing = true }, modifier = Modifier.weight(1f))
                    SecondaryButton(stringResource(R.string.kaggle_remove), { model.remove() }, modifier = Modifier.weight(1f))
                }
            }
            if (model.hasWaitingJob) {
                PrimaryButton(
                    text = stringResource(R.string.action_continue),
                    icon = VokalIcons.ArrowRight,
                    onClick = {
                        model.startWaitingJob()
                        onContinue()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            VokalCard(title = stringResource(R.string.kaggle_steps_title)) {
                SetupStep(1, R.string.kaggle_step_account, R.string.kaggle_open_signup) { openTab(context, KaggleStudio.SIGN_UP_URL) }
                SetupStep(2, R.string.kaggle_step_phone, R.string.kaggle_open_settings) { openTab(context, KaggleStudio.SETTINGS_URL) }
                SetupStep(3, R.string.kaggle_step_key, R.string.kaggle_open_key) { openTab(context, KaggleStudio.API_TOKENS_URL) }
            }
            VokalCard(title = stringResource(R.string.kaggle_details_title)) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.trim() },
                    label = { Text(stringResource(R.string.kaggle_username)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it.trim() },
                    label = { Text(stringResource(R.string.kaggle_key)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                val checking = check is KaggleCheck.Checking
                PrimaryButton(
                    text = stringResource(if (checking) R.string.kaggle_checking else R.string.kaggle_connect),
                    icon = VokalIcons.Check,
                    enabled = !checking && username.isNotBlank() && key.isNotBlank(),
                    onClick = {
                        editing = false
                        model.connect(username, key)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                (check as? KaggleCheck.Failed)?.let {
                    InfoNote(stringResource(it.problem.messageRes()), tone = NoteTone.Warning)
                }
                if (current != null) LinkButton(stringResource(R.string.action_cancel), { editing = false })
            }
            InfoNote(stringResource(R.string.kaggle_privacy))
        }
    }
}

@Composable
private fun SetupStep(number: Int, text: Int, button: Int, onClick: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("$number.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
    SecondaryButton(stringResource(button), onClick, icon = VokalIcons.ArrowRight, modifier = Modifier.fillMaxWidth())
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
                        SecondaryButton(stringResource(R.string.kaggle_account_title), { onOpen(Routes.KAGGLE_ACCOUNT) }, modifier = Modifier.fillMaxWidth())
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
        Text(
            stringResource(R.string.kaggle_elapsed, minutesSeconds((now - state.startedAt).coerceAtLeast(0))),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.offline) InfoNote(stringResource(R.string.kaggle_offline), tone = NoteTone.Warning)
        InfoNote(stringResource(R.string.kaggle_leave_ok))
    }
    SecondaryButton(stringResource(R.string.kaggle_stop), onStop, modifier = Modifier.fillMaxWidth())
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

private fun openTab(context: Context, url: String) {
    val uri = Uri.parse(url)
    try {
        CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, uri)
    } catch (e: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (ignored: ActivityNotFoundException) {
            // No browser: nothing to open.
        }
    }
}
