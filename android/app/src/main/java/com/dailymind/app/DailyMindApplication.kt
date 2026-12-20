package com.dailymind.app

import android.app.Application
import com.dailymind.app.core.briefing.BriefingNotifications
import com.dailymind.app.core.briefing.BriefingScheduler
import com.dailymind.app.core.notifications.ReminderNotifications
import com.dailymind.app.core.notifications.ReminderScheduler
import com.dailymind.app.core.sync.SyncScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Inject

@HiltAndroidApp
class DailyMindApplication : Application() {

    @Inject lateinit var reminderScheduler: ReminderScheduler
    @Inject lateinit var briefingScheduler: BriefingScheduler

    /** Lives as long as the process; used for app-wide background work. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        ReminderNotifications.createChannels(this)
        com.dailymind.app.core.inbox.InboxNotifications.createChannel(this)
        BriefingNotifications.createChannel(this)
        reminderScheduler.start(appScope)
        briefingScheduler.start(appScope)
        SyncScheduler.schedulePeriodic(this)
    }
}
