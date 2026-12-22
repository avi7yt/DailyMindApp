package com.dailymind.app.core.database

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "tasks",
    indices = [
        Index("deletedAtEpochMs"),
        Index("status"),
        Index("dueAtEpochMs"),
        Index("syncState")
    ]
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String? = null,
    val status: TaskStatusEntity = TaskStatusEntity.TODO,
    val priority: TaskPriorityEntity = TaskPriorityEntity.MEDIUM,
    val dueAtEpochMs: Long? = null,
    val completedAtEpochMs: Long? = null,
    val category: String? = null,
    val tagsCsv: String = "",
    val syncState: SyncState = SyncState.PENDING_CREATE,
    val syncVersion: Int = 1,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val deletedAtEpochMs: Long? = null
)

@Entity(
    tableName = "subtasks",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("taskId"), Index("deletedAtEpochMs")]
)
data class SubtaskEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val title: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0,
    val syncState: SyncState = SyncState.PENDING_CREATE,
    val syncVersion: Int = 1,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val deletedAtEpochMs: Long? = null
)

@Entity(
    tableName = "event_categories",
    indices = [Index("name"), Index("deletedAtEpochMs")]
)
data class EventCategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String = "#3F51B5",
    val syncState: SyncState = SyncState.PENDING_CREATE,
    val syncVersion: Int = 1,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val deletedAtEpochMs: Long? = null
)

@Entity(
    tableName = "events",
    indices = [
        Index("startsAtEpochMs"),
        Index("categoryId"),
        Index("deletedAtEpochMs"),
        Index("syncState")
    ]
)
data class EventEntity(
    @PrimaryKey val id: String,
    val categoryId: String? = null,
    val categoryName: String? = null,
    val categoryColorHex: String? = null,
    val title: String,
    val description: String? = null,
    val location: String? = null,
    val startsAtEpochMs: Long,
    val endsAtEpochMs: Long,
    val isAllDay: Boolean = false,
    val timezone: String = "Asia/Kolkata",
    val recurrenceRule: String? = null,
    @ColumnInfo(defaultValue = "SCHEDULED")
    val status: EventStatusEntity = EventStatusEntity.SCHEDULED,
    /** Only for cancelled events; optional. */
    val cancelReason: String? = null,
    val statusAtEpochMs: Long? = null,
    val syncState: SyncState = SyncState.PENDING_CREATE,
    val syncVersion: Int = 1,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val deletedAtEpochMs: Long? = null
) {
    val isActive: Boolean get() = status == EventStatusEntity.SCHEDULED
}

@Entity(
    tableName = "reminders",
    indices = [
        Index("taskId"),
        Index("eventId"),
        Index("remindAtEpochMs"),
        Index("deletedAtEpochMs"),
        Index("syncState")
    ]
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    val targetType: ReminderTargetTypeEntity,
    val taskId: String? = null,
    val eventId: String? = null,
    val title: String,
    val remindAtEpochMs: Long,
    val status: ReminderStatusEntity = ReminderStatusEntity.SCHEDULED,
    val snoozedUntilEpochMs: Long? = null,
    val minutesBefore: Int? = null,
    val syncState: SyncState = SyncState.PENDING_CREATE,
    val syncVersion: Int = 1,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val deletedAtEpochMs: Long? = null
)

data class TaskWithRelations(
    @Embedded val task: TaskEntity,
    @Relation(parentColumn = "id", entityColumn = "taskId")
    val subtasks: List<SubtaskEntity>,
    @Relation(parentColumn = "id", entityColumn = "taskId")
    val reminders: List<ReminderEntity>
)

data class EventWithReminders(
    @Embedded val event: EventEntity,
    @Relation(parentColumn = "id", entityColumn = "eventId")
    val reminders: List<ReminderEntity>
)
