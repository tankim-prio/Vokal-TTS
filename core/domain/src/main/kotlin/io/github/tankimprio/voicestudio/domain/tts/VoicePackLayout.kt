package io.github.tankimprio.voicestudio.domain.tts

/**
 * Finds the parts of an imported voice package (a sherpa-onnx VITS/Piper voice):
 * one `.onnx` model, `tokens.txt`, optionally `lexicon.txt`, and usually an `espeak-ng-data` folder.
 * Packages are often wrapped in a single top folder; that is handled.
 */
data class VoicePackLayout(
    val model: String,
    val tokens: String,
    val lexicon: String?,
    /** Folder containing espeak-ng phoneme data, or null for character-based voices. */
    val espeakDataDir: String?,
)

sealed interface LayoutResult {
    data class Found(val layout: VoicePackLayout) : LayoutResult
    data object NoModel : LayoutResult
    data object SeveralModels : LayoutResult
    data object NoTokens : LayoutResult
}

object VoicePackDetector {
    const val ESPEAK_DIR = "espeak-ng-data"

    /** @param files relative paths of every regular file in the extracted package, using '/' separators. */
    fun detect(files: List<String>): LayoutResult {
        val models = files.filter { it.endsWith(".onnx", ignoreCase = true) && !it.contains("$ESPEAK_DIR/") }
        if (models.isEmpty()) return LayoutResult.NoModel
        if (models.size > 1) return LayoutResult.SeveralModels
        val model = models.single()
        val base = model.substringBeforeLast('/', "")
        fun inBase(name: String) = if (base.isEmpty()) name else "$base/$name"
        val tokens = files.firstOrNull { it == inBase("tokens.txt") }
            ?: files.singleOrNull { it.substringAfterLast('/') == "tokens.txt" }
            ?: return LayoutResult.NoTokens
        val lexicon = files.firstOrNull { it == inBase("lexicon.txt") }
        val espeak = files.firstOrNull { "/$ESPEAK_DIR/" in "/$it" }?.let { path ->
            val rooted = "/$path"
            val prefix = rooted.substring(0, rooted.indexOf("/$ESPEAK_DIR/")).trimStart('/')
            if (prefix.isEmpty()) ESPEAK_DIR else "$prefix/$ESPEAK_DIR"
        }
        return LayoutResult.Found(VoicePackLayout(model, tokens, lexicon, espeak))
    }
}

/** Protects extraction against "zip slip" (entries that try to escape the target folder). */
object ArchivePaths {
    /** Returns a clean relative path, or null when the entry is unsafe or should be skipped. */
    fun safeRelative(entryName: String): String? {
        val normalized = entryName.replace('\\', '/')
        if (normalized.isEmpty() || normalized.endsWith('/') || normalized.contains(':')) return null
        val parts = normalized.split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.isEmpty() || parts.any { it == ".." }) return null
        if (parts.any { it == "__MACOSX" || it == ".DS_Store" }) return null
        return parts.joinToString("/")
    }
}
