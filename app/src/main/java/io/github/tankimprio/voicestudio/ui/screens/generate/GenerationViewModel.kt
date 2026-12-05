package io.github.tankimprio.voicestudio.ui.screens.generate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.ai.EngineException
import io.github.tankimprio.voicestudio.ai.GeneratedSpeech
import io.github.tankimprio.voicestudio.ai.SpeechGenerator
import io.github.tankimprio.voicestudio.ai.VoicePackStore
import io.github.tankimprio.voicestudio.audio.AudioPlayer
import io.github.tankimprio.voicestudio.data.SpeechChoice
import io.github.tankimprio.voicestudio.data.UserPreferencesRepository
import io.github.tankimprio.voicestudio.data.db.VoicePackEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

/** Why generation stopped without a result. */
enum class GenerationProblem { NO_TEXT, ENGINE, STORAGE }

sealed interface GenerationState {
    data object Idle : GenerationState
    data class Working(val done: Int, val total: Int) : GenerationState
    data class Done(val speech: GeneratedSpeech) : GenerationState
    data class Failed(val problem: GenerationProblem) : GenerationState
}

data class VoiceChoiceUi(
    /** null while loading. */
    val voices: List<VoicePackEntity>? = null,
    val selected: VoicePackEntity? = null,
    val speed: Float = SpeechChoice.NORMAL_SPEED,
)

class GenerationViewModel(
    private val voicePacks: VoicePackStore,
    private val speech: SpeechGenerator,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {

    val choice: StateFlow<VoiceChoiceUi> =
        combine(voicePacks.observe(), preferences.speechChoice) { voices, saved ->
            VoiceChoiceUi(
                voices = voices,
                selected = voices.firstOrNull { it.id == saved.voicePackId } ?: voices.firstOrNull(),
                speed = saved.speed,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VoiceChoiceUi())

    private val _speaker = MutableStateFlow(0)
    val speaker: StateFlow<Int> = _speaker.asStateFlow()

    private val _state = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val state: StateFlow<GenerationState> = _state.asStateFlow()

    val player = AudioPlayer()
    private var job: Job? = null

    fun selectVoice(pack: VoicePackEntity) {
        _speaker.value = 0
        viewModelScope.launch { preferences.setSpeechChoice(SpeechChoice(pack.id, choice.value.speed)) }
    }

    fun setSpeed(speed: Float) {
        val rounded = (Math.round(speed * 10f) / 10f).coerceIn(SpeechChoice.MIN_SPEED, SpeechChoice.MAX_SPEED)
        viewModelScope.launch { preferences.setSpeechChoice(SpeechChoice(choice.value.selected?.id, rounded)) }
    }

    fun setSpeaker(id: Int) {
        val max = (choice.value.selected?.numSpeakers ?: 1) - 1
        _speaker.value = id.coerceIn(0, max.coerceAtLeast(0))
    }

    fun generate(text: String) {
        val pack = choice.value.selected ?: return
        if (_state.value is GenerationState.Working) return
        if (text.none { it.isLetterOrDigit() }) {
            _state.value = GenerationState.Failed(GenerationProblem.NO_TEXT)
            return
        }
        player.stop()
        job = viewModelScope.launch {
            _state.value = GenerationState.Working(0, 1)
            _state.value = try {
                val result = speech.generate(pack, text, _speaker.value, choice.value.speed) { done, total ->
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
