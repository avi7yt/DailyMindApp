package com.dailymind.app.core.profile

import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.ceil

/** Profile → Weekly goal: tasks done Monday to Sunday against the user's own target. */
data class WeeklyGoalProgress(
    /** The user's target, or null when no goal is set. */
    val target: Int?,
    val doneThisWeek: Int,
    /** Last week's count, only once the goal has run for a full week. */
    val lastWeekDone: Int?,
    /** Last four full weeks' average, rounded up, plus one; at least three. */
    val suggestedTarget: Int,
    /** At most two records set this week, in order: day, week, streak. */
    val newBests: List<String>
) {
    val reached: Boolean get() = target != null && doneThisWeek >= target
    val remaining: Int get() = ((target ?: 0) - doneThisWeek).coerceAtLeast(0)
}

object WeeklyGoalCalculator {

    fun compute(
        tasks: List<TaskEntity>,
        now: ZonedDateTime,
        target: Int?,
        goalSetWeekStart: LocalDate?
    ): WeeklyGoalProgress {
        val nowMs = now.toInstant().toEpochMilli()
        val today = now.toLocalDate()
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val doneDays: List<LocalDate> = tasks
            .filter {
                it.deletedAtEpochMs == null && it.status == TaskStatusEntity.COMPLETED &&
                    it.completedAtEpochMs != null && it.completedAtEpochMs <= nowMs
            }
            .map { Instant.ofEpochMilli(it.completedAtEpochMs!!).atZone(now.zone).toLocalDate() }
        val perDay: Map<LocalDate, Int> = doneDays.groupingBy { it }.eachCount()
        fun weekOf(day: LocalDate) = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val perWeek: Map<LocalDate, Int> = doneDays.groupingBy(::weekOf).eachCount()

        val doneThisWeek = perWeek[weekStart] ?: 0
        val lastFour = (1..4).map { perWeek[weekStart.minusWeeks(it.toLong())] ?: 0 }
        val suggested = maxOf(3, ceil(lastFour.average()).toInt() + 1).coerceAtMost(100)

        val lastWeekDone = if (target != null && goalSetWeekStart != null && goalSetWeekStart < weekStart) {
            perWeek[weekStart.minusWeeks(1)] ?: 0
        } else null

        val bests = buildList {
            val thisWeekDays = perDay.filterKeys { it >= weekStart }
            val earlierDayBest = perDay.filterKeys { it < weekStart }.values.maxOrNull() ?: 0
            val bestDay = thisWeekDays.entries.maxWithOrNull(compareBy({ it.value }, { it.key }))
            if (bestDay != null && earlierDayBest > 0 && bestDay.value > earlierDayBest) {
                val name = bestDay.key.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                add("New best: ${tasksDone(bestDay.value)} on $name")
            }

            val earlierWeekBest = perWeek.filterKeys { it < weekStart }.values.maxOrNull() ?: 0
            if (earlierWeekBest > 0 && doneThisWeek > earlierWeekBest) add("Best week yet: ${tasksDone(doneThisWeek)}")

            val runs = runsOf(perDay.keys)
            val current = runs.firstOrNull { it.last == today || it.last == today.minusDays(1) }
            if (current != null && current.last >= weekStart && current.length >= 3) {
                val others = runs.filter { it !== current }
                if (others.isNotEmpty() && others.all { current.length > it.length }) {
                    add("Longest streak yet: ${current.length} days")
                }
            }
        }.take(2)

        return WeeklyGoalProgress(target, doneThisWeek, lastWeekDone, suggested, bests)
    }

    private class Run(val first: LocalDate, val last: LocalDate) {
        val length: Int get() = (last.toEpochDay() - first.toEpochDay()).toInt() + 1
    }

    /** Maximal runs of consecutive days. */
    private fun runsOf(days: Set<LocalDate>): List<Run> {
        val sorted = days.sorted()
        val runs = mutableListOf<Run>()
        var start: LocalDate? = null
        var prev: LocalDate? = null
        for (d in sorted) {
            if (prev == null || d != prev.plusDays(1)) {
                if (start != null) runs += Run(start, prev!!)
                start = d
            }
            prev = d
        }
        if (start != null) runs += Run(start, prev!!)
        return runs
    }

    private fun tasksDone(count: Int) = if (count == 1) "1 task done" else "$count tasks done"
}
