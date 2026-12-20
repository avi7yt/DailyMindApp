package com.dailymind.app.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.dailymind.app.MainActivity
import com.dailymind.app.R
import com.dailymind.app.core.database.ReminderEntity
import com.dailymind.app.core.database.ReminderTargetTypeEntity

/** Builds and posts reminder notifications. */
object ReminderNotifications {

    /**
     * Normal-importance channel: sound/vibration and a shade entry, but no heads-up pop-up.
     * A new id is used because Android doesn't let an app lower an existing channel's importance.
     */
    const val CHANNEL_REMINDERS = "reminders_v2"

    /** Old high-importance (pop-up) channel from the first release; deleted on startup. */
    private const val LEGACY_CHANNEL_REMINDERS = "reminders"

    const val ACTION_DONE = "com.dailymind.app.action.REMINDER_DONE"
    const val ACTION_SNOOZE = "com.dailymind.app.action.REMINDER_SNOOZE"
    const val EXTRA_REMINDER_ID = "reminder_id"

    const val SNOOZE_MINUTES = 10L

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.deleteNotificationChannel(LEGACY_CHANNEL_REMINDERS)
        val channel = NotificationChannel(
            CHANNEL_REMINDERS,
            "Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifies you at the reminder times you set for tasks and events"
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun canPost(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun notificationId(reminderId: String): Int = reminderId.hashCode()

    /**
     * @param detail second line, e.g. "Due 5:30 PM" or "Starts 4:30 PM · Room 204"
     * @param hideOnLockScreen show only a generic label while the device is locked
     */
    fun show(
        context: Context,
        reminder: ReminderEntity,
        detail: String?,
        hideOnLockScreen: Boolean
    ) {
        if (!canPost(context)) return

        val isTask = reminder.targetType == ReminderTargetTypeEntity.TASK
        val openApp = PendingIntent.getActivity(
            context,
            notificationId(reminder.id),
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val publicVersion = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_dailymind)
            .setContentTitle("DailyMind reminder")
            .setContentText(if (isTask) "You have a task reminder" else "You have an event reminder")
            .build()

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_dailymind)
            .setContentTitle(reminder.title)
            .setContentText(detail)
            .setCategory(if (isTask) NotificationCompat.CATEGORY_REMINDER else NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setWhen(reminder.snoozedUntilEpochMs ?: reminder.remindAtEpochMs)
            .setShowWhen(true)
            .setVisibility(
                if (hideOnLockScreen) NotificationCompat.VISIBILITY_PRIVATE
                else NotificationCompat.VISIBILITY_PUBLIC
            )
            .setPublicVersion(publicVersion)
            .addAction(
                0,
                if (isTask) "Mark done" else "Dismiss",
                actionIntent(context, ACTION_DONE, reminder.id)
            )
            .addAction(
                0,
                "Snooze $SNOOZE_MINUTES min",
                actionIntent(context, ACTION_SNOOZE, reminder.id)
            )
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId(reminder.id), notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the post; nothing else to do.
        }
    }

    fun cancel(context: Context, reminderId: String) {
        NotificationManagerCompat.from(context).cancel(notificationId(reminderId))
    }

    private fun actionIntent(context: Context, action: String, reminderId: String): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            notificationId(reminderId),
            Intent(context, ReminderActionReceiver::class.java)
                .setAction(action)
                // Unique data so Done/Snooze intents for different reminders never overwrite each other.
                .setData(Uri.parse("dailymind://reminder/$reminderId"))
                .putExtra(EXTRA_REMINDER_ID, reminderId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
