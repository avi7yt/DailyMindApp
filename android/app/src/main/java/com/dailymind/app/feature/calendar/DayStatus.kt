package com.dailymind.app.feature.calendar

import com.dailymind.app.core.database.EventStatusEntity
import com.dailymind.app.core.database.TaskStatusEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * What a day holds, by state: tasks due that day plus events starting that day. The calendar
 * draws it as one bar split by ratio, in progress order: done, in progress, to do, cancelled.
 */
data class DayStatus(
    val done: Int = 0,
    val inProgress: Int = 0,
    val toDo: Int = 0,
    val cancelled: Int = 0
) {
    val total: Int get() = done + inProgress + toDo + cancelled

    /** "2 done, 3 in progress, 4 cancelled" for screen readers; empty parts are left out. */
    fun describe(): String = listOfNotNull(
        done.takeIf { it > 0 }?.let { "$it done" },
        inProgress.takeIf { it > 0 }?.let { "$it in progress" },
        toDo.takeIf { it > 0 }?.let { "$it to do" },
        cancelled.takeIf { it > 0 }?.let { "$it cancelled" }
    ).joinToString(", ")

    operator fun plus(other: DayStatus) = DayStatus(
        done + other.done,
        inProgress + other.inProgress,
        toDo + other.toDo,
        cancelled + other.cancelled
    )

    companion object {
        fun of(status: TaskStatusEntity) = when (status) {
            TaskStatusEntity.COMPLETED -> DayStatus(done = 1)
            TaskStatusEntity.IN_PROGRESS -> DayStatus(inProgress = 1)
            TaskStatusEntity.TODO -> DayStatus(toDo = 1)
            TaskStatusEntity.CANCELLED -> DayStatus(cancelled = 1)
        }

        /**
         * How an event counts: a scheduled event that has already ended counts as done, since it
         * happened; one still to come counts as to do.
         */
        fun eventState(status: EventStatusEntity, endsAtEpochMs: Long, nowMs: Long): EventStatusEntity =
            if (status == EventStatusEntity.SCHEDULED && endsAtEpochMs <= nowMs) EventStatusEntity.COMPLETED else status

        fun of(status: EventStatusEntity) = when (status) {
            EventStatusEntity.COMPLETED -> DayStatus(done = 1)
            EventStatusEntity.SCHEDULED -> DayStatus(toDo = 1)
            EventStatusEntity.CANCELLED -> DayStatus(cancelled = 1)
        }

        /**
         * Builds the per-day map. [tasks] are (due time, status) and [events] are (start time,
         * status), in epoch milliseconds; tasks without a due date have no day and are skipped.
         */
        fun byDay(
            tasks: List<Pair<Long?, TaskStatusEntity>>,
            events: List<Pair<Long, EventStatusEntity>>,
            zone: ZoneId
        ): Map<LocalDate, DayStatus> {
            fun day(epochMs: Long) = Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()
            val result = HashMap<LocalDate, DayStatus>()
            tasks.forEach { (due, status) ->
                if (due != null) result.merge(day(due), of(status), DayStatus::plus)
            }
            events.forEach { (start, status) -> result.merge(day(start), of(status), DayStatus::plus) }
            return result
        }
    }
}
