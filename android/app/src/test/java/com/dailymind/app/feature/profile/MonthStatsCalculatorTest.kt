package com.dailymind.app.feature.profile

import com.dailymind.app.core.database.EventEntity
import com.dailymind.app.core.database.EventStatusEntity
import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import com.dailymind.app.core.profile.CategoryCount
import com.dailymind.app.feature.calendar.DayStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

class MonthStatsCalculatorTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 26, 12, 0, 0, 0, zone)
    private fun at(month: Int, day: Int, hour: Int = 10) =
        ZonedDateTime.of(2026, month, day, hour, 0, 0, 0, zone).toInstant().toEpochMilli()

    private var n = 0
    private fun task(due: Long?, status: TaskStatusEntity, category: String? = null, deleted: Boolean = false) =
        TaskEntity(id = "t${n++}", title = "t", dueAtEpochMs = due, status = status, category = category,
            createdAtEpochMs = 0, updatedAtEpochMs = 0, deletedAtEpochMs = if (deleted) 1 else null)

    private fun event(start: Long, status: EventStatusEntity = EventStatusEntity.SCHEDULED, category: String? = null) =
        EventEntity(id = "e${n++}", title = "e", startsAtEpochMs = start, endsAtEpochMs = start + 3_600_000,
            status = status, categoryName = category, createdAtEpochMs = 0, updatedAtEpochMs = 0)

    @Test
    fun `counts the last four months newest first, tasks by due day and events by start day`() {
        val stats = MonthStatsCalculator.compute(
            tasks = listOf(
                task(at(12, 2), TaskStatusEntity.COMPLETED),
                task(at(12, 3), TaskStatusEntity.IN_PROGRESS),
                task(at(12, 28), TaskStatusEntity.TODO),
                task(at(12, 5), TaskStatusEntity.CANCELLED),
                task(null, TaskStatusEntity.COMPLETED),              // no due day: not counted
                task(at(12, 2), TaskStatusEntity.COMPLETED, deleted = true),
                task(at(11, 10), TaskStatusEntity.COMPLETED),
                task(at(8, 10), TaskStatusEntity.COMPLETED),         // older than four months
            ),
            events = listOf(
                event(at(12, 20)),                                   // ended: done
                event(at(12, 30)),                                   // still to come: to do
                event(at(12, 21), EventStatusEntity.CANCELLED),
            ),
            now = now
        )
        assertEquals(
            listOf(YearMonth.of(2026, 12), YearMonth.of(2026, 11), YearMonth.of(2026, 10), YearMonth.of(2026, 9)),
            stats.months.map { it.month }
        )
        val december = stats.months[0]
        assertEquals(DayStatus(done = 2, inProgress = 1, toDo = 2, cancelled = 2), december.mix)
        assertEquals(DayStatus(done = 1), december.days[LocalDate.of(2026, 12, 2)])
        assertEquals(40, december.donePercent) // 2 of the 5 that still count
        assertEquals(100, stats.months[1].donePercent)
        assertNull(stats.months[2].donePercent)
    }

    @Test
    fun `filter keeps only tasks or only events`() {
        val tasks = listOf(task(at(12, 2), TaskStatusEntity.COMPLETED))
        val events = listOf(event(at(12, 20)), event(at(12, 30)))
        assertEquals(1, MonthStatsCalculator.compute(tasks, events, now, MonthFilter.TASKS).months[0].mix.total)
        assertEquals(2, MonthStatsCalculator.compute(tasks, events, now, MonthFilter.EVENTS).months[0].mix.total)
        assertEquals(3, MonthStatsCalculator.compute(tasks, events, now, MonthFilter.ALL).months[0].mix.total)
    }

    @Test
    fun `best week is the Monday to Sunday week with most done, clipped to the month`() {
        val stats = MonthStatsCalculator.compute(
            tasks = listOf(
                task(at(12, 1), TaskStatusEntity.COMPLETED),         // Tue 1 Dec: week 1-6 Dec (clipped)
                task(at(12, 15), TaskStatusEntity.COMPLETED),
                task(at(12, 16), TaskStatusEntity.COMPLETED),
                task(at(12, 21), TaskStatusEntity.COMPLETED),        // Monday: next week
                task(at(12, 17), TaskStatusEntity.TODO),
            ),
            events = emptyList(),
            now = now
        )
        assertEquals(BestWeek(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 20), 2), stats.months[0].bestWeek)
        assertNull(stats.months[1].bestWeek)
    }

    @Test
    fun `top categories rank done tasks and events together`() {
        val stats = MonthStatsCalculator.compute(
            tasks = listOf(
                task(at(12, 2), TaskStatusEntity.COMPLETED, "Work"),
                task(at(12, 3), TaskStatusEntity.COMPLETED, "Study"),
                task(at(12, 4), TaskStatusEntity.TODO, "Study"),     // not done
            ),
            events = listOf(event(at(12, 20), category = "Work")),
            now = now
        )
        assertEquals(listOf(CategoryCount("Work", 2), CategoryCount("Study", 1)), stats.months[0].topCategories)
    }

    @Test
    fun `comparison is in percentage points against last month`() {
        fun stats(decDone: Int, decOpen: Int, novDone: Int, novOpen: Int) = MonthStatsCalculator.compute(
            tasks = List(decDone) { task(at(12, 2), TaskStatusEntity.COMPLETED) } +
                List(decOpen) { task(at(12, 3), TaskStatusEntity.TODO) } +
                List(novDone) { task(at(11, 2), TaskStatusEntity.COMPLETED) } +
                List(novOpen) { task(at(11, 3), TaskStatusEntity.TODO) },
            events = emptyList(),
            now = now
        )
        assertEquals("You're up 25 points on November", stats(3, 1, 1, 1).comparison)
        assertEquals("You're down 50 points on November", stats(1, 1, 1, 0).comparison)
        assertEquals("Level with November", stats(1, 1, 1, 1).comparison)
        assertNull(stats(1, 0, 0, 0).comparison)
    }
}
