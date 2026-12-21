package com.dailymind.app.debug

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

/**
 * DEBUG BUILDS ONLY. Measures how late each alarm type is delivered while the app is in the
 * background (OEM battery managers such as vivo's freezer can hold alarms back).
 *
 *   adb shell am broadcast -n com.dailymind.app.debug/com.dailymind.app.debug.AlarmProbeReceiver \
 *       -a com.dailymind.app.debug.PROBE_SCHEDULE --ei delaySec 60
 *   adb logcat -s AlarmProbe
 */
class AlarmProbeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val am = context.getSystemService(AlarmManager::class.java)
        when (intent.action) {
            ACTION_SCHEDULE -> {
                val at = System.currentTimeMillis() + intent.getIntExtra("delaySec", 60) * 1000L
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire(context, "exactAllowWhileIdle", at, 1))
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, null), fire(context, "alarmClock", at, 2))
                Log.i(TAG, "Scheduled both probes for $at (canExact=${canExact(am)})")
            }
            ACTION_FIRE -> {
                val due = intent.getLongExtra("due", 0L)
                Log.i(TAG, "FIRED mode=${intent.getStringExtra("mode")} late by ${System.currentTimeMillis() - due} ms")
            }
        }
    }

    // canScheduleExactAlarms() exists from Android 12; before that exact alarms are always allowed.
    private fun canExact(am: AlarmManager) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()

    private fun fire(context: Context, mode: String, due: Long, code: Int) = PendingIntent.getBroadcast(
        context, 9000 + code,
        Intent(context, AlarmProbeReceiver::class.java).setAction(ACTION_FIRE)
            .putExtra("mode", mode).putExtra("due", due),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    companion object {
        private const val TAG = "AlarmProbe"
        const val ACTION_SCHEDULE = "com.dailymind.app.debug.PROBE_SCHEDULE"
        const val ACTION_FIRE = "com.dailymind.app.debug.PROBE_FIRE"
    }
}
