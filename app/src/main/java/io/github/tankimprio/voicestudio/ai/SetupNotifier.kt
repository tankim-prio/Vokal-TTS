package io.github.tankimprio.voicestudio.ai

import android.Manifest
import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.tankimprio.voicestudio.MainActivity
import io.github.tankimprio.voicestudio.R

/**
 * Short notifications about work on Kaggle (the Bangla voice setup, a Studio job): ready, stopped,
 * or a long wait, so the app need not stay open. Only when notifications are allowed and the app is not on screen;
 * it says nothing about the voice, the account or the token.
 */
class SetupNotifier(private val context: Context) {

    fun setupFinished(success: Boolean) =
        show(if (success) R.string.bs_ready else R.string.bs_failed, if (success) R.string.bs_note_ready else R.string.bs_note_failed)

    /** A Studio job on Kaggle ended: its audio is ready, or it stopped. */
    fun studioFinished(success: Boolean) =
        show(if (success) R.string.kaggle_note_ready_title else R.string.kaggle_note_failed_title,
            if (success) R.string.kaggle_note_ready else R.string.kaggle_note_failed, id = STUDIO_ID)

    /** Kaggle has had the setup in line for ten minutes: the owner can keep waiting or use Colab. */
    fun colabOffer() = show(R.string.bs_offer_title, R.string.bs_note_offer)

    private fun show(title: Int, text: Int, id: Int = NOTIFICATION_ID) {
        if (!allowed() || appOnScreen()) return
        ensureChannel()
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(context.getString(title))
            .setContentText(context.getString(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // Permission was taken back in the meantime: nothing to show.
        }
    }

    private fun allowed(): Boolean {
        val permitted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return permitted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun appOnScreen(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.notify_channel_setup), NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    private companion object {
        const val CHANNEL = "voice_setup"
        const val NOTIFICATION_ID = 4101
        const val STUDIO_ID = 4102
    }
}
