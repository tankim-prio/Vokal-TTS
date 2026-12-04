package io.github.tankimprio.voicestudio.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.domain.recording.RecordingPackage
import io.github.tankimprio.voicestudio.ui.components.InfoCard
import io.github.tankimprio.voicestudio.ui.components.ScreenTitle

@Composable
private fun ScrollableScreen(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

/** Honest placeholder: explains that no AI engine is installed instead of failing silently (spec section 14). */
@Composable
fun GenerateScreen() {
    ScrollableScreen {
        ScreenTitle(stringResource(R.string.generate_title))
        InfoCard(
            title = stringResource(R.string.generate_not_ready_title),
            body = stringResource(R.string.generate_not_ready_body),
        )
    }
}

@StringRes
private fun RecordingPackage.nameRes(): Int = when (this) {
    RecordingPackage.ALPHA -> R.string.package_alpha
    RecordingPackage.BETA -> R.string.package_beta
    RecordingPackage.GAMMA -> R.string.package_gamma
    RecordingPackage.DELTA -> R.string.package_delta
}

/** Empty voice library + the real package rules from :core:domain. */
@Composable
fun MyVoicesScreen() {
    val sessionSeconds = RecordingPackage.TYPICAL_SESSION_SECONDS
    ScrollableScreen {
        ScreenTitle(stringResource(R.string.nav_my_voices))
        InfoCard(
            title = stringResource(R.string.my_voices_empty_title),
            body = stringResource(R.string.my_voices_empty_body),
        ) {
            RecordingPackage.ordered.forEach { pkg ->
                HorizontalDivider()
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    Text(
                        text = "${pkg.symbol}  ${stringResource(pkg.nameRes())}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = pluralStringResource(R.plurals.package_minutes, pkg.targetMinutes, pkg.targetMinutes),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    val sessions = pkg.estimatedSessions(sessionSeconds)
                    Text(
                        text = pluralStringResource(R.plurals.package_sessions, sessions, sessions, sessionSeconds),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider()
            Text(
                text = stringResource(R.string.package_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ProjectsScreen() {
    ScrollableScreen {
        ScreenTitle(stringResource(R.string.nav_projects))
        InfoCard(
            title = stringResource(R.string.projects_empty_title),
            body = stringResource(R.string.projects_empty_body),
        )
    }
}
