package com.dailymind.app.core.briefing

import com.dailymind.app.core.database.EventEntity
import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What the daily briefing notification says. */
data class Briefing(
    /** Collapsed title, e.g. "2 events, 3 tasks today". */
    val title: String,
    /** Collapsed second line, e.g. "First up: Team sync at 3:00 PM". */
    val text: String,
    /** Expanded lines, one per item. */
    val lines: List<String>
)

/** Turns today's local tasks and events into the morning briefing. Pure, so it is unit-tested. */
object BriefingBuilder {

    private const val MAX_LINES = 6

    fun build(
        events: List<EventEntity>,
        tasks: List<TaskEntity>,
        pendingReview: Int,
        now: ZonedDateTime,
        is24Hour: Boolean
    ): Briefing {
        val zone = now.zone
        val dayStart = now.toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = now.toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val nowMs = now.toInstant().toEpochMilli()
        val timeFormat = DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", Locale.ENGLISH)
        fun time(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).format(timeFormat)
        // Date-only tasks (e.g. from Inbox capture) are stored as due 23:59 local: "today", not a time.
        fun isEndOfDay(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).let { it.hour == 23 && it.minute == 59 }

        val todayEvents = events
            .filter { it.deletedAtEpochMs == null && it.isActive && it.startsAtEpochMs < dayEnd && it.endsAtEpochMs > dayStart }
            .sortedWith(compareByDescending<EventEntity> { it.isAllDay }.thenBy { it.startsAtEpochMs })
        val openTasks = tasks.filter {
            it.deletedAtEpochMs == null &&
                it.status != TaskStatusEntity.COMPLETED && it.status != TaskStatusEntity.CANCELLED
        }
        val dueToday = openTasks
            .filter { it.dueAtEpochMs != null && it.dueAtEpochMs >= dayStart && it.dueAtEpochMs < dayEnd }
            .sortedBy { it.dueAtEpochMs }
        val overdue = openTasks.count { it.dueAtEpochMs != null && it.dueAtEpochMs < dayStart }

        val title = listOfNotNull(
            todayEvents.size.takeIf { it > 0 }?.let { plural(it, "event") },
            dueToday.size.takeIf { it > 0 }?.let { plural(it, "task") }
        ).joinToString(", ").ifEmpty { null }?.let { "$it today" } ?: "Your day is clear"

        // The next thing with a time, whether a meeting or a timed task.
        val nextEvent = todayEvents.firstOrNull { !it.isAllDay && it.startsAtEpochMs >= nowMs }
        val nextTask = dueToday.firstOrNull { it.dueAtEpochMs!! >= nowMs && !isEndOfDay(it.dueAtEpochMs) }
        val firstUp = when {
            nextEvent != null && (nextTask == null || nextEvent.startsAtEpochMs <= nextTask.dueAtEpochMs!!) ->
                "First up: ${nextEvent.title} at ${time(nextEvent.startsAtEpochMs)}"
            nextTask != null -> "First up: ${nextTask.title}, due ${time(nextTask.dueAtEpochMs!!)}"
            else -> null
        }
        val text = firstUp
            ?: dueToday.firstOrNull()?.let { "Due today: ${it.title}" }
            ?: overdue.takeIf { it > 0 }?.let { "${plural(it, "overdue task")} to catch up on" }
            ?: pendingReview.takeIf { it > 0 }?.let { "${plural(it, "suggestion")} to review in Inbox" }
            ?: "Nothing scheduled. Enjoy the free time."

        val itemLines = todayEvents.map { event ->
            val start = if (event.isAllDay || event.startsAtEpochMs < dayStart) "All day" else time(event.startsAtEpochMs)
            "$start  ${event.title}"
        } + dueToday.map { task ->
            val due = if (isEndOfDay(task.dueAtEpochMs!!)) "Today" else time(task.dueAtEpochMs)
            "$due  ${task.title}"
        }
        val shown = if (itemLines.size > MAX_LINES) itemLines.take(MAX_LINES - 1) + "+${itemLines.size - (MAX_LINES - 1)} more" else itemLines
        val lines = shown +
            listOfNotNull(
                overdue.takeIf { it > 0 }?.let { "${plural(it, "overdue task")}" },
                pendingReview.takeIf { it > 0 }?.let { "${plural(it, "suggestion")} to review in Inbox" }
            )

        return Briefing(title = title, text = text, lines = lines)
    }

    private fun plural(count: Int, noun: String) = if (count == 1) "1 $noun" else "$count ${noun}s"
}
