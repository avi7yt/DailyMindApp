package com.dailymind.app.core.briefing

import com.dailymind.app.core.database.EventEntity
import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class BriefingBuilderTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 21, 8, 0, 0, 0, zone)
    private fun at(day: Int, h: Int, m: Int = 0) = ZonedDateTime.of(2026, 12, day, h, m, 0, 0, zone).toInstant().toEpochMilli()

    private fun event(title: String, start: Long, end: Long, allDay: Boolean = false, deleted: Boolean = false) =
        EventEntity(id = title, title = title, startsAtEpochMs = start, endsAtEpochMs = end, isAllDay = allDay,
            createdAtEpochMs = 0, updatedAtEpochMs = 0, deletedAtEpochMs = if (deleted) 1 else null)

    private fun task(title: String, due: Long?, status: TaskStatusEntity = TaskStatusEntity.TODO) =
        TaskEntity(id = title, title = title, dueAtEpochMs = due, status = status, createdAtEpochMs = 0, updatedAtEpochMs = 0)

    @Test
    fun `summarises today and picks the next timed item`() {
        val b = BriefingBuilder.build(
            events = listOf(
                event("Team sync", at(21, 15), at(21, 16)),
                event("Holiday", at(21, 0), at(22, 0), allDay = true),
                event("Tomorrow call", at(22, 10), at(22, 11)),
                event("Deleted", at(21, 9), at(21, 10), deleted = true),
            ),
            tasks = listOf(
                task("Pay fees", at(21, 11)),
                task("Expense form", at(21, 23, 59)),
                task("Old report", at(19, 17)),
                task("Done thing", at(21, 12), TaskStatusEntity.COMPLETED),
                task("Someday", null),
            ),
            pendingReview = 2,
            now = now,
            is24Hour = false
        )
        assertEquals("2 events, 2 tasks today", b.title)
        assertEquals("First up: Pay fees, due 11:00 AM", b.text)
        assertEquals(
            listOf(
                "All day  Holiday", "3:00 PM  Team sync", "11:00 AM  Pay fees", "Today  Expense form",
                "1 overdue task", "2 suggestions to review in Inbox"
            ),
            b.lines
        )
    }

    @Test
    fun `clear day falls back to overdue then a friendly line`() {
        val overdue = BriefingBuilder.build(emptyList(), listOf(task("Old", at(20, 9))), 0, now, true)
        assertEquals("Your day is clear", overdue.title)
        assertEquals("1 overdue task to catch up on", overdue.text)

        val empty = BriefingBuilder.build(emptyList(), emptyList(), 0, now, true)
        assertEquals("Nothing scheduled. Enjoy the free time.", empty.text)
        assertEquals(emptyList<String>(), empty.lines)
    }

    @Test
    fun `next trigger is today if still ahead, else tomorrow`() {
        val today8 = at(21, 8)
        assertEquals(today8, BriefingScheduler.nextTrigger(8 * 60, zone, now.minusMinutes(5).toInstant()))
        assertEquals(at(22, 8), BriefingScheduler.nextTrigger(8 * 60, zone, now.toInstant()))
        assertEquals(at(22, 8), BriefingScheduler.nextTrigger(8 * 60, zone, now.plusHours(3).toInstant()))
    }
}
