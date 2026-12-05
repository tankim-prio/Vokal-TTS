package io.github.tankimprio.voicestudio.data.db

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** A narration project: a script and the voice chosen for it. */
@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val script: String,
    /** Saved voice profile id; null until voices exist. */
    @ColumnInfo(name = "voice_id") val voiceId: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/** A user-preferred reading for a difficult word or name. */
@Entity(
    tableName = "pronunciations",
    indices = [Index(value = ["term_key"], unique = true)],
)
data class PronunciationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val term: String,
    /** Lower-case, trimmed term used for uniqueness. */
    @ColumnInfo(name = "term_key") val termKey: String,
    val reading: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updated_at DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun get(id: Long): ProjectEntity?

    @Insert
    suspend fun insert(project: ProjectEntity): Long

    @Update
    suspend fun update(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface PronunciationDao {
    @Query("SELECT * FROM pronunciations ORDER BY term COLLATE NOCASE")
    fun observeAll(): Flow<List<PronunciationEntity>>

    @Insert
    suspend fun insert(entry: PronunciationEntity): Long

    @Query("DELETE FROM pronunciations WHERE id = :id")
    suspend fun delete(id: Long)
}

/**
 * Local database. Version history must only grow, with a migration for every change,
 * so user data survives app updates.
 */
@Database(
    entities = [
        ProjectEntity::class,
        PronunciationEntity::class,
        VoiceProfileEntity::class,
        VoiceConsentEntity::class,
        VoiceRecordingEntity::class,
        VoicePackEntity::class,
        GenerationEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class VokalDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun pronunciationDao(): PronunciationDao
    abstract fun voiceDao(): VoiceDao
    abstract fun speechDao(): SpeechDao

    companion object {
        const val FILE_NAME = "vokal.db"

        fun create(context: Context): VokalDatabase =
            Room.databaseBuilder(context, VokalDatabase::class.java, FILE_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}

/**
 * Adds the personal-voice tables. The SQL must match what Room generates for the entities;
 * MigrationSqlTest compares it with the exported schema on every cloud build.
 */
object Migrations {
    val CREATE_VOICE_PROFILES =
        "CREATE TABLE IF NOT EXISTS `voice_profiles` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`name` TEXT NOT NULL, `language` TEXT NOT NULL, `package_id` TEXT NOT NULL, " +
            "`mic_checked_at` INTEGER, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL)"
    val CREATE_VOICE_CONSENTS =
        "CREATE TABLE IF NOT EXISTS `voice_consents` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`profile_id` INTEGER NOT NULL, `statement` TEXT NOT NULL, `revision` INTEGER NOT NULL, " +
            "`language` TEXT NOT NULL, `audio_file` TEXT NOT NULL, `confirmed_at` INTEGER NOT NULL)"
    val CREATE_VOICE_CONSENTS_INDEX =
        "CREATE INDEX IF NOT EXISTS `index_voice_consents_profile_id` ON `voice_consents` (`profile_id`)"
    val CREATE_VOICE_RECORDINGS =
        "CREATE TABLE IF NOT EXISTS `voice_recordings` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`profile_id` INTEGER NOT NULL, `kind` TEXT NOT NULL, `passage_id` TEXT NOT NULL, " +
            "`passage_revision` INTEGER NOT NULL, `category` TEXT NOT NULL, `file_name` TEXT NOT NULL, " +
            "`duration_ms` INTEGER NOT NULL, `speech_ms` INTEGER NOT NULL, `sample_rate` INTEGER NOT NULL, " +
            "`outcome` TEXT NOT NULL, `content_hash` TEXT NOT NULL, `created_at` INTEGER NOT NULL)"
    val CREATE_VOICE_RECORDINGS_INDEX =
        "CREATE INDEX IF NOT EXISTS `index_voice_recordings_profile_id` ON `voice_recordings` (`profile_id`)"

    val CREATE_VOICE_PACKS =
        "CREATE TABLE IF NOT EXISTS `voice_packs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`name` TEXT NOT NULL, `folder` TEXT NOT NULL, `model_path` TEXT NOT NULL, `tokens_path` TEXT NOT NULL, " +
            "`lexicon_path` TEXT, `espeak_data_path` TEXT, `sample_rate` INTEGER NOT NULL, " +
            "`num_speakers` INTEGER NOT NULL, `size_bytes` INTEGER NOT NULL, `voice_profile_id` INTEGER, " +
            "`imported_at` INTEGER NOT NULL)"
    val CREATE_GENERATIONS =
        "CREATE TABLE IF NOT EXISTS `generations` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`text` TEXT NOT NULL, `voice_pack_id` INTEGER, `voice_name` TEXT NOT NULL, " +
            "`speaker_id` INTEGER NOT NULL, `speed` REAL NOT NULL, `file_name` TEXT NOT NULL, " +
            "`duration_ms` INTEGER NOT NULL, `sample_rate` INTEGER NOT NULL, `created_at` INTEGER NOT NULL)"

    val VERSION_3 = listOf(CREATE_VOICE_PACKS, CREATE_GENERATIONS)

    val VERSION_2 = listOf(
        CREATE_VOICE_PROFILES,
        CREATE_VOICE_CONSENTS,
        CREATE_VOICE_CONSENTS_INDEX,
        CREATE_VOICE_RECORDINGS,
        CREATE_VOICE_RECORDINGS_INDEX,
    )
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        Migrations.VERSION_2.forEach(db::execSQL)
    }
}

/** Adds imported voice files and generation history. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        Migrations.VERSION_3.forEach(db::execSQL)
    }
}
