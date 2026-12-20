package com.dailymind.app.core.notifications

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dailymind.app.core.briefing.BriefingScheduler
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Alarms are wiped on reboot and on app updates, and wall-clock alarms need re-checking
 * after time/timezone changes or when exact-alarm access is granted.
 */
@AndroidEntryPoint
class RescheduleReceiver : BroadcastReceiver() {

    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var briefingScheduler: BriefingScheduler

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED ->
                goAsyncWithTimeout {
                    scheduler.rescheduleAll()
                    briefingScheduler.rescheduleNow()
                }
        }
    }
}
