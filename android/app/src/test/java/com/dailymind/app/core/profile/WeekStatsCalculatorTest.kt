package com.dailymind.app.core.profile

import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class WeekStatsCalculatorTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 21, 18, 0, 0, 0, zone)
    private fun at(day: Int, h: Int, m: Int = 0) = ZonedDateTime.of(2026, 12, day, h, m, 0, 0, zone).toInstant().toEpochMilli()

    private var n = 0
    private fun task(due: Long?, completed: Long?, status: TaskStatusEntity = if (completed != null) TaskStatusEntity.COMPLETED else TaskStatusEntity.TODO, deleted: Boolean = false, category: String? = null) =
        TaskEntity(id = "t${n++}", title = "t", dueAtEpochMs = due, completedAtEpochMs = completed, status = status,
            category = category, createdAtEpochMs = 0, updatedAtEpochMs = 0, deletedAtEpochMs = if (deleted) 1 else null)

    @Test
    fun `counts done, on time and streak over the last 7 days`() {
        val stats = WeekStatsCalculator.compute(
            listOf(
                task(due = at(20, 17), completed = at(20, 16)),          // on time, done yesterday
                task(due = at(19, 23, 59), completed = at(21, 9)),       // late, done today
                task(due = at(18, 10), completed = null),                // missed
                task(due = at(23, 10), completed = null),                // due later: not counted
                task(due = null, completed = at(19, 12)),                // done, no due date
                task(due = null, completed = at(10, 12)),                // done before the window
                task(due = at(20, 9), completed = null, status = TaskStatusEntity.CANCELLED),
                task(due = at(20, 9), completed = at(20, 8), deleted = true),
            ),
            now
        )
        assertEquals(3, stats.tasksDone)
        assertEquals(1, stats.onTime)
        assertEquals(3, stats.dueTotal)
        assertEquals(3, stats.dayStreak) // 19, 20, 21
    }

    @Test
    fun `streak survives until today ends, and breaks on a gap`() {
        val alive = WeekStatsCalculator.compute(listOf(task(null, at(20, 10)), task(null, at(19, 10))), now)
        assertEquals(2, alive.dayStreak)
        val broken = WeekStatsCalculator.compute(listOf(task(null, at(19, 10))), now)
        assertEquals(0, broken.dayStreak)
    }

    @Test
    fun `splits completions by day and counts the week before`() {
        val stats = WeekStatsCalculator.compute(
            listOf(
                task(null, at(21, 9)),
                task(null, at(21, 11)),
                task(null, at(19, 12)),
                task(null, at(15, 0, 1)),   // first day of the window
                task(null, at(14, 23)),     // previous week
                task(null, at(8, 10)),      // previous week, first day
                task(null, at(7, 10)),      // older: not counted
            ),
            now
        )
        assertEquals(listOf(1, 0, 0, 0, 1, 0, 2), stats.doneByDay)
        assertEquals(4, stats.tasksDone)
        assertEquals(2, stats.previousWeekDone)
    }

    @Test
    fun `best streak is the longest run ever, not just the current one`() {
        val stats = WeekStatsCalculator.compute(
            listOf(
                task(null, at(1, 9)), task(null, at(2, 9)), task(null, at(3, 9)), task(null, at(3, 20)), task(null, at(4, 9)),
                task(null, at(20, 9)), task(null, at(21, 9)),
            ),
            now
        )
        assertEquals(2, stats.dayStreak)
        assertEquals(4, stats.bestStreak)
    }

    @Test
    fun `status mix counts tasks due up to the end of today by status`() {
        val stats = WeekStatsCalculator.compute(
            listOf(
                task(due = at(20, 10), completed = at(20, 9)),
                task(due = at(21, 23), completed = null),                                     // later today: counted
                task(due = at(19, 10), completed = null, status = TaskStatusEntity.IN_PROGRESS),
                task(due = at(18, 10), completed = null, status = TaskStatusEntity.CANCELLED),
                task(due = at(22, 10), completed = null),                                     // tomorrow: not counted
                task(due = at(10, 10), completed = null),                                     // before the window
                task(due = at(20, 10), completed = null, deleted = true),
            ),
            now
        )
        assertEquals(StatusMix(done = 1, inProgress = 1, toDo = 1, cancelled = 1), stats.statusMix)
        assertEquals(50, stats.onTimePercent) // 1 of 2 due up to now; cancelled and later-today left out
    }

    @Test
    fun `top categories rank finished tasks in the period`() {
        val stats = WeekStatsCalculator.compute(
            listOf(
                task(null, at(21, 9), category = "Work"),
                task(null, at(20, 9), category = "Work"),
                task(null, at(19, 9), category = "Study"),
                task(null, at(19, 10), category = " "),
                task(null, at(18, 9), category = "Health"),
                task(null, at(18, 10), category = "Admin"),
                task(null, at(1, 9), category = "Study"),           // before the 7-day window
                task(null, null, category = "Work"),                // not done
            ),
            now
        )
        assertEquals(
            listOf(CategoryCount("Work", 2), CategoryCount("Admin", 1), CategoryCount("Health", 1)),
            stats.topCategories
        )
        assertEquals(null, WeekStatsCalculator.compute(emptyList(), now).onTimePercent)
    }

    @Test
    fun `thirty day period widens the window and the comparison`() {
        val stats = WeekStatsCalculator.compute(
            listOf(
                task(null, at(21, 9)),
                task(null, at(1, 9)),                                                    // in the 30 days (from 22 Nov)
                task(null, ZonedDateTime.of(2026, 11, 22, 0, 0, 1, 0, zone).toInstant().toEpochMilli()), // first day
                task(null, ZonedDateTime.of(2026, 11, 21, 12, 0, 0, 0, zone).toInstant().toEpochMilli()), // previous 30
            ),
            now,
            StatsPeriod.MONTH
        )
        assertEquals(30, stats.doneByDay.size)
        assertEquals(3, stats.tasksDone)
        assertEquals(1, stats.previousWeekDone)
        assertEquals(1, stats.doneByDay.first())
        assertEquals(1, stats.doneByDay.last())
    }
}
