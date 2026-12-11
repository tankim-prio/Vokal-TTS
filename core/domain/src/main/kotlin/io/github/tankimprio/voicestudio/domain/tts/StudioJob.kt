package io.github.tankimprio.voicestudio.domain.tts

import io.github.tankimprio.voicestudio.domain.accounts.HuggingFace

/** The voices of the Colab Studio notebook. Keys must match `VOICES` in studio/vokal_studio.py. */
enum class StudioVoice(val key: String, val language: VoiceLanguage, val label: String) {
    BANGLA_FEMALE("bn_female", VoiceLanguage.BANGLA, "Bangla female"),
    BANGLA_MALE("bn_male", VoiceLanguage.BANGLA, "Bangla male"),
    ENGLISH_US("en_us", VoiceLanguage.ENGLISH, "English (US)"),
    ENGLISH_US_MINE("en_us_mine", VoiceLanguage.ENGLISH, "English (US), my voice sample"),
    ENGLISH_INDIAN_FEMALE("en_in_female", VoiceLanguage.ENGLISH, "English (Indian) female"),
    ENGLISH_INDIAN_MALE("en_in_male", VoiceLanguage.ENGLISH, "English (Indian) male"),
    ;

    /** US English uses Chatterbox-Turbo; Bangla uses IndicF5 (sounds in the same voice); Indian English svara-TTS. */
    val usesSoundTags: Boolean get() = this != ENGLISH_INDIAN_FEMALE && this != ENGLISH_INDIAN_MALE

    /** Tags this voice can perform, from [StudioTags]. */
    val supportedTags: List<String>
        get() = when (this) {
            ENGLISH_US, ENGLISH_US_MINE -> StudioTags.ENGLISH
            BANGLA_FEMALE, BANGLA_MALE -> StudioTags.BANGLA
            ENGLISH_INDIAN_FEMALE, ENGLISH_INDIAN_MALE -> StudioTags.SVARA
        }

    companion object {
        fun fromKey(key: String?): StudioVoice? = entries.firstOrNull { it.key == key }

        /** The first voice to suggest for text in [language]. */
        fun suggestedFor(language: VoiceLanguage): StudioVoice =
            if (language == VoiceLanguage.ENGLISH) ENGLISH_US else BANGLA_FEMALE
    }
}

/**
 * The small "Studio file" the app saves and the notebook reads, so the user never edits code in
 * Colab. Plain JSON: `{"app":"vokal-tts","version":1,"voice":"bn_female","own_voice_confirmed":false,"text":"…"}`.
 */
object StudioJob {
    const val VERSION = 1
    const val MIME = "application/json"
    const val FILE_NAME = "vokal-studio-file.json"

    /** "best" checks every sentence and keeps the clearest take; "fast" makes one take. */
    const val QUALITY_BEST = "best"
    const val QUALITY_FAST = "fast"

    fun toJson(
        text: String,
        voice: StudioVoice,
        ownVoiceConfirmed: Boolean = false,
        quality: String? = null,
        jobId: String? = null,
        banglaRepo: String? = null,
    ): String =
        buildString {
            append("{\"app\":\"vokal-tts\",\"version\":").append(VERSION)
            append(",\"voice\":").append(quote(voice.key))
            append(",\"own_voice_confirmed\":").append(ownVoiceConfirmed && voice == StudioVoice.ENGLISH_US_MINE)
            if (quality != null) append(",\"quality\":").append(quote(quality))
            if (jobId != null) append(",\"job_id\":").append(quote(jobId))
            // The owner's copy of the Bangla voice, only for the Bangla voices and only in the safe shape.
            if (voice.language == VoiceLanguage.BANGLA && HuggingFace.isRepoId(banglaRepo)) {
                append(",\"bangla_repo\":").append(quote(banglaRepo!!))
            }
            append(",\"text\":").append(quote(text))
            append("}")
        }

    /**
     * Adds the user's own Bangla voice (quick clone in their private dataset) to a job for Kaggle only:
     * it carries the Hugging Face token, so it never goes into the Studio file saved for Colab.
     */
    fun withOwnBangla(json: String, voice: StudioVoice, dataset: String?, token: String?): String {
        if (voice.language != VoiceLanguage.BANGLA || !HuggingFace.isRepoId(dataset) || token.isNullOrBlank()) return json
        require(json.endsWith("}"))
        return json.dropLast(1) + ",\"own_bangla\":{\"repo\":" + quote(dataset!!) + ",\"token\":" + quote(token.trim()) + "}}"
    }

    /** A JSON string literal; non-ASCII text (Bangla) is kept as UTF-8. */
    fun quote(value: String): String = buildString(value.length + 2) {
        append('"')
        for (ch in value) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                else -> if (ch < ' ' || ch == ' ' || ch == ' ') {
                    append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    append(ch)
                }
            }
        }
        append('"')
    }
}
