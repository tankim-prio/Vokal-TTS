package io.github.tankimprio.voicestudio.ui.screens.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.screens.accounts.AccountsCard

/**
 * Home: only the account connections (Kaggle, Hugging Face, Colab).
 * Everything else stays one tap away in the bottom bar and the menu.
 */
@Composable
fun HomeScreen(onOpen: (String) -> Unit) {
    VokalPage(
        eyebrow = stringResource(R.string.home_eyebrow),
        title = stringResource(R.string.home_title),
        description = stringResource(R.string.home_description),
    ) {
        AccountsCard(onOpen, home = true)
    }
}
