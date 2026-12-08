package io.github.tankimprio.voicestudio.ui.screens.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ai.ConnectProgressStore
import io.github.tankimprio.voicestudio.ai.HuggingFaceProblem
import io.github.tankimprio.voicestudio.ai.SignInState
import io.github.tankimprio.voicestudio.domain.accounts.ConnectProgress
import io.github.tankimprio.voicestudio.domain.accounts.HuggingFace
import io.github.tankimprio.voicestudio.domain.tts.KaggleStudio
import io.github.tankimprio.voicestudio.ui.appContainer
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.LinkButton
import io.github.tankimprio.voicestudio.ui.components.NoteTone
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.screens.generate.KaggleCheck
import io.github.tankimprio.voicestudio.ui.screens.generate.KaggleSetupViewModel
import io.github.tankimprio.voicestudio.ui.screens.generate.messageRes
import io.github.tankimprio.voicestudio.ui.vokalViewModel

private const val KAGGLE_LOGIN_URL = "https://www.kaggle.com/account/login"
private const val COLAB_URL = "https://colab.research.google.com/"

/**
 * Remembers which step's page was opened; when the user comes back to the app, the next step opens
 * by itself. Returns the function to call when a step's page is opened.
 */
@Composable
internal fun rememberAutoAdvance(step: Int, last: Int, onAdvance: () -> Unit): (Int) -> Unit {
    var opened by rememberSaveable { mutableIntStateOf(-1) }
    LifecycleResumeEffect(step, opened) {
        if (opened == step && step < last) {
            opened = -1
            onAdvance()
        }
        onPauseOrDispose { }
    }
    return { opened = it }
}

// ---------------------------------------------------------------------------------------------
// Kaggle: sign in → verify phone → create key → paste key
// ---------------------------------------------------------------------------------------------

