package com.dailymind.app.core.profile

import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class TodayProgressTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 21, 10, 0, 0, 0, zone)
    private fun at(day: Int, h: Int) = ZonedDateTime.of(2026, 12, day, h, 0, 0, 0, zone).toInstant().toEpochMilli()

    private var n = 0
    private fun task(due: Long?, completed: Long? = null, status: TaskStatusEntity = if (completed != null) TaskStatusEntity.COMPLETED else TaskStatusEntity.TODO, deleted: Boolean = false) =
        TaskEntity(id = "t${n++}", title = "t", dueAtEpochMs = due, completedAtEpochMs = completed, status = status,
            createdAtEpochMs = 0, updatedAtEpochMs = 0, deletedAtEpochMs = if (deleted) 1 else null)

    @Test
    fun `done today counts any due date and total adds open tasks due today`() {
        val p = TodayProgressCalculator.compute(
            listOf(
                task(due = at(19, 9), completed = at(21, 8)),                 // overdue, finished today
                task(due = null, completed = at(21, 9)),                      // no due date, finished today
                task(due = at(21, 18)),                                       // open, due later today
                task(due = at(21, 20), status = TaskStatusEntity.IN_PROGRESS),
                task(due = at(21, 12), status = TaskStatusEntity.CANCELLED),  // cancelled: ignored
                task(due = at(22, 9)),                                        // tomorrow: ignored
                task(due = at(21, 9), deleted = true),                        // deleted: ignored
                task(due = null, completed = at(20, 9))                       // yesterday
            ),
            now
        )
        assertEquals(2, p.doneToday)
        assertEquals(4, p.total)
        assertEquals("2 of 4 done today", p.headline)
        assertEquals("2/4", p.ringLabel)
        assertFalse(p.allDone)
        assertEquals(0.5f, p.fraction)
        assertEquals("2-day streak · best 2", p.streakLine)
    }

    @Test
    fun `nothing done yet says how many to go and a broken streak invites a new one`() {
        val p = TodayProgressCalculator.compute(listOf(task(due = at(21, 18)), task(due = at(21, 19))), now)
        assertEquals("2 to go today", p.headline)
        assertEquals("0/2", p.ringLabel)
        assertEquals(0f, p.fraction)
        assertEquals("Start a new streak", p.streakLine)
        assertTrue(p.visible)
    }

    @Test
    fun `everything done reads as all done`() {
        val p = TodayProgressCalculator.compute(listOf(task(due = at(21, 9), completed = at(21, 9))), now)
        assertEquals("All 1 done today", p.headline)
        assertEquals(1f, p.fraction)
        assertTrue(p.allDone)
    }

    @Test
    fun `a streak alone keeps the card without a headline`() {
        val p = TodayProgressCalculator.compute(listOf(task(due = null, completed = at(20, 9))), now)
        assertTrue(p.visible)
        assertEquals(null, p.headline)
        assertEquals(null, p.ringLabel)
        assertEquals("1-day streak · best 1", p.streakLine)
        assertFalse(p.allDone)
    }

    @Test
    fun `hidden when nothing is due, done or running`() {
        assertFalse(TodayProgressCalculator.compute(listOf(task(due = at(23, 9))), now).visible)
    }
}
