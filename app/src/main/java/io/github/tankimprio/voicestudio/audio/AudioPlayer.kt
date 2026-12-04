package io.github.tankimprio.voicestudio.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.IOException

/** Plays a local recording so the user can listen before saving. One file at a time. */
class AudioPlayer {
    private var player: MediaPlayer? = null
    private val _playing = MutableStateFlow<File?>(null)

    /** The file being played, or null. */
    val playing: StateFlow<File?> = _playing.asStateFlow()

    /** @return false when the file cannot be played. */
    fun play(file: File): Boolean {
        stop()
        val mediaPlayer = MediaPlayer()
        return try {
            mediaPlayer.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            mediaPlayer.setDataSource(file.absolutePath)
            mediaPlayer.setOnCompletionListener { stop() }
            mediaPlayer.prepare()
            mediaPlayer.start()
            player = mediaPlayer
            _playing.value = file
            true
        } catch (e: IOException) {
            mediaPlayer.release()
            false
        } catch (e: IllegalStateException) {
            mediaPlayer.release()
            false
        }
    }

    fun toggle(file: File): Boolean = if (_playing.value == file) {
        stop()
        true
    } else {
        play(file)
    }

    fun stop() {
        player?.let {
            runCatching { if (it.isPlaying) it.stop() }
            it.release()
        }
        player = null
        _playing.value = null
    }
}
