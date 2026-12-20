package com.dailymind.app.core.briefing

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import com.dailymind.app.core.database.DailyMindDao
import com.dailymind.app.core.datastore.AppPreferencesRepository
import com.dailymind.app.core.inbox.InboxRepository
import com.dailymind.app.core.notifications.goAsyncWithTimeout
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZonedDateTime
import javax.inject.Inject

/** Fires at the briefing time: builds the summary from local data, posts it, sets tomorrow's alarm. */
@AndroidEntryPoint
class BriefingAlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var dao: DailyMindDao
    @Inject lateinit var preferences: AppPreferencesRepository
    @Inject lateinit var inbox: InboxRepository
    @Inject lateinit var scheduler: BriefingScheduler

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_BRIEFING) return
        val appContext = context.applicationContext
        val isTest = intent.getBooleanExtra(EXTRA_TEST, false)

        goAsyncWithTimeout {
            val prefs = preferences.preferencesFlow.first()
            val wanted = prefs.isSignedIn && prefs.notificationPreferences.dailyBriefingEnabled
            if (isTest || wanted) {
                val events = dao.observeEventsWithReminders().first().map { it.event }
                val tasks = dao.observeTasksWithRelations().first().map { it.task }
                // Inbox suggestions live on the server: include the count only if it comes back quickly.
                val pendingReview = if (inbox.hasSession()) {
                    withTimeoutOrNull(3_000) {
                        runCatching {
                            inbox.list().sumOf { item -> item.extractions.count { it.reviewStatus == "PENDING_REVIEW" } }
                        }.getOrNull()
                    } ?: 0
                } else 0

                val briefing = BriefingBuilder.build(
                    events = events,
                    tasks = tasks,
                    pendingReview = pendingReview,
                    now = ZonedDateTime.now(),
                    is24Hour = DateFormat.is24HourFormat(appContext)
                )
                BriefingNotifications.show(appContext, briefing, prefs.notificationPreferences.hideSensitiveLockScreen)
            }
            if (!isTest) scheduler.rescheduleNow()
        }
    }

    companion object {
        const val ACTION_BRIEFING = "com.dailymind.app.action.DAILY_BRIEFING"
        const val EXTRA_TEST = "test"
    }
}
