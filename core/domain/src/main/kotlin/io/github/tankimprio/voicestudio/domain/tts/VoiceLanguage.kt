package io.github.tankimprio.voicestudio.domain.tts

/** The language a voice reads, as far as it can be known from its files. */
enum class VoiceLanguage { BANGLA, ENGLISH, OTHER }

/** A readable label for a voice file, e.g. "vits-piper-en_US-amy-low" → "Amy", English (US). */
data class VoiceDescription(val displayName: String, val language: VoiceLanguage, val region: String?)

object VoiceNaming {
    private val PIPER = Regex("""^(?:vits-)?(?:piper-)?([a-z]{2,3})_([A-Za-z]{2})-([A-Za-z0-9_]+?)(?:-(x_low|low|medium|high))?$""")
    private val GENERIC = Regex("""^vits-(?:coqui|mms|icefall|zh|melo)?-?([a-z]{2,3})(?:-(.+))?$""")

    fun describe(fileName: String): VoiceDescription {
        val base = fileName.trim()
        PIPER.matchEntire(base)?.let { m ->
            val (lang, region, speaker) = m.destructured
            return VoiceDescription(prettify(speaker), languageOf(lang), region.uppercase())
        }
        GENERIC.matchEntire(base)?.let { m ->
            val lang = m.groupValues[1]
            val rest = m.groupValues[2]
            val language = languageOf(lang)
            if (language != VoiceLanguage.OTHER) {
                val name = rest.removePrefix("custom_").removePrefix("custom-").ifBlank { "Voice" }
                return VoiceDescription(prettify(name), language, null)
            }
        }
        return VoiceDescription(base, VoiceLanguage.OTHER, null)
    }

    /**
     * The language of a voice from any of its names (user label, package folder, model file name).
     * Lets a voice keep its language after the user renames it, e.g. to "English 1".
     */
    fun languageFromNames(vararg names: String?): VoiceLanguage =
        names.asSequence()
            .filterNotNull()
            .map { describe(it.substringAfterLast('/').substringBeforeLast(".onnx")).language }
            .firstOrNull { it != VoiceLanguage.OTHER } ?: VoiceLanguage.OTHER

    fun languageOf(code: String): VoiceLanguage = when (code.lowercase()) {
        "bn", "ben" -> VoiceLanguage.BANGLA
        "en", "eng" -> VoiceLanguage.ENGLISH
        else -> VoiceLanguage.OTHER
    }

    private fun prettify(raw: String): String =
        raw.split('_', '-').filter { it.isNotBlank() }.joinToString(" ") { part ->
            part.replaceFirstChar { it.uppercaseChar() }
        }
}

/** Which script a piece of text is mainly written in, used to pick a matching voice. */
object TextLanguage {
    fun detect(text: String): VoiceLanguage {
        var bangla = 0
        var latin = 0
        for (c in text) {
            when {
                c in 'ঀ'..'৿' -> bangla++
                c in 'a'..'z' || c in 'A'..'Z' -> latin++
            }
        }
        if (bangla == 0 && latin == 0) return VoiceLanguage.OTHER
        return if (bangla >= latin) VoiceLanguage.BANGLA else VoiceLanguage.ENGLISH
    }

    /** True when the token list of a character-based voice contains Bangla letters. */
    fun tokensAreBangla(tokenLines: Sequence<String>): Boolean =
        tokenLines.take(MAX_TOKEN_LINES).any { line -> line.any { it in 'ঀ'..'৿' } }

    private const val MAX_TOKEN_LINES = 2_000
}
