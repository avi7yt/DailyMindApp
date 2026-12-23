package com.dailymind.app.feature.work

import com.dailymind.app.core.profile.RoleCategoryDefaults
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailymind.app.BuildConfig
import com.dailymind.app.core.database.ReminderEntity
import com.dailymind.app.core.database.ReminderTargetTypeEntity
import com.dailymind.app.core.database.SubtaskEntity
import com.dailymind.app.core.database.SyncState
import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskPriorityEntity
import com.dailymind.app.core.database.TaskStatusEntity
import com.dailymind.app.core.database.TaskWithRelations
import com.dailymind.app.core.datastore.AppPreferencesRepository
import com.dailymind.app.core.demo.DemoModeController
import com.dailymind.app.core.demo.RoleDemoCatalog
import com.dailymind.app.core.model.WorkItem
import com.dailymind.app.core.profile.UserRole
import com.dailymind.app.data.repository.NewReminderDraft
import com.dailymind.app.data.repository.ProductivityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZoneId
import javax.inject.Inject

/** Current is the default: open work plus what was finished today. Finished tasks live in Done and Cancelled. */
enum class TaskFilterOption(val label: String) {
    CURRENT("Current"),
    ACTIVE("Active"),
    UPCOMING("Upcoming"),
    IN_PROGRESS("In progress"),
    COMPLETED("Done"),
    CANCELLED("Cancelled");

    fun matches(task: TaskEntity, status: TaskDisplayStatus, nowMs: Long): Boolean = when (this) {
        CURRENT -> task.isCurrent(nowMs)
        // Needs attention now: due today or already late.
        ACTIVE -> status == TaskDisplayStatus.ACTIVE || status == TaskDisplayStatus.OVERDUE
        UPCOMING -> status == TaskDisplayStatus.UPCOMING || status == TaskDisplayStatus.TODO
        IN_PROGRESS -> status == TaskDisplayStatus.IN_PROGRESS
        COMPLETED -> status == TaskDisplayStatus.DONE
        CANCELLED -> status == TaskDisplayStatus.CANCELLED
    }
}

enum class TaskSortOption(val label: String) {
    DUE_DATE("Due date"),
    PRIORITY("Priority"),
    UPDATED("Recently updated")
}

