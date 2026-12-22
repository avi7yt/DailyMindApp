package com.dailymind.app.data.repository

import com.dailymind.app.core.database.DailyMindDao
import com.dailymind.app.core.database.EventCategoryEntity
import com.dailymind.app.core.database.EventEntity
import com.dailymind.app.core.database.EventStatusEntity
import com.dailymind.app.core.database.EventWithReminders
import com.dailymind.app.core.database.ReminderEntity
import com.dailymind.app.core.database.ReminderStatusEntity
import com.dailymind.app.core.database.ReminderTargetTypeEntity
import com.dailymind.app.core.database.SubtaskEntity
import com.dailymind.app.core.database.SyncState
import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskPriorityEntity
import com.dailymind.app.core.database.TaskStatusEntity
import com.dailymind.app.core.database.TaskWithRelations
import com.dailymind.app.core.datastore.AuthTokenStore
import com.dailymind.app.core.network.CreateCategoryRequest
import com.dailymind.app.core.network.CreateEventRequest
import com.dailymind.app.core.network.CreateReminderInputDto
import com.dailymind.app.core.network.CreateReminderRequest
import com.dailymind.app.core.network.CreateSubtaskInputDto
import com.dailymind.app.core.network.CreateTaskRequest
import com.dailymind.app.core.network.DailyMindApiService
import com.dailymind.app.core.network.EventCategoryDto
import com.dailymind.app.core.network.EventDto
import com.dailymind.app.core.network.ReminderDto
import com.dailymind.app.core.network.SubtaskDto
import com.dailymind.app.core.network.TaskDto
import com.dailymind.app.core.network.UpdateEventRequest
import com.dailymind.app.core.network.UpdateReminderRequest
import com.dailymind.app.core.network.UpdateSubtaskRequest
import com.dailymind.app.core.network.UpdateTaskRequest
import android.os.Build
import android.util.Log
import com.dailymind.app.BuildConfig
import com.dailymind.app.core.datastore.AppPreferencesRepository
import com.dailymind.app.core.network.DevAuthRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class NewReminderDraft(
    val title: String? = null,
    val remindAtEpochMs: Long,
    val minutesBefore: Int? = null
)

