package io.github.tankimprio.voicestudio.ui.screens.accounts

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ai.ColabCheck
import io.github.tankimprio.voicestudio.ai.ConnectProgressStore
import io.github.tankimprio.voicestudio.domain.accounts.BanglaSetup
import io.github.tankimprio.voicestudio.domain.accounts.HuggingFace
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
import io.github.tankimprio.voicestudio.ui.theme.VokalTheme
import kotlinx.coroutines.delay

/**
 * The Bangla voice setup through Colab on one screen: one button here (copy the token and open
 * Colab), three taps there (▶, Run anyway, Paste + Enter), then the app finds the finished copy by
 * itself. Google lets no app run Colab, so those three taps stay with the owner.
 */
@Composable
fun ColabSetupScreen(onOpen: (String) -> Unit, onDone: () -> Unit) {
    val container = appContainer()
    val colab = container.banglaColab
    val check by colab.check.collectAsStateWithLifecycle()
    val account by container.huggingFaceAccounts.account.collectAsStateWithLifecycle()
    val progress by container.connectProgress.progress.collectAsStateWithLifecycle()
    val started = progress[ConnectProgressStore.BANGLA_COLAB] != null
    val context = LocalContext.current
    var problemOpening by remember { mutableStateOf(false) }
    var copied by rememberSaveable { mutableStateOf(false) }

    fun copyToken() {
        colab.token()?.let { copySecret(context, it) }
    }

    fun openColab() {
        problemOpening = !openInBrowser(context, BanglaSetup.COLAB_NOTEBOOK_URL)
    }

    val ready = check as? ColabCheck.Ready
    if (ready != null) {
        VokalPage(title = stringResource(R.string.cb_title), description = stringResource(R.string.connect_all_done)) {
            DoneCard(
                title = stringResource(R.string.bs_ready),
                badge = stringResource(R.string.bs_copy_name, ready.repo),
                lines = listOf(stringResource(R.string.bs_ready_sub)),
            )
            PrimaryButton(stringResource(R.string.bs_try), { onOpen(Routes.GENERATE_STUDIO) }, icon = VokalIcons.Waveform, modifier = Modifier.fillMaxWidth())
            SecondaryButton(stringResource(R.string.action_done), onDone, modifier = Modifier.fillMaxWidth())
        }
        return
    }

    VokalPage(title = stringResource(R.string.cb_title), description = stringResource(R.string.cb_intro)) {
        if (account == null) {
            InfoNote(stringResource(R.string.cb_no_token), tone = NoteTone.Warning)
            SecondaryButton(stringResource(R.string.account_connect), { onOpen(Routes.CONNECT_HUGGING_FACE) }, modifier = Modifier.fillMaxWidth())
            return@VokalPage
        }

        if (colabLimitActive()) InfoNote(stringResource(R.string.colab_limit_warning), tone = NoteTone.Warning)

        // 1 · The token: already in the app; a new one can be made on Hugging Face's token page.
        StepSection(1, stringResource(R.string.cb_step_token), done = copied || started) {
            Text(stringResource(R.string.cb_token_text), style = MaterialTheme.typography.bodyMedium)
            SecondaryButton(
                stringResource(if (copied) R.string.cb_copied else R.string.cb_copy),
                {
                    copyToken()
                    copied = true
                },
                icon = if (copied) VokalIcons.Check else VokalIcons.File,
                modifier = Modifier.fillMaxWidth(),
            )
            LinkButton(stringResource(R.string.cb_new_token), { openPage(context, HuggingFace.NEW_TOKEN_URL) })
            Hint(stringResource(R.string.cb_new_token_hint))
        }

        // 2 · Open Colab (copies the token again, so the clipboard is right).
        StepSection(2, stringResource(R.string.cb_step_open), done = started) {
            PrimaryButton(
                stringResource(R.string.cb_run),
                {
                    copyToken()
                    copied = true
                    openColab()
                    if (!problemOpening) colab.markStarted()
                },
                icon = VokalIcons.Play,
                modifier = Modifier.fillMaxWidth(),
            )
            Hint(stringResource(R.string.cb_run_note))
            if (problemOpening) InfoNote(stringResource(R.string.connect_open_failed), tone = NoteTone.Warning)
        }

        // 3 · The three taps in Colab, drawn.
        StepSection(3, stringResource(R.string.cb_in_colab), done = false) {
            PlayPicture()
            RunAnywayPicture()
            TokenPromptPicture()
            NumberedLines(
                listOf(R.string.cb_do_1, R.string.cb_s3_2, R.string.cb_do_3, R.string.cb_do_wait).map { stringResource(it) },
            )
            Hint(stringResource(R.string.cb_s2_hint))
            // Colab said "Cannot connect to GPU backend": remember it, so the app can point to Kaggle.
            LinkButton(stringResource(R.string.colab_limit_mark), { container.colabAccount.markGpuLimit() })
        }

        // 4 · Wait: the app finds the finished copy by itself.
        StepSection(4, stringResource(R.string.cb_step_wait), done = false) {
            if (started) {
                ColabStatus(check, onCheck = colab::checkNow)
            } else {
                Text(stringResource(R.string.cb_wait_before), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A numbered step; the number turns into a green check when the step is done. */
@Composable
private fun StepSection(number: Int, title: String, done: Boolean, content: @Composable () -> Unit) {
    val success = VokalTheme.extraColors.success
    VokalCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (done) {
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(success),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(VokalIcons.Check, contentDescription = stringResource(R.string.connect_step_done), tint = Color.White, modifier = Modifier.size(16.dp))
                }
            } else {
                StepBadge(number)
            }
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        }
        content()
    }
}

/** While Colab works: the app looks for the finished copy every minute and each time the owner comes back. */
@Composable
fun ColabWatcher(started: Boolean, onCheck: () -> Unit) {
    LifecycleResumeEffect(started) {
        if (started) onCheck()
        onPauseOrDispose { }
    }
    LaunchedEffect(started) {
        while (started) {
            delay(BanglaSetup.COLAB_CHECK_EVERY_MS)
            onCheck()
        }
    }
}

@Composable
private fun ColabStatus(check: ColabCheck, onCheck: () -> Unit) {
    ColabWatcher(started = true, onCheck = onCheck)
    if (check == ColabCheck.NoInternet) {
        InfoNote(stringResource(R.string.cb_s4_offline), tone = NoteTone.Warning)
    } else {
        Text(stringResource(R.string.cb_waiting), style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun NumberedLines(lines: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEachIndexed { index, line ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StepBadge(index + 1)
                Text(line, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

// ---------------------------------------------------------------------------------------------
// Small drawings of the part of the page to use (drawn here: no screenshots, nothing to go stale
// in size, and the numbers match the steps written under them). Pictures are decorative for
// screen readers: the written steps say the same.
// ---------------------------------------------------------------------------------------------

@Composable
private fun StepBadge(number: Int) {
    Box(
        Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Text("$number", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
    }
}

/** A plain frame that looks like a page on a phone. */
@Composable
private fun Frame(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { },
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun Highlight(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) { content() }
}

/** The single notebook cell with its play button (1). */
@Composable
private fun PlayPicture() {
    Frame {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(VokalIcons.Play, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Text(stringResource(R.string.pic_play_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            StepBadge(1)
        }
    }
}

/** Colab's warning for notebooks from GitHub, with "Run anyway" marked (2). */
@Composable
private fun RunAnywayPicture() {
    Frame {
        Text(stringResource(R.string.pic_warning), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.pic_cancel), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Highlight { Text(stringResource(R.string.pic_run_anyway), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold) }
            StepBadge(2)
        }
    }
}

@Composable
private fun TokenPromptPicture() {
    Frame {
        Text(
            stringResource(R.string.pic_token_prompt),
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Highlight(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth().height(16.dp))
            }
            Surface(shape = RoundedCornerShape(6.dp), color = Color.Black.copy(alpha = 0.75f)) {
                Text(
                    stringResource(R.string.pic_paste),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            StepBadge(3)
        }
    }
}

// ---------------------------------------------------------------------------------------------

/**
 * Copies the token for the Colab notebook. Marked sensitive (Android 13+) so the phone does not show
 * it in the clipboard preview.
 */
private fun copySecret(context: Context, text: String) {
    val clip = ClipData.newPlainText("token", text)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
}

/**
 * Opens the notebook in the full browser, not an in-app tab: the Colab page must stay open in Chrome
 * while the owner comes back to the app.
 */
private fun openInBrowser(context: Context, url: String): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: ActivityNotFoundException) {
    false
}
