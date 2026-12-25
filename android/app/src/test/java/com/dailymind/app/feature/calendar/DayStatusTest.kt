package com.dailymind.app.feature.calendar

import com.dailymind.app.core.database.EventStatusEntity
import com.dailymind.app.core.database.TaskStatusEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class DayStatusTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(day: Int, hour: Int = 10) =
        ZonedDateTime.of(2026, 12, day, hour, 0, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun countsTasksAndEventsByStateOnTheirDay() {
        val tasks = listOf(
            at(24) to TaskStatusEntity.COMPLETED,
            at(24) to TaskStatusEntity.COMPLETED,
            at(24) to TaskStatusEntity.IN_PROGRESS,
            at(24) to TaskStatusEntity.IN_PROGRESS,
            at(24) to TaskStatusEntity.IN_PROGRESS,
            at(24) to TaskStatusEntity.CANCELLED,
            at(24) to TaskStatusEntity.CANCELLED,
            null to TaskStatusEntity.TODO // no due date: no day
        )
        val events = listOf(
            at(24) to EventStatusEntity.CANCELLED,
            at(24) to EventStatusEntity.CANCELLED,
            at(25) to EventStatusEntity.SCHEDULED
        )
        val byDay = DayStatus.byDay(tasks, events, zone)
        assertEquals(DayStatus(done = 2, inProgress = 3, cancelled = 4), byDay[LocalDate.of(2026, 12, 24)])
        assertEquals(DayStatus(toDo = 1), byDay[LocalDate.of(2026, 12, 25)])
        assertNull(byDay[LocalDate.of(2026, 12, 26)])
    }

    @Test
    fun usesTheUsersTimeZoneForTheDay() {
        // 23:30 in Kolkata on the 24th is still the 24th there.
        val byDay = DayStatus.byDay(listOf(at(24, 23) to TaskStatusEntity.TODO), emptyList(), zone)
        assertEquals(1, byDay[LocalDate.of(2026, 12, 24)]?.total)
    }

    @Test
    fun describesOnlyTheNonEmptyParts() {
        assertEquals("2 done, 3 in progress, 4 cancelled", DayStatus(done = 2, inProgress = 3, cancelled = 4).describe())
    }

    @Test
    fun aScheduledEventCountsAsDoneOnceItHasEnded() {
        val now = at(25, 12)
        assertEquals(EventStatusEntity.COMPLETED, DayStatus.eventState(EventStatusEntity.SCHEDULED, at(25, 11), now))
        assertEquals(EventStatusEntity.SCHEDULED, DayStatus.eventState(EventStatusEntity.SCHEDULED, at(25, 13), now))
        assertEquals(EventStatusEntity.CANCELLED, DayStatus.eventState(EventStatusEntity.CANCELLED, at(24), now))
    }
}
