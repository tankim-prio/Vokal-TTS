package io.github.tankimprio.voicestudio.domain.script

import io.github.tankimprio.voicestudio.domain.recording.RecordingPackage

/** Speaking language of a recording. Independent of the interface language (spec section 17). */
enum class RecordingLanguage(val code: String, val wordsPerMinute: Int) {
    BANGLA("bn", wordsPerMinute = 115),
    ENGLISH("en", wordsPerMinute = 150);

    companion object {
        fun fromCode(code: String?): RecordingLanguage? = entries.firstOrNull { it.code == code }
    }
}

/** Training purpose of a passage (spec section 20, category distribution table). */
enum class PassageCategory(val key: String) {
    EVERYDAY("everyday"),
    STORY("story"),
    PRONUNCIATION("pronunciation"),
    EMOTION("emotion"),
    CONVERSATION("conversation"),
    NUMBERS("numbers"),
    SOFT_ENERGETIC("soft_energetic");

    /** Target accepted minutes of this category for a package. Totals equal the package length. */
    fun targetMinutes(pkg: RecordingPackage): Int = when (pkg) {
        RecordingPackage.ALPHA -> intArrayOf(2, 1, 1, 0, 1, 0, 0)
        RecordingPackage.BETA -> intArrayOf(3, 1, 2, 1, 1, 1, 1)
        RecordingPackage.GAMMA -> intArrayOf(6, 3, 4, 2, 2, 2, 1)
        RecordingPackage.DELTA -> intArrayOf(9, 4, 5, 4, 3, 3, 2)
        RecordingPackage.EPSILON -> intArrayOf(13, 7, 7, 7, 4, 4, 3)
    }[ordinal]

    companion object {
        fun fromKey(key: String?): PassageCategory? = entries.firstOrNull { it.key == key }
    }
}

/** What a passage is used for. Reference and evaluation passages never count toward a package. */
enum class PassageUse(val key: String) {
    SESSION("session"),
    REFERENCE("reference");

    companion object {
        fun fromKey(key: String?): PassageUse? = entries.firstOrNull { it.key == key }
    }
}

/** One original reading passage with its metadata (spec section 20, "Script metadata"). */
data class Passage(
    val id: String,
    val language: RecordingLanguage,
    val category: PassageCategory,
    val use: PassageUse,
    /** 1 = easy, 2 = medium, 3 = demanding. */
    val difficulty: Int,
    /** Short reading instruction, e.g. "Read in a calm, friendly voice". */
    val instruction: String,
    val text: String,
    val revision: Int,
) {
    val wordCount: Int get() = text.split(WHITESPACE).count { it.isNotBlank() }

    /** Rough reading time at the language's typical pace. Used only to spot incomplete readings. */
    val estimatedMillis: Long get() = wordCount * 60_000L / language.wordsPerMinute

    private companion object {
        val WHITESPACE = Regex("\\s+")
    }
}

/**
 * Curated coverage selection (spec section 21): until reliable phoneme alignment exists for
 * Bangla, the next passage comes from the category that is furthest behind its target.
 */
object PassagePicker {
    /**
     * @param acceptedMillisByCategory accepted speech already recorded per category.
     * @param usedIds passages already accepted, or skipped in this sitting.
     * @return the next passage, or null when every available passage has been used.
     */
    fun next(
        library: List<Passage>,
        pkg: RecordingPackage,
        acceptedMillisByCategory: Map<PassageCategory, Long>,
        usedIds: Set<String>,
    ): Passage? {
        val available = library.filter { it.use == PassageUse.SESSION && it.id !in usedIds }
        if (available.isEmpty()) return null
        val byCategory = available.groupBy { it.category }
        val category = byCategory.keys.maxWith(
            compareBy<PassageCategory> { remainingMillis(it, pkg, acceptedMillisByCategory) }
                .thenByDescending { it.ordinal },
        )
        return byCategory.getValue(category).minWith(compareBy<Passage> { it.difficulty }.thenBy { it.id })
    }

    fun remainingMillis(
        category: PassageCategory,
        pkg: RecordingPackage,
        acceptedMillisByCategory: Map<PassageCategory, Long>,
    ): Long = category.targetMinutes(pkg) * 60_000L - (acceptedMillisByCategory[category] ?: 0L)

    fun referencePassages(library: List<Passage>, language: RecordingLanguage): List<Passage> =
        library.filter { it.use == PassageUse.REFERENCE && it.language == language }.sortedBy { it.id }
}
