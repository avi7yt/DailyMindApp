package com.dailymind.app.feature.dashboard

import com.dailymind.app.core.database.EventEntity
import com.dailymind.app.core.database.EventStatusEntity
import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import com.dailymind.app.core.profile.TodayProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class TodayWeekTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(day: Int, h: Int) = ZonedDateTime.of(2026, 12, day, h, 0, 0, 0, zone).toInstant().toEpochMilli()
    private var n = 0
    private fun task(due: Long?, status: TaskStatusEntity = TaskStatusEntity.TODO, deleted: Boolean = false) =
        TaskEntity(id = "t${n++}", title = "t", dueAtEpochMs = due, status = status,
            createdAtEpochMs = 0, updatedAtEpochMs = 0, deletedAtEpochMs = if (deleted) 1 else null)
    private fun event(start: Long, end: Long, status: EventStatusEntity = EventStatusEntity.SCHEDULED, allDay: Boolean = false) =
        EventEntity(id = "e${n++}", title = "e", startsAtEpochMs = start, endsAtEpochMs = end, isAllDay = allDay,
            status = status, createdAtEpochMs = 0, updatedAtEpochMs = 0)

    // Wednesday 30 December 2026.
    private val today = LocalDate.of(2026, 12, 30)

    @Test
    fun `the strip is the monday-first week of today with today and the selection marked`() {
        val days = TodayWeek.week(today, selected = LocalDate.of(2026, 12, 31), counts = mapOf(LocalDate.of(2026, 12, 28) to 2))
        assertEquals(7, days.size)
        assertEquals(LocalDate.of(2026, 12, 28), days.first().date)
        assertEquals(LocalDate.of(2027, 1, 3), days.last().date)
        assertEquals(listOf(today), days.filter { it.isToday }.map { it.date })
        assertEquals(listOf(LocalDate.of(2026, 12, 31)), days.filter { it.isSelected }.map { it.date })
        assertEquals(2, days.first().itemCount)
        assertEquals(0, days[1].itemCount)
    }

    @Test
    fun `day counts take tasks by due day and events on every day they cover, skipping cancelled and deleted`() {
        val counts = TodayWeek.itemCounts(
            tasks = listOf(
                task(at(29, 10)),
                task(at(29, 18), status = TaskStatusEntity.COMPLETED),
                task(at(29, 12), status = TaskStatusEntity.CANCELLED),
                task(at(29, 13), deleted = true),
                task(null)
            ),
            events = listOf(
                event(at(29, 9), at(29, 10)),
                event(at(30, 22), at(31, 2)),                                  // runs past midnight
                event(at(31, 0), at(31, 0) + 86_400_000L, allDay = true),       // all day, exclusive end
                event(at(29, 15), at(29, 16), status = EventStatusEntity.CANCELLED)
            ),
            zone = zone
        )
        assertEquals(3, counts[LocalDate.of(2026, 12, 29)])
        assertEquals(1, counts[LocalDate.of(2026, 12, 30)])
        assertEquals(2, counts[LocalDate.of(2026, 12, 31)])
        assertTrue(LocalDate.of(2027, 1, 1) !in counts)
    }

    @Test
    fun `the heading counts what is left, then all done, then events, then nothing`() {
        assertEquals("3 tasks left today", TodayWeek.heading(TodayProgress(doneToday = 1, total = 4), eventsToday = 2))
        assertEquals("1 task left today", TodayWeek.heading(TodayProgress(doneToday = 0, total = 1), eventsToday = 0))
        assertEquals("All done today", TodayWeek.heading(TodayProgress(doneToday = 2, total = 2), eventsToday = 1))
        assertEquals("2 events today", TodayWeek.heading(TodayProgress(), eventsToday = 2))
        assertEquals("1 event today", TodayWeek.heading(TodayProgress(), eventsToday = 1))
        assertEquals("Nothing due today", TodayWeek.heading(TodayProgress(), eventsToday = 0))
    }

    @Test
    fun `another day's title names the day`() {
        assertEquals("Tomorrow", TodayWeek.dayTitle(LocalDate.of(2026, 12, 31), today))
        assertEquals("Yesterday", TodayWeek.dayTitle(LocalDate.of(2026, 12, 29), today))
        assertEquals("Sunday 3 January", TodayWeek.dayTitle(LocalDate.of(2027, 1, 3), today))
    }
}
