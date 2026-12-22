package com.dailymind.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyMindDao {

    // Tasks
    @Transaction
    @Query("SELECT * FROM tasks WHERE deletedAtEpochMs IS NULL ORDER BY CASE WHEN dueAtEpochMs IS NULL THEN 1 ELSE 0 END, dueAtEpochMs ASC, updatedAtEpochMs DESC")
    fun observeTasksWithRelations(): Flow<List<TaskWithRelations>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskWithRelations(taskId: String): TaskWithRelations?

    @Query("SELECT * FROM tasks WHERE syncState != 'SYNCED'")
    suspend fun getPendingSyncTasks(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTasks(tasks: List<TaskEntity>)

    @Query("DELETE FROM tasks")
    suspend fun clearTasks()

    @Query("SELECT id FROM tasks WHERE syncState = 'SYNCED' AND deletedAtEpochMs IS NULL")
    suspend fun getSyncedLiveTaskIds(): List<String>

    /** Tasks deleted on the server (another device, or a Notion page that left the import). */
    @Query("UPDATE tasks SET deletedAtEpochMs = :nowMs, updatedAtEpochMs = :nowMs WHERE id IN (:ids)")
    suspend fun markTasksDeletedRemotely(ids: List<String>, nowMs: Long)

    // Subtasks
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubtask(subtask: SubtaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubtasks(subtasks: List<SubtaskEntity>)

    @Query("SELECT * FROM subtasks WHERE id = :subtaskId LIMIT 1")
    suspend fun getSubtask(subtaskId: String): SubtaskEntity?

    @Query("UPDATE subtasks SET deletedAtEpochMs = :nowMs, updatedAtEpochMs = :nowMs, syncState = :syncState WHERE taskId = :taskId AND deletedAtEpochMs IS NULL")
    suspend fun softDeleteSubtasksForTask(taskId: String, nowMs: Long, syncState: SyncState)

    @Query("DELETE FROM subtasks")
    suspend fun clearSubtasks()

    // Events & Categories
    @Transaction
    @Query("SELECT * FROM events WHERE deletedAtEpochMs IS NULL ORDER BY startsAtEpochMs ASC")
    fun observeEventsWithReminders(): Flow<List<EventWithReminders>>

    @Transaction
    @Query("SELECT * FROM events WHERE id = :eventId LIMIT 1")
    suspend fun getEventWithReminders(eventId: String): EventWithReminders?

    @Query("SELECT * FROM events WHERE syncState != 'SYNCED'")
    suspend fun getPendingSyncEvents(): List<EventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(event: EventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvents(events: List<EventEntity>)

    @Query("SELECT * FROM event_categories WHERE deletedAtEpochMs IS NULL ORDER BY name ASC")
    fun observeEventCategories(): Flow<List<EventCategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEventCategory(category: EventCategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEventCategories(categories: List<EventCategoryEntity>)

    @Query("DELETE FROM events")
    suspend fun clearEvents()

    @Query("SELECT id FROM events WHERE syncState = 'SYNCED' AND deletedAtEpochMs IS NULL")
    suspend fun getSyncedLiveEventIds(): List<String>

    /** Events deleted on the server (another device, or Google Calendar). */
    @Query("UPDATE events SET deletedAtEpochMs = :nowMs, updatedAtEpochMs = :nowMs WHERE id IN (:ids)")
    suspend fun markEventsDeletedRemotely(ids: List<String>, nowMs: Long)

    @Query("DELETE FROM event_categories")
    suspend fun clearCategories()

    // Reminders
    @Query("SELECT * FROM reminders WHERE deletedAtEpochMs IS NULL ORDER BY remindAtEpochMs ASC")
    fun observeReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :reminderId LIMIT 1")
    suspend fun getReminder(reminderId: String): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE syncState != 'SYNCED'")
    suspend fun getPendingSyncReminders(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(reminder: ReminderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminders(reminders: List<ReminderEntity>)

    @Query("UPDATE reminders SET deletedAtEpochMs = :nowMs, updatedAtEpochMs = :nowMs, syncState = :syncState WHERE taskId = :taskId AND deletedAtEpochMs IS NULL")
    suspend fun softDeleteRemindersForTask(taskId: String, nowMs: Long, syncState: SyncState)

    @Query("UPDATE reminders SET deletedAtEpochMs = :nowMs, updatedAtEpochMs = :nowMs, syncState = :syncState WHERE eventId = :eventId AND deletedAtEpochMs IS NULL")
    suspend fun softDeleteRemindersForEvent(eventId: String, nowMs: Long, syncState: SyncState)

    @Query("DELETE FROM reminders")
    suspend fun clearReminders()

    @Query("SELECT id FROM reminders WHERE syncState = 'SYNCED' AND deletedAtEpochMs IS NULL")
    suspend fun getSyncedLiveReminderIds(): List<String>

    @Query("UPDATE reminders SET deletedAtEpochMs = :nowMs, updatedAtEpochMs = :nowMs WHERE id IN (:ids) OR (eventId IN (:eventIds) AND deletedAtEpochMs IS NULL)")
    suspend fun markRemindersDeletedRemotely(ids: List<String>, eventIds: List<String>, nowMs: Long)
}