@Singleton
class ProductivityRepository @Inject constructor(
    private val dao: DailyMindDao,
    private val apiService: DailyMindApiService,
    private val tokenStore: AuthTokenStore,
    private val preferencesRepository: AppPreferencesRepository
) {
    fun observeTasks(): Flow<List<TaskWithRelations>> =
        dao.observeTasksWithRelations().map { list ->
            list.map { relation ->
                relation.copy(
                    subtasks = relation.subtasks
                        .filter { it.deletedAtEpochMs == null }
                        .sortedWith(compareBy({ it.sortOrder }, { it.createdAtEpochMs })),
                    reminders = relation.reminders
                        .filter { it.deletedAtEpochMs == null }
                        .sortedBy { it.remindAtEpochMs }
                )
            }
        }

    fun observeEvents(): Flow<List<EventWithReminders>> =
        dao.observeEventsWithReminders().map { list ->
            list.map { relation ->
                relation.copy(
                    reminders = relation.reminders
                        .filter { it.deletedAtEpochMs == null }
                        .sortedBy { it.remindAtEpochMs }
                )
            }
        }

    fun observeCategories(): Flow<List<EventCategoryEntity>> = dao.observeEventCategories()

    fun observeReminders(): Flow<List<ReminderEntity>> = dao.observeReminders()

    private fun hasRemoteToken(): Boolean =
        !tokenStore.currentTokensSync().accessToken.isNullOrBlank()

    suspend fun createTask(
        title: String,
        description: String?,
        priority: TaskPriorityEntity,
        status: TaskStatusEntity,
        dueAtEpochMs: Long?,
        category: String?,
        tags: List<String>,
        subtaskTitles: List<String>,
        reminders: List<NewReminderDraft>
    ): String {
        val nowMs = System.currentTimeMillis()
        val taskId = UUID.randomUUID().toString()
        val cleanTitle = title.trim()
        val cleanTags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

        val taskEntity = TaskEntity(
            id = taskId,
            title = cleanTitle,
            description = description?.trim()?.ifBlank { null },
            status = status,
            priority = priority,
            dueAtEpochMs = dueAtEpochMs,
            completedAtEpochMs = if (status == TaskStatusEntity.COMPLETED) nowMs else null,
            category = category?.trim()?.ifBlank { null },
            tagsCsv = cleanTags.joinToString(","),
            syncState = SyncState.PENDING_CREATE,
            createdAtEpochMs = nowMs,
            updatedAtEpochMs = nowMs
        )
        dao.upsertTask(taskEntity)

        val subtaskEntities = subtaskTitles
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { index, stTitle ->
                SubtaskEntity(
                    id = UUID.randomUUID().toString(),
                    taskId = taskId,
                    title = stTitle,
                    isCompleted = false,
                    sortOrder = index,
                    syncState = SyncState.PENDING_CREATE,
                    createdAtEpochMs = nowMs,
                    updatedAtEpochMs = nowMs
                )
            }
        if (subtaskEntities.isNotEmpty()) {
            dao.upsertSubtasks(subtaskEntities)
        }

        val reminderEntities = reminders.map { rem ->
            ReminderEntity(
                id = UUID.randomUUID().toString(),
                targetType = ReminderTargetTypeEntity.TASK,
                taskId = taskId,
                title = rem.title?.trim()?.ifBlank { null } ?: cleanTitle,
                remindAtEpochMs = rem.remindAtEpochMs,
                minutesBefore = rem.minutesBefore,
                syncState = SyncState.PENDING_CREATE,
                createdAtEpochMs = nowMs,
                updatedAtEpochMs = nowMs
            )
        }
        if (reminderEntities.isNotEmpty()) {
            dao.upsertReminders(reminderEntities)
        }

        if (hasRemoteToken()) {
            runCatching {
                val response = apiService.createTask(
                    CreateTaskRequest(
                        id = taskId,
                        title = taskEntity.title,
                        description = taskEntity.description,
                        status = taskEntity.status.name,
                        priority = taskEntity.priority.name,
                        dueAt = dueAtEpochMs?.let { Instant.ofEpochMilli(it).toString() },
                        category = taskEntity.category,
                        tags = cleanTags,
                        subtasks = subtaskEntities.map {
                            CreateSubtaskInputDto(
                                id = it.id,
                                title = it.title,
                                isCompleted = it.isCompleted,
                                sortOrder = it.sortOrder
                            )
                        },
                        reminders = reminderEntities.map {
                            CreateReminderInputDto(
                                id = it.id,
                                title = it.title,
                                remindAt = Instant.ofEpochMilli(it.remindAtEpochMs).toString(),
                                minutesBefore = it.minutesBefore
                            )
                        }
                    )
                )
                response.data?.let { saveRemoteTask(it) }
            }
        }
        return taskId
    }

    suspend fun updateTask(
        taskId: String,
        title: String,
        description: String?,
        priority: TaskPriorityEntity,
        status: TaskStatusEntity,
        dueAtEpochMs: Long?,
        category: String?,
        tags: List<String>
    ) {
        val existing = dao.getTaskWithRelations(taskId)?.task ?: return
        val nowMs = System.currentTimeMillis()
        val cleanTags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val nextCompletedAt = when (status) {
            TaskStatusEntity.COMPLETED -> existing.completedAtEpochMs ?: nowMs
            else -> null
        }

        val updated = existing.copy(
            title = title.trim(),
            description = description?.trim()?.ifBlank { null },
            priority = priority,
            status = status,
            dueAtEpochMs = dueAtEpochMs,
            completedAtEpochMs = nextCompletedAt,
            category = category?.trim()?.ifBlank { null },
            tagsCsv = cleanTags.joinToString(","),
            syncState = if (existing.syncState == SyncState.PENDING_CREATE) {
                SyncState.PENDING_CREATE
            } else {
                SyncState.PENDING_UPDATE
            },
            updatedAtEpochMs = nowMs
        )
        dao.upsertTask(updated)

        if (hasRemoteToken()) {
            runCatching {
                val res = apiService.updateTask(
                    id = taskId,
                    request = UpdateTaskRequest(
                        title = updated.title,
                        description = updated.description,
                        status = updated.status.name,
                        priority = updated.priority.name,
                        dueAt = dueAtEpochMs?.let { Instant.ofEpochMilli(it).toString() },
                        category = updated.category,
                        tags = cleanTags
                    )
                )
                res.data?.let { saveRemoteTask(it) }
            }
        }
    }

    /** Completes a task (used by the reminder notification's "Mark done" action). No-op if already done. */
    suspend fun markTaskCompleted(taskId: String) {
        val task = dao.getTaskWithRelations(taskId)?.task ?: return
        if (task.status == TaskStatusEntity.COMPLETED || task.deletedAtEpochMs != null) return
        toggleTaskCompleted(task)
    }

    suspend fun findTask(taskId: String): TaskWithRelations? =
        dao.getTaskWithRelations(taskId)?.takeIf { it.task.deletedAtEpochMs == null }

    suspend fun findEvent(eventId: String): EventWithReminders? =
        dao.getEventWithReminders(eventId)?.takeIf { it.event.deletedAtEpochMs == null }

    /**
     * Moves an item's upcoming reminders by [deltaMs] after the item itself moved.
     * Reminders that already fired are left alone. Pushed on the next sync.
     */
    suspend fun shiftReminders(reminders: List<ReminderEntity>, deltaMs: Long) {
        if (deltaMs == 0L) return
        val nowMs = System.currentTimeMillis()
        reminders
            .filter { it.deletedAtEpochMs == null && (it.status == ReminderStatusEntity.SCHEDULED || it.status == ReminderStatusEntity.SNOOZED) }
            .forEach { reminder ->
                dao.upsertReminder(
                    reminder.copy(
                        remindAtEpochMs = reminder.remindAtEpochMs + deltaMs,
                        snoozedUntilEpochMs = null,
                        status = ReminderStatusEntity.SCHEDULED,
                        syncState = if (reminder.syncState == SyncState.PENDING_CREATE) SyncState.PENDING_CREATE else SyncState.PENDING_UPDATE,
                        updatedAtEpochMs = nowMs
                    )
                )
            }
    }

    /** True when the app holds backend tokens (i.e. the user is signed in to the server). */
    fun hasBackendSession(): Boolean = hasRemoteToken()

    suspend fun toggleTaskCompleted(task: TaskEntity) {
        val nextStatus = if (task.status == TaskStatusEntity.COMPLETED) {
            TaskStatusEntity.TODO
        } else {
            TaskStatusEntity.COMPLETED
        }
        val tags = task.tagsCsv.split(",").filter { it.isNotBlank() }
        updateTask(
            taskId = task.id,
            title = task.title,
            description = task.description,
            priority = task.priority,
            status = nextStatus,
            dueAtEpochMs = task.dueAtEpochMs,
            category = task.category,
            tags = tags
        )
    }

    suspend fun deleteTask(taskId: String) {
        val existing = dao.getTaskWithRelations(taskId)?.task ?: return
        val nowMs = System.currentTimeMillis()
        dao.upsertTask(
            existing.copy(
                deletedAtEpochMs = nowMs,
                updatedAtEpochMs = nowMs,
                syncState = SyncState.PENDING_DELETE
            )
        )
        dao.softDeleteSubtasksForTask(taskId, nowMs, SyncState.PENDING_DELETE)
        dao.softDeleteRemindersForTask(taskId, nowMs, SyncState.PENDING_DELETE)

        if (hasRemoteToken()) {
            runCatching {
                apiService.deleteTask(taskId)
                dao.upsertTask(
                    existing.copy(
                        deletedAtEpochMs = nowMs,
                        updatedAtEpochMs = nowMs,
                        syncState = SyncState.SYNCED
                    )
                )
            }
        }
    }

    suspend fun addSubtask(taskId: String, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val nowMs = System.currentTimeMillis()
        val existingCount = dao.getTaskWithRelations(taskId)?.subtasks?.size ?: 0
        val subtaskId = UUID.randomUUID().toString()
        val entity = SubtaskEntity(
            id = subtaskId,
            taskId = taskId,
            title = clean,
            isCompleted = false,
            sortOrder = existingCount,
            syncState = SyncState.PENDING_CREATE,
            createdAtEpochMs = nowMs,
            updatedAtEpochMs = nowMs
        )
        dao.upsertSubtask(entity)

        if (hasRemoteToken()) {
            runCatching {
                val res = apiService.createSubtask(
                    taskId = taskId,
                    request = CreateSubtaskInputDto(
                        id = subtaskId,
                        title = clean,
                        isCompleted = false,
                        sortOrder = existingCount
                    )
                )
                res.data?.let { dao.upsertSubtask(it.toEntity()) }
            }
        }
    }

    suspend fun toggleSubtask(subtask: SubtaskEntity) {
        val nowMs = System.currentTimeMillis()
        val updated = subtask.copy(
            isCompleted = !subtask.isCompleted,
            syncState = if (subtask.syncState == SyncState.PENDING_CREATE) {
                SyncState.PENDING_CREATE
            } else {
                SyncState.PENDING_UPDATE
            },
            updatedAtEpochMs = nowMs
        )
        dao.upsertSubtask(updated)

        if (hasRemoteToken()) {
            runCatching {
                val res = apiService.updateSubtask(
                    taskId = subtask.taskId,
                    subtaskId = subtask.id,
                    request = UpdateSubtaskRequest(isCompleted = updated.isCompleted)
                )
                res.data?.let { dao.upsertSubtask(it.toEntity()) }
            }
        }
    }

    suspend fun deleteSubtask(taskId: String, subtaskId: String) {
        val existing = dao.getSubtask(subtaskId) ?: return
        val nowMs = System.currentTimeMillis()
        dao.upsertSubtask(
            existing.copy(
                deletedAtEpochMs = nowMs,
                updatedAtEpochMs = nowMs,
                syncState = SyncState.PENDING_DELETE
            )
        )
        if (hasRemoteToken()) {
            runCatching {
                apiService.deleteSubtask(taskId, subtaskId)
                dao.upsertSubtask(
                    existing.copy(
                        deletedAtEpochMs = nowMs,
                        updatedAtEpochMs = nowMs,
                        syncState = SyncState.SYNCED
                    )
                )
            }
        }
    }

    // Calendar Events & Categories
    suspend fun createCategory(name: String, colorHex: String = "#6879E8"): EventCategoryEntity {
        val nowMs = System.currentTimeMillis()
        val categoryId = UUID.randomUUID().toString()
        val entity = EventCategoryEntity(
            id = categoryId,
            name = name.trim(),
            colorHex = colorHex,
            syncState = SyncState.PENDING_CREATE,
            createdAtEpochMs = nowMs,
            updatedAtEpochMs = nowMs
        )
        dao.upsertEventCategory(entity)

        if (hasRemoteToken()) {
            runCatching {
                val res = apiService.createCategory(
                    CreateCategoryRequest(id = categoryId, name = entity.name, colorHex = colorHex)
                )
                res.data?.let {
                    dao.upsertEventCategory(it.toEntity(nowMs))
                    return it.toEntity(nowMs)
                }
            }
        }
        return entity
    }

    suspend fun createEvent(
        title: String,
        description: String?,
        location: String?,
        startsAtEpochMs: Long,
        endsAtEpochMs: Long,
        isAllDay: Boolean,
        timezone: String,
        category: EventCategoryEntity?,
        recurrenceRule: String?,
        reminders: List<NewReminderDraft>
    ): String {
        val nowMs = System.currentTimeMillis()
        val eventId = UUID.randomUUID().toString()
        val cleanTitle = title.trim()

        val eventEntity = EventEntity(
            id = eventId,
            categoryId = category?.id,
            categoryName = category?.name,
            categoryColorHex = category?.colorHex,
            title = cleanTitle,
            description = description?.trim()?.ifBlank { null },
            location = location?.trim()?.ifBlank { null },
            startsAtEpochMs = startsAtEpochMs,
            endsAtEpochMs = maxOf(endsAtEpochMs, startsAtEpochMs),
            isAllDay = isAllDay,
            timezone = timezone.ifBlank { "Asia/Kolkata" },
            recurrenceRule = recurrenceRule?.ifBlank { null },
            syncState = SyncState.PENDING_CREATE,
            createdAtEpochMs = nowMs,
            updatedAtEpochMs = nowMs
        )
        dao.upsertEvent(eventEntity)

        val reminderEntities = reminders.map { rem ->
            ReminderEntity(
                id = UUID.randomUUID().toString(),
                targetType = ReminderTargetTypeEntity.EVENT,
                eventId = eventId,
                title = rem.title?.trim()?.ifBlank { null } ?: cleanTitle,
                remindAtEpochMs = rem.remindAtEpochMs,
                minutesBefore = rem.minutesBefore,
                syncState = SyncState.PENDING_CREATE,
                createdAtEpochMs = nowMs,
                updatedAtEpochMs = nowMs
            )
        }
        if (reminderEntities.isNotEmpty()) {
            dao.upsertReminders(reminderEntities)
        }

        if (hasRemoteToken()) {
            runCatching {
                val res = apiService.createEvent(
                    CreateEventRequest(
                        id = eventId,
                        categoryId = category?.id,
                        title = eventEntity.title,
                        description = eventEntity.description,
                        location = eventEntity.location,
                        startsAt = Instant.ofEpochMilli(eventEntity.startsAtEpochMs).toString(),
                        endsAt = Instant.ofEpochMilli(eventEntity.endsAtEpochMs).toString(),
                        isAllDay = eventEntity.isAllDay,
                        timezone = eventEntity.timezone,
                        recurrenceRule = eventEntity.recurrenceRule,
                        reminders = reminderEntities.map {
                            CreateReminderInputDto(
                                id = it.id,
                                title = it.title,
                                remindAt = Instant.ofEpochMilli(it.remindAtEpochMs).toString(),
                                minutesBefore = it.minutesBefore
                            )
                        }
                    )
                )
                res.data?.let { saveRemoteEvent(it) }
            }
        }
        return eventId
    }

    suspend fun updateEvent(
        eventId: String,
        title: String,
        description: String?,
        location: String?,
        startsAtEpochMs: Long,
        endsAtEpochMs: Long,
        isAllDay: Boolean,
        timezone: String,
        category: EventCategoryEntity?,
        recurrenceRule: String?
    ) {
        val existing = dao.getEventWithReminders(eventId)?.event ?: return
        val nowMs = System.currentTimeMillis()
        val updated = existing.copy(
            categoryId = category?.id,
            categoryName = category?.name,
            categoryColorHex = category?.colorHex,
            title = title.trim(),
            description = description?.trim()?.ifBlank { null },
            location = location?.trim()?.ifBlank { null },
            startsAtEpochMs = startsAtEpochMs,
            endsAtEpochMs = maxOf(endsAtEpochMs, startsAtEpochMs),
            isAllDay = isAllDay,
            timezone = timezone.ifBlank { "Asia/Kolkata" },
            recurrenceRule = recurrenceRule?.ifBlank { null },
            syncState = if (existing.syncState == SyncState.PENDING_CREATE) {
                SyncState.PENDING_CREATE
            } else {
                SyncState.PENDING_UPDATE
            },
            updatedAtEpochMs = nowMs
        )
        dao.upsertEvent(updated)

        if (hasRemoteToken()) {
            runCatching {
                val res = apiService.updateEvent(
                    id = eventId,
                    request = UpdateEventRequest(
                        categoryId = updated.categoryId,
                        title = updated.title,
                        description = updated.description,
                        location = updated.location,
                        startsAt = Instant.ofEpochMilli(updated.startsAtEpochMs).toString(),
                        endsAt = Instant.ofEpochMilli(updated.endsAtEpochMs).toString(),
                        isAllDay = updated.isAllDay,
                        timezone = updated.timezone,
                        recurrenceRule = updated.recurrenceRule,
                        status = updated.status.name,
                        cancelReason = updated.cancelReason.statusReason(updated.status)
                    )
                )
                res.data?.let { saveRemoteEvent(it) }
            }
        }
    }

    suspend fun deleteEvent(eventId: String) {
        val existing = dao.getEventWithReminders(eventId)?.event ?: return
        val nowMs = System.currentTimeMillis()
        dao.upsertEvent(
            existing.copy(
                deletedAtEpochMs = nowMs,
                updatedAtEpochMs = nowMs,
                syncState = SyncState.PENDING_DELETE
            )
        )
        dao.softDeleteRemindersForEvent(eventId, nowMs, SyncState.PENDING_DELETE)

        if (hasRemoteToken()) {
            runCatching {
                apiService.deleteEvent(eventId)
                dao.upsertEvent(
                    existing.copy(
                        deletedAtEpochMs = nowMs,
                        updatedAtEpochMs = nowMs,
                        syncState = SyncState.SYNCED
                    )
                )
            }
        }
    }

    /**
     * Marks an event done, cancelled (with an optional reason) or back to scheduled.
     * Reminders stay stored but don't fire while the event isn't scheduled.
     */
    suspend fun setEventStatus(eventId: String, status: EventStatusEntity, cancelReason: String? = null) {
        val existing = dao.getEventWithReminders(eventId)?.event ?: return
        val nowMs = System.currentTimeMillis()
        val updated = existing.copy(
            status = status,
            cancelReason = if (status == EventStatusEntity.CANCELLED) cancelReason?.trim()?.ifBlank { null } else null,
            statusAtEpochMs = if (status != existing.status) nowMs else existing.statusAtEpochMs,
            syncState = if (existing.syncState == SyncState.PENDING_CREATE) SyncState.PENDING_CREATE else SyncState.PENDING_UPDATE,
            updatedAtEpochMs = nowMs
        )
        dao.upsertEvent(updated)

        if (hasRemoteToken() && updated.syncState == SyncState.PENDING_UPDATE) {
            runCatching {
                apiService.updateEvent(
                    id = eventId,
                    request = UpdateEventRequest(
                        status = updated.status.name,
                        cancelReason = updated.cancelReason.statusReason(updated.status)
                    )
                ).data?.let { saveRemoteEvent(it) }
            }
        }
    }

    // Manual Reminders
    suspend fun addReminder(
        targetType: ReminderTargetTypeEntity,
        taskId: String?,
        eventId: String?,
        title: String,
        remindAtEpochMs: Long,
        minutesBefore: Int? = null
    ): String {
        val nowMs = System.currentTimeMillis()
        val reminderId = UUID.randomUUID().toString()
        val entity = ReminderEntity(
            id = reminderId,
            targetType = targetType,
            taskId = taskId,
            eventId = eventId,
            title = title.trim(),
            remindAtEpochMs = remindAtEpochMs,
            minutesBefore = minutesBefore,
            syncState = SyncState.PENDING_CREATE,
            createdAtEpochMs = nowMs,
            updatedAtEpochMs = nowMs
        )
        dao.upsertReminder(entity)

        if (hasRemoteToken()) {
            runCatching {
                val res = apiService.createReminder(
                    CreateReminderRequest(
                        id = reminderId,
                        targetType = targetType.name,
                        taskId = taskId,
                        eventId = eventId,
                        title = entity.title,
                        remindAt = Instant.ofEpochMilli(remindAtEpochMs).toString(),
                        minutesBefore = minutesBefore
                    )
                )
                res.data?.let { dao.upsertReminder(it.toEntity()) }
            }
        }
        return reminderId
    }

    suspend fun deleteReminder(reminderId: String) {
        val existing = dao.getReminder(reminderId) ?: return
        val nowMs = System.currentTimeMillis()
        dao.upsertReminder(
            existing.copy(
                deletedAtEpochMs = nowMs,
                updatedAtEpochMs = nowMs,
                syncState = SyncState.PENDING_DELETE
            )
        )
        if (hasRemoteToken()) {
            runCatching {
                apiService.deleteReminder(reminderId)
                dao.upsertReminder(
                    existing.copy(
                        deletedAtEpochMs = nowMs,
                        updatedAtEpochMs = nowMs,
                        syncState = SyncState.SYNCED
                    )
                )
            }
        }
    }

    suspend fun updateReminderStatus(
        reminderId: String,
        status: ReminderStatusEntity,
        snoozedUntilEpochMs: Long? = null
    ) {
        val existing = dao.getReminder(reminderId) ?: return
        val nowMs = System.currentTimeMillis()
        val updated = existing.copy(
            status = status,
            snoozedUntilEpochMs = snoozedUntilEpochMs,
            syncState = if (existing.syncState == SyncState.PENDING_CREATE) {
                SyncState.PENDING_CREATE
            } else {
                SyncState.PENDING_UPDATE
            },
            updatedAtEpochMs = nowMs
        )
        dao.upsertReminder(updated)

        if (hasRemoteToken()) {
            runCatching {
                val res = apiService.updateReminder(
                    id = reminderId,
                    request = UpdateReminderRequest(
                        status = status.name,
                        snoozedUntil = snoozedUntilEpochMs?.let { Instant.ofEpochMilli(it).toString() }
                    )
                )
                res.data?.let { dao.upsertReminder(it.toEntity()) }
            }
        }
    }

    /**
     * Makes sure we hold a backend session. If the user signed in while the backend was
     * unreachable, no tokens were stored and every API call was skipped forever. In debug
     * builds we recover by (re)creating a dev session for the signed-in email.
     */
    private suspend fun ensureRemoteSession(): Boolean {
        if (hasRemoteToken()) return true
        // Dev sessions only exist for debug builds without Google sign-in; with Google configured
        // the backend rejects /auth/dev-session and the user must sign in with Google again.
        if (!BuildConfig.DEBUG || BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()) return false

        val prefs = preferencesRepository.preferencesFlow.first()
        if (!prefs.isSignedIn || prefs.email.isBlank()) return false

        return runCatching {
            val session = apiService.createDevSession(
                DevAuthRequest(
                    email = prefs.email,
                    fullName = prefs.fullName.ifBlank { prefs.email.substringBefore("@") },
                    deviceName = "${Build.MANUFACTURER} ${Build.MODEL}"
                )
            ).data ?: return false
            tokenStore.saveTokens(
                userId = session.user?.id,
                accessToken = session.accessToken,
                refreshToken = session.refreshToken
            )
            true
        }.onFailure { Log.w(TAG, "Backend session unavailable: ${it.message}") }
            .getOrDefault(false)
    }

    suspend fun syncWithBackend(): Boolean {
        if (!ensureRemoteSession()) return false

        return runCatching {
            // 1. Push pending tasks
            dao.getPendingSyncTasks().forEach { task ->
                when (task.syncState) {
                    SyncState.PENDING_CREATE -> {
                        val full = dao.getTaskWithRelations(task.id)
                        apiService.createTask(
                            CreateTaskRequest(
                                id = task.id,
                                title = task.title,
                                description = task.description,
                                status = task.status.name,
                                priority = task.priority.name,
                                dueAt = task.dueAtEpochMs?.let { Instant.ofEpochMilli(it).toString() },
                                category = task.category,
                                tags = task.tagsCsv.split(",").filter { it.isNotBlank() },
                                subtasks = full?.subtasks?.filter { it.deletedAtEpochMs == null }?.map {
                                    CreateSubtaskInputDto(it.id, it.title, it.isCompleted, it.sortOrder)
                                }
                            )
                        ).data?.let { saveRemoteTask(it) }
                    }
                    SyncState.PENDING_UPDATE -> {
                        apiService.updateTask(
                            task.id,
                            UpdateTaskRequest(
                                title = task.title,
                                description = task.description,
                                status = task.status.name,
                                priority = task.priority.name,
                                dueAt = task.dueAtEpochMs?.let { Instant.ofEpochMilli(it).toString() },
                                category = task.category,
                                tags = task.tagsCsv.split(",").filter { it.isNotBlank() }
                            )
                        ).data?.let { saveRemoteTask(it) }
                    }
                    SyncState.PENDING_DELETE -> {
                        apiService.deleteTask(task.id)
                        dao.upsertTask(task.copy(syncState = SyncState.SYNCED))
                    }
                    SyncState.SYNCED -> Unit
                }
            }

            // 2. Push pending events
            dao.getPendingSyncEvents().forEach { event ->
                when (event.syncState) {
                    SyncState.PENDING_CREATE -> {
                        apiService.createEvent(
                            CreateEventRequest(
                                id = event.id,
                                categoryId = event.categoryId,
                                title = event.title,
                                description = event.description,
                                location = event.location,
                                startsAt = Instant.ofEpochMilli(event.startsAtEpochMs).toString(),
                                endsAt = Instant.ofEpochMilli(event.endsAtEpochMs).toString(),
                                isAllDay = event.isAllDay,
                                timezone = event.timezone,
                                recurrenceRule = event.recurrenceRule,
                                status = event.status.name,
                                cancelReason = event.cancelReason.statusReason(event.status)
                            )
                        ).data?.let { saveRemoteEvent(it) }
                    }
                    SyncState.PENDING_UPDATE -> {
                        apiService.updateEvent(
                            event.id,
                            UpdateEventRequest(
                                categoryId = event.categoryId,
                                title = event.title,
                                description = event.description,
                                location = event.location,
                                startsAt = Instant.ofEpochMilli(event.startsAtEpochMs).toString(),
                                endsAt = Instant.ofEpochMilli(event.endsAtEpochMs).toString(),
                                isAllDay = event.isAllDay,
                                timezone = event.timezone,
                                recurrenceRule = event.recurrenceRule,
                                status = event.status.name,
                                cancelReason = event.cancelReason.statusReason(event.status)
                            )
                        ).data?.let { saveRemoteEvent(it) }
                    }
                    SyncState.PENDING_DELETE -> {
                        apiService.deleteEvent(event.id)
                        dao.upsertEvent(event.copy(syncState = SyncState.SYNCED))
                    }
                    SyncState.SYNCED -> Unit
                }
            }

            // 3. Push pending reminders (e.g. Done / Snooze tapped on a notification while offline).
            //    Runs after tasks and events so their targets already exist on the server.
            dao.getPendingSyncReminders().forEach { reminder ->
                runCatching { pushReminder(reminder) }
                    .onFailure { Log.w(TAG, "Reminder ${reminder.id} not pushed: ${it.message}") }
            }

            // 4. Pull authoritative server data (skip items still pending locally)
            val pendingTaskIds = dao.getPendingSyncTasks().map { it.id }.toSet()
            val pendingEventIds = dao.getPendingSyncEvents().map { it.id }.toSet()
            val pendingReminderIds = dao.getPendingSyncReminders().map { it.id }.toSet()

            apiService.getCategories().data?.let { categories ->
                val now = System.currentTimeMillis()
                dao.upsertEventCategories(categories.map { it.toEntity(now) })
            }

            // Let the server pull in Notion changes first (a no-op when Notion isn't connected).
            runCatching { apiService.syncNotion() }
                .onFailure { Log.w(TAG, "Notion import skipped: ${it.message}") }
            // Ask the server to check recent Gmail in the background (no-op when not connected,
            // and at most every few minutes); suggestions land in Inbox.
            runCatching { apiService.syncGmail(wait = false) }
                .onFailure { Log.w(TAG, "Gmail check skipped: ${it.message}") }

            apiService.getTasks().data?.let { tasks ->
                tasks.forEach { dto ->
                    if (dto.id !in pendingTaskIds) {
                        saveRemoteTask(dto)
                    }
                }
                // Synced tasks the server no longer lists were deleted elsewhere (another device,
                // or a Notion page that was removed or lost its due date).
                val serverIds = tasks.mapTo(HashSet()) { it.id }
                val removedTaskIds = dao.getSyncedLiveTaskIds().filter { it !in serverIds }
                if (removedTaskIds.isNotEmpty()) {
                    dao.markTasksDeletedRemotely(removedTaskIds, System.currentTimeMillis())
                }
            }

            // Let the server catch up with Google Calendar first (a no-op when not connected).
            runCatching { apiService.syncGoogleCalendar() }
                .onFailure { Log.w(TAG, "Google Calendar sync skipped: ${it.message}") }

            val removedEventIds = mutableListOf<String>()
            apiService.getEvents().data?.let { events ->
                events.forEach { dto ->
                    if (dto.id !in pendingEventIds) {
                        saveRemoteEvent(dto)
                    }
                }
                // Synced events the server no longer lists were deleted elsewhere.
                val serverIds = events.mapTo(HashSet()) { it.id }
                removedEventIds += dao.getSyncedLiveEventIds().filter { it !in serverIds }
            }

            apiService.getReminders().data?.let { reminders ->
                reminders.forEach { dto ->
                    if (dto.id !in pendingReminderIds) {
                        dao.upsertReminder(dto.toEntity())
                    }
                }
                val serverIds = reminders.mapTo(HashSet()) { it.id }
                val removedReminderIds = dao.getSyncedLiveReminderIds().filter { it !in serverIds }
                if (removedReminderIds.isNotEmpty() || removedEventIds.isNotEmpty()) {
                    // Soft-deleting reminders also cancels their alarms (ReminderScheduler watches the table).
                    dao.markRemindersDeletedRemotely(removedReminderIds, removedEventIds, System.currentTimeMillis())
                }
            }
            if (removedEventIds.isNotEmpty()) {
                dao.markEventsDeletedRemotely(removedEventIds, System.currentTimeMillis())
            }
            true
        }.onFailure { Log.w(TAG, "Sync failed: ${it.message}", it) }
            .getOrDefault(false)
    }

    private suspend fun pushReminder(reminder: ReminderEntity) {
        val remindAt = Instant.ofEpochMilli(reminder.remindAtEpochMs).toString()
        when (reminder.syncState) {
            SyncState.PENDING_CREATE -> {
                if (reminder.deletedAtEpochMs != null) {
                    // Created and deleted offline: the server never knew about it.
                    dao.upsertReminder(reminder.copy(syncState = SyncState.SYNCED))
                    return
                }
                apiService.createReminder(
                    CreateReminderRequest(
                        id = reminder.id,
                        targetType = reminder.targetType.name,
                        taskId = reminder.taskId,
                        eventId = reminder.eventId,
                        title = reminder.title,
                        remindAt = remindAt,
                        minutesBefore = reminder.minutesBefore
                    )
                )
                // The create endpoint ignores status, so follow up if it changed offline.
                val response = if (reminder.status != ReminderStatusEntity.SCHEDULED) {
                    apiService.updateReminder(reminder.id, reminder.toUpdateRequest())
                } else null
                dao.upsertReminder(
                    response?.data?.toEntity() ?: reminder.copy(syncState = SyncState.SYNCED)
                )
            }
            SyncState.PENDING_UPDATE -> {
                apiService.updateReminder(reminder.id, reminder.toUpdateRequest())
                    .data?.let { dao.upsertReminder(it.toEntity()) }
            }
            SyncState.PENDING_DELETE -> {
                try {
                    apiService.deleteReminder(reminder.id)
                } catch (e: retrofit2.HttpException) {
                    if (e.code() != 404) throw e // 404: already gone on the server
                }
                dao.upsertReminder(reminder.copy(syncState = SyncState.SYNCED))
            }
            SyncState.SYNCED -> Unit
        }
    }

    private fun ReminderEntity.toUpdateRequest() = UpdateReminderRequest(
        title = title,
        remindAt = Instant.ofEpochMilli(remindAtEpochMs).toString(),
        status = status.name,
        snoozedUntil = snoozedUntilEpochMs?.let { Instant.ofEpochMilli(it).toString() }
    )

    suspend fun clearLocalUserData() {
        dao.clearReminders()
        dao.clearSubtasks()
        dao.clearTasks()
        dao.clearEvents()
        dao.clearCategories()
    }

    private suspend fun saveRemoteTask(dto: TaskDto) {
        dao.upsertTask(dto.toEntity())
        if (dto.subtasks.isNotEmpty()) {
            dao.upsertSubtasks(dto.subtasks.map { it.toEntity() })
        }
        if (dto.reminders.isNotEmpty()) {
            dao.upsertReminders(dto.reminders.map { it.toEntity() })
        }
    }

    private suspend fun saveRemoteEvent(dto: EventDto) {
        dao.upsertEvent(dto.toEntity())
        if (dto.reminders.isNotEmpty()) {
            dao.upsertReminders(dto.reminders.map { it.toEntity() })
        }
    }
}

