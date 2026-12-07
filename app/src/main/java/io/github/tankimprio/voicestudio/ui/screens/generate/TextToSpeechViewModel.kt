package io.github.tankimprio.voicestudio.ui.screens.generate

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tankimprio.voicestudio.data.UserPreferencesRepository
import io.github.tankimprio.voicestudio.data.db.ProjectDao
import io.github.tankimprio.voicestudio.data.db.ProjectEntity
import io.github.tankimprio.voicestudio.domain.text.InputRules
import io.github.tankimprio.voicestudio.domain.text.ScriptStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/** One-off messages the screen shows in a snackbar. */
enum class ScriptMessage { IMPORTED, IMPORT_TOO_LARGE, IMPORT_NOT_TEXT, IMPORT_FAILED, SAVED_TO_PROJECT, TOO_LONG }

data class TextToSpeechState(
    val script: String = "",
    val stats: ScriptStats = ScriptStats.of(""),
    val loaded: Boolean = false,
    val message: ScriptMessage? = null,
    val savedProjectId: Long? = null,
)

class TextToSpeechViewModel(
    private val preferences: UserPreferencesRepository,
    private val projects: ProjectDao,
    /** Keeps the text while the app is in the background; a new visit starts empty. */
    private val saved: SavedStateHandle,
    /** Studio receives its own text from projects. */
    private val studio: Boolean = false,
) : ViewModel() {

    private val _state = MutableStateFlow(TextToSpeechState())
    val state: StateFlow<TextToSpeechState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            // Text sent from a project is handed over once; otherwise the screen starts clean.
            val text = saved.get<String>(KEY_SCRIPT) ?: takeHandOver()
            saved[KEY_SCRIPT] = text
            _state.update { it.copy(script = text, stats = ScriptStats.of(text), loaded = true) }
        }
    }

    private suspend fun takeHandOver(): String {
        val text = (if (studio) preferences.studioDraft else preferences.scriptDraft).first()
        if (text.isNotEmpty()) {
            if (studio) preferences.setStudioDraft("") else preferences.setScriptDraft("")
        }
        return text
    }

    fun onScriptChange(text: String) {
        if (InputRules.script(text) != null) {
            _state.update { it.copy(message = ScriptMessage.TOO_LONG) }
            return
        }
        _state.update { it.copy(script = text, stats = ScriptStats.of(text)) }
        saved[KEY_SCRIPT] = text
    }

    fun clear() = onScriptChange("")

    /** Reads a user-chosen .txt file through the Storage Access Framework (no storage permission). */
    fun import(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { readText(resolver, uri) }
            when (result) {
                is ImportResult.Text -> {
                    if (InputRules.script(result.value) != null) {
                        _state.update { it.copy(message = ScriptMessage.IMPORT_TOO_LARGE) }
                    } else {
                        onScriptChange(result.value)
                        _state.update { it.copy(message = ScriptMessage.IMPORTED) }
                    }
                }
                is ImportResult.Failed -> _state.update { it.copy(message = result.reason) }
            }
        }
    }

    fun saveToProject(defaultName: String) {
        val script = _state.value.script
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val id = projects.insert(
                ProjectEntity(name = defaultName, script = script, createdAt = now, updatedAt = now),
            )
            _state.update { it.copy(message = ScriptMessage.SAVED_TO_PROJECT, savedProjectId = id) }
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }

    private sealed interface ImportResult {
        data class Text(val value: String) : ImportResult
        data class Failed(val reason: ScriptMessage) : ImportResult
    }

    private fun readText(resolver: ContentResolver, uri: Uri): ImportResult = try {
        resolver.openInputStream(uri)?.use { input ->
            val bytes = input.readNBytesCompat(InputRules.IMPORT_MAX_BYTES + 1)
            if (bytes.size > InputRules.IMPORT_MAX_BYTES) {
                ImportResult.Failed(ScriptMessage.IMPORT_TOO_LARGE)
            } else {
                val decoder = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                val text = decoder.decode(java.nio.ByteBuffer.wrap(bytes)).toString().removeByteOrderMark()
                ImportResult.Text(text)
            }
        } ?: ImportResult.Failed(ScriptMessage.IMPORT_FAILED)
    } catch (_: CharacterCodingException) {
        ImportResult.Failed(ScriptMessage.IMPORT_NOT_TEXT)
    } catch (_: Exception) {
        ImportResult.Failed(ScriptMessage.IMPORT_FAILED)
    }

    /** Some editors start UTF-8 files with an invisible byte-order mark; drop it. */
    private fun String.removeByteOrderMark(): String =
        if (isNotEmpty() && this[0].code == BYTE_ORDER_MARK) substring(1) else this

    private fun java.io.InputStream.readNBytesCompat(limit: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0L
        while (total < limit) {
            val read = read(buffer, 0, minOf(buffer.size.toLong(), limit - total).toInt())
            if (read < 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    private companion object {
        const val KEY_SCRIPT = "script"
        const val BYTE_ORDER_MARK = 0xFEFF
    }
}
