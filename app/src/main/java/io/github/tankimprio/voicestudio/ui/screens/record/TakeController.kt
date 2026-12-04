package io.github.tankimprio.voicestudio.ui.screens.record

import io.github.tankimprio.voicestudio.audio.AudioPlayer
import io.github.tankimprio.voicestudio.audio.RecordedTake
import io.github.tankimprio.voicestudio.audio.RecordingException
import io.github.tankimprio.voicestudio.audio.WavRecorder
import io.github.tankimprio.voicestudio.data.VoiceStorage
import io.github.tankimprio.voicestudio.domain.audio.QualityReport
import io.github.tankimprio.voicestudio.domain.audio.RecordingQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/** Why a take could not be recorded, in terms the screens can explain. */
enum class TakeProblem { NO_PERMISSION, MICROPHONE_UNAVAILABLE, STORAGE_FULL, FAILED, INTERRUPTED }

/** One recording attempt, from the countdown to the measured result. */
sealed interface TakeState {
    data object Idle : TakeState
    data class Countdown(val secondsLeft: Int) : TakeState
    data class Recording(val elapsedMillis: Long, val levelDbfs: Double) : TakeState
    data class Done(val take: RecordedTake, val report: QualityReport) : TakeState
    data class Failed(val problem: TakeProblem) : TakeState
}

/**
 * Shared recording logic for the consent, microphone test, reference and session screens.
 * Countdown → record → measure → result. Unsaved takes are deleted when replaced or released.
 */
class TakeController(
    private val scope: CoroutineScope,
    private val recorder: WavRecorder,
    private val storage: VoiceStorage,
    private val maxMillis: Long,
    private val countdownSeconds: Int,
    /** Estimated reading time of what the user reads, or null when there is no passage. */
    private val expectedMillis: () -> Long?,
) {
    private val _state = MutableStateFlow<TakeState>(TakeState.Idle)
    val state: StateFlow<TakeState> = _state.asStateFlow()

    val player = AudioPlayer()
    private var job: Job? = null

    val isBusy: Boolean
        get() = _state.value is TakeState.Countdown || _state.value is TakeState.Recording

    fun hasPermission(): Boolean = recorder.hasPermission()

    fun start() {
        if (isBusy) return
        discardCurrent()
        val file = storage.newTakeFile()
        job = scope.launch {
            val attempt = this
            try {
                for (left in countdownSeconds downTo 1) {
                    _state.value = TakeState.Countdown(left)
                    delay(1_000)
                }
                _state.value = TakeState.Recording(0, SILENT)
                val take = recorder.record(file, maxMillis) { elapsed, level ->
                    if (attempt.isActive) _state.value = TakeState.Recording(elapsed, level)
                }
                val report = RecordingQuality.evaluate(take.measurements, expectedMillis())
                _state.value = TakeState.Done(take, report)
            } catch (e: CancellationException) {
                file.delete()
                throw e
            } catch (e: RecordingException) {
                file.delete()
                _state.value = TakeState.Failed(e.reason.toProblem())
            }
        }
    }

    /** Finishes the recording normally; the result is measured and shown. */
    fun stop() {
        if (_state.value is TakeState.Countdown) {
            job?.cancel()
            _state.value = TakeState.Idle
        } else {
            recorder.requestStop()
        }
    }

    /** The app was hidden: a half-finished take is thrown away and the user is told why. */
    fun interrupt() {
        player.stop()
        if (isBusy) {
            job?.cancel()
            _state.value = TakeState.Failed(TakeProblem.INTERRUPTED)
        }
    }

    /** Discards the current result and returns to the start. */
    fun reset() {
        discardCurrent()
        _state.value = TakeState.Idle
    }

    /** Called after the take file was moved to permanent storage. */
    fun markSaved() {
        player.stop()
        _state.value = TakeState.Idle
    }

    fun togglePlayback(file: File): Boolean = player.toggle(file)

    /** Stops everything and deletes any unsaved take. Call from ViewModel.onCleared. */
    fun release() {
        job?.cancel()
        discardCurrent()
        player.stop()
    }

    private fun discardCurrent() {
        player.stop()
        (_state.value as? TakeState.Done)?.take?.file?.delete()
    }

    private fun RecordingException.Reason.toProblem(): TakeProblem = when (this) {
        RecordingException.Reason.NO_PERMISSION -> TakeProblem.NO_PERMISSION
        RecordingException.Reason.MICROPHONE_UNAVAILABLE -> TakeProblem.MICROPHONE_UNAVAILABLE
        RecordingException.Reason.STORAGE_FULL -> TakeProblem.STORAGE_FULL
        RecordingException.Reason.FAILED -> TakeProblem.FAILED
    }

    private companion object {
        const val SILENT = -96.0
    }
}