private fun parseIsoMs(raw: String?): Long? =
    raw?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }

private fun TaskDto.toEntity(): TaskEntity = TaskEntity(
    id = id,
    title = title,
    description = description,
    status = runCatching { TaskStatusEntity.valueOf(status) }.getOrDefault(TaskStatusEntity.TODO),
    priority = runCatching { TaskPriorityEntity.valueOf(priority) }.getOrDefault(TaskPriorityEntity.MEDIUM),
    dueAtEpochMs = parseIsoMs(dueAt),
    completedAtEpochMs = parseIsoMs(completedAt),
    category = category,
    tagsCsv = tags.joinToString(","),
    syncState = SyncState.SYNCED,
    syncVersion = syncVersion,
    createdAtEpochMs = parseIsoMs(createdAt) ?: System.currentTimeMillis(),
    updatedAtEpochMs = parseIsoMs(updatedAt) ?: System.currentTimeMillis()
)

private fun SubtaskDto.toEntity(): SubtaskEntity = SubtaskEntity(
    id = id,
    taskId = taskId,
    title = title,
    isCompleted = isCompleted,
    sortOrder = sortOrder,
    syncState = SyncState.SYNCED,
    syncVersion = syncVersion,
    createdAtEpochMs = parseIsoMs(createdAt) ?: System.currentTimeMillis(),
    updatedAtEpochMs = parseIsoMs(updatedAt) ?: System.currentTimeMillis()
)

