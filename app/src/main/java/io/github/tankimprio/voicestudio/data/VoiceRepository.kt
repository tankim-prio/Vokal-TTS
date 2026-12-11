package io.github.tankimprio.voicestudio.data

import androidx.room.withTransaction
import io.github.tankimprio.voicestudio.audio.RecordedTake
import io.github.tankimprio.voicestudio.data.db.RecordingTotals
import io.github.tankimprio.voicestudio.data.db.VoiceConsentEntity
import io.github.tankimprio.voicestudio.data.db.VoiceProfileEntity
import io.github.tankimprio.voicestudio.data.db.VoiceRecordingEntity
import io.github.tankimprio.voicestudio.data.db.VokalDatabase
import io.github.tankimprio.voicestudio.domain.audio.RoomSound
import io.github.tankimprio.voicestudio.domain.consent.ConsentStatement
import io.github.tankimprio.voicestudio.domain.recording.RecordingPackage
import io.github.tankimprio.voicestudio.domain.recording.RecordingProgress
import io.github.tankimprio.voicestudio.domain.script.Passage
import io.github.tankimprio.voicestudio.domain.script.PassageCategory
import io.github.tankimprio.voicestudio.domain.script.RecordingLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.File

/** A voice being recorded, with progress measured from saved recordings only. */
data class VoiceSummary(
    val id: Long,
    val name: String,
    val language: RecordingLanguage,
    val recordingPackage: RecordingPackage,
    val microphoneChecked: Boolean,
    val progress: RecordingProgress,
    val sessionCount: Int,
    val referenceCount: Int,
    val updatedAt: Long,
    /** Newest room-sound sample, or null when none was recorded. */
    val lastRoomSoundAt: Long? = null,
    /** Newest saved session, or null when none. */
    val lastSessionAt: Long? = null,
) {
    /** Whether the sessions recorded now need a fresh room-sound sample first. */
    fun roomSoundNeeded(now: Long): Boolean = RoomSound.needed(lastRoomSoundAt, lastSessionAt, now)
}

/** What has been recorded for a voice, used to choose the next passage. */
data class RecordedPassages(
    val sessionIds: Set<String>,
    val referenceIds: Set<String>,
    val acceptedMillisByCategory: Map<PassageCategory, Long>,
)

enum class SaveResult { SAVED, DUPLICATE, FILE_MISSING }

/** A saved recording file with what is needed to send it for voice creation. */
data class StoredRecording(val file: File, val passageId: String, val passageRevision: Int, val recordedAt: Long)

/** Everything one voice has recorded, for "Create my voice". */
data class VoiceRecordings(val language: RecordingLanguage, val sessions: List<StoredRecording>, val rooms: List<StoredRecording>)

private const val ROOM_PASSAGE_ID = "room"
const val VOICE_NAME_MAX = 40

private fun cleanName(name: String) = name.trim().replace(Regex("\\s+"), " ").take(VOICE_NAME_MAX)

