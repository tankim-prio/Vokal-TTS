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
    entities = [ProjectEntity::class, PronunciationEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class VokalDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun pronunciationDao(): PronunciationDao

    companion object {
        const val FILE_NAME = "vokal.db"

        fun create(context: Context): VokalDatabase =
            Room.databaseBuilder(context, VokalDatabase::class.java, FILE_NAME).build()
    }
}