@Composable
fun ConnectKaggleScreen(startAtKey: Boolean, onFinished: (continueStudio: Boolean) -> Unit) {
    val model = vokalViewModel { KaggleSetupViewModel(it.kaggleAccounts, it.kaggleClient, it.kaggleRunner) }
    val check by model.check.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val progress = appContainer().connectProgress
    val steps = listOf(
        stringResource(R.string.kg_s1),
        stringResource(R.string.kg_s2),
        stringResource(R.string.kg_s3),
        stringResource(R.string.kg_s4),
    )
    // A half-finished connection continues at its saved step; "change key only" goes straight to the key.
    var step by rememberSaveable {
        mutableIntStateOf(if (startAtKey) 3 else ConnectProgress.resumeStep(progress.get(ConnectProgressStore.KAGGLE), total = 4))
    }
    var problemOpening by remember { mutableStateOf(false) }
    val markOpened = rememberAutoAdvance(step, last = 3) { step++ }
    val name = stringResource(R.string.account_kaggle)
    fun saveProgress() {
        if (!startAtKey) progress.save(ConnectProgressStore.KAGGLE, ConnectProgress(step, total = 4))
    }
    LaunchedEffect(step) { if (step > 0) saveProgress() }
    LaunchedEffect(check) { if (check is KaggleCheck.Connected) progress.clear(ConnectProgressStore.KAGGLE) }

    if (check is KaggleCheck.Connected) {
        val account by model.account.collectAsStateWithLifecycle()
        VokalPage(title = stringResource(R.string.connect_title, name), description = stringResource(R.string.connect_all_done)) {
            DoneCard(
                title = stringResource(R.string.connect_connected_title, name),
                badge = stringResource(R.string.account_as, account?.username.orEmpty()),
                lines = listOf(
                    stringResource(R.string.kg_done_1),
                    stringResource(R.string.kg_done_2),
                    stringResource(R.string.connect_change_later),
                ),
            )
            val waiting = model.hasWaitingJob
            PrimaryButton(
                text = stringResource(if (waiting) R.string.kg_continue_studio else R.string.action_done),
                icon = if (waiting) VokalIcons.ArrowRight else VokalIcons.Check,
                onClick = { onFinished(waiting) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        return
    }

    VokalPage(
        title = stringResource(R.string.connect_title, name),
        description = stringResource(R.string.connect_step_of, step + 1, steps.size, steps[step]),
    ) {
        StepBar(steps.size, step)
        fun open(url: String) {
            problemOpening = !openPage(context, url)
            if (!problemOpening) {
                saveProgress()
                markOpened(step)
            }
        }
        when (step) {
            0 -> CurrentStep(AccountKind.KAGGLE, stringResource(R.string.kg_s1_title), stringResource(R.string.kg_s1_text)) {
                PrimaryButton(stringResource(R.string.kg_s1_button), { open(KAGGLE_LOGIN_URL) }, icon = VokalIcons.ArrowRight, modifier = Modifier.fillMaxWidth())
                Hint(stringResource(R.string.connect_come_back))
            }
            1 -> CurrentStep(AccountKind.KAGGLE, stringResource(R.string.kg_s2_title), stringResource(R.string.kg_s2_text)) {
                PrimaryButton(stringResource(R.string.kg_s2_button), { open(KaggleStudio.SETTINGS_URL) }, icon = VokalIcons.ArrowRight, modifier = Modifier.fillMaxWidth())
                Hint(stringResource(R.string.connect_come_back))
            }
            2 -> CurrentStep(AccountKind.KAGGLE, stringResource(R.string.kg_s3_title), stringResource(R.string.kg_s3_text)) {
                PrimaryButton(stringResource(R.string.kg_s3_button), { open(KaggleStudio.API_TOKENS_URL) }, icon = VokalIcons.ArrowRight, modifier = Modifier.fillMaxWidth())
                Hint(stringResource(R.string.kg_s3_note))
            }
            else -> CurrentStep(AccountKind.KAGGLE, stringResource(R.string.kg_s4_title), stringResource(R.string.kg_s4_text)) {
                SecondaryButton(stringResource(R.string.kg_s3_button), {
                    problemOpening = !openPage(context, KaggleStudio.API_TOKENS_URL)
                }, icon = VokalIcons.ArrowRight, modifier = Modifier.fillMaxWidth())
                var username by rememberSaveable { mutableStateOf(model.account.value?.username.orEmpty()) }
                var key by remember { mutableStateOf("") }
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.trim().take(40) },
                    label = { Text(stringResource(R.string.kaggle_username)) },
                    supportingText = { Text(stringResource(R.string.kg_username_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                SecretField(
                    value = key,
                    onValueChange = { key = it.trim().take(200) },
                    label = stringResource(R.string.kaggle_key),
                    onPaste = { key = clipboardText(context).take(200) },
                )
                val checking = check is KaggleCheck.Checking
                PrimaryButton(
                    text = stringResource(if (checking) R.string.kaggle_checking else R.string.kaggle_connect),
                    icon = VokalIcons.Check,
                    enabled = !checking && username.isNotBlank() && key.isNotBlank(),
                    onClick = { model.connect(username, key) },
                    modifier = Modifier.fillMaxWidth(),
                )
                (check as? KaggleCheck.Failed)?.let { InfoNote(stringResource(it.problem.messageRes()), tone = NoteTone.Warning) }
                Hint(stringResource(R.string.connect_saved_safely))
            }
        }
        if (problemOpening) InfoNote(stringResource(R.string.connect_open_failed), tone = NoteTone.Warning)
        StepList(steps, step)
        if (step < 3) LinkButton(stringResource(R.string.connect_already), { step++ }, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

// ---------------------------------------------------------------------------------------------
// Hugging Face: sign in → allow (nothing to copy), or create token → paste token
// ---------------------------------------------------------------------------------------------

@Composable
fun ConnectHuggingFaceScreen(onOpen: (String) -> Unit, onFinished: () -> Unit) {
    val container = appContainer()
    val signIn = container.huggingFaceSignIn
    val state by signIn.state.collectAsStateWithLifecycle()
    val account by container.huggingFaceAccounts.account.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val progress = container.connectProgress
    val saved = progress.get(ConnectProgressStore.HUGGING_FACE)
    var useToken by rememberSaveable { mutableStateOf(!signIn.available || saved?.tokenMode == true) }
    // Continue a half-finished connection. The sign-in path's step 2 only makes sense while the
    // sign-in page is still open, so otherwise it starts again at step 1.
    var step by rememberSaveable {
        val resume = ConnectProgress.resumeStep(saved, total = 2, tokenMode = useToken)
        val signInOpen = state is SignInState.Waiting || state is SignInState.Checking
        mutableIntStateOf(if (!useToken && !signInOpen) 0 else resume)
    }
    var problemOpening by remember { mutableStateOf(false) }
    val markOpened = rememberAutoAdvance(step, last = 1) { step++ }
    val name = stringResource(R.string.account_hf)
    fun saveProgress() = progress.save(ConnectProgressStore.HUGGING_FACE, ConnectProgress(step, total = 2, tokenMode = useToken))
    LaunchedEffect(step, useToken) { if (step > 0) saveProgress() }
    LaunchedEffect(state, account) {
        if (state is SignInState.Done && account != null) progress.clear(ConnectProgressStore.HUGGING_FACE)
    }

    // A fresh visit starts clean (a sign-in still in progress is kept).
    LaunchedEffect(Unit) {
        if (state is SignInState.Done || state is SignInState.Failed) signIn.reset()
    }

    if (state is SignInState.Done && account != null) {
        VokalPage(title = stringResource(R.string.connect_title, name), description = stringResource(R.string.connect_all_done)) {
            DoneCard(
                title = stringResource(R.string.connect_connected_title, name),
                badge = stringResource(R.string.account_as, account?.username.orEmpty()),
                lines = listOf(
                    stringResource(if (account?.signedIn == true) R.string.hf_done_signin else R.string.connect_saved_safely),
                    stringResource(R.string.connect_change_later),
                ),
            )
            BanglaSetupCard(onOpen)
            PrimaryButton(stringResource(R.string.action_done), {
                signIn.reset()
                onFinished()
            }, icon = VokalIcons.Check, modifier = Modifier.fillMaxWidth())
        }
        return
    }

    val steps = if (useToken) {
        listOf(stringResource(R.string.hf_t1), stringResource(R.string.hf_t2))
    } else {
        listOf(stringResource(R.string.hf_s1), stringResource(R.string.hf_s2))
    }
    VokalPage(
        title = stringResource(R.string.connect_title, name),
        description = stringResource(R.string.connect_step_of, step + 1, steps.size, steps[step]),
    ) {
        StepBar(steps.size, step)
        if (!useToken) {
            if (step == 0) {
                CurrentStep(AccountKind.HUGGING_FACE, stringResource(R.string.hf_s1_title), stringResource(R.string.hf_s1_text)) {
                    PrimaryButton(
                        stringResource(R.string.hf_s1_button),
                        {
                            val url = signIn.begin()
                            problemOpening = url == null || !openPage(context, url)
                            if (!problemOpening) {
                                saveProgress()
                                step = 1
                            }
                        },
                        icon = VokalIcons.ArrowRight,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Hint(stringResource(R.string.hf_s1_note))
                }
            } else {
                CurrentStep(AccountKind.HUGGING_FACE, stringResource(R.string.hf_s2_title), stringResource(R.string.hf_s2_text)) {
                    when (val current = state) {
                        is SignInState.Failed -> {
                            InfoNote(stringResource(current.problem.messageRes()), tone = NoteTone.Warning)
                            PrimaryButton(stringResource(R.string.kaggle_try_again), {
                                signIn.reset()
                                step = 0
                            }, modifier = Modifier.fillMaxWidth())
                        }
                        else -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text(
                                    stringResource(if (current is SignInState.Checking) R.string.kaggle_checking else R.string.hf_waiting),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            SecondaryButton(stringResource(R.string.hf_open_again), {
                                signIn.begin()?.let { problemOpening = !openPage(context, it) }
                            }, modifier = Modifier.fillMaxWidth())
                            Hint(stringResource(R.string.hf_s2_note))
                        }
                    }
                }
            }
        } else if (step == 0) {
            CurrentStep(AccountKind.HUGGING_FACE, stringResource(R.string.hf_t1_title), stringResource(R.string.hf_t1_text)) {
                PrimaryButton(stringResource(R.string.hf_t1_button), {
                    problemOpening = !openPage(context, HuggingFace.NEW_TOKEN_URL)
                    if (!problemOpening) {
                        saveProgress()
                        markOpened(0)
                    }
                }, icon = VokalIcons.ArrowRight, modifier = Modifier.fillMaxWidth())
                Hint(stringResource(R.string.connect_come_back))
            }
        } else {
            CurrentStep(AccountKind.HUGGING_FACE, stringResource(R.string.hf_t2_title), stringResource(R.string.kg_s4_text)) {
                // Straight to the token page from here too, so the token is one tap away.
                SecondaryButton(stringResource(R.string.hf_t1_button), {
                    problemOpening = !openPage(context, HuggingFace.NEW_TOKEN_URL)
                }, icon = VokalIcons.ArrowRight, modifier = Modifier.fillMaxWidth())
                var token by remember { mutableStateOf("") }
                SecretField(
                    value = token,
                    onValueChange = { token = it.trim().take(200) },
                    label = stringResource(R.string.hf_token_label),
                    onPaste = { token = clipboardText(context).take(200) },
                )
                val checking = state is SignInState.Checking
                PrimaryButton(
                    text = stringResource(if (checking) R.string.kaggle_checking else R.string.kaggle_connect),
                    icon = VokalIcons.Check,
                    enabled = !checking && token.isNotBlank(),
                    onClick = { signIn.usePastedToken(token) },
                    modifier = Modifier.fillMaxWidth(),
                )
                (state as? SignInState.Failed)?.let { InfoNote(stringResource(it.problem.messageRes()), tone = NoteTone.Warning) }
                Hint(stringResource(R.string.connect_saved_safely))
            }
        }
        if (problemOpening) InfoNote(stringResource(R.string.connect_open_failed), tone = NoteTone.Warning)
        StepList(steps, step)
        if (useToken && step == 0) {
            LinkButton(stringResource(R.string.connect_already), { step = 1 }, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        if (!useToken) {
            LinkButton(stringResource(R.string.hf_token_instead), {
                signIn.reset()
                useToken = true
                step = 0
            }, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

fun HuggingFaceProblem.messageRes(): Int = when (this) {
    HuggingFaceProblem.NO_INTERNET -> R.string.hf_problem_internet
    HuggingFaceProblem.WRONG_TOKEN -> R.string.hf_problem_token
    HuggingFaceProblem.DENIED -> R.string.hf_problem_denied
    HuggingFaceProblem.NOT_SET_UP, HuggingFaceProblem.ERROR -> R.string.hf_problem_other
}

// ---------------------------------------------------------------------------------------------
// Colab: sign in with Google (Colab gives apps no key, so the user confirms)
// ---------------------------------------------------------------------------------------------

@Composable
fun ConnectColabScreen(onFinished: () -> Unit) {
    val colab = appContainer().colabAccount
    val progress = appContainer().connectProgress
    val ready by colab.ready.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var finished by rememberSaveable { mutableStateOf(false) }
    var problemOpening by remember { mutableStateOf(false) }
    val name = stringResource(R.string.account_colab)

    if (finished && ready) {
        VokalPage(title = stringResource(R.string.connect_title, name), description = stringResource(R.string.connect_all_done)) {
            DoneCard(
                title = stringResource(R.string.co_done_title),
                badge = stringResource(R.string.account_ready) + " · " + stringResource(R.string.account_detail_colab_ready),
                lines = listOf(stringResource(R.string.co_done_1), stringResource(R.string.co_done_2)),
            )
            PrimaryButton(stringResource(R.string.action_done), onFinished, icon = VokalIcons.Check, modifier = Modifier.fillMaxWidth())
        }
        return
    }

    val steps = listOf(stringResource(R.string.co_s1))
    VokalPage(
        title = stringResource(R.string.connect_title, name),
        description = stringResource(R.string.connect_step_of, 1, 1, steps[0]),
    ) {
        StepBar(1, 0)
        CurrentStep(AccountKind.COLAB, stringResource(R.string.co_s1_title), stringResource(R.string.co_s1_text)) {
            PrimaryButton(stringResource(R.string.co_s1_button), {
                problemOpening = !openPage(context, COLAB_URL)
                if (!problemOpening) progress.save(ConnectProgressStore.COLAB, ConnectProgress(0, total = 1))
            }, icon = VokalIcons.ArrowRight, modifier = Modifier.fillMaxWidth())
            SecondaryButton(stringResource(R.string.co_confirm), {
                colab.setReady(true)
                progress.clear(ConnectProgressStore.COLAB)
                finished = true
            }, icon = VokalIcons.Check, modifier = Modifier.fillMaxWidth())
            Hint(stringResource(R.string.co_s1_note))
        }
        if (problemOpening) InfoNote(stringResource(R.string.connect_open_failed), tone = NoteTone.Warning)
    }
}

// ---------------------------------------------------------------------------------------------

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A hidden text field with a Paste button: keys are pasted, never typed or shown. */
@Composable
private fun SecretField(value: String, onValueChange: (String) -> Unit, label: String, onPaste: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.weight(1f),
        )
        SecondaryButton(stringResource(R.string.connect_paste), onPaste)
    }
}
