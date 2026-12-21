package com.dailymind.app.core.inbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DefaultRemindersTest {
    private val minute = 60_000L
    private val now = 1_000_000_000_000L

    @Test fun timedEventRemindsHalfAnHourBefore() {
        val start = now + 3 * 60 * minute
        val draft = DefaultReminders.forEvent(start, allDay = false, nowMs = now)!!
        assertEquals(start - 30 * minute, draft.remindAtEpochMs)
        assertEquals(30, draft.minutesBefore)
    }

    @Test fun allDayEventRemindsAtNineTheDayBefore() {
        val midnight = now + 3 * 24 * 60 * minute
        val draft = DefaultReminders.forEvent(midnight, allDay = true, nowMs = now)!!
        assertEquals(midnight - 15 * 60 * minute, draft.remindAtEpochMs)
    }

    @Test fun tasksRemindAnHourBeforeOrAtNineForDateOnly() {
        val due = now + 5 * 60 * minute
        assertEquals(due - 60 * minute, DefaultReminders.forTask(due, dateOnly = false, isReminder = false, nowMs = now)!!.remindAtEpochMs)
        assertEquals(due, DefaultReminders.forTask(due, dateOnly = false, isReminder = true, nowMs = now)!!.remindAtEpochMs)
        val endOfDay = now + 2 * 24 * 60 * minute
        assertEquals(endOfDay - (14 * 60 + 59) * minute, DefaultReminders.forTask(endOfDay, dateOnly = true, isReminder = false, nowMs = now)!!.remindAtEpochMs)
    }

    @Test fun skipsPastTimesAndMissingDueDates() {
        assertNull(DefaultReminders.forEvent(now + 10 * minute, allDay = false, nowMs = now))
        assertNull(DefaultReminders.forTask(null, dateOnly = false, isReminder = false, nowMs = now))
    }
}
