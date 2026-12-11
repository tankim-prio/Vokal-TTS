package io.github.tankimprio.voicestudio.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Where personal voice audio lives, all inside private app storage (spec section 53):
 * - recordings/<voiceId>/sessions/   accepted training sessions
 * - recordings/<voiceId>/reference/  reference clips (never counted toward a package)
 * - recordings/<voiceId>/room/       room-sound samples, one per sitting (never counted)
 * - recordings/<voiceId>/clone/      results of "Create my voice" (listening copies)
 * - consent/<voiceId>/               spoken consent, separate from training data
 * - cache/takes/                     the take being reviewed; deleted when discarded
 */
class VoiceStorage(private val filesDir: File, private val cacheDir: File) {
    private fun voiceDir(voiceId: Long) = File(filesDir, "${AppFolders.RECORDINGS}/$voiceId")

    fun sessionDir(voiceId: Long) = File(voiceDir(voiceId), "sessions")
    fun referenceDir(voiceId: Long) = File(voiceDir(voiceId), "reference")
    fun roomDir(voiceId: Long) = File(voiceDir(voiceId), "room")
    /** Results of "Create my voice": before/after cleaning, the quick-clone sample and its reference. */
    fun cloneDir(voiceId: Long) = File(voiceDir(voiceId), "clone")
    fun consentDir(voiceId: Long) = File(filesDir, "${AppFolders.CONSENT}/$voiceId")

    private val takesDir get() = File(cacheDir, "takes")

    /** A fresh temporary file for a new take. */
    fun newTakeFile(): File = File(takesDir.apply { mkdirs() }, "take-${UUID.randomUUID()}.wav")

    /** Moves a reviewed take into permanent storage and returns its new file name. */
    suspend fun keep(take: File, folder: File): String = withContext(Dispatchers.IO) {
        if (!take.isFile) throw java.io.FileNotFoundException("Take is missing")
        folder.mkdirs()
        val name = "${UUID.randomUUID()}.wav"
        val target = File(folder, name)
        if (!take.renameTo(target)) {
            take.copyTo(target, overwrite = false)
            take.delete()
        }
        name
    }

    suspend fun discard(take: File?) {
        if (take == null) return
        withContext(Dispatchers.IO) { take.delete() }
    }

    /** Leftover takes from an interrupted session; nothing in them was saved. */
    suspend fun clearTakes() = withContext(Dispatchers.IO) { takesDir.deleteRecursively() }

    /** Deletes every audio file of one voice: sessions, reference clips, room sound and consent. */
    suspend fun deleteVoice(voiceId: Long): Boolean = withContext(Dispatchers.IO) {
        val recordings = voiceDir(voiceId).let { !it.exists() || it.deleteRecursively() }
        val consent = consentDir(voiceId).let { !it.exists() || it.deleteRecursively() }
        recordings && consent
    }
}
