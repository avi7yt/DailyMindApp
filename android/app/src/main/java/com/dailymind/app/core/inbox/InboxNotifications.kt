package com.dailymind.app.core.inbox

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.dailymind.app.MainActivity
import com.dailymind.app.R
import com.dailymind.app.core.notifications.ReminderNotifications

/** "New tasks found" alert, posted when a capture finishes while the app is in the background. */
object InboxNotifications {
    const val CHANNEL_INBOX = "inbox_v1"
    const val EXTRA_OPEN_INBOX = "com.dailymind.app.extra.OPEN_INBOX"
    private const val NOTIFICATION_ID = 4_201

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_INBOX, "New tasks found", NotificationManager.IMPORTANCE_DEFAULT)
            .apply { description = "When DailyMind finds tasks or events in text you shared" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission") // checked by canPost
    fun showFound(context: Context, count: Int) {
        if (count <= 0 || !ReminderNotifications.canPost(context)) return
        val open = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_INBOX, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = if (count == 1) "1 suggestion is ready to review" else "$count suggestions are ready to review"
        val notification = NotificationCompat.Builder(context, CHANNEL_INBOX)
            .setSmallIcon(R.drawable.ic_stat_dailymind)
            .setContentTitle("New tasks found")
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}
