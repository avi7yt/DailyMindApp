package com.dailymind.app.core.notifications

import com.dailymind.app.core.time.DueLabels
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dailymind.app.core.database.DailyMindDao
import com.dailymind.app.core.database.ReminderStatusEntity
import com.dailymind.app.core.database.ReminderTargetTypeEntity
import com.dailymind.app.core.database.TaskStatusEntity
import com.dailymind.app.core.datastore.AppPreferencesRepository
import com.dailymind.app.core.sync.SyncScheduler
import com.dailymind.app.data.repository.ProductivityRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

/** Fired by AlarmManager at a reminder's time: shows the notification and marks it TRIGGERED. */
@AndroidEntryPoint
class ReminderAlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var dao: DailyMindDao
    @Inject lateinit var repository: ProductivityRepository
    @Inject lateinit var preferences: AppPreferencesRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val reminderId = intent.getStringExtra(ReminderNotifications.EXTRA_REMINDER_ID) ?: return
        val appContext = context.applicationContext

        goAsyncWithTimeout {
            val reminder = dao.getReminder(reminderId) ?: return@goAsyncWithTimeout
            val fireAt = reminder.fireAtEpochMs() ?: return@goAsyncWithTimeout
            // Stale alarm (reminder was moved later after this alarm was set): ignore.
            if (fireAt > System.currentTimeMillis() + EARLY_TOLERANCE_MS) return@goAsyncWithTimeout

            val prefs = preferences.preferencesFlow.first()
            val zone = runCatching { ZoneId.of(prefs.timezone) }.getOrElse { ZoneId.systemDefault() }

            val detail: String?
            var skip = false
            if (reminder.targetType == ReminderTargetTypeEntity.TASK && reminder.taskId != null) {
                val task = dao.getTaskWithRelations(reminder.taskId)?.task
                // Don't nag about work that is already finished or deleted.
                skip = task == null || task.deletedAtEpochMs != null ||
                    task.status == TaskStatusEntity.COMPLETED || task.status == TaskStatusEntity.CANCELLED
                detail = task?.dueAtEpochMs?.let { "Due ${DueLabels.format(it, zone)}" }
            } else if (reminder.eventId != null) {
                val event = dao.getEventWithReminders(reminder.eventId)?.event
                // Done or cancelled events don't need a reminder any more.
                skip = event == null || event.deletedAtEpochMs != null || !event.isActive
                detail = event?.let {
                    val starts = if (it.isAllDay) "All day" else "Starts ${formatTime(it.startsAtEpochMs, zone)}"
                    listOfNotNull(starts, it.location?.takeIf(String::isNotBlank)).joinToString(" · ")
                }
            } else {
                detail = null
            }

            if (!skip && prefs.notificationPreferences.deadlineAlertsEnabled) {
                ReminderNotifications.show(
                    appContext,
                    reminder,
                    detail,
                    hideOnLockScreen = prefs.notificationPreferences.hideSensitiveLockScreen
                )
            }
            // Local write first; the server update is retried by the sync job if it doesn't finish here.
            repository.updateReminderStatus(reminderId, ReminderStatusEntity.TRIGGERED)
        }
        SyncScheduler.syncSoon(appContext)
    }

    private fun formatTime(epochMs: Long, zone: ZoneId): String {
        val time = Instant.ofEpochMilli(epochMs).atZone(zone)
        val today = Instant.now().atZone(zone).toLocalDate()
        val pattern = if (time.toLocalDate() == today) "h:mm a" else "EEE d MMM, h:mm a"
        return time.format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
    }

    companion object {
        const val ACTION_FIRE = "com.dailymind.app.action.REMINDER_FIRE"
        private const val EARLY_TOLERANCE_MS = 60_000L
    }
}
