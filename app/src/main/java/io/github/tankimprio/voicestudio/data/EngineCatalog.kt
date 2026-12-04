package io.github.tankimprio.voicestudio.data

import androidx.annotation.StringRes
import io.github.tankimprio.voicestudio.R

/** What is genuinely known about a fact today. The UI shows this — never an invented value. */
enum class FactStatus { VERIFIED, NOT_VERIFIED, NOT_TESTED, NOT_AVAILABLE }

data class EngineFact(@param:StringRes val label: Int, @param:StringRes val value: Int?, val status: FactStatus)

/**
 * AI voice engine candidates. Nothing is installed or downloadable yet; facts come from the
 * project's model licence register and stay "not verified" until checked on real devices.
 */
data class EngineCandidate(
    val id: String,
    val name: String,
    @param:StringRes val language: Int,
    @param:StringRes val purpose: Int,
    val installed: Boolean,
    val facts: List<EngineFact>,
)

object EngineCatalog {
    val candidates: List<EngineCandidate> = listOf(
        EngineCandidate(
            id = "qwen3-tts",
            name = "Qwen3-TTS",
            language = R.string.language_english,
            purpose = R.string.engine_purpose_english,
            installed = false,
            facts = listOf(
                EngineFact(R.string.fact_licence, R.string.value_apache_2, FactStatus.NOT_VERIFIED),
                EngineFact(R.string.fact_languages, R.string.value_qwen_languages, FactStatus.NOT_VERIFIED),
                EngineFact(R.string.fact_model_size, null, FactStatus.NOT_TESTED),
                EngineFact(R.string.fact_runtime, null, FactStatus.NOT_TESTED),
                EngineFact(R.string.fact_memory, null, FactStatus.NOT_TESTED),
                EngineFact(R.string.fact_checksum, null, FactStatus.NOT_AVAILABLE),
            ),
        ),
        EngineCandidate(
            id = "indicf5",
            name = "IndicF5",
            language = R.string.language_bangla,
            purpose = R.string.engine_purpose_bangla,
            installed = false,
            facts = listOf(
                EngineFact(R.string.fact_licence, R.string.value_mit, FactStatus.NOT_VERIFIED),
                EngineFact(R.string.fact_commercial, null, FactStatus.NOT_VERIFIED),
                EngineFact(R.string.fact_model_size, null, FactStatus.NOT_TESTED),
                EngineFact(R.string.fact_runtime, null, FactStatus.NOT_TESTED),
                EngineFact(R.string.fact_memory, null, FactStatus.NOT_TESTED),
                EngineFact(R.string.fact_checksum, null, FactStatus.NOT_AVAILABLE),
            ),
        ),
    )

    fun find(id: String?): EngineCandidate? = candidates.firstOrNull { it.id == id }

    /** True once at least one real engine is installed and verified. */
    val anyInstalled: Boolean get() = candidates.any { it.installed }
}