class VoiceRepository(
    private val db: VokalDatabase,
    private val storage: VoiceStorage,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.voiceDao()

    fun observeVoices(): Flow<List<VoiceSummary>> =
        combine(dao.observeProfiles(), dao.observeTotals()) { profiles, totals ->
            profiles.mapNotNull { summarize(it, totals) }
        }

    fun observeVoice(id: Long): Flow<VoiceSummary?> = observeVoices().map { list -> list.firstOrNull { it.id == id } }

    private fun summarize(profile: VoiceProfileEntity, totals: List<RecordingTotals>): VoiceSummary? {
        val language = RecordingLanguage.fromCode(profile.language) ?: return null
        val pkg = RecordingPackage.fromStorageId(profile.packageId) ?: return null
        val sessions = totals.firstOrNull { it.profileId == profile.id && it.kind == VoiceRecordingEntity.KIND_SESSION }
        val references = totals.firstOrNull { it.profileId == profile.id && it.kind == VoiceRecordingEntity.KIND_REFERENCE }
        val room = totals.firstOrNull { it.profileId == profile.id && it.kind == VoiceRecordingEntity.KIND_ROOM }
        return VoiceSummary(
            id = profile.id,
            name = profile.name,
            language = language,
            recordingPackage = pkg,
            microphoneChecked = profile.micCheckedAt != null,
            progress = RecordingProgress(pkg, sessions?.speechMs ?: 0L),
            sessionCount = sessions?.count ?: 0,
            referenceCount = references?.count ?: 0,
            updatedAt = profile.updatedAt,
            lastRoomSoundAt = room?.lastAt,
            lastSessionAt = sessions?.lastAt,
        )
    }

    /** Creates the voice together with its consent record. The consent take is moved to the consent folder. */
    suspend fun createVoice(
        language: RecordingLanguage,
        pkg: RecordingPackage,
        statement: ConsentStatement,
        consentTake: RecordedTake,
        name: String = "",
    ): Long {
        val time = now()
        val id = dao.insertProfile(
            VoiceProfileEntity(
                name = cleanName(name),
                language = language.code,
                packageId = pkg.storageId,
                createdAt = time,
                updatedAt = time,
            ),
        )
        try {
            val fileName = storage.keep(consentTake.file, storage.consentDir(id))
            dao.insertConsent(
                VoiceConsentEntity(
                    profileId = id,
                    statement = statement.text,
                    revision = statement.revision,
                    language = statement.language.code,
                    audioFile = fileName,
                    confirmedAt = time,
                ),
            )
        } catch (e: Exception) {
            dao.deleteProfile(id)
            storage.deleteVoice(id)
            throw e
        }
        return id
    }

    suspend fun markMicrophoneChecked(id: Long) = dao.markMicrophoneChecked(id, now())

    suspend fun recordedPassages(id: Long): RecordedPassages {
        val rows = dao.recordings(id)
        val sessions = rows.filter { it.kind == VoiceRecordingEntity.KIND_SESSION }
        return RecordedPassages(
            sessionIds = sessions.map { it.passageId }.toSet(),
            referenceIds = rows.filter { it.kind == VoiceRecordingEntity.KIND_REFERENCE }.map { it.passageId }.toSet(),
            acceptedMillisByCategory = sessions
                .groupBy { PassageCategory.fromKey(it.category) }
                .mapNotNull { (category, list) -> category?.let { it to list.sumOf { r -> r.speechMs } } }
                .toMap(),
        )
    }

    /**
     * Saves a take that passed review. Exact duplicates of an earlier recording are refused
     * (spec section 19: duplicates never count).
     */
    suspend fun saveRecording(
        voiceId: Long,
        reference: Boolean,
        passage: Passage,
        take: RecordedTake,
        acceptedAfterReview: Boolean,
    ): SaveResult {
        if (!take.file.isFile) return SaveResult.FILE_MISSING
        if (dao.countWithHash(voiceId, take.sha256) > 0) {
            storage.discard(take.file)
            return SaveResult.DUPLICATE
        }
        val folder = if (reference) storage.referenceDir(voiceId) else storage.sessionDir(voiceId)
        val fileName = storage.keep(take.file, folder)
        val time = now()
        try {
            db.withTransaction {
                dao.insertRecording(
                    VoiceRecordingEntity(
                        profileId = voiceId,
                        kind = if (reference) VoiceRecordingEntity.KIND_REFERENCE else VoiceRecordingEntity.KIND_SESSION,
                        passageId = passage.id,
                        passageRevision = passage.revision,
                        category = passage.category.key,
                        fileName = fileName,
                        durationMs = take.measurements.totalMillis,
                        speechMs = take.measurements.countableSpeechMillis,
                        sampleRate = take.sampleRate,
                        outcome = if (acceptedAfterReview) {
                            VoiceRecordingEntity.OUTCOME_ACCEPTED_AFTER_REVIEW
                        } else {
                            VoiceRecordingEntity.OUTCOME_ACCEPTED
                        },
                        contentHash = take.sha256,
                        createdAt = time,
                    ),
                )
                dao.touch(voiceId, time)
            }
        } catch (e: Exception) {
            storage.discard(File(folder, fileName))
            throw e
        }
        return SaveResult.SAVED
    }

    /**
     * Saves the room-sound sample of this sitting. It is stored with the recordings but never counts
     * toward the package (speech_ms is 0) and is not checked for duplicates (silence can repeat).
     */
    suspend fun saveRoomSound(voiceId: Long, take: RecordedTake): SaveResult {
        if (!take.file.isFile) return SaveResult.FILE_MISSING
        val folder = storage.roomDir(voiceId)
        val fileName = storage.keep(take.file, folder)
        val time = now()
        try {
            db.withTransaction {
                dao.insertRecording(
                    VoiceRecordingEntity(
                        profileId = voiceId,
                        kind = VoiceRecordingEntity.KIND_ROOM,
                        passageId = ROOM_PASSAGE_ID,
                        passageRevision = 0,
                        category = ROOM_PASSAGE_ID,
                        fileName = fileName,
                        durationMs = take.measurements.totalMillis,
                        speechMs = 0,
                        sampleRate = take.sampleRate,
                        outcome = VoiceRecordingEntity.OUTCOME_ACCEPTED,
                        contentHash = take.sha256,
                        createdAt = time,
                    ),
                )
                dao.touch(voiceId, time)
            }
        } catch (e: Exception) {
            storage.discard(File(folder, fileName))
            throw e
        }
        return SaveResult.SAVED
    }

    /** Renames a voice; the name is what the user sees everywhere (My Voices, Studio, In this phone). */
    suspend fun renameVoice(id: Long, name: String) = dao.rename(id, cleanName(name), now())

    /** Number of voices, for the suggested name of a new one. */
    suspend fun voiceCount(): Int = dao.observeProfiles().first().size

    /** The voice's saved sessions and room-sound samples, oldest first; files that went missing are left out. */
    suspend fun recordingsFor(id: Long): VoiceRecordings? {
        val profile = dao.profile(id) ?: return null
        val language = RecordingLanguage.fromCode(profile.language) ?: return null
        val rows = dao.recordings(id)
        fun list(kind: String, dir: File) = rows.filter { it.kind == kind }
            .map { StoredRecording(File(dir, it.fileName), it.passageId, it.passageRevision, it.createdAt) }
            .filter { it.file.isFile }
        return VoiceRecordings(
            language,
            list(VoiceRecordingEntity.KIND_SESSION, storage.sessionDir(id)),
            list(VoiceRecordingEntity.KIND_ROOM, storage.roomDir(id)),
        )
    }

    /** Removes the voice, every recording, the consent record and its audio (spec section 57). */
    suspend fun deleteVoice(id: Long) {
        db.withTransaction {
            dao.deleteRecordings(id)
            dao.deleteConsents(id)
            dao.detachFromProjects(id)
            dao.deleteProfile(id)
        }
        storage.deleteVoice(id)
    }
}
