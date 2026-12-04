package io.github.tankimprio.voicestudio.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Real facts about this phone — used by Diagnostics, Model Manager and Storage. Never invented. */
data class DeviceSnapshot(
    val manufacturer: String,
    val model: String,
    val androidRelease: String,
    val sdkInt: Int,
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val freeStorageBytes: Long,
    val totalStorageBytes: Long,
    val supportedAbis: List<String>,
)

/** Real space used by this app, measured on the device, grouped as on the Storage screen. */
data class AppStorageUsage(
    val recordings: Long,
    val models: Long,
    val generatedAudio: Long,
    val projectsAndSettings: Long,
    val temporaryFiles: Long,
) {
    val total: Long get() = recordings + models + generatedAudio + projectsAndSettings + temporaryFiles
}

class DeviceInfoProvider(private val context: Context) {

    suspend fun snapshot(): DeviceSnapshot = withContext(Dispatchers.IO) {
        val activityManager = context.getSystemService(ActivityManager::class.java)
        val memory = ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
        val stat = StatFs(context.filesDir.absolutePath)
        DeviceSnapshot(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            totalRamBytes = memory.totalMem,
            availableRamBytes = memory.availMem,
            freeStorageBytes = stat.availableBytes,
            totalStorageBytes = stat.totalBytes,
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
        )
    }

    suspend fun storageUsage(): AppStorageUsage = withContext(Dispatchers.IO) {
        val files = context.filesDir
        val dataDir = files.parentFile
        AppStorageUsage(
            recordings = sizeOf(File(files, AppFolders.RECORDINGS)) + sizeOf(File(files, AppFolders.CONSENT)),
            models = sizeOf(File(files, AppFolders.MODELS)),
            generatedAudio = sizeOf(File(files, AppFolders.GENERATED)),
            projectsAndSettings = sizeOf(context.getDatabasePath(DATABASE_PROBE).parentFile) +
                sizeOf(File(files, "datastore")) +
                (dataDir?.let { sizeOf(File(it, "shared_prefs")) } ?: 0L),
            temporaryFiles = sizeOf(context.cacheDir),
        )
    }

    /** Deletes only the cache folder. Recordings, models and projects are never touched here. */
    suspend fun clearTemporaryFiles(): Boolean = withContext(Dispatchers.IO) {
        context.cacheDir.listFiles()?.all { it.deleteRecursively() } ?: true
    }

    private fun sizeOf(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private companion object {
        const val DATABASE_PROBE = "probe.db"
    }
}

/** Folder names inside private app storage. Created by the features that use them. */
object AppFolders {
    /** Personal voice recordings: one folder per voice, with sessions/ and reference/ inside. */
    const val RECORDINGS = "recordings"

    /** Spoken consent statements, kept apart from training recordings. */
    const val CONSENT = "consent"
    const val MODELS = "models"
    const val GENERATED = "generated"
}
