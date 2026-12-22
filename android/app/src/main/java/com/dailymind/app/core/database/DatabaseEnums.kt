package com.dailymind.app.core.database

enum class SyncState {
    SYNCED,
    PENDING_CREATE,
    PENDING_UPDATE,
    PENDING_DELETE
}

/** Done or cancelled events stay on the calendar, but their reminders no longer fire. */
enum class EventStatusEntity {
    SCHEDULED,
    COMPLETED,
    CANCELLED
}

enum class TaskStatusEntity {
    TODO,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED
}

enum class TaskPriorityEntity {
    LOW,
    MEDIUM,
    HIGH,
    URGENT
}

enum class ReminderTargetTypeEntity {
    TASK,
    EVENT
}

enum class ReminderStatusEntity {
    SCHEDULED,
    TRIGGERED,
    SNOOZED,
    COMPLETED,
    CANCELLED
}
