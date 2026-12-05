package io.github.tankimprio.voicestudio.ai

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import io.github.tankimprio.voicestudio.domain.tts.StudioFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Audio that Colab downloaded into the phone's Downloads folder. */
data class FoundStudioAudio(val uri: Uri, val name: String, val addedAtSeconds: Long)

/**
 * Hands files between the app and the user's own Colab session through the phone's Downloads
 * folder: the Studio file goes out, the finished audio comes back. Nothing goes over the network.
 */
class StudioExchange(private val context: Context) {
    private val prefs = context.getSharedPreferences("studio_exchange", Context.MODE_PRIVATE)

    /** Android 10+ can save into Downloads without any permission. */
    val canSaveToDownloads: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    /** When the last Studio file was handed over (ms), so only newer audio is picked up. */
    val startedAt: Long get() = prefs.getLong(KEY_STARTED_AT, 0L)

    val audioPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun canFindAudio(): Boolean =
        ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED

    fun markStarted(now: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_STARTED_AT, now).apply()
    }

    /**
     * Saves [bytes] as Downloads/[name], replacing the copy this app saved last time under [slot]
     * (so the user always picks one obvious file). Returns false when it cannot be saved.
     */
    suspend fun saveToDownloads(slot: String, name: String, mime: String, bytes: ByteArray): Boolean =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext false
            try {
                deletePrevious(slot)
                val uri = insertDownload(name, mime, bytes) ?: return@withContext false
                prefs.edit().putString(slot, uri.toString()).apply()
                true
            } catch (e: Exception) {
                // IOException, SecurityException or IllegalStateException from the media store.
                false
            }
        }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun insertDownload(name: String, mime: String, bytes: ByteArray): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        val written = resolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } != null
        if (!written) {
            resolver.delete(uri, null, null)
            return null
        }
        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return uri
    }

    private fun deletePrevious(slot: String) {
        val previous = prefs.getString(slot, null) ?: return
        try {
            context.contentResolver.delete(Uri.parse(previous), null, null)
        } catch (e: Exception) {
            // Already deleted by the user, or no longer ours: a new file is saved anyway.
        }
        prefs.edit().remove(slot).apply()
    }

    /**
     * The newest `vokal-studio-*` audio added to the phone since the Studio file was handed over
     * and not imported yet. Needs [audioPermission].
     */
    suspend fun findNewAudio(): FoundStudioAudio? = withContext(Dispatchers.IO) {
        if (!canFindAudio()) return@withContext null
        val since = (startedAt / 1000) - EARLY_SECONDS
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DATE_ADDED,
        )
        try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Audio.Media.DISPLAY_NAME} LIKE ? AND ${MediaStore.Audio.Media.DATE_ADDED} >= ?",
                arrayOf(StudioFile.OUTPUT_PREFIX + "%", since.toString()),
                "${MediaStore.Audio.Media.DATE_ADDED} DESC",
            )?.use { cursor ->
                val imported = prefs.getLong(KEY_IMPORTED_ID, -1L)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    if (id == imported) return@use null
                    val name = cursor.getString(1) ?: continue
                    if (StudioFile.extensionOf(name) == null) continue
                    return@use FoundStudioAudio(
                        ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
                        name,
                        cursor.getLong(2),
                    )
                }
                null
            }
        } catch (e: SecurityException) {
            null
        }
    }

    fun markImported(audio: FoundStudioAudio) {
        prefs.edit().putLong(KEY_IMPORTED_ID, ContentUris.parseId(audio.uri)).apply()
    }

    companion object {
        const val SLOT_JOB = "job_uri"
        const val SLOT_NOTEBOOK = "notebook_uri"
        private const val KEY_STARTED_AT = "started_at"
        private const val KEY_IMPORTED_ID = "imported_id"

        /** Allows for a phone clock a little behind the download time. */
        private const val EARLY_SECONDS = 120L
    }
}
