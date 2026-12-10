package io.github.tankimprio.voicestudio.ui.screens.accounts

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ai.ConnectProgressStore
import io.github.tankimprio.voicestudio.domain.accounts.AccountPages
import io.github.tankimprio.voicestudio.domain.accounts.ConnectProgress
import io.github.tankimprio.voicestudio.ui.appContainer
import io.github.tankimprio.voicestudio.ui.components.ConfirmDialog
import io.github.tankimprio.voicestudio.ui.components.DangerButton
import io.github.tankimprio.voicestudio.ui.components.LinkButton
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.theme.VokalTheme

enum class AccountKind(val label: Int, val letters: String, val progressKey: String) {
    KAGGLE(R.string.account_kaggle, "K", ConnectProgressStore.KAGGLE),
    HUGGING_FACE(R.string.account_hf, "HF", ConnectProgressStore.HUGGING_FACE),
    COLAB(R.string.account_colab, "Co", ConnectProgressStore.COLAB),
}

/**
 * The accounts card used on Home and in Settings: one row per service, green with "Connected" and
 * an Edit button when connected, amber "In progress" with Continue and Start over when a connection
 * was left half-way, and a Connect button otherwise.
 */
@Composable
fun AccountsCard(onOpen: (String) -> Unit, home: Boolean) {
    val container = appContainer()
    val kaggle by container.kaggleAccounts.account.collectAsStateWithLifecycle()
    val huggingFace by container.huggingFaceAccounts.account.collectAsStateWithLifecycle()
    val colab by container.colabAccount.ready.collectAsStateWithLifecycle()
    val progress by container.connectProgress.progress.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editing by rememberSaveable { mutableStateOf<AccountKind?>(null) }
    val connected = listOf(kaggle != null, huggingFace != null, colab).count { it }

    VokalCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(if (home) R.string.accounts_home_title else R.string.accounts_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            Pill(stringResource(R.string.accounts_count, connected, 3), good = connected == 3)
        }
        Text(
            stringResource(if (home) R.string.accounts_home_subtitle else R.string.accounts_settings_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AccountRow(
            kind = AccountKind.KAGGLE,
            connected = kaggle != null,
            detail = kaggle?.let { stringResource(R.string.account_as, it.username) } ?: stringResource(R.string.account_detail_kaggle),
            onConnect = { onOpen(Routes.CONNECT_KAGGLE) },
            onEdit = { editing = AccountKind.KAGGLE },
            onOpenSite = { kaggle?.let { openPage(context, AccountPages.kaggle(it.username)) } },
            progress = progress[ConnectProgressStore.KAGGLE],
            onStartOver = { container.connectProgress.clear(ConnectProgressStore.KAGGLE) },
            extra = { KaggleGpuLine() },
        )
        AccountRow(
            kind = AccountKind.HUGGING_FACE,
            connected = huggingFace != null,
            detail = huggingFace?.let { stringResource(R.string.account_as, it.username) }
                ?: stringResource(if (container.huggingFaceSignIn.available) R.string.account_detail_hf else R.string.account_detail_hf_token),
            onConnect = { onOpen(Routes.CONNECT_HUGGING_FACE) },
            onEdit = { editing = AccountKind.HUGGING_FACE },
            onOpenSite = { huggingFace?.let { openPage(context, AccountPages.huggingFace(it.username)) } },
            progress = progress[ConnectProgressStore.HUGGING_FACE],
            onStartOver = {
                container.huggingFaceSignIn.reset()
                container.connectProgress.clear(ConnectProgressStore.HUGGING_FACE)
            },
        )
        AccountRow(
            kind = AccountKind.COLAB,
            connected = colab,
            detail = stringResource(if (colab) R.string.account_detail_colab_ready else R.string.account_detail_colab),
            onConnect = { onOpen(Routes.CONNECT_COLAB) },
            onEdit = { editing = AccountKind.COLAB },
            onOpenSite = { openPage(context, AccountPages.COLAB_HOME) },
            progress = progress[ConnectProgressStore.COLAB],
            onStartOver = { container.connectProgress.clear(ConnectProgressStore.COLAB) },
            readyOnly = true,
            extra = { ColabGpuLine() },
        )
    }

    editing?.let { kind ->
        EditAccountSheet(
            kind = kind,
            detail = when (kind) {
                AccountKind.KAGGLE -> kaggle?.username?.let { stringResource(R.string.account_as, it) }
                AccountKind.HUGGING_FACE -> huggingFace?.username?.let { stringResource(R.string.account_as, it) }
                AccountKind.COLAB -> stringResource(R.string.account_detail_colab_ready)
            }.orEmpty(),
            onDismiss = { editing = null },
            onAnother = {
                editing = null
                // Another account starts from step 1.
                container.connectProgress.clear(kind.progressKey)
                if (kind == AccountKind.HUGGING_FACE) container.huggingFaceSignIn.reset()
                onOpen(kind.connectRoute())
            },
            onKeyOnly = if (kind == AccountKind.KAGGLE) {
                {
                    editing = null
                    onOpen(Routes.CONNECT_KAGGLE_KEY)
                }
            } else {
                null
            },
            onDisconnect = {
                editing = null
                container.connectProgress.clear(kind.progressKey)
                when (kind) {
                    AccountKind.KAGGLE -> container.kaggleAccounts.remove()
                    AccountKind.HUGGING_FACE -> container.huggingFaceAccounts.remove()
                    AccountKind.COLAB -> container.colabAccount.setReady(false)
                }
            },
        )
    }
}

fun AccountKind.connectRoute(): String = when (this) {
    AccountKind.KAGGLE -> Routes.CONNECT_KAGGLE
    AccountKind.HUGGING_FACE -> Routes.CONNECT_HUGGING_FACE
    AccountKind.COLAB -> Routes.CONNECT_COLAB
}

@Composable
private fun AccountRow(
    kind: AccountKind,
    connected: Boolean,
    detail: String,
    onConnect: () -> Unit,
    onEdit: () -> Unit,
    progress: ConnectProgress?,
    onStartOver: () -> Unit,
    onOpenSite: () -> Unit,
    readyOnly: Boolean = false,
    /** A line under the detail, such as this week's Kaggle GPU time. */
    extra: (@Composable () -> Unit)? = null,
) {
    val success = VokalTheme.extraColors.success
    val warning = VokalTheme.extraColors.warning
    // A connected account wins over any old half-finished attempt.
    val inProgress = if (connected) null else progress
    val name = stringResource(kind.label)
    val status = when {
        inProgress != null -> stringResource(R.string.account_in_progress, inProgress.shownStep, inProgress.total)
        !connected -> stringResource(R.string.account_not_connected)
        readyOnly -> stringResource(R.string.account_ready)
        else -> stringResource(R.string.account_connected)
    }
    val accent = when {
        connected -> success
        inProgress != null -> warning
        else -> null
    }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = accent?.copy(alpha = 0.10f) ?: MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent?.copy(alpha = 0.45f) ?: MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ServiceTile(kind)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                Pill(status, good = connected, inProgress = inProgress != null)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (connected) extra?.invoke()
            }
            when {
                connected -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SecondaryButton(stringResource(R.string.account_open), onOpenSite)
                    SecondaryButton(stringResource(R.string.account_edit), onEdit)
                }
                inProgress != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PrimaryButton(stringResource(R.string.account_continue), onConnect)
                    LinkButton(stringResource(R.string.account_start_over), onStartOver)
                }
                else -> PrimaryButton(stringResource(R.string.account_connect), onConnect)
            }
        }
    }
}

