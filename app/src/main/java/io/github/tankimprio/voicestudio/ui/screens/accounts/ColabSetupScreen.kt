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
import androidx.compose.runtime.mutableIntStateOf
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
import io.github.tankimprio.voicestudio.domain.accounts.BanglaSetup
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

/**
 * The Bangla voice setup through Colab, one step per screen: copy the token, open Colab, run it,
 * check. Google lets no app run Colab, so the owner taps through; each step has a small drawing of
 * the part of the page to use.
 */
@Composable
fun ColabSetupScreen(onOpen: (String) -> Unit, onDone: () -> Unit) {
    val container = appContainer()
    val colab = container.banglaColab
    val check by colab.check.collectAsStateWithLifecycle()
    val account by container.huggingFaceAccounts.account.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(colab.resumeStep()) }
    var copied by remember { mutableStateOf(false) }
    var problemOpening by remember { mutableStateOf(false) }
    val markOpened = rememberAutoAdvance(step, last = 2) { step++ }
    val steps = listOf(
        stringResource(R.string.cb_s1),
        stringResource(R.string.cb_s2),
        stringResource(R.string.cb_s3),
        stringResource(R.string.cb_s4),
    )
    LaunchedEffect(step) { if (check !is ColabCheck.Ready) colab.saveStep(step) }

    fun copyToken() {
        val token = colab.token() ?: return
        copySecret(context, token)
        copied = true
    }

    fun openColab() {
        problemOpening = !openInBrowser(context, BanglaSetup.COLAB_NOTEBOOK_URL)
        if (!problemOpening) markOpened(step)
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

    VokalPage(
        title = stringResource(R.string.cb_title),
        description = stringResource(R.string.bs_step_of, step + 1, steps.size, steps[step]),
    ) {
        StepBar(steps.size, step)
        if (account == null) {
            InfoNote(stringResource(R.string.cb_no_token), tone = NoteTone.Warning)
            SecondaryButton(stringResource(R.string.account_connect), { onOpen(Routes.CONNECT_HUGGING_FACE) }, modifier = Modifier.fillMaxWidth())
            return@VokalPage
        }
        when (step) {
            0 -> StepCard(steps[0], stringResource(R.string.cb_s1_text), picture = { TokenPicture(copied) }) {
                PrimaryButton(
                    stringResource(if (copied) R.string.cb_copied else R.string.cb_s1),
                    {
                        copyToken()
                        step = 1
                    },
                    icon = if (copied) VokalIcons.Check else VokalIcons.File,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            1 -> StepCard(steps[1], stringResource(R.string.cb_s2_text), picture = { BrowserPicture() }) {
                PrimaryButton(stringResource(R.string.cb_s2), ::openColab, icon = VokalIcons.ArrowRight, modifier = Modifier.fillMaxWidth())
                Hint(stringResource(R.string.cb_s2_hint))
            }
            2 -> StepCard(steps[2], null, picture = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RunAllPicture()
                    TokenPromptPicture()
                }
            }) {
                NumberedLines(
                    listOf(R.string.cb_s3_1, R.string.cb_s3_2, R.string.cb_s3_3, R.string.cb_s3_4).map { stringResource(it) },
                )
                PrimaryButton(stringResource(R.string.cb_s3_done), { step = 3 }, icon = VokalIcons.Check, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SecondaryButton(stringResource(R.string.cb_open_again), ::openColab, modifier = Modifier.weight(1f))
                    SecondaryButton(stringResource(R.string.cb_copy_again), ::copyToken, modifier = Modifier.weight(1f))
                }
            }
            else -> CheckStep(steps[3], check, onCheck = colab::checkNow, onOpenColab = ::openColab)
        }
        if (problemOpening) InfoNote(stringResource(R.string.connect_open_failed), tone = NoteTone.Warning)
        if (step > 0) {
            LinkButton(stringResource(R.string.action_back), { step-- })
        }
        LinkButton(stringResource(R.string.account_start_over), {
            colab.startOver()
            copied = false
            step = 0
        })
    }
}

@Composable
private fun CheckStep(title: String, check: ColabCheck, onCheck: () -> Unit, onOpenColab: () -> Unit) {
    // Check on arriving here and each time the owner comes back to the app.
    LifecycleResumeEffect(Unit) {
        onCheck()
        onPauseOrDispose { }
    }
    StepCard(title, null, picture = null) {
        when (check) {
            ColabCheck.Checking, ColabCheck.Idle -> {
                Text(stringResource(R.string.cb_s4_checking), style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            ColabCheck.NotYet -> InfoNote(stringResource(R.string.cb_s4_notyet), tone = NoteTone.Warning)
            ColabCheck.NoInternet -> InfoNote(stringResource(R.string.cb_s4_offline), tone = NoteTone.Warning)
            is ColabCheck.Ready -> Unit
        }
        if (check == ColabCheck.NotYet || check == ColabCheck.NoInternet) {
            PrimaryButton(stringResource(R.string.cb_check_again), onCheck, modifier = Modifier.fillMaxWidth())
            SecondaryButton(stringResource(R.string.cb_open_again), onOpenColab, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** One step: its picture, a short text, then its buttons. */
@Composable
private fun StepCard(
    title: String,
    text: String?,
    picture: (@Composable () -> Unit)?,
    actions: @Composable () -> Unit,
) {
    VokalCard(title = title) {
        if (picture != null) picture()
        if (text != null) Text(text, style = MaterialTheme.typography.bodyMedium)
        actions()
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

@Composable
private fun TokenPicture(copied: Boolean) {
    Frame {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(R.string.pic_token_masked),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Highlight {
                Icon(if (copied) VokalIcons.Check else VokalIcons.File, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun BrowserPicture() {
    Frame {
        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.pic_colab_url),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        Text(stringResource(R.string.pic_notebook_title), style = MaterialTheme.typography.titleSmall)
        repeat(2) { CellLine(widthFraction = if (it == 0) 0.85f else 0.6f) }
    }
}

@Composable
private fun CellLine(widthFraction: Float) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outline),
        )
        Box(
            Modifier
                .fillMaxWidth(widthFraction)
                .height(14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surface),
        )
    }
}

@Composable
private fun RunAllPicture() {
    Frame {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(R.string.pic_file, R.string.pic_edit, R.string.pic_view).forEach {
                Text(stringResource(it), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Highlight { Text(stringResource(R.string.pic_runtime), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold) }
            StepBadge(1)
        }
        Row(Modifier.padding(start = 60.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(R.string.pic_run_all), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.pic_ctrl_f9), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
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