data class WorkUiState(
    val role: UserRole = UserRole.STUDENT,
    val timezone: String = "Asia/Kolkata",
    val searchQuery: String = "",
    val selectedFilter: TaskFilterOption = TaskFilterOption.CURRENT,
    /** Tasks per filter, before search, for the chip counts. */
    val filterCounts: Map<TaskFilterOption, Int> = emptyMap(),
    /** Taken when the list was built, so badges and filters agree. */
    val nowMs: Long = System.currentTimeMillis(),
    val selectedSort: TaskSortOption = TaskSortOption.DUE_DATE,
    val tasks: List<TaskWithRelations> = emptyList(),
    /** Category quick picks: categories the user already uses, then ones suggested for their role. */
    val categorySuggestions: List<String> = emptyList(),
    val demoItems: List<WorkItem> = emptyList(),
    val isDemoModeEnabled: Boolean = false,
    val isDebugBuild: Boolean = BuildConfig.DEBUG,
    val isSyncing: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class WorkViewModel @Inject constructor(
    private val repository: ProductivityRepository,
    preferencesRepository: AppPreferencesRepository,
    private val demoModeController: DemoModeController
) : ViewModel() {

    private val queryState = MutableStateFlow("")
    private val filterState = MutableStateFlow(TaskFilterOption.CURRENT)
    private val sortState = MutableStateFlow(TaskSortOption.DUE_DATE)
    private val syncState = MutableStateFlow(false)
    private val errorState = MutableStateFlow<String?>(null)

    val uiState: StateFlow<WorkUiState> = combine(
        preferencesRepository.preferencesFlow,
        repository.observeTasks(),
        demoModeController.isEnabled,
        queryState,
        filterState,
        sortState,
        syncState,
        errorState
    ) { values ->
        val prefs = values[0] as com.dailymind.app.core.datastore.AppSessionPreferences
        @Suppress("UNCHECKED_CAST")
        val allTasks = values[1] as List<TaskWithRelations>
        val isDemo = values[2] as Boolean
        val query = values[3] as String
        val filter = values[4] as TaskFilterOption
        val sort = values[5] as TaskSortOption
        val syncing = values[6] as Boolean
        val error = values[7] as String?

        val nowMs = System.currentTimeMillis()
        val zone = runCatching { ZoneId.of(prefs.timezone.ifBlank { "Asia/Kolkata" }) }.getOrElse { ZoneId.of("Asia/Kolkata") }
        val statuses = allTasks.associate { it.task.id to TaskDisplayStatus.of(it.task, nowMs, zone) }
        fun statusOf(rel: TaskWithRelations) = statuses.getValue(rel.task.id)
        val counts = TaskFilterOption.entries.associateWith { option ->
            allTasks.count { option.matches(it.task, statusOf(it), nowMs) }
        }

        val filtered = allTasks
            .filter { rel -> filter.matches(rel.task, statusOf(rel), nowMs) }
            .filter { rel ->
                if (query.isBlank()) true
                else {
                    val q = query.trim()
                    rel.task.title.contains(q, ignoreCase = true) ||
                        (rel.task.description?.contains(q, ignoreCase = true) == true) ||
                        (rel.task.category?.contains(q, ignoreCase = true) == true) ||
                        rel.task.tagsCsv.contains(q, ignoreCase = true)
                }
            }
            .let { list ->
                when (sort) {
                    TaskSortOption.DUE_DATE -> list.sortedWith(
                        compareBy<TaskWithRelations> { it.task.dueAtEpochMs == null }
                            .thenBy { it.task.dueAtEpochMs ?: Long.MAX_VALUE }
                            .thenByDescending { it.task.updatedAtEpochMs }
                    )
                    TaskSortOption.PRIORITY -> list.sortedWith(
                        compareByDescending<TaskWithRelations> { priorityRank(it.task.priority) }
                            .thenBy { it.task.dueAtEpochMs ?: Long.MAX_VALUE }
                    )
                    TaskSortOption.UPDATED -> list.sortedByDescending { it.task.updatedAtEpochMs }
                }
            }
            // In Current, today's finished tasks sink below the open ones.
            .let { list -> if (filter == TaskFilterOption.CURRENT) list.sortedBy { !statusOf(it).isOpen } else list }

        WorkUiState(
            role = prefs.role,
            timezone = prefs.timezone,
            searchQuery = query,
            selectedFilter = filter,
            filterCounts = counts,
            nowMs = nowMs,
            selectedSort = sort,
            tasks = filtered,
            categorySuggestions = RoleCategoryDefaults.merge(
                own = allTasks.mapNotNull { it.task.category?.trim()?.takeIf(String::isNotEmpty) }
                    .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key },
                roleDefaults = RoleCategoryDefaults.taskCategories(prefs.role)
            ),
            demoItems = if (allTasks.isEmpty() && isDemo) RoleDemoCatalog.workItemsFor(prefs.role) else emptyList(),
            isDemoModeEnabled = isDemo,
            isSyncing = syncing,
            errorMessage = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WorkUiState()
    )

    fun onSearchQueryChanged(query: String) {
        queryState.value = query
    }

    fun onFilterSelected(filter: TaskFilterOption) {
        filterState.value = filter
    }

    fun onSortSelected(sort: TaskSortOption) {
        sortState.value = sort
    }

    fun toggleDemoMode() {
        demoModeController.toggle()
    }

    fun syncTasks() {
        viewModelScope.launch {
            syncState.value = true
            repository.syncWithBackend()
            syncState.value = false
        }
    }

    fun createTask(
        title: String,
        description: String?,
        priority: TaskPriorityEntity,
        status: TaskStatusEntity,
        dueAtEpochMs: Long?,
        category: String?,
        tagsCsv: String,
        subtasks: List<String>,
        reminders: List<NewReminderDraft>
    ) {
        if (title.trim().isEmpty()) {
            errorState.value = "Task title cannot be empty"
            return
        }
        viewModelScope.launch {
            errorState.value = null
            repository.createTask(
                title = title,
                description = description,
                priority = priority,
                status = status,
                dueAtEpochMs = dueAtEpochMs,
                category = category,
                tags = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                subtaskTitles = subtasks,
                reminders = reminders
            )
        }
    }

    fun updateTask(
        taskId: String,
        title: String,
        description: String?,
        priority: TaskPriorityEntity,
        status: TaskStatusEntity,
        dueAtEpochMs: Long?,
        category: String?,
        tagsCsv: String
    ) {
        if (title.trim().isEmpty()) {
            errorState.value = "Task title cannot be empty"
            return
        }
        viewModelScope.launch {
            errorState.value = null
            repository.updateTask(
                taskId = taskId,
                title = title,
                description = description,
                priority = priority,
                status = status,
                dueAtEpochMs = dueAtEpochMs,
                category = category,
                tags = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            )
        }
    }

    /** Quick status change from a long press, keeping everything else as it is. */
    fun setTaskStatus(task: TaskEntity, status: TaskStatusEntity) {
        if (task.status == status) return
        viewModelScope.launch {
            repository.updateTask(
                taskId = task.id,
                title = task.title,
                description = task.description,
                priority = task.priority,
                status = status,
                dueAtEpochMs = task.dueAtEpochMs,
                category = task.category,
                tags = task.tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            )
        }
    }

    fun toggleTaskCompleted(task: TaskEntity) {
        viewModelScope.launch {
            repository.toggleTaskCompleted(task)
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(taskId)
        }
    }

    fun addSubtask(taskId: String, title: String) {
        viewModelScope.launch {
            repository.addSubtask(taskId, title)
        }
    }

    fun toggleSubtask(subtask: SubtaskEntity) {
        viewModelScope.launch {
            repository.toggleSubtask(subtask)
        }
    }

    fun deleteSubtask(taskId: String, subtaskId: String) {
        viewModelScope.launch {
            repository.deleteSubtask(taskId, subtaskId)
        }
    }

    fun addTaskReminder(taskId: String, title: String, remindAtEpochMs: Long, minutesBefore: Int? = null) {
        viewModelScope.launch {
            repository.addReminder(
                targetType = ReminderTargetTypeEntity.TASK,
                taskId = taskId,
                eventId = null,
                title = title,
                remindAtEpochMs = remindAtEpochMs,
                minutesBefore = minutesBefore
            )
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            repository.deleteReminder(reminder.id)
        }
    }

    fun clearError() {
        errorState.update { null }
    }

    companion object {
        fun priorityRank(priority: TaskPriorityEntity): Int = when (priority) {
            TaskPriorityEntity.LOW -> 1
            TaskPriorityEntity.MEDIUM -> 2
            TaskPriorityEntity.HIGH -> 3
            TaskPriorityEntity.URGENT -> 4
        }

        fun hasPendingSync(task: TaskEntity): Boolean = task.syncState != SyncState.SYNCED
    }
}
