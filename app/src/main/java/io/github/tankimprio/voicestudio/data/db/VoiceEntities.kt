package io.github.tankimprio.voicestudio.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * A personal voice being recorded. The voice itself (an AI profile or fine-tuned weights)
 * does not exist yet; this row only tracks the recordings collected for it.
 */
@Entity(tableName = "voice_profiles")
data class VoiceProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** User-chosen name; empty until the user names the voice. */
    val name: String,
    /** Recording language code: "bn" or "en". */
    val language: String,
    /** RecordingPackage.storageId, e.g. "min20". Older rows may hold a legacy name; see RecordingPackage.fromStorageId. */
    @ColumnInfo(name = "package_id") val packageId: String,
    /** When the microphone test was last completed; null if never. */
    @ColumnInfo(name = "mic_checked_at") val micCheckedAt: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/** Ownership consent, kept apart from the training recordings (spec section 22). */
@Entity(tableName = "voice_consents", indices = [Index(value = ["profile_id"])])
data class VoiceConsentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "profile_id") val profileId: Long,
    /** The exact statement the user was asked to read. */
    val statement: String,
    val revision: Int,
    val language: String,
    /** File name inside the consent folder. */
    @ColumnInfo(name = "audio_file") val audioFile: String,
    @ColumnInfo(name = "confirmed_at") val confirmedAt: Long,
)

/** One saved recording: a reference clip, an accepted training session or a room-sound sample. Rejected takes are never stored. */
@Entity(tableName = "voice_recordings", indices = [Index(value = ["profile_id"])])
data class VoiceRecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "profile_id") val profileId: Long,
    /** [KIND_SESSION], [KIND_REFERENCE] or [KIND_ROOM] (the room-sound sample of one sitting; speech_ms is 0). */
    val kind: String,
    @ColumnInfo(name = "passage_id") val passageId: String,
    @ColumnInfo(name = "passage_revision") val passageRevision: Int,
    /** PassageCategory key at the time of recording. */
    val category: String,
    /** File name inside the profile's folder for this kind. */
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "duration_ms") val durationMs: Long,
    /** Measured countable speech (long pauses capped). This is what counts toward the package. */
    @ColumnInfo(name = "speech_ms") val speechMs: Long,
    @ColumnInfo(name = "sample_rate") val sampleRate: Int,
    /** [OUTCOME_ACCEPTED] or [OUTCOME_ACCEPTED_AFTER_REVIEW]. */
    val outcome: String,
    /** SHA-256 of the audio samples, used to refuse exact duplicates. */
    @ColumnInfo(name = "content_hash") val contentHash: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
) {
    companion object {
        const val KIND_SESSION = "SESSION"
        const val KIND_REFERENCE = "REFERENCE"
        const val KIND_ROOM = "ROOM"
        const val OUTCOME_ACCEPTED = "ACCEPTED"
        const val OUTCOME_ACCEPTED_AFTER_REVIEW = "ACCEPTED_AFTER_REVIEW"
    }
}

/** Saved speech per profile and kind, for progress without loading every row. */
data class RecordingTotals(
    @ColumnInfo(name = "profile_id") val profileId: Long,
    val kind: String,
    @ColumnInfo(name = "speech_ms") val speechMs: Long,
    val count: Int,
    /** Newest recording of this kind. */
    @ColumnInfo(name = "last_at") val lastAt: Long,
)

@Dao
interface VoiceDao {
    @Query("SELECT * FROM voice_profiles ORDER BY updated_at DESC")
    fun observeProfiles(): Flow<List<VoiceProfileEntity>>

    @Query("SELECT * FROM voice_profiles WHERE id = :id")
    fun observeProfile(id: Long): Flow<VoiceProfileEntity?>

    @Query("SELECT * FROM voice_profiles WHERE id = :id")
    suspend fun profile(id: Long): VoiceProfileEntity?

    @Query(
        "SELECT profile_id, kind, SUM(speech_ms) AS speech_ms, COUNT(*) AS count, MAX(created_at) AS last_at " +
            "FROM voice_recordings GROUP BY profile_id, kind",
    )
    fun observeTotals(): Flow<List<RecordingTotals>>

    @Query("SELECT * FROM voice_recordings WHERE profile_id = :profileId ORDER BY created_at")
    suspend fun recordings(profileId: Long): List<VoiceRecordingEntity>

    @Query("SELECT COUNT(*) FROM voice_recordings WHERE profile_id = :profileId AND content_hash = :hash")
    suspend fun countWithHash(profileId: Long, hash: String): Int

    @Query("SELECT * FROM voice_consents WHERE profile_id = :profileId")
    suspend fun consents(profileId: Long): List<VoiceConsentEntity>

    @Insert
    suspend fun insertProfile(profile: VoiceProfileEntity): Long

    @Insert
    suspend fun insertConsent(consent: VoiceConsentEntity): Long

    @Insert
    suspend fun insertRecording(recording: VoiceRecordingEntity): Long

    @Query("UPDATE voice_profiles SET mic_checked_at = :at, updated_at = :at WHERE id = :id")
    suspend fun markMicrophoneChecked(id: Long, at: Long)

    @Query("UPDATE voice_profiles SET updated_at = :at WHERE id = :id")
    suspend fun touch(id: Long, at: Long)

    @Query("UPDATE voice_profiles SET name = :name, updated_at = :at WHERE id = :id")
    suspend fun rename(id: Long, name: String, at: Long)

    @Query("DELETE FROM voice_recordings WHERE profile_id = :profileId")
    suspend fun deleteRecordings(profileId: Long)

    @Query("DELETE FROM voice_consents WHERE profile_id = :profileId")
    suspend fun deleteConsents(profileId: Long)

    @Query("DELETE FROM voice_profiles WHERE id = :id")
    suspend fun deleteProfile(id: Long)

    @Query("UPDATE projects SET voice_id = NULL WHERE voice_id = :id")
    suspend fun detachFromProjects(id: Long)
}
