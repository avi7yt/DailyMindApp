package com.dailymind.app.core.profile

import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/** One square in the Activity grid. Level 0 is nothing done; 1-3 scale to the busiest day. */
data class ActivityDay(
    val date: LocalDate,
    val done: Int,
    val level: Int,
    val isToday: Boolean,
    val isFuture: Boolean
)

/** Tasks finished per day over the last weeks, as Monday-first columns ending with this week. */
data class ActivityHistory(val weeks: List<List<ActivityDay>>) {
    val totalDone: Int get() = weeks.sumOf { week -> week.sumOf { it.done } }
    fun day(date: LocalDate): ActivityDay? = weeks.firstNotNullOfOrNull { week -> week.firstOrNull { it.date == date } }

    companion object {
        const val WEEKS = 16

        fun compute(tasks: List<TaskEntity>, now: ZonedDateTime, weeks: Int = WEEKS): ActivityHistory {
            val zone = now.zone
            val today = now.toLocalDate()
            val firstDay = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(weeks - 1L)
            val counts = tasks
                .filter { it.deletedAtEpochMs == null && it.status == TaskStatusEntity.COMPLETED && it.completedAtEpochMs != null }
                .map { Instant.ofEpochMilli(it.completedAtEpochMs!!).atZone(zone).toLocalDate() }
                .filter { !it.isBefore(firstDay) && !it.isAfter(today) }
                .groupingBy { it }
                .eachCount()
            val busiest = counts.values.maxOrNull() ?: 0
            fun level(done: Int): Int = when {
                done == 0 || busiest == 0 -> 0
                done * 3 <= busiest -> 1
                done * 3 <= busiest * 2 -> 2
                else -> 3
            }
            return ActivityHistory(
                (0 until weeks).map { w ->
                    (0 until 7).map { d ->
                        val date = firstDay.plusDays(w * 7L + d)
                        val done = counts[date] ?: 0
                        ActivityDay(date, done, level(done), isToday = date == today, isFuture = date.isAfter(today))
                    }
                }
            )
        }
    }
}
