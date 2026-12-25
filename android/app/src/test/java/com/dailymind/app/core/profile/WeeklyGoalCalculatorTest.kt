package com.dailymind.app.core.profile

import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class WeeklyGoalCalculatorTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    // Saturday; the week runs Monday 21 to Sunday 27 December.
    private val now = ZonedDateTime.of(2026, 12, 26, 12, 0, 0, 0, zone)

    private var n = 0
    private fun done(month: Int, day: Int, hour: Int = 10, deleted: Boolean = false) = TaskEntity(
        id = "t${n++}", title = "t", status = TaskStatusEntity.COMPLETED,
        completedAtEpochMs = ZonedDateTime.of(2026, month, day, hour, 0, 0, 0, zone).toInstant().toEpochMilli(),
        createdAtEpochMs = 0, updatedAtEpochMs = 0, deletedAtEpochMs = if (deleted) 1 else null
    )
    private fun doneTimes(month: Int, day: Int, times: Int) = List(times) { done(month, day, 9 + it) }

    private fun compute(tasks: List<TaskEntity>, target: Int? = null, setWeek: LocalDate? = null) =
        WeeklyGoalCalculator.compute(tasks, now, target, setWeek)

    @Test
    fun `counts tasks completed this week whatever their due date`() {
        val p = compute(listOf(done(12, 21), done(12, 23), done(12, 26), done(12, 20), done(12, 22, deleted = true)))
        assertEquals(3, p.doneThisWeek)
    }

    @Test
    fun `suggests last four weeks average plus one, at least three`() {
        val tasks = doneTimes(11, 24, 5) + doneTimes(12, 1, 6) + doneTimes(12, 8, 7) + doneTimes(12, 15, 7)
        assertEquals(8, compute(tasks).suggestedTarget)
        assertEquals(3, compute(emptyList()).suggestedTarget)
    }

    @Test
    fun `last week result shows only when the goal was set before this week`() {
        val tasks = doneTimes(12, 16, 4)
        assertEquals(4, compute(tasks, target = 5, setWeek = LocalDate.of(2026, 12, 14)).lastWeekDone)
        assertNull(compute(tasks, target = 5, setWeek = LocalDate.of(2026, 12, 21)).lastWeekDone)
        assertNull(compute(tasks, target = null, setWeek = LocalDate.of(2026, 12, 14)).lastWeekDone)
    }

    @Test
    fun `reached and remaining`() {
        val tasks = doneTimes(12, 22, 3)
        val reached = compute(tasks, target = 3)
        assertTrue(reached.reached)
        assertEquals(0, reached.remaining)
        val notYet = compute(tasks, target = 5)
        assertFalse(notYet.reached)
        assertEquals(2, notYet.remaining)
    }

    @Test
    fun `new best day only when this week beats every earlier day`() {
        val beaten = compute(doneTimes(12, 10, 2) + doneTimes(12, 22, 3))
        assertTrue("New best: 3 tasks done on Tuesday" in beaten.newBests)
        val tied = compute(doneTimes(12, 10, 3) + doneTimes(12, 22, 3))
        assertTrue(tied.newBests.none { it.startsWith("New best") })
    }

    @Test
    fun `new best week only when this week beats every earlier week`() {
        assertTrue("Best week yet: 3 tasks done" in compute(doneTimes(12, 8, 2) + doneTimes(12, 22, 3)).newBests)
        assertTrue(compute(doneTimes(12, 22, 3)).newBests.none { it.startsWith("Best week") })
    }

    @Test
    fun `longest streak line needs at least three days, ending this week, beating an earlier run`() {
        val current = listOf(done(12, 1), done(12, 2), done(12, 22), done(12, 23), done(12, 24), done(12, 25))
        assertTrue("Longest streak yet: 4 days" in compute(current).newBests)
        val ended = listOf(done(12, 1), done(12, 2), done(12, 17), done(12, 18), done(12, 19), done(12, 20))
        assertTrue(compute(ended).newBests.none { it.startsWith("Longest streak") })
    }

    @Test
    fun `at most two lines in order day, week, streak`() {
        val tasks = listOf(done(12, 1), done(12, 2)) + doneTimes(12, 22, 2) + listOf(done(12, 23), done(12, 24), done(12, 25))
        assertEquals(
            listOf("New best: 2 tasks done on Tuesday", "Best week yet: 5 tasks done"),
            compute(tasks).newBests
        )
    }
}
