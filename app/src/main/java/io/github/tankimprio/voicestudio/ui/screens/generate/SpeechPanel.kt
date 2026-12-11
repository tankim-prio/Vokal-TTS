package io.github.tankimprio.voicestudio.ui.screens.generate

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ai.VoiceItem
import io.github.tankimprio.voicestudio.data.SpeechChoice
import io.github.tankimprio.voicestudio.domain.tts.DeliveryScript
import io.github.tankimprio.voicestudio.domain.tts.StudioFile
import io.github.tankimprio.voicestudio.domain.tts.StudioTags
import io.github.tankimprio.voicestudio.domain.tts.TextLanguage
import io.github.tankimprio.voicestudio.domain.tts.VoiceLanguage
import io.github.tankimprio.voicestudio.ui.components.InfoNote
import io.github.tankimprio.voicestudio.ui.components.NoteTone
import io.github.tankimprio.voicestudio.ui.components.OptionCard
import io.github.tankimprio.voicestudio.ui.components.PrimaryButton
import io.github.tankimprio.voicestudio.ui.components.SecondaryButton
import io.github.tankimprio.voicestudio.ui.components.VokalCard
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons
import io.github.tankimprio.voicestudio.ui.navigation.Routes
import io.github.tankimprio.voicestudio.ui.screens.record.ListenButton
import io.github.tankimprio.voicestudio.ui.screens.record.minutesSeconds
import io.github.tankimprio.voicestudio.ui.vokalSavedViewModel
import kotlinx.coroutines.launch

