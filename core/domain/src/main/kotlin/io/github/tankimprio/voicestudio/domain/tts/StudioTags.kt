package io.github.tankimprio.voicestudio.domain.tts

/**
 * Expression tags that only the free Colab "Studio" voices can perform (studio/vokal_studio.py).
 * The phone voices skip them. Names and aliases must match the notebook.
 */
object StudioTags {
    val EMOTIONS = listOf("happy", "sad", "angry", "fear", "surprised", "disgust")
    val STYLES = listOf("clear", "formal", "chat", "whisper", "dramatic", "sarcastic", "narration")
    val SOUNDS = listOf("laugh", "chuckle", "sigh", "gasp", "cough", "groan", "sniff", "shush", "clear throat", "crying")

    /** Every Studio voice: a thinking "umm…" or a short breathing pause. */
    val FILLERS = listOf("hmm", "breath")

    /**
     * Bangla studio voices (IndicF5 engine): every emotion and style except sarcasm, and every sound
     * (made in the same voice). Must match BANGLA_TAGS and BANGLA_SOUNDS in the notebook.
     */
    val BANGLA = EMOTIONS + listOf("clear", "formal", "chat", "whisper", "dramatic", "narration") + SOUNDS + FILLERS

    /** Indian English studio voices (svara-TTS): emotion and style at the end of each sentence. */
    val SVARA = listOf("happy", "sad", "angry", "fear", "surprised", "disgust", "clear", "formal", "chat") + FILLERS

    /** US English studio voice (Chatterbox-Turbo): sounds and a few emotions, inline. */
    val ENGLISH = listOf(
        "happy", "angry", "fear", "surprised", "laugh", "chuckle", "sigh", "gasp", "cough",
        "groan", "sniff", "shush", "clear throat", "crying", "whisper", "dramatic", "sarcastic", "narration",
    ) + FILLERS

    private val ALIASES = mapOf(
        "anger" to "angry", "mad" to "angry", "scared" to "fear", "afraid" to "fear", "fearful" to "fear",
        "surprise" to "surprised", "disgusted" to "disgust", "whispering" to "whisper", "whispers" to "whisper",
        "laughs" to "laugh", "laughing" to "laugh", "chuckles" to "chuckle", "sighs" to "sigh", "gasps" to "gasp",
        "coughs" to "cough", "cry" to "crying", "cries" to "crying", "sniffs" to "sniff", "groans" to "groan",
        "casual" to "chat", "confused" to "hmm", "thinking" to "hmm", "um" to "hmm", "uh" to "hmm",
        "breathe" to "breath", "breathing" to "breath", "inhale" to "breath",
    )
    private val WHITESPACE = Regex("""\s+""")

    /** The tag's studio name, `neutral`, or null when it is not a studio tag. */
    fun canonical(raw: String): String? {
        val tag = raw.trim().trim('[', ']').trim().lowercase().replace(WHITESPACE, " ")
        val name = ALIASES[tag] ?: tag
        return name.takeIf { it == "neutral" || it in EMOTIONS || it in STYLES || it in SOUNDS || it in FILLERS }
    }

    fun isStudioTag(raw: String): Boolean = canonical(raw) != null

    /** Tags shown as buttons in Studio mode, most useful first. */
    fun buttonsFor(language: VoiceLanguage): List<String> = when (language) {
        VoiceLanguage.ENGLISH -> listOf("happy", "angry", "surprised", "whisper", "laugh", "chuckle", "sigh", "gasp", "hmm", "breath")
        else -> listOf(
            "happy", "sad", "angry", "fear", "surprised", "whisper", "laugh", "crying", "sigh", "gasp",
            "narration", "hmm", "breath",
        )
    }

    /** Which studio tags in [script] the chosen Studio voice will skip. */
    fun unsupported(script: String, voice: StudioVoice): List<String> = unsupported(script, voice.supportedTags)

    /** Which studio tags in [script] the chosen language's usual studio voice will skip. */
    fun unsupported(script: String, language: VoiceLanguage): List<String> =
        unsupported(script, if (language == VoiceLanguage.ENGLISH) ENGLISH else BANGLA)

    private fun unsupported(script: String, supported: List<String>): List<String> {
        return Regex("""\[([^\[\]]{1,24})]""").findAll(script)
            .mapNotNull { canonical(it.groupValues[1]) }
            .filter { it != "neutral" && it !in supported }
            .distinct()
            .map { "[$it]" }
            .toList()
    }
}