private fun EventCategoryDto.toEntity(nowMs: Long): EventCategoryEntity = EventCategoryEntity(
    id = id,
    name = name,
    colorHex = colorHex,
    syncState = SyncState.SYNCED,
    syncVersion = syncVersion,
    createdAtEpochMs = nowMs,
    updatedAtEpochMs = nowMs
)

private fun EventDto.toEntity(): EventEntity = EventEntity(
    id = id,
    categoryId = categoryId,
    categoryName = category?.name,
    categoryColorHex = category?.colorHex,
    title = title,
    description = description,
    location = location,
    startsAtEpochMs = parseIsoMs(startsAt) ?: System.currentTimeMillis(),
    endsAtEpochMs = parseIsoMs(endsAt) ?: System.currentTimeMillis(),
    isAllDay = isAllDay,
    timezone = timezone,
    recurrenceRule = recurrenceRule,
    status = runCatching { EventStatusEntity.valueOf(status) }.getOrDefault(EventStatusEntity.SCHEDULED),
    cancelReason = cancelReason,
    statusAtEpochMs = parseIsoMs(statusAt),
    syncState = SyncState.SYNCED,
    syncVersion = syncVersion,
    createdAtEpochMs = parseIsoMs(createdAt) ?: System.currentTimeMillis(),
    updatedAtEpochMs = parseIsoMs(updatedAt) ?: System.currentTimeMillis()
)

private fun ReminderDto.toEntity(): ReminderEntity = ReminderEntity(
    id = id,
    targetType = runCatching { ReminderTargetTypeEntity.valueOf(targetType) }
        .getOrDefault(ReminderTargetTypeEntity.TASK),
    taskId = taskId,
    eventId = eventId,
    title = title,
    remindAtEpochMs = parseIsoMs(remindAt) ?: System.currentTimeMillis(),
    status = runCatching { ReminderStatusEntity.valueOf(status) }
        .getOrDefault(ReminderStatusEntity.SCHEDULED),
    snoozedUntilEpochMs = parseIsoMs(snoozedUntil),
    minutesBefore = minutesBefore,
    syncState = SyncState.SYNCED,
    syncVersion = syncVersion,
    createdAtEpochMs = parseIsoMs(createdAt) ?: System.currentTimeMillis(),
    updatedAtEpochMs = parseIsoMs(updatedAt) ?: System.currentTimeMillis()
)

private const val TAG = "DailyMindSync"

/** Cancelled events send their reason ("" clears it); other statuses send none, so the server clears it. */
private fun String?.statusReason(status: EventStatusEntity): String? =
    if (status == EventStatusEntity.CANCELLED) this.orEmpty() else null
