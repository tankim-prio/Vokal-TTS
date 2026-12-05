package io.github.tankimprio.voicestudio.ui.screens.generate

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.ai.EngineException
import io.github.tankimprio.voicestudio.ai.GeneratedSpeech
import io.github.tankimprio.voicestudio.ai.SpeechGenerator
import io.github.tankimprio.voicestudio.ai.StudioImportException
import io.github.tankimprio.voicestudio.ai.StudioImportProblem
import io.github.tankimprio.voicestudio.ai.StudioImporter
import io.github.tankimprio.voicestudio.ai.VoiceItem
import io.github.tankimprio.voicestudio.ai.VoicePackStore
import io.github.tankimprio.voicestudio.audio.AudioPlayer
import io.github.tankimprio.voicestudio.data.SpeechChoice
import io.github.tankimprio.voicestudio.data.UserPreferencesRepository
import io.github.tankimprio.voicestudio.domain.tts.DeliveryScript
import io.github.tankimprio.voicestudio.domain.tts.VoiceLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

/** Why generation stopped without a result. */
enum class GenerationProblem { NO_TEXT, ENGINE, STORAGE, NOT_AUDIO, TOO_LARGE }

sealed interface GenerationState {
    data object Idle : GenerationState
    data class Working(val done: Int, val total: Int) : GenerationState
    data class Done(val speech: GeneratedSpeech) : GenerationState
    data class Failed(val problem: GenerationProblem) : GenerationState
}

data class VoiceChoiceUi(
    /** null while loading. */
    val voices: List<VoiceItem>? = null,
    val selected: VoiceItem? = null,
    val speed: Float = SpeechChoice.NORMAL_SPEED,
    val expressiveness: Float = SpeechChoice.DEFAULT_EXPRESSIVENESS,
)

class GenerationViewModel(
    private val voicePacks: VoicePackStore,
    private val speech: SpeechGenerator,
    private val studio: StudioImporter,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {

    val choice: StateFlow<VoiceChoiceUi> =
        combine(voicePacks.observeItems(), preferences.speechChoice) { voices, saved ->
            VoiceChoiceUi(
                voices = voices,
                selected = voices.firstOrNull { it.pack.id == saved.voicePackId } ?: voices.firstOrNull(),
                speed = saved.speed,
                expressiveness = saved.expressiveness,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VoiceChoiceUi())

    private val _speaker = MutableStateFlow(0)
    val speaker: StateFlow<Int> = _speaker.asStateFlow()

    private val _state = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val state: StateFlow<GenerationState> = _state.asStateFlow()

    val player = AudioPlayer()
    private var job: Job? = null

    init {
        // Show the most recent audio again after the app was closed in the background.
        viewModelScope.launch {
            val latest = speech.observeHistory().first().firstOrNull() ?: return@launch
            val file = speech.fileOf(latest)
            if (_state.value == GenerationState.Idle && file.isFile) {
                _state.value = GenerationState.Done(GeneratedSpeech(latest, file))
            }
        }
    }

    fun selectVoice(item: VoiceItem) {
        _speaker.value = 0
        save { it.copy(voicePackId = item.pack.id) }
    }

    fun setSpeed(speed: Float) {
        val rounded = (Math.round(speed * 10f) / 10f).coerceIn(SpeechChoice.MIN_SPEED, SpeechChoice.MAX_SPEED)
        save { it.copy(speed = rounded) }
    }

    fun setExpressiveness(value: Float) {
        val rounded = (Math.round(value * 20f) / 20f)
            .coerceIn(SpeechChoice.MIN_EXPRESSIVENESS, SpeechChoice.MAX_EXPRESSIVENESS)
        save { it.copy(expressiveness = rounded) }
    }

    /**
     * Picks a voice that reads the text's language when the current one does not, so Bangla text
     * is never sent to an English voice by accident. Does nothing when no matching voice exists.
     */
    fun matchLanguage(textLanguage: VoiceLanguage) {
        if (textLanguage == VoiceLanguage.OTHER) return
        val current = choice.value
        val selected = current.selected ?: return
        if (selected.language == textLanguage) return
        val match = current.voices.orEmpty().firstOrNull { it.language == textLanguage } ?: return
        selectVoice(match)
    }

    private fun save(change: (SpeechChoice) -> SpeechChoice) {
        val c = choice.value
        val now = SpeechChoice(c.selected?.pack?.id, c.speed, c.expressiveness)
        viewModelScope.launch { preferences.setSpeechChoice(change(now)) }
    }

    fun setSpeaker(id: Int) {
        val max = (choice.value.selected?.pack?.numSpeakers ?: 1) - 1
        _speaker.value = id.coerceIn(0, max.coerceAtLeast(0))
    }

    fun generate(text: String) {
        val pack = choice.value.selected?.pack ?: return
        if (_state.value is GenerationState.Working) return
        if (DeliveryScript.plainText(text).none { it.isLetterOrDigit() }) {
            _state.value = GenerationState.Failed(GenerationProblem.NO_TEXT)
            return
        }
        player.stop()
        job = viewModelScope.launch {
            _state.value = GenerationState.Working(0, 1)
            _state.value = try {
                val c = choice.value
                val result = speech.generate(pack, text, _speaker.value, c.speed, c.expressiveness) { done, total ->
                    _state.value = GenerationState.Working(done, total)
                }
                GenerationState.Done(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: EngineException) {
                GenerationState.Failed(GenerationProblem.ENGINE)
            } catch (e: Exception) {
                GenerationState.Failed(GenerationProblem.STORAGE)
            }
        }
    }

    /** Adds audio made in the Colab Studio to the History and shows it as the latest result. */
    fun importStudioAudio(resolver: ContentResolver, uri: Uri, script: String) {
        if (_state.value is GenerationState.Working) return
        player.stop()
        job = viewModelScope.launch {
            _state.value = GenerationState.Working(0, 1)
            _state.value = try {
                GenerationState.Done(studio.import(resolver, uri, script))
            } catch (e: CancellationException) {
                throw e
            } catch (e: StudioImportException) {
                GenerationState.Failed(
                    when (e.problem) {
                        StudioImportProblem.NOT_AUDIO -> GenerationProblem.NOT_AUDIO
                        StudioImportProblem.TOO_LARGE -> GenerationProblem.TOO_LARGE
                        StudioImportProblem.STORAGE -> GenerationProblem.STORAGE
                    },
                )
            } catch (e: Exception) {
                GenerationState.Failed(GenerationProblem.STORAGE)
            }
        }
    }

    /** Stops after the current sentence; nothing half-finished is kept. */
    fun cancel() {
        job?.cancel()
        _state.value = GenerationState.Idle
    }

    fun togglePlayback(file: File): Boolean = player.toggle(file)

    override fun onCleared() {
        player.stop()
    }
}
