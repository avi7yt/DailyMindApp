package com.dailymind.app.core.profile

import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class ActivityHistoryTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 24, 18, 0, 0, 0, zone) // a Thursday
    private fun at(month: Int, day: Int, h: Int = 10) = ZonedDateTime.of(2026, month, day, h, 0, 0, 0, zone).toInstant().toEpochMilli()

    private var n = 0
    private fun done(month: Int, day: Int, deleted: Boolean = false) = TaskEntity(
        id = "t${n++}", title = "t", status = TaskStatusEntity.COMPLETED, completedAtEpochMs = at(month, day),
        createdAtEpochMs = 0, updatedAtEpochMs = 0, deletedAtEpochMs = if (deleted) 1 else null
    )
    private fun open(month: Int, day: Int) = TaskEntity(
        id = "t${n++}", title = "t", dueAtEpochMs = at(month, day), createdAtEpochMs = 0, updatedAtEpochMs = 0
    )

    @Test
    fun `sixteen weeks of Monday-first columns ending with this week`() {
        val h = ActivityHistory.compute(emptyList(), now)
        assertEquals(16, h.weeks.size)
        assertTrue(h.weeks.all { it.size == 7 })
        assertEquals(DayOfWeek.MONDAY, h.weeks.first().first().date.dayOfWeek)
        assertEquals(LocalDate.of(2026, 12, 21), h.weeks.last().first().date)
        assertTrue(h.weeks.last().single { it.date == LocalDate.of(2026, 12, 24) }.isToday)
        assertTrue(h.weeks.last().single { it.date == LocalDate.of(2026, 12, 26) }.isFuture)
    }

    @Test
    fun `counts finished tasks per day and ignores deleted and open ones`() {
        val h = ActivityHistory.compute(
            listOf(done(12, 24), done(12, 24), done(12, 23), done(12, 23, deleted = true), open(12, 22)),
            now
        )
        assertEquals(2, h.day(LocalDate.of(2026, 12, 24))?.done)
        assertEquals(1, h.day(LocalDate.of(2026, 12, 23))?.done)
        assertEquals(0, h.day(LocalDate.of(2026, 12, 22))?.done)
        assertEquals(3, h.totalDone)
    }

    @Test
    fun `levels scale to the busiest day`() {
        val tasks = List(6) { done(12, 24) } + List(3) { done(12, 23) } + listOf(done(12, 22))
        val h = ActivityHistory.compute(tasks, now)
        assertEquals(3, h.day(LocalDate.of(2026, 12, 24))?.level)
        assertEquals(2, h.day(LocalDate.of(2026, 12, 23))?.level)
        assertEquals(1, h.day(LocalDate.of(2026, 12, 22))?.level)
        assertEquals(0, h.day(LocalDate.of(2026, 12, 21))?.level)
    }

    @Test
    fun `days before the window are not counted`() {
        val h = ActivityHistory.compute(listOf(done(8, 1)), now)
        assertEquals(0, h.totalDone)
    }
}
