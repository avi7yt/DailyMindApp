package com.dailymind.app.feature.work

import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import java.time.Instant
import java.time.ZoneId

/**
 * What a task's badge says. The stored status only knows to do / in progress / done / cancelled;
 * for a to-do task the due time decides the rest:
 * - no due date: To do
 * - due on a later day: Upcoming
 * - due today and the time hasn't passed: Active (its day has come)
 * - due time passed: Overdue
 */
enum class TaskDisplayStatus(val label: String) {
    TODO("To do"),
    UPCOMING("Upcoming"),
    ACTIVE("Active"),
    OVERDUE("Overdue"),
    IN_PROGRESS("In progress"),
    DONE("Done"),
    CANCELLED("Cancelled");

    val isOpen: Boolean get() = this != DONE && this != CANCELLED

    companion object {
        fun of(task: TaskEntity, nowMs: Long, zone: ZoneId): TaskDisplayStatus = when (task.status) {
            TaskStatusEntity.COMPLETED -> DONE
            TaskStatusEntity.CANCELLED -> CANCELLED
            TaskStatusEntity.IN_PROGRESS -> IN_PROGRESS
            TaskStatusEntity.TODO -> {
                val due = task.dueAtEpochMs
                when {
                    due == null -> TODO
                    due < nowMs -> OVERDUE
                    Instant.ofEpochMilli(due).atZone(zone).toLocalDate() ==
                        Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate() -> ACTIVE
                    else -> UPCOMING
                }
            }
        }

        /** One line for the editor, so it's clear why a task shows the badge it does. */
        fun explain(status: TaskDisplayStatus): String = when (status) {
            TODO -> "No due date yet"
            UPCOMING -> "Becomes Active on its due day"
            ACTIVE -> "Due today"
            OVERDUE -> "Due time has passed"
            IN_PROGRESS -> "You've started it"
            DONE -> "Finished"
            CANCELLED -> "Won't be done"
        }
    }
}

/** How long a finished task stays in the Current list before it moves to Done or Cancelled only. */
const val RECENTLY_FINISHED_MS = 24 * 60 * 60 * 1000L

/** Current list: open tasks, plus tasks finished in the last day so a tick doesn't make them vanish. */
fun TaskEntity.isCurrent(nowMs: Long): Boolean = when (status) {
    TaskStatusEntity.TODO, TaskStatusEntity.IN_PROGRESS -> true
    TaskStatusEntity.COMPLETED -> nowMs - (completedAtEpochMs ?: updatedAtEpochMs) <= RECENTLY_FINISHED_MS
    TaskStatusEntity.CANCELLED -> nowMs - updatedAtEpochMs <= RECENTLY_FINISHED_MS
}
