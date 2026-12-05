package io.github.tankimprio.voicestudio.ui.screens.generate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalPage
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.vokalSavedViewModel

/** "On this phone": script, voice settings and offline generation. Only real engine controls are shown. */
@Composable
fun TextToSpeechScreen(onOpen: (String) -> Unit) {
    val viewModel = vokalSavedViewModel { app, saved -> TextToSpeechViewModel(app.userPreferences, app.database.projectDao(), saved) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val defaultProjectName = stringResource(R.string.tts_default_project_name)

    val messageText = state.message?.let { stringResource(it.textRes()) }
    LaunchedEffect(state.message) {
        if (messageText != null) {
            snackbar.showSnackbar(messageText)
            viewModel.messageShown()
        }
    }

    Box(Modifier.fillMaxSize()) {
        VokalPage(
            title = stringResource(R.string.engine_phone),
            description = stringResource(R.string.tts_phone_description),
        ) {
            ScriptEditorSection(viewModel, state, studioTags = emptyList())

            SpeechPanel(script = state.script, onOpen = onOpen)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(
                    text = stringResource(R.string.tts_save_to_project),
                    onClick = { viewModel.saveToProject(defaultProjectName) },
                    icon = VokalIcons.Folder,
                    enabled = state.script.isNotBlank(),
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = stringResource(R.string.screen_pronunciation_title),
                    onClick = { onOpen(Routes.PRONUNCIATION) },
                    icon = VokalIcons.Book,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

fun ScriptMessage.textRes(): Int = when (this) {
    ScriptMessage.IMPORTED -> R.string.tts_msg_imported
    ScriptMessage.IMPORT_TOO_LARGE -> R.string.tts_msg_too_large
    ScriptMessage.IMPORT_NOT_TEXT -> R.string.tts_msg_not_text
    ScriptMessage.IMPORT_FAILED -> R.string.tts_msg_import_failed
    ScriptMessage.SAVED_TO_PROJECT -> R.string.tts_msg_saved_project
    ScriptMessage.TOO_LONG -> R.string.tts_msg_too_long
}
