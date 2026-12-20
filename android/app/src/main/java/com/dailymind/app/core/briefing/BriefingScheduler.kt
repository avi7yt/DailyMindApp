package com.dailymind.app.core.briefing

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.dailymind.app.MainActivity
import com.dailymind.app.core.datastore.AppPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps one alarm set for the next daily briefing. Follows the briefing time, the on/off switch
 * and sign-in state from preferences, so Settings changes take effect without extra calls.
 */
@Singleton
class BriefingScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: AppPreferencesRepository
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    private data class Config(val active: Boolean, val minutes: Int)

    private val configFlow = preferences.preferencesFlow
        .map { Config(it.isLoaded && it.isSignedIn && it.notificationPreferences.dailyBriefingEnabled, it.briefingMinutes) }

    /** Start following preferences. Call once from Application.onCreate. */
    fun start(scope: CoroutineScope) {
        scope.launch {
            configFlow.distinctUntilChanged().collect { apply(it) }
        }
    }

    /** Re-set the alarm, e.g. after it fired, a reboot or a time zone change. */
    suspend fun rescheduleNow() = apply(configFlow.first())

    private fun apply(config: Config) {
        val pending = alarmIntent()
        if (!config.active) {
            alarmManager.cancel(pending)
            Log.d(TAG, "Briefing off")
            return
        }
        val triggerAt = nextTrigger(config.minutes, ZoneId.systemDefault(), Instant.now())
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            // Alarm-clock alarm for the same reason as reminders: vivo-style battery managers hold
            // ordinary alarms for a frozen app until it is opened.
            val show = PendingIntent.getActivity(
                context, REQUEST_CODE, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, show), pending)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
        Log.d(TAG, "Next briefing at ${Instant.ofEpochMilli(triggerAt)}")
    }

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, BriefingAlarmReceiver::class.java).setAction(BriefingAlarmReceiver.ACTION_BRIEFING),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    companion object {
        private const val TAG = "BriefingScheduler"
        private const val REQUEST_CODE = 4_100

        /** Today at [minutes] past midnight in [zone], or tomorrow if that has passed. */
        fun nextTrigger(minutes: Int, zone: ZoneId, now: Instant): Long {
            val time = LocalTime.of(minutes / 60, minutes % 60)
            val today = ZonedDateTime.of(now.atZone(zone).toLocalDate(), time, zone)
            // 30 s slack so an alarm delivered a little early doesn't re-schedule itself for today.
            val next = if (today.toInstant().isAfter(now.plusSeconds(30))) today else today.plusDays(1)
            return next.toInstant().toEpochMilli()
        }

        /** Debug: post the briefing right away, ignoring the switch, without touching the schedule. */
        fun sendTestNow(context: Context) {
            context.sendBroadcast(
                Intent(context, BriefingAlarmReceiver::class.java)
                    .setAction(BriefingAlarmReceiver.ACTION_BRIEFING)
                    .putExtra(BriefingAlarmReceiver.EXTRA_TEST, true)
            )
        }
    }
}
