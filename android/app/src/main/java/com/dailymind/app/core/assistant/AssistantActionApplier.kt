package com.dailymind.app.core.assistant

import android.content.Context
import com.dailymind.app.core.database.TaskPriorityEntity
import com.dailymind.app.core.database.TaskStatusEntity
import com.dailymind.app.core.inbox.DefaultReminders
import com.dailymind.app.core.network.AssistantActionDto
import com.dailymind.app.core.sync.SyncScheduler
import com.dailymind.app.data.repository.ProductivityRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Applies an assistant's proposed change on this device; the normal sync carries it to the server. */
@Singleton
class AssistantActionApplier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: ProductivityRepository
) {
    class NotApplicable(message: String) : Exception(message)

    suspend fun apply(action: AssistantActionDto, nowMs: Long = System.currentTimeMillis()) {
        when (action.type) {
            "CREATE_TASK" -> createTask(action, nowMs)
            "CREATE_EVENT" -> createEvent(action, nowMs)
            "UPDATE_TASK" -> updateTask(action)
            "UPDATE_EVENT" -> updateEvent(action)
            "COMPLETE_TASK" -> {
                val id = action.targetId ?: throw NotApplicable("No task given")
                repository.findTask(id) ?: throw NotApplicable("That task no longer exists")
                repository.markTaskCompleted(id)
            }
            else -> throw NotApplicable("This app version can't do that yet")
        }
        SyncScheduler.syncSoon(context)
    }

    private suspend fun createTask(action: AssistantActionDto, nowMs: Long) {
        val title = action.title ?: throw NotApplicable("No title given")
        val due = action.dueAt.toEpochMs()
        repository.createTask(
            title = title,
            description = null,
            priority = action.priority.toPriority() ?: TaskPriorityEntity.MEDIUM,
            status = TaskStatusEntity.TODO,
            dueAtEpochMs = due,
            category = null,
            tags = emptyList(),
            subtaskTitles = emptyList(),
            reminders = listOfNotNull(DefaultReminders.forTask(due, due?.isDateOnly() == true, isReminder = false, nowMs = nowMs))
        )
    }

    private suspend fun createEvent(action: AssistantActionDto, nowMs: Long) {
        val title = action.title ?: throw NotApplicable("No title given")
        val start = action.startsAt.toEpochMs() ?: throw NotApplicable("No time given")
        val end = action.endsAt.toEpochMs() ?: start
        val allDay = action.isAllDay == true
        repository.createEvent(
            title = title,
            description = null,
            location = null,
            startsAtEpochMs = start,
            endsAtEpochMs = end,
            isAllDay = allDay,
            timezone = ZoneId.systemDefault().id,
            category = null,
            recurrenceRule = null,
            reminders = listOfNotNull(DefaultReminders.forEvent(start, allDay, nowMs))
        )
    }

    private suspend fun updateTask(action: AssistantActionDto) {
        val existing = repository.findTask(action.targetId ?: throw NotApplicable("No task given"))
            ?: throw NotApplicable("That task no longer exists")
        val task = existing.task
        val newDue = action.dueAt.toEpochMs() ?: task.dueAtEpochMs
        repository.updateTask(
            taskId = task.id,
            title = action.title ?: task.title,
            description = task.description,
            priority = action.priority.toPriority() ?: task.priority,
            status = task.status,
            dueAtEpochMs = newDue,
            category = task.category,
            tags = task.tagsCsv.split(',').filter { it.isNotBlank() }
        )
        val oldDue = task.dueAtEpochMs
        if (oldDue != null && newDue != null) repository.shiftReminders(existing.reminders, newDue - oldDue)
    }

    private suspend fun updateEvent(action: AssistantActionDto) {
        val existing = repository.findEvent(action.targetId ?: throw NotApplicable("No event given"))
            ?: throw NotApplicable("That event no longer exists")
        val event = existing.event
        val start = action.startsAt.toEpochMs() ?: event.startsAtEpochMs
        val end = action.endsAt.toEpochMs() ?: event.endsAtEpochMs
        val category = event.categoryId?.let { id -> repository.observeCategories().first().firstOrNull { it.id == id } }
        repository.updateEvent(
            eventId = event.id,
            title = action.title ?: event.title,
            description = event.description,
            location = event.location,
            startsAtEpochMs = start,
            endsAtEpochMs = end,
            isAllDay = action.isAllDay ?: event.isAllDay,
            timezone = event.timezone,
            category = category,
            recurrenceRule = event.recurrenceRule
        )
        repository.shiftReminders(existing.reminders, start - event.startsAtEpochMs)
    }

    private fun String?.toEpochMs(): Long? = this?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }

    private fun String?.toPriority(): TaskPriorityEntity? = this?.let { runCatching { TaskPriorityEntity.valueOf(it) }.getOrNull() }

    /** Date-only tasks are stored due at 23:59 local time. */
    private fun Long.isDateOnly(): Boolean {
        val time = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalTime()
        return time.hour == 23 && time.minute == 59
    }
}
