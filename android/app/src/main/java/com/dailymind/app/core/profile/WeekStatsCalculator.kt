package com.dailymind.app.core.profile

import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime

/** How long the Profile stats look back: today plus the days before it. */
enum class StatsPeriod(val days: Int, val label: String) {
    WEEK(7, "7 days"),
    MONTH(30, "30 days")
}

/** Tasks due in the period, by where they stand now. */
data class StatusMix(val done: Int = 0, val inProgress: Int = 0, val toDo: Int = 0, val cancelled: Int = 0) {
    val total: Int get() = done + inProgress + toDo + cancelled
}

/** One category and how many of its tasks were finished in the period. */
data class CategoryCount(val name: String, val done: Int)

/** Task activity over the chosen period (today and the days before it), for Profile. */
data class WeekStats(
    /** Tasks completed in the period. */
    val tasksDone: Int,
    /** Of the tasks due in the period (up to now), how many were finished by their due time. */
    val onTime: Int,
    val dueTotal: Int,
    /** Consecutive days, up to today, with at least one task completed. Today not counted against it yet. */
    val dayStreak: Int,
    /** Tasks completed on each day of the period, oldest first; the last entry is today. */
    val doneByDay: List<Int> = List(7) { 0 },
    /** Tasks completed in the same number of days before this period, for a comparison. */
    val previousWeekDone: Int = 0,
    /** Open tasks (to do or in progress) whose due time has already passed. */
    val overdue: Int = 0,
    val period: StatsPeriod = StatsPeriod.WEEK,
    /** Longest run of consecutive days with something completed, ever. */
    val bestStreak: Int = 0,
    /** Tasks due in the period up to the end of today, by current status. */
    val statusMix: StatusMix = StatusMix(),
    /** Categories with the most tasks finished in the period, most first, at most three. */
    val topCategories: List<CategoryCount> = emptyList()
) {
    /** On-time share as a whole percent, or null when nothing was due. */
    val onTimePercent: Int? get() = if (dueTotal == 0) null else Math.round(onTime * 100f / dueTotal)
}

object WeekStatsCalculator {

    fun compute(tasks: List<TaskEntity>, now: ZonedDateTime, period: StatsPeriod = StatsPeriod.WEEK): WeekStats {
        val zone = now.zone
        val today = now.toLocalDate()
        val span = period.days.toLong()
        val firstDay = today.minusDays(span - 1)
        val windowStart = firstDay.atStartOfDay(zone).toInstant().toEpochMilli()
        val endOfToday = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        val nowMs = now.toInstant().toEpochMilli()
        val live = tasks.filter { it.deletedAtEpochMs == null }

        val completed = live.filter { it.status == TaskStatusEntity.COMPLETED && it.completedAtEpochMs != null }
        val doneInWindow = completed.filter { it.completedAtEpochMs!! in windowStart..nowMs }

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

        var best = 0
        var run = 0
        var previous: LocalDate? = null
        for (d in doneDays.sorted()) {
            run = if (previous != null && d == previous.plusDays(1)) run + 1 else 1
            best = maxOf(best, run)
            previous = d
        }

        val doneDates = completed
            .filter { it.completedAtEpochMs!! <= nowMs }
            .map { Instant.ofEpochMilli(it.completedAtEpochMs!!).atZone(zone).toLocalDate() }
        val doneByDay = (span - 1 downTo 0).map { back -> doneDates.count { it == today.minusDays(back) } }
        val previousStart = firstDay.minusDays(span)
        val previousEnd = firstDay.minusDays(1)
        val previousDone = doneDates.count { !it.isBefore(previousStart) && !it.isAfter(previousEnd) }

        val dueThisPeriod = live.filter { it.dueAtEpochMs != null && it.dueAtEpochMs in windowStart..endOfToday }
        val mix = StatusMix(
            done = dueThisPeriod.count { it.status == TaskStatusEntity.COMPLETED },
            inProgress = dueThisPeriod.count { it.status == TaskStatusEntity.IN_PROGRESS },
            toDo = dueThisPeriod.count { it.status == TaskStatusEntity.TODO },
            cancelled = dueThisPeriod.count { it.status == TaskStatusEntity.CANCELLED }
        )

        val topCategories = doneInWindow
            .mapNotNull { it.category?.trim()?.takeIf(String::isNotEmpty) }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(3)
            .map { CategoryCount(it.key, it.value) }

        return WeekStats(
            tasksDone = doneInWindow.size,
            onTime = onTime,
            dueTotal = due.size,
            dayStreak = streak,
            doneByDay = doneByDay,
            previousWeekDone = previousDone,
            overdue = live.count {
                (it.status == TaskStatusEntity.TODO || it.status == TaskStatusEntity.IN_PROGRESS) &&
                    it.dueAtEpochMs != null && it.dueAtEpochMs < nowMs
            },
            period = period,
            bestStreak = best,
            statusMix = mix,
            topCategories = topCategories
        )
    }
}
