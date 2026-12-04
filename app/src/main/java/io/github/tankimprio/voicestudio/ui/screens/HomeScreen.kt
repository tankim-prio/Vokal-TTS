package io.github.tankimprio.voicestudio.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ui.components.FeatureCard
import io.github.tankimprio.voicestudio.ui.components.InfoCard
import io.github.tankimprio.voicestudio.ui.components.ScreenTitle
import io.github.tankimprio.voicestudio.ui.navigation.TopLevelDestination

private data class HomeFeature(
    @param:StringRes val title: Int,
    @param:StringRes val description: Int,
    val opens: TopLevelDestination,
)

// Most-used features first (spec section 14).
private val homeFeatures = listOf(
    HomeFeature(R.string.feature_tts_title, R.string.feature_tts_desc, TopLevelDestination.GENERATE),
    HomeFeature(R.string.feature_my_voice_title, R.string.feature_my_voice_desc, TopLevelDestination.MY_VOICES),
    HomeFeature(R.string.feature_designer_title, R.string.feature_designer_desc, TopLevelDestination.MY_VOICES),
    HomeFeature(R.string.feature_studio_title, R.string.feature_studio_desc, TopLevelDestination.PROJECTS),
    HomeFeature(R.string.feature_projects_title, R.string.feature_projects_desc, TopLevelDestination.PROJECTS),
)

@Composable
fun HomeScreen(onOpenSection: (TopLevelDestination) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenTitle(stringResource(R.string.home_welcome_title, stringResource(R.string.app_name)))
        }
        item {
            Text(
                text = stringResource(R.string.tagline),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        item {
            InfoCard(
                title = stringResource(R.string.home_intro),
                body = stringResource(R.string.home_dev_notice),
            )
        }
        item {
            Text(
                text = stringResource(R.string.home_features_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
        }
        items(homeFeatures) { feature ->
            FeatureCard(
                title = stringResource(feature.title),
                description = stringResource(feature.description),
                statusLabel = stringResource(R.string.status_planned),
                onClick = { onOpenSection(feature.opens) },
            )
        }
    }
}
