package io.github.tankimprio.voicestudio.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** An imported voice file (a sherpa-onnx VITS/Piper voice package) stored in private app storage. */
@Entity(tableName = "voice_packs")
data class VoicePackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Folder name inside files/voice-packs. */
    val folder: String,
    /** Paths relative to the folder. */
    @ColumnInfo(name = "model_path") val modelPath: String,
    @ColumnInfo(name = "tokens_path") val tokensPath: String,
    @ColumnInfo(name = "lexicon_path") val lexiconPath: String?,
    @ColumnInfo(name = "espeak_data_path") val espeakDataPath: String?,
    /** Measured when the voice was loaded during import. */
    @ColumnInfo(name = "sample_rate") val sampleRate: Int,
    @ColumnInfo(name = "num_speakers") val numSpeakers: Int,
    @ColumnInfo(name = "size_bytes") val sizeBytes: Long,
    /** The personal voice this file was trained from, when the user linked one. */
    @ColumnInfo(name = "voice_profile_id") val voiceProfileId: Long?,
    @ColumnInfo(name = "imported_at") val importedAt: Long,
)

/** One finished generation, kept for the History screen. */
@Entity(tableName = "generations")
data class GenerationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    @ColumnInfo(name = "voice_pack_id") val voicePackId: Long?,
    /** Voice name at the time, so history still reads well after a voice is deleted. */
    @ColumnInfo(name = "voice_name") val voiceName: String,
    @ColumnInfo(name = "speaker_id") val speakerId: Int,
    val speed: Float,
    /** File name inside files/outputs. */
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "duration_ms") val durationMs: Long,
    @ColumnInfo(name = "sample_rate") val sampleRate: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Dao
interface SpeechDao {
    @Query("SELECT * FROM voice_packs ORDER BY imported_at DESC")
    fun observeVoicePacks(): Flow<List<VoicePackEntity>>

    @Query("SELECT * FROM voice_packs WHERE id = :id")
    suspend fun voicePack(id: Long): VoicePackEntity?

    @Insert
    suspend fun insertVoicePack(pack: VoicePackEntity): Long

    @Query("UPDATE voice_packs SET name = :name WHERE id = :id")
    suspend fun renameVoicePack(id: Long, name: String)

    @Query("UPDATE voice_packs SET voice_profile_id = :profileId WHERE id = :id")
    suspend fun linkVoicePack(id: Long, profileId: Long?)

    @Query("DELETE FROM voice_packs WHERE id = :id")
    suspend fun deleteVoicePack(id: Long)

    @Query("SELECT * FROM generations ORDER BY created_at DESC")
    fun observeGenerations(): Flow<List<GenerationEntity>>

    @Query("SELECT * FROM generations WHERE id = :id")
    suspend fun generation(id: Long): GenerationEntity?

    @Insert
    suspend fun insertGeneration(generation: GenerationEntity): Long

    @Query("DELETE FROM generations WHERE id = :id")
    suspend fun deleteGeneration(id: Long)

    @Query("UPDATE voice_packs SET voice_profile_id = NULL WHERE voice_profile_id = :profileId")
    suspend fun unlinkProfile(profileId: Long)
}
