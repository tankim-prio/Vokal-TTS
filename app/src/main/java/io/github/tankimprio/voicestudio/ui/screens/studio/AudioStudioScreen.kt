package io.github.tankimprio.voicestudio.ui.screens.studio

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ui.components.EmptyState
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes

/** Audio Studio. Editing tools appear once there is real audio to edit; no sample waveform is faked. */
@Composable
fun AudioStudioScreen(onOpen: (String) -> Unit) {
    VokalPage(
        title = stringResource(R.string.screen_studio_title),
        description = stringResource(R.string.studio_description),
    ) {
        EmptyState(
            icon = VokalIcons.Sliders,
            title = stringResource(R.string.studio_empty_title),
            body = stringResource(R.string.studio_empty_body),
        ) {
            PrimaryButton(
                text = stringResource(R.string.home_hero_action),
                icon = VokalIcons.Waveform,
                onClick = { onOpen(Routes.GENERATE) },
            )
        }
    }
}
