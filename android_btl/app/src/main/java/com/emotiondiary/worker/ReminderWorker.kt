package com.emotiondiary.worker

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.emotiondiary.R
import com.emotiondiary.ui.home.HomeActivity

/**
 * ReminderWorker — posts a daily diary reminder notification.
 *
 * Scheduled via WorkManager PeriodicWorkRequest (24h interval) in SettingsActivity.
 * Respects Android 13+ POST_NOTIFICATIONS permission check before posting.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    companion object {
        const val NOTIFICATION_ID = 1001
        const val CHANNEL_ID = "reminder_channel"
    }

    override fun doWork(): Result {
        postNotification(applicationContext)
        return Result.success()
    }

    private fun postNotification(context: Context) {
        // Android 13+ (TIRAMISU+) requires POST_NOTIFICATIONS runtime permission
        if (ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            // Permission not granted — skip silently (user will be prompted next time reminder is toggled on)
            return
        }

        val intent = Intent(context, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_diary)
            .setContentTitle(context.getString(R.string.notification_reminder_title))
            .setContentText(context.getString(R.string.notification_reminder_text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}
