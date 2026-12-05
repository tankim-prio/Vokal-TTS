package io.github.tankimprio.voicestudio.ui.screens.generate

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.ai.GeneratedSpeech
import io.github.tankimprio.voicestudio.ai.StudioExchange
import io.github.tankimprio.voicestudio.ai.StudioImportException
import io.github.tankimprio.voicestudio.ai.StudioImportProblem
import io.github.tankimprio.voicestudio.ai.StudioImporter
import io.github.tankimprio.voicestudio.audio.AudioPlayer
import io.github.tankimprio.voicestudio.domain.tts.StudioJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class StudioProblem { SAVE_FAILED, OPEN_FAILED, NOT_FOUND, NOT_AUDIO, TOO_LARGE, STORAGE }

data class StudioUi(
    /** The Studio file was handed to Colab in this visit. */
    val started: Boolean = false,
    val busy: Boolean = false,
    val result: GeneratedSpeech? = null,
    val notebookSaved: Boolean = false,
    val problem: StudioProblem? = null,
)

/** Studio step 3: hand the Studio file to Colab and bring the finished audio back. */
class StudioViewModel(
    private val exchange: StudioExchange,
    private val importer: StudioImporter,
) : ViewModel() {
    private val _state = MutableStateFlow(StudioUi())
    val state: StateFlow<StudioUi> = _state.asStateFlow()
    val player = AudioPlayer()

    val canSaveToDownloads: Boolean get() = exchange.canSaveToDownloads
    val audioPermission: String get() = exchange.audioPermission
    fun canFindAudio(): Boolean = exchange.canFindAudio()

    /** Saves the Studio file into Downloads, then [onReady] opens Colab. */
    fun start(json: String, onReady: () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, problem = null) }
            val ok = exchange.saveToDownloads(StudioExchange.SLOT_JOB, StudioJob.FILE_NAME, StudioJob.MIME, json.toByteArray(Charsets.UTF_8))
            if (ok) exchange.markStarted()
            _state.update { it.copy(busy = false, started = ok, problem = if (ok) null else StudioProblem.SAVE_FAILED) }
            if (ok) onReady()
        }
    }

    /** Older Android: the user saved the Studio file with the system picker. */
    fun startedWithPicker() {
        exchange.markStarted()
        _state.update { it.copy(started = true, problem = null) }
    }

    fun saveNotebook(bytes: ByteArray?) {
        viewModelScope.launch {
            val ok = bytes != null &&
                exchange.saveToDownloads(StudioExchange.SLOT_NOTEBOOK, NOTEBOOK_FILE_NAME, "application/octet-stream", bytes)
            _state.update { it.copy(notebookSaved = ok, problem = if (ok) null else StudioProblem.SAVE_FAILED) }
        }
    }

    fun report(problem: StudioProblem) = _state.update { it.copy(problem = problem) }

    /** Looks for audio Colab downloaded since the Studio file was handed over, and adds it. */
    fun findAudio(resolver: ContentResolver, script: String, quiet: Boolean) {
        if (_state.value.busy || _state.value.result != null) return
        viewModelScope.launch {
            val found = exchange.findNewAudio()
            if (found == null) {
                if (!quiet) _state.update { it.copy(problem = StudioProblem.NOT_FOUND) }
                return@launch
            }
            if (importNow(resolver, found.uri, script)) exchange.markImported(found)
        }
    }

    /** The user picked the file themselves. */
    fun importUri(resolver: ContentResolver, uri: Uri, script: String) {
        viewModelScope.launch { importNow(resolver, uri, script) }
    }

    private suspend fun importNow(resolver: ContentResolver, uri: Uri, script: String): Boolean {
        player.stop()
        _state.update { it.copy(busy = true, problem = null) }
        return try {
            val speech = importer.import(resolver, uri, script)
            _state.update { it.copy(busy = false, result = speech) }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: StudioImportException) {
            val problem = when (e.problem) {
                StudioImportProblem.NOT_AUDIO -> StudioProblem.NOT_AUDIO
                StudioImportProblem.TOO_LARGE -> StudioProblem.TOO_LARGE
                StudioImportProblem.STORAGE -> StudioProblem.STORAGE
            }
            _state.update { it.copy(busy = false, problem = problem) }
            false
        } catch (e: Exception) {
            _state.update { it.copy(busy = false, problem = StudioProblem.STORAGE) }
            false
        }
    }

    /** Ready for the next text. The finished audio stays in History. */
    fun reset() {
        player.stop()
        _state.value = StudioUi()
    }

    fun togglePlayback(file: File): Boolean = player.toggle(file)

    override fun onCleared() {
        player.stop()
    }

    companion object {
        const val NOTEBOOK_FILE_NAME = "Vokal_Studio.ipynb"
    }
}
