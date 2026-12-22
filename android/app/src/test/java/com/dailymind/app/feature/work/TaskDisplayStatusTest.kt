package com.dailymind.app.feature.work

import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskDisplayStatusTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(day: Int, hour: Int) = ZonedDateTime.of(2026, 12, day, hour, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val now = at(23, 14) // Wed 23 Dec, 2 PM

    private fun task(status: TaskStatusEntity = TaskStatusEntity.TODO, due: Long? = null, completedAt: Long? = null, updatedAt: Long = now) =
        TaskEntity(id = "t", title = "T", status = status, dueAtEpochMs = due, completedAtEpochMs = completedAt, createdAtEpochMs = 0, updatedAtEpochMs = updatedAt)

    @Test
    fun todoBecomesActiveOnItsDueDayAndOverdueAfterTheTime() {
        assertEquals(TaskDisplayStatus.TODO, TaskDisplayStatus.of(task(), now, zone))
        assertEquals(TaskDisplayStatus.UPCOMING, TaskDisplayStatus.of(task(due = at(24, 9)), now, zone))
        assertEquals(TaskDisplayStatus.ACTIVE, TaskDisplayStatus.of(task(due = at(23, 18)), now, zone))
        assertEquals(TaskDisplayStatus.OVERDUE, TaskDisplayStatus.of(task(due = at(23, 10)), now, zone))
    }

    @Test
    fun storedStatusesWin() {
        assertEquals(TaskDisplayStatus.IN_PROGRESS, TaskDisplayStatus.of(task(TaskStatusEntity.IN_PROGRESS, due = at(20, 9)), now, zone))
        assertEquals(TaskDisplayStatus.DONE, TaskDisplayStatus.of(task(TaskStatusEntity.COMPLETED, due = at(20, 9)), now, zone))
        assertEquals(TaskDisplayStatus.CANCELLED, TaskDisplayStatus.of(task(TaskStatusEntity.CANCELLED), now, zone))
    }

    @Test
    fun currentKeepsOpenTasksAndOnlyRecentlyFinishedOnes() {
        assertTrue(task().isCurrent(now))
        assertTrue(task(TaskStatusEntity.COMPLETED, completedAt = now - 3_600_000).isCurrent(now))
        assertFalse(task(TaskStatusEntity.COMPLETED, completedAt = at(20, 9)).isCurrent(now))
        assertFalse(task(TaskStatusEntity.CANCELLED, updatedAt = at(21, 9)).isCurrent(now))
    }

    @Test
    fun activeFilterTakesDueTodayAndLateWork() {
        val dueToday = task(due = at(23, 18))
        val late = task(due = at(22, 9))
        val later = task(due = at(26, 9))
        fun active(t: TaskEntity) = TaskFilterOption.ACTIVE.matches(t, TaskDisplayStatus.of(t, now, zone), now)
        assertTrue(active(dueToday))
        assertTrue(active(late))
        assertFalse(active(later))
    }
}
