package io.github.tankimprio.voicestudio.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ui.components.IconTile
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.LinkButton
import io.github.tankimprio.voicestudio.ui.components.LinkRow
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.SectionLabel
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.screens.accounts.AccountsCard
import io.github.tankimprio.voicestudio.ui.screens.generate.rememberHasVoices
import io.github.tankimprio.voicestudio.ui.theme.VokalTheme

/** Home: narration first, then personal voice and original voice design, then the workspace. */
@Composable
fun HomeScreen(onOpen: (String) -> Unit) {
    VokalPage(
        eyebrow = stringResource(R.string.home_eyebrow),
        title = stringResource(R.string.home_title),
        description = stringResource(R.string.home_description),
    ) {
        AccountsCard(onOpen, home = true)

        HeroCard(onCreateNarration = { onOpen(Routes.GENERATE) })

        FeatureCard(
            icon = VokalIcons.Mic,
            title = stringResource(R.string.home_my_voice_title),
            subtitle = stringResource(R.string.home_my_voice_subtitle),
        ) {
            PrimaryButton(
                text = stringResource(R.string.home_my_voice_action),
                onClick = { onOpen(Routes.MY_VOICES) },
                icon = VokalIcons.ArrowRight,
            )
        }

        FeatureCard(
            icon = VokalIcons.Sparkle,
            title = stringResource(R.string.screen_designer_title),
            subtitle = stringResource(R.string.home_designer_subtitle),
        ) {
            SecondaryButton(
                text = stringResource(R.string.home_designer_action),
                onClick = { onOpen(Routes.VOICE_DESIGNER) },
                icon = VokalIcons.ArrowRight,
            )
        }

        SectionLabel(stringResource(R.string.home_workspace_title))
        LinkRow(VokalIcons.Mic, stringResource(R.string.nav_my_voices), stringResource(R.string.menu_voices_subtitle), { onOpen(Routes.MY_VOICES) })
        LinkRow(VokalIcons.Sliders, stringResource(R.string.screen_studio_title), stringResource(R.string.menu_studio_subtitle), { onOpen(Routes.AUDIO_STUDIO) })
        LinkRow(VokalIcons.Folder, stringResource(R.string.nav_projects), stringResource(R.string.menu_projects_subtitle), { onOpen(Routes.PROJECTS) })
        LinkRow(VokalIcons.Clock, stringResource(R.string.screen_history_title), stringResource(R.string.menu_history_subtitle), { onOpen(Routes.HISTORY) })

        val hasVoices by rememberHasVoices()
        if (hasVoices == false) {
            InfoNote(stringResource(R.string.home_engine_note))
            LinkButton(stringResource(R.string.action_open_model_manager), { onOpen(Routes.MODEL_MANAGER) })
        }
    }
}

@Composable
private fun HeroCard(onCreateNarration: () -> Unit) {
    val extra = VokalTheme.extraColors
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = extra.hero, contentColor = extra.onHero),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.home_hero_eyebrow).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = extra.onHero.copy(alpha = 0.8f),
            )
            Text(
                stringResource(R.string.home_hero_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.home_hero_body),
                style = MaterialTheme.typography.bodyMedium,
                color = extra.onHero.copy(alpha = 0.9f),
            )
            Button(
                onClick = onCreateNarration,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = extra.onHero, contentColor = extra.hero),
            ) {
                Text(stringResource(R.string.home_hero_action), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun FeatureCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    action: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(icon)
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            action()
        }
    }
}
