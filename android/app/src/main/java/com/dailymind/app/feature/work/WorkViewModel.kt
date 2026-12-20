package com.dailymind.app.feature.work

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
import javax.inject.Inject

enum class TaskFilterOption(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    IN_PROGRESS("In progress"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled")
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
    val selectedFilter: TaskFilterOption = TaskFilterOption.ALL,
    val selectedSort: TaskSortOption = TaskSortOption.DUE_DATE,
    val tasks: List<TaskWithRelations> = emptyList(),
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
    private val filterState = MutableStateFlow(TaskFilterOption.ALL)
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

        val filtered = allTasks
            .filter { rel ->
                when (filter) {
                    TaskFilterOption.ALL -> true
                    TaskFilterOption.ACTIVE ->
                        rel.task.status == TaskStatusEntity.TODO || rel.task.status == TaskStatusEntity.IN_PROGRESS
                    TaskFilterOption.IN_PROGRESS -> rel.task.status == TaskStatusEntity.IN_PROGRESS
                    TaskFilterOption.COMPLETED -> rel.task.status == TaskStatusEntity.COMPLETED
                    TaskFilterOption.CANCELLED -> rel.task.status == TaskStatusEntity.CANCELLED
                }
            }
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

        WorkUiState(
            role = prefs.role,
            timezone = prefs.timezone,
            searchQuery = query,
            selectedFilter = filter,
            selectedSort = sort,
            tasks = filtered,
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
