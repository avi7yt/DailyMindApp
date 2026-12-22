package com.dailymind.app.core.profile

import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime

/** Last 7 days (today and the 6 days before it) of task activity, for Profile → "This week". */
data class WeekStats(
    /** Tasks completed in the last 7 days. */
    val tasksDone: Int,
    /** Of the tasks due in the last 7 days (up to now), how many were finished by their due time. */
    val onTime: Int,
    val dueTotal: Int,
    /** Consecutive days, up to today, with at least one task completed. Today not counted against it yet. */
    val dayStreak: Int,
    /** Tasks completed on each of the last 7 days, oldest first; the last entry is today. */
    val doneByDay: List<Int> = List(7) { 0 },
    /** Tasks completed in the 7 days before this window, for a "vs last week" comparison. */
    val previousWeekDone: Int = 0,
    /** Open tasks (to do or in progress) whose due time has already passed. */
    val overdue: Int = 0
)

object WeekStatsCalculator {

    fun compute(tasks: List<TaskEntity>, now: ZonedDateTime): WeekStats {
        val zone = now.zone
        val today = now.toLocalDate()
        val windowStart = today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
        val nowMs = now.toInstant().toEpochMilli()
        val live = tasks.filter { it.deletedAtEpochMs == null }

        val completed = live.filter { it.status == TaskStatusEntity.COMPLETED && it.completedAtEpochMs != null }
        val tasksDone = completed.count { it.completedAtEpochMs!! in windowStart..nowMs }

        val due = live.filter {
            it.status != TaskStatusEntity.CANCELLED && it.dueAtEpochMs != null && it.dueAtEpochMs in windowStart..nowMs
        }
        val onTime = due.count {
            it.status == TaskStatusEntity.COMPLETED && it.completedAtEpochMs != null && it.completedAtEpochMs <= it.dueAtEpochMs!!
        }

        val doneDays: Set<LocalDate> = completed
            .map { Instant.ofEpochMilli(it.completedAtEpochMs!!).atZone(zone).toLocalDate() }
            .toSet()
        // A streak is still alive if nothing is done yet today but yesterday counted.
        var day = if (today in doneDays) today else today.minusDays(1)
        var streak = 0
        while (day in doneDays) {
            streak++
            day = day.minusDays(1)
        }

        val doneDates = completed
            .filter { it.completedAtEpochMs!! <= nowMs }
            .map { Instant.ofEpochMilli(it.completedAtEpochMs!!).atZone(zone).toLocalDate() }
        val doneByDay = (6 downTo 0).map { back -> doneDates.count { it == today.minusDays(back.toLong()) } }
        val previousStart = today.minusDays(13)
        val previousEnd = today.minusDays(7)
        val previousWeekDone = doneDates.count { !it.isBefore(previousStart) && !it.isAfter(previousEnd) }

        return WeekStats(
            tasksDone = tasksDone,
            onTime = onTime,
            dueTotal = due.size,
            dayStreak = streak,
            doneByDay = doneByDay,
            previousWeekDone = previousWeekDone,
            overdue = live.count {
                (it.status == TaskStatusEntity.TODO || it.status == TaskStatusEntity.IN_PROGRESS) &&
                    it.dueAtEpochMs != null && it.dueAtEpochMs < nowMs
            }
        )
    }
}
