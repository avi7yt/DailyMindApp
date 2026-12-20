package com.dailymind.app.core.briefing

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

/** The once-a-day "your day" summary. Tapping it opens the Today tab. */
object BriefingNotifications {
    const val CHANNEL_BRIEFING = "briefing_v1"
    const val EXTRA_OPEN_TODAY = "com.dailymind.app.extra.OPEN_TODAY"
    private const val NOTIFICATION_ID = 4_101

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_BRIEFING, "Daily briefing", NotificationManager.IMPORTANCE_DEFAULT)
            .apply { description = "A summary of your day at the time you choose in Settings" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission") // checked by canPost
    fun show(context: Context, briefing: Briefing, hideOnLockScreen: Boolean) {
        if (!ReminderNotifications.canPost(context)) return
        val open = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_TODAY, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val style = NotificationCompat.InboxStyle().setBigContentTitle(briefing.title)
        briefing.lines.forEach(style::addLine)

        val publicVersion = NotificationCompat.Builder(context, CHANNEL_BRIEFING)
            .setSmallIcon(R.drawable.ic_stat_dailymind)
            .setContentTitle("Your daily briefing")
            .build()

        val notification = NotificationCompat.Builder(context, CHANNEL_BRIEFING)
            .setSmallIcon(R.drawable.ic_stat_dailymind)
            .setContentTitle(briefing.title)
            .setContentText(briefing.text)
            .apply { if (briefing.lines.isNotEmpty()) setStyle(style) }
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setVisibility(
                if (hideOnLockScreen) NotificationCompat.VISIBILITY_PRIVATE else NotificationCompat.VISIBILITY_PUBLIC
            )
            .setPublicVersion(publicVersion)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}
