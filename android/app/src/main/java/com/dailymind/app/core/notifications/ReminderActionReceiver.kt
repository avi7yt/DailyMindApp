package com.dailymind.app.core.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dailymind.app.core.database.DailyMindDao
import com.dailymind.app.core.database.ReminderStatusEntity
import com.dailymind.app.core.sync.SyncScheduler
import com.dailymind.app.data.repository.ProductivityRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** Handles the "Mark done" / "Dismiss" and "Snooze" buttons on a reminder notification. */
@AndroidEntryPoint
class ReminderActionReceiver : BroadcastReceiver() {

    @Inject lateinit var dao: DailyMindDao
    @Inject lateinit var repository: ProductivityRepository

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(ReminderNotifications.EXTRA_REMINDER_ID) ?: return
        val appContext = context.applicationContext
        ReminderNotifications.cancel(appContext, reminderId)

        goAsyncWithTimeout {
            when (intent.action) {
                ReminderNotifications.ACTION_DONE -> {
                    repository.updateReminderStatus(reminderId, ReminderStatusEntity.COMPLETED)
                    dao.getReminder(reminderId)?.taskId?.let { repository.markTaskCompleted(it) }
                }
                ReminderNotifications.ACTION_SNOOZE -> {
                    val until = System.currentTimeMillis() + ReminderNotifications.SNOOZE_MINUTES * 60_000L
                    // The scheduler sees the SNOOZED row and sets a new alarm automatically.
                    repository.updateReminderStatus(reminderId, ReminderStatusEntity.SNOOZED, until)
                }
            }
        }
        SyncScheduler.syncSoon(appContext)
    }
}
