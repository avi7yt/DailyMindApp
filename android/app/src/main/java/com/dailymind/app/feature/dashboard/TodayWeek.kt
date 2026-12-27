package com.dailymind.app.feature.dashboard

import com.dailymind.app.core.database.EventEntity
import com.dailymind.app.core.database.EventStatusEntity
import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import com.dailymind.app.core.profile.TodayProgress
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** One day in Today's week strip. */
data class WeekStripDay(
    val date: LocalDate,
    /** Tasks due and events on that day, cancelled ones left out. */
    val itemCount: Int,
    val isToday: Boolean,
    val isSelected: Boolean
)

/** Today's week strip and heading. */
object TodayWeek {

    /** The Monday-first week that holds [today]. */
    fun week(today: LocalDate, selected: LocalDate, counts: Map<LocalDate, Int>): List<WeekStripDay> {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return (0L until 7L).map { offset ->
            val date = monday.plusDays(offset)
            WeekStripDay(date, counts[date] ?: 0, isToday = date == today, isSelected = date == selected)
        }
    }

    /** How many tasks are due and events happen on each day. Events count on every day they cover. */
    fun itemCounts(tasks: List<TaskEntity>, events: List<EventEntity>, zone: ZoneId): Map<LocalDate, Int> {
        val counts = mutableMapOf<LocalDate, Int>()
        tasks.forEach { task ->
            val due = task.dueAtEpochMs ?: return@forEach
            if (task.deletedAtEpochMs != null || task.status == TaskStatusEntity.CANCELLED) return@forEach
            val day = Instant.ofEpochMilli(due).atZone(zone).toLocalDate()
            counts[day] = (counts[day] ?: 0) + 1
        }
        events.forEach { event ->
            if (event.deletedAtEpochMs != null || event.status == EventStatusEntity.CANCELLED) return@forEach
            eventDays(event, zone).forEach { day -> counts[day] = (counts[day] ?: 0) + 1 }
        }
        return counts
    }

    /** The days an event covers. Ends are exclusive, so an event ending at midnight stops the day before. */
    fun eventDays(event: EventEntity, zone: ZoneId): List<LocalDate> {
        val start = Instant.ofEpochMilli(event.startsAtEpochMs).atZone(zone).toLocalDate()
        val end = Instant.ofEpochMilli(maxOf(event.startsAtEpochMs, event.endsAtEpochMs - 1)).atZone(zone).toLocalDate()
        return generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }.take(62).toList()
    }

    /** Today's big heading. */
    fun heading(progress: TodayProgress, eventsToday: Int): String {
        val left = progress.total - progress.doneToday
        return when {
            left > 0 -> if (left == 1) "1 task left today" else "$left tasks left today"
            progress.total > 0 -> "All done today"
            eventsToday > 0 -> if (eventsToday == 1) "1 event today" else "$eventsToday events today"
            else -> "Nothing due today"
        }
    }

    /** The title over another day's items: "Tomorrow", "Yesterday" or "Sunday 3 January". */
    fun dayTitle(date: LocalDate, today: LocalDate): String = when (date) {
        today.plusDays(1) -> "Tomorrow"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(DayTitleFormat)
    }

    private val DayTitleFormat = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
}
