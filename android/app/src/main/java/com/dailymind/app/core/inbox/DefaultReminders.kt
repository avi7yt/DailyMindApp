package com.dailymind.app.core.inbox

import com.dailymind.app.data.repository.NewReminderDraft

/**
 * Reminders DailyMind adds to items the AI created (Inbox suggestions and Assistant changes).
 * Times in the past are skipped.
 */
object DefaultReminders {
    private const val MINUTE_MS = 60_000L
    private const val DAY_MS = 24 * 60 * MINUTE_MS
    private const val NINE_AM_OFFSET_MS = 9 * 60 * MINUTE_MS
    private const val END_OF_DAY_OFFSET_MS = (23 * 60 + 59) * MINUTE_MS

    /** All-day events (e.g. an exam day): 09:00 the day before. Timed events: 30 minutes before. */
    fun forEvent(start: Long, allDay: Boolean, nowMs: Long): NewReminderDraft? {
        val at = if (allDay) start + NINE_AM_OFFSET_MS - DAY_MS else start - 30 * MINUTE_MS
        return if (at > nowMs) NewReminderDraft(remindAtEpochMs = at, minutesBefore = if (allDay) null else 30) else null
    }

    /**
     * Timed tasks: an hour before. Date-only tasks (stored as 23:59 local): 09:00 that morning.
     * A "reminder" item fires at its own time.
     */
    fun forTask(due: Long?, dateOnly: Boolean, isReminder: Boolean, nowMs: Long): NewReminderDraft? {
        if (due == null) return null
        val at = when {
            isReminder -> due
            dateOnly -> due - (END_OF_DAY_OFFSET_MS - NINE_AM_OFFSET_MS)
            else -> due - 60 * MINUTE_MS
        }
        return if (at > nowMs) NewReminderDraft(remindAtEpochMs = at) else null
    }
}