/** Voice choice, speed, Generate with real progress, and the finished audio (play, save, share). */
@Composable
fun SpeechPanel(script: String, onOpen: (String) -> Unit) {
    val viewModel = generationViewModel()
    val choice by viewModel.choice.collectAsStateWithLifecycle()
    val speaker by viewModel.speaker.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playing by viewModel.player.playing.collectAsStateWithLifecycle()

    VokalCard(title = stringResource(R.string.tts_voice_settings_title)) {
        val voices = choice.voices
        when {
            voices == null -> Unit
            voices.isEmpty() -> {
                InfoNote(stringResource(R.string.speech_no_voice))
                PrimaryButton(
                    text = stringResource(R.string.voice_import_action),
                    icon = VokalIcons.Download,
                    onClick = { onOpen(Routes.MODEL_MANAGER) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            else -> {
                val textLanguage = TextLanguage.detect(DeliveryScript.plainText(script))
                LaunchedEffect(textLanguage, voices.size) { viewModel.matchLanguage(textLanguage) }
                voices.forEach { item ->
                    OptionCard(
                        title = item.title,
                        subtitle = voiceSubtitle(item),
                        selected = choice.selected?.pack?.id == item.pack.id,
                        onSelect = { viewModel.selectVoice(item) },
                    )
                }
                val selected = choice.selected
                if (selected != null && textLanguage != VoiceLanguage.OTHER &&
                    selected.language != VoiceLanguage.OTHER && selected.language != textLanguage
                ) {
                    InfoNote(
                        stringResource(
                            R.string.speech_language_mismatch,
                            stringResource(textLanguage.labelRes()),
                            stringResource(selected.language.labelRes()),
                        ),
                        tone = NoteTone.Warning,
                    )
                }
                if (selected != null && selected.pack.numSpeakers > 1) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.voice_speaker_of, speaker + 1, selected.pack.numSpeakers),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryButton(text = "−", onClick = { viewModel.setSpeaker(speaker - 1) }, enabled = speaker > 0)
                        SecondaryButton(
                            text = "+",
                            onClick = { viewModel.setSpeaker(speaker + 1) },
                            enabled = speaker < selected.pack.numSpeakers - 1,
                        )
                    }
                }
                val speedLabel = stringResource(R.string.speech_speed, choice.speed)
                Text(speedLabel, style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = choice.speed,
                    onValueChange = viewModel::setSpeed,
                    valueRange = SpeechChoice.MIN_SPEED..SpeechChoice.MAX_SPEED,
                    steps = 14,
                    modifier = Modifier.semantics { contentDescription = speedLabel },
                )
                val expressionLabel = stringResource(
                    R.string.speech_expressiveness,
                    stringResource(
                        when {
                            choice.expressiveness < 0.5f -> R.string.expressiveness_calm
                            choice.expressiveness > 0.8f -> R.string.expressiveness_lively
                            else -> R.string.expressiveness_natural
                        },
                    ),
                )
                Text(expressionLabel, style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = choice.expressiveness,
                    onValueChange = viewModel::setExpressiveness,
                    valueRange = SpeechChoice.MIN_EXPRESSIVENESS..SpeechChoice.MAX_EXPRESSIVENESS,
                    modifier = Modifier.semantics { contentDescription = expressionLabel },
                )
            }
        }

        when (val s = state) {
            is GenerationState.Working -> {
                val fraction = if (s.total == 0) 0f else s.done.toFloat() / s.total
                val label = stringResource(R.string.speech_progress, s.done, s.total)
                Text(label, style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = label },
                )
                SecondaryButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = viewModel::cancel,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            else -> PrimaryButton(
                text = stringResource(R.string.tts_generate),
                onClick = { viewModel.generate(script) },
                icon = VokalIcons.Sparkle,
                enabled = choice.selected != null && script.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        (state as? GenerationState.Failed)?.let {
            InfoNote(stringResource(it.problem.messageRes()), tone = NoteTone.Warning)
        }
    }

    (state as? GenerationState.Done)?.let { done ->
        if (done.speech.ignoredTags.isNotEmpty()) {
            InfoNote(
                stringResource(R.string.speech_tags_ignored, done.speech.ignoredTags.joinToString(" ")),
                tone = NoteTone.Warning,
            )
            if (done.speech.ignoredTags.any { StudioTags.isStudioTag(it) }) {
                InfoNote(stringResource(R.string.speech_tags_try_studio))
            }
        }
        GeneratedAudioCard(
            file = done.speech.file,
            durationMillis = done.speech.generation.durationMs,
            createdAt = done.speech.generation.createdAt,
            playing = playing == done.speech.file,
            onPlay = { viewModel.togglePlayback(done.speech.file) },
        )
        PrimaryButton(
            text = stringResource(R.string.action_done),
            onClick = {
                viewModel.player.stop()
                onOpen(Routes.GENERATE)
            },
            icon = VokalIcons.Check,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** One shared instance for phone and Studio mode, so the latest audio shows in both. */
@Composable
fun generationViewModel(): GenerationViewModel = vokalSavedViewModel(key = "speech") { app, saved ->
    GenerationViewModel(app.voicePacks, app.speech, app.userPreferences, saved)
}

/** Listen, save to the phone and share. Used after generating and in History. */
@Composable
fun GeneratedAudioCard(
    file: java.io.File,
    durationMillis: Long,
    createdAt: Long,
    playing: Boolean,
    onPlay: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val chooserTitle = stringResource(R.string.action_share)
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(StudioFile.mimeOf(file.name))) { uri ->
        if (uri != null) scope.launch { AudioSharing.saveTo(context, file, uri) }
    }
    VokalCard(title = stringResource(R.string.speech_result_title)) {
        Text(
            stringResource(R.string.speech_result_length, minutesSeconds(durationMillis)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ListenButton(playing = playing, onClick = onPlay, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            SecondaryButton(
                text = stringResource(R.string.action_save_to_phone),
                icon = VokalIcons.Download,
                onClick = { saveLauncher.launch(AudioSharing.suggestedName(createdAt, file)) },
                modifier = Modifier.weight(1f),
            )
            SecondaryButton(
                text = stringResource(R.string.action_share),
                icon = VokalIcons.Share,
                onClick = { AudioSharing.share(context, file, chooserTitle) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

fun VoiceLanguage.labelRes(): Int = when (this) {
    VoiceLanguage.BANGLA -> R.string.language_bangla
    VoiceLanguage.ENGLISH -> R.string.language_english
    VoiceLanguage.OTHER -> R.string.voice_language_other
}

@Composable
private fun voiceSubtitle(item: VoiceItem): String {
    val language = stringResource(item.language.labelRes())
    val where = item.region?.let { " ($it)" }.orEmpty()
    val speakers = if (item.pack.numSpeakers > 1) {
        stringResource(R.string.voice_speakers_count, item.pack.numSpeakers)
    } else {
        stringResource(R.string.voice_single_speaker)
    }
    if (item.pack.voiceProfileId != null) return stringResource(R.string.voice_mine_subtitle, language)
    return "$language$where · $speakers"
}
