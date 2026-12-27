package com.dailymind.app.core.profile

import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import java.time.ZonedDateTime

/** How today is going, for the card at the top of Today. */
data class TodayProgress(
    /** Tasks completed today, whatever their due date. */
    val doneToday: Int = 0,
    /** Done today plus open tasks still due today. */
    val total: Int = 0,
    val streak: Int = 0,
    val bestStreak: Int = 0
) {
    val visible: Boolean get() = total > 0 || streak > 0

    /** Never "0 of 5": a day that hasn't started yet reads as what's left. */
    val headline: String?
        get() = when {
            total == 0 -> null
            doneToday == 0 -> "$total to go today"
            doneToday == total -> "All $total done today"
            else -> "$doneToday of $total done today"
        }

    /** Every task for today is done: the one moment the card turns green. */
    val allDone: Boolean get() = total > 0 && doneToday == total

    /** Inside the ring: "3/5"; none when nothing is due today. */
    val ringLabel: String? get() = if (total == 0) null else "$doneToday/$total"

    val fraction: Float get() = if (total == 0) 0f else doneToday.toFloat() / total

    val streakLine: String
        get() = if (streak > 0) "$streak-day streak · best $bestStreak" else "Start a new streak"
}

object TodayProgressCalculator {

    fun compute(tasks: List<TaskEntity>, now: ZonedDateTime): TodayProgress {
        val zone = now.zone
        val today = now.toLocalDate()
        val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val live = tasks.filter { it.deletedAtEpochMs == null }

        val doneToday = live.count {
            it.status == TaskStatusEntity.COMPLETED && it.completedAtEpochMs != null && it.completedAtEpochMs in start until end
        }
        val openDueToday = live.count {
            (it.status == TaskStatusEntity.TODO || it.status == TaskStatusEntity.IN_PROGRESS) &&
                it.dueAtEpochMs != null && it.dueAtEpochMs in start until end
        }
        // Same streak rules as Profile, so the two never disagree.
        val stats = WeekStatsCalculator.compute(tasks, now)
        return TodayProgress(doneToday, doneToday + openDueToday, stats.dayStreak, stats.bestStreak)
    }
}
