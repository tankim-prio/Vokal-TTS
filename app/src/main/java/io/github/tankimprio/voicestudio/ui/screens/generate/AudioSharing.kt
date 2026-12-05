package io.github.tankimprio.voicestudio.ui.screens.generate

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import io.github.tankimprio.voicestudio.domain.tts.StudioFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Sharing and saving generated speech. Only files in files/outputs can be shared. */
object AudioSharing {
    const val WAV_MIME = "audio/wav"

    fun share(context: Context, file: File, chooserTitle: String): Boolean {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(StudioFile.mimeOf(file.name))
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return try {
            context.startActivity(Intent.createChooser(send, chooserTitle))
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    /** Copies the file to a place the user picked (Storage Access Framework, no permission needed). */
    suspend fun saveTo(context: Context, file: File, target: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(target)?.use { out -> file.inputStream().use { it.copyTo(out) } } != null
        } catch (e: IOException) {
            false
        } catch (e: SecurityException) {
            false
        }
    }

    fun suggestedName(createdAt: Long, file: File): String {
        val format = java.text.SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", java.util.Locale.US)
        val extension = StudioFile.extensionOf(file.name) ?: "wav"
        return "Vokal_${format.format(java.util.Date(createdAt))}.$extension"
    }
}