@Composable
fun ServiceTile(kind: AccountKind) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            kind.letters,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

/**
 * Small rounded status label; "good" is green with a check, "in progress" amber with a clock, so the
 * state is never shown by colour alone.
 */
@Composable
fun Pill(text: String, good: Boolean, modifier: Modifier = Modifier, inProgress: Boolean = false) {
    val success = VokalTheme.extraColors.success
    val warning = VokalTheme.extraColors.warning
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = when {
            good -> success.copy(alpha = 0.16f)
            inProgress -> warning.copy(alpha = 0.18f)
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        contentColor = when {
            good -> success
            inProgress -> warning
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (good) Icon(VokalIcons.Check, contentDescription = null, modifier = Modifier.size(14.dp))
            if (inProgress && !good) Icon(VokalIcons.Clock, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditAccountSheet(
    kind: AccountKind,
    detail: String,
    onDismiss: () -> Unit,
    onAnother: () -> Unit,
    onKeyOnly: (() -> Unit)?,
    onDisconnect: () -> Unit,
) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    val name = stringResource(kind.label)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.edit_title).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ServiceTile(kind)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    Pill(stringResource(if (kind == AccountKind.COLAB) R.string.account_ready else R.string.account_connected) + " · " + detail, good = true)
                }
            }
            SecondaryButton(stringResource(R.string.edit_another), onAnother, modifier = Modifier.fillMaxWidth())
            onKeyOnly?.let { SecondaryButton(stringResource(R.string.edit_key_only), it, modifier = Modifier.fillMaxWidth()) }
            DangerButton(stringResource(R.string.edit_disconnect), { confirm = true }, modifier = Modifier.fillMaxWidth())
            LinkButton(stringResource(R.string.action_cancel), onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally))
            Text(
                stringResource(R.string.edit_another_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (confirm) {
        ConfirmDialog(
            title = stringResource(R.string.edit_disconnect),
            message = stringResource(R.string.edit_disconnect_confirm, name),
            confirmText = stringResource(R.string.edit_disconnect),
            onConfirm = {
                confirm = false
                onDisconnect()
            },
            onDismiss = { confirm = false },
        )
    }
}

/** Settings → Accounts as its own page (from the menu): the card, then the owner's Bangla voice setup. */
@Composable
fun AccountsScreen(onOpen: (String) -> Unit) {
    VokalPage(title = stringResource(R.string.accounts_title), description = stringResource(R.string.accounts_settings_subtitle)) {
        AccountsCard(onOpen, home = false)
        BanglaSetupCard(onOpen)
    }
}

/** Shown once Hugging Face is connected: the owner's one-time Bangla voice setup. */
@Composable
fun BanglaSetupCard(onOpen: (String) -> Unit) {
    val container = appContainer()
    val huggingFace by container.huggingFaceAccounts.account.collectAsStateWithLifecycle()
    val repo by container.banglaVoice.localRepo.collectAsStateWithLifecycle()
    if (huggingFace == null) return
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.bs_card_title), style = MaterialTheme.typography.titleSmall)
            Text(
                repo?.let { stringResource(R.string.bs_card_done, it) } ?: stringResource(R.string.bs_card_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SecondaryButton(stringResource(R.string.bs_title), { onOpen(Routes.BANGLA_SETUP) }, icon = VokalIcons.Sparkle, modifier = Modifier.fillMaxWidth())
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Step-by-step building blocks shared by the connect screens
// ---------------------------------------------------------------------------------------------

/** Segmented progress bar: one segment per step. */
@Composable
fun StepBar(count: Int, current: Int) {
    val label = stringResource(R.string.connect_progress, current + 1, count)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(count) { index ->
            Box(
                Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (index <= current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}

/** The step being done now, framed in the accent colour. */
@Composable
fun CurrentStep(kind: AccountKind, title: String, text: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ServiceTile(kind)
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            }
            Text(text, style = MaterialTheme.typography.bodyMedium)
            content()
        }
    }
}

/** Every step with its state: done (green check), now, or still to come. */
@Composable
fun StepList(steps: List<String>, current: Int) {
    VokalCard {
        steps.forEachIndexed { index, title ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 32.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StepDot(index, done = index < current, now = index == current)
                Text(
                    title,
                    style = if (index == current) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                    color = if (index == current) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                when {
                    index < current -> Pill(stringResource(R.string.connect_step_done), good = true)
                    index == current -> Pill(stringResource(R.string.connect_now), good = false)
                }
            }
        }
    }
}

@Composable
private fun StepDot(index: Int, done: Boolean, now: Boolean) {
    val success = VokalTheme.extraColors.success
    val modifier = Modifier
        .size(28.dp)
        .clip(CircleShape)
    when {
        done -> Box(modifier.background(success), contentAlignment = Alignment.Center) {
            Icon(VokalIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
        now -> Box(modifier.background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
            Text("${index + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
        }
        else -> Box(modifier.border(2.dp, MaterialTheme.colorScheme.outline, CircleShape), contentAlignment = Alignment.Center) {
            Text("${index + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The green "connected" card at the end of a connect flow. */
@Composable
fun DoneCard(title: String, badge: String, lines: List<String>) {
    val success = VokalTheme.extraColors.success
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = success.copy(alpha = 0.10f)),
        border = BorderStroke(1.dp, success.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(success.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(VokalIcons.Check, contentDescription = null, tint = success, modifier = Modifier.size(34.dp))
            }
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Pill(badge, good = true)
        }
    }
    if (lines.isNotEmpty()) {
        VokalCard {
            lines.forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(VokalIcons.Check, contentDescription = null, tint = success, modifier = Modifier.size(18.dp))
                    Text(line, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** Opens a page in an in-app browser tab (keeps the user's Google sign-in), else the browser. */
fun openPage(context: Context, url: String): Boolean {
    val uri = Uri.parse(url)
    return try {
        CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, uri)
        true
    } catch (e: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }
}

/** The text on the clipboard (for the Paste buttons), read only when the user taps Paste. */
fun clipboardText(context: Context): String =
    context.getSystemService(ClipboardManager::class.java)?.primaryClip
        ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
