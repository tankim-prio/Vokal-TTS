package io.github.tankimprio.voicestudio.data

import android.content.res.AssetManager
import io.github.tankimprio.voicestudio.domain.script.Passage
import io.github.tankimprio.voicestudio.domain.script.PassageFormat
import io.github.tankimprio.voicestudio.domain.script.RecordingLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Loads the bundled passage library once per language (a few kilobytes of text). */
class PassageLibrary(private val assets: AssetManager) {
    private val mutex = Mutex()
    private val cache = mutableMapOf<RecordingLanguage, List<Passage>>()

    suspend fun passages(language: RecordingLanguage): List<Passage> = mutex.withLock {
        cache[language] ?: withContext(Dispatchers.IO) {
            val text = assets.open("passages/${language.code}.txt").bufferedReader(Charsets.UTF_8).use { it.readText() }
            PassageFormat.parse(language, text)
        }.also { cache[language] = it }
    }
}
