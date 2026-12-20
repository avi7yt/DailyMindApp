package com.dailymind.app.core.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import com.dailymind.app.MainActivity
import com.dailymind.app.core.database.DailyMindDao
import com.dailymind.app.core.database.ReminderEntity
import com.dailymind.app.core.database.ReminderStatusEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps Android alarms in step with the reminders table.
 *
 * Instead of every create/edit/delete/sync path scheduling alarms itself, the scheduler
 * watches the table and reconciles: active future reminders get an alarm, everything else
 * gets its alarm cancelled. AlarmManager can't list alarms, so the ids we scheduled are
 * remembered in SharedPreferences.
 */
@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: DailyMindDao
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val store = context.getSharedPreferences("reminder_alarms", Context.MODE_PRIVATE)
    private val mutex = Mutex()

    /** Start watching the database. Call once from Application.onCreate. */
    fun start(scope: CoroutineScope) {
        scope.launch {
            dao.observeReminders().collectLatest { reconcile(it) }
        }
    }

    /** One-shot reconcile, e.g. after boot, a time change or a permission change. */
    suspend fun rescheduleAll() {
        reconcile(dao.observeReminders().first())
    }

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    private suspend fun reconcile(reminders: List<ReminderEntity>) = mutex.withLock {
        val now = System.currentTimeMillis()
        val desired = reminders.mapNotNull { reminder ->
            reminder.fireAtEpochMs()
                ?.takeIf { it >= now - MISSED_GRACE_MS }
                ?.let { reminder.id to it }
        }.toMap()

        val previouslyScheduled = store.getStringSet(KEY_IDS, emptySet()).orEmpty()
        (previouslyScheduled - desired.keys).forEach { cancelAlarm(it) }
        desired.forEach { (id, fireAt) -> setAlarm(id, maxOf(fireAt, now)) }

        store.edit().putStringSet(KEY_IDS, desired.keys).apply()
        Log.d(TAG, "Reconciled: ${desired.size} alarm(s) scheduled")
    }

    private fun setAlarm(reminderId: String, triggerAtMs: Long) {
        val pending = alarmIntent(reminderId, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        if (canScheduleExact()) {
            // setAlarmClock, not setExactAndAllowWhileIdle: OEM battery managers (measured on vivo's
            // "fast_freezer") hold ordinary exact alarms for a frozen background app until it is
            // opened, but always deliver alarm-clock alarms on time. Side effect: Android shows an
            // alarm icon in the status bar for the next reminder. See debug AlarmProbeReceiver.
            val showIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtMs, showIntent), pending)
        } else {
            // Without "Alarms & reminders" access Android may delay this by several minutes.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pending)
        }
    }

    private fun cancelAlarm(reminderId: String) {
        alarmIntent(reminderId, PendingIntent.FLAG_NO_CREATE)?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
    }

    private fun alarmIntent(reminderId: String, flag: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            Intent(context, ReminderAlarmReceiver::class.java)
                .setAction(ReminderAlarmReceiver.ACTION_FIRE)
                .setData(Uri.parse("dailymind://reminder/$reminderId"))
                .putExtra(ReminderNotifications.EXTRA_REMINDER_ID, reminderId),
            flag or PendingIntent.FLAG_IMMUTABLE
        )

    companion object {
        private const val TAG = "ReminderScheduler"
        private const val KEY_IDS = "scheduled_ids"

        /** Reminders missed while the phone was off still fire if they are at most this old. */
        const val MISSED_GRACE_MS = 24 * 60 * 60 * 1000L
    }
}

/** When this reminder should fire next, or null if it is not active. */
fun ReminderEntity.fireAtEpochMs(): Long? {
    if (deletedAtEpochMs != null) return null
    return when (status) {
        ReminderStatusEntity.SCHEDULED -> remindAtEpochMs
        ReminderStatusEntity.SNOOZED -> snoozedUntilEpochMs ?: remindAtEpochMs
        ReminderStatusEntity.TRIGGERED,
        ReminderStatusEntity.COMPLETED,
        ReminderStatusEntity.CANCELLED -> null
    }
}
