package io.github.tankimprio.voicestudio.domain.tts

/** Rules for audio files brought back from the Colab Studio (or any audio the user adds). */
object StudioFile {
    const val MAX_BYTES = 300L * 1024 * 1024

    /** The notebook names every result `vokal-studio-<time>-<voice>.wav`. */
    const val OUTPUT_PREFIX = "vokal-studio-"

    private val MIME_BY_EXTENSION = linkedMapOf(
        "wav" to "audio/wav",
        "mp3" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "aac" to "audio/aac",
        "ogg" to "audio/ogg",
        "opus" to "audio/ogg",
        "flac" to "audio/flac",
    )
    private val EXTENSION_BY_MIME = mapOf(
        "audio/wav" to "wav", "audio/x-wav" to "wav", "audio/wave" to "wav", "audio/vnd.wave" to "wav",
        "audio/mpeg" to "mp3", "audio/mp3" to "mp3", "audio/mp4" to "m4a", "audio/x-m4a" to "m4a",
        "audio/aac" to "aac", "audio/ogg" to "ogg", "audio/opus" to "opus", "audio/flac" to "flac",
        "audio/x-flac" to "flac",
    )

    /** Mime types the file picker should offer. */
    val PICKER_TYPES = arrayOf("audio/*")

    fun extensionOf(fileName: String?): String? {
        val ext = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()
        return ext.takeIf { it in MIME_BY_EXTENSION }
    }

    fun extensionForMime(mime: String?): String? = mime?.lowercase()?.let { EXTENSION_BY_MIME[it] }

    fun mimeOf(fileName: String): String = MIME_BY_EXTENSION[extensionOf(fileName)] ?: "audio/*"

    /** History label, e.g. "Studio · Bangla female", or just "Studio" for other files. */
    fun voiceName(fileName: String?): String {
        val stem = fileName?.substringBeforeLast('.').orEmpty()
        // The notebook ends file names with the voice key, e.g. `...-bn_female.wav`.
        val voice = StudioVoice.entries.sortedByDescending { it.key.length }.firstOrNull { stem.endsWith("-" + it.key) }
        return if (voice == null) "Studio" else "Studio · ${voice.label}"
    }
}
