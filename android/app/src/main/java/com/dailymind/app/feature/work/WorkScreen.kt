package com.dailymind.app.feature.work

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dailymind.app.core.database.ReminderEntity
import com.dailymind.app.core.database.SubtaskEntity
import com.dailymind.app.core.database.SyncState
import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskPriorityEntity
import com.dailymind.app.core.database.TaskStatusEntity
import com.dailymind.app.core.database.TaskWithRelations
import com.dailymind.app.data.repository.NewReminderDraft
import com.dailymind.app.designsystem.component.DailyMindCard
import com.dailymind.app.designsystem.component.DailyMindEmptyState
import com.dailymind.app.designsystem.component.DailyMindPrimaryButton
import com.dailymind.app.designsystem.component.DailyMindSecondaryButton
import com.dailymind.app.designsystem.component.DailyMindSectionHeader
import com.dailymind.app.designsystem.component.DailyMindStatusChip
import com.dailymind.app.designsystem.component.DailyMindTextField
import com.dailymind.app.designsystem.component.SelectedSourcePayload
import com.dailymind.app.designsystem.component.SourceDetailDialog
import com.dailymind.app.designsystem.component.SourceMetadataLine
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.SemanticSuccess
import com.dailymind.app.designsystem.theme.SemanticWarning
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun WorkScreen(
    uiState: WorkUiState,
    openCreateOnEntry: Boolean = false,
    onCreateSheetConsumed: () -> Unit = {},
    onSearchQueryChanged: (String) -> Unit,
    onFilterSelected: (TaskFilterOption) -> Unit,
    onSortSelected: (TaskSortOption) -> Unit,
    onSyncClick: () -> Unit,
    onToggleDemoMode: () -> Unit,
    onCreateTask: (String, String?, TaskPriorityEntity, TaskStatusEntity, Long?, String?, String, List<String>, List<NewReminderDraft>) -> Unit,
    onUpdateTask: (String, String, String?, TaskPriorityEntity, TaskStatusEntity, Long?, String?, String) -> Unit,
    onToggleTaskCompleted: (TaskEntity) -> Unit,
    onDeleteTask: (String) -> Unit,
    onAddSubtask: (String, String) -> Unit,
    onToggleSubtask: (SubtaskEntity) -> Unit,
    onDeleteSubtask: (String, String) -> Unit,
    onAddReminder: (String, String, Long, Int?) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit,
    onOpenInboxClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateSheet by remember { mutableStateOf(false) }
    var editingTaskId by remember { mutableStateOf<String?>(null) }
    var selectedDemoItem by remember { mutableStateOf<SelectedSourcePayload?>(null) }

    val activeEditingTask = remember(uiState.tasks, editingTaskId) {
        editingTaskId?.let { id -> uiState.tasks.firstOrNull { it.task.id == id } }
    }

    LaunchedEffect(openCreateOnEntry) {
        if (openCreateOnEntry) {
            showCreateSheet = true
            onCreateSheetConsumed()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DailyMindSpacing.md, vertical = DailyMindSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DailyMindStatusChip(label = uiState.role.focusLabel)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (uiState.isDebugBuild) {
                            FilterChip(
                                selected = uiState.isDemoModeEnabled,
                                onClick = onToggleDemoMode,
                                label = { Text(if (uiState.isDemoModeEnabled) "Demo on" else "Demo") }
                            )
                        }
                        IconButton(onClick = onSyncClick) {
                            Icon(Icons.Outlined.Sync, contentDescription = "Sync tasks")
                        }
                    }
                }

                DailyMindSectionHeader(
                    title = "Work",
                    subtitle = "Tasks, subtasks, priorities, and manual reminders for ${uiState.role.displayName}."
                )

                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChanged,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search tasks, categories, or tags") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = if (uiState.searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { onSearchQueryChanged("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    } else null,
                    shape = MaterialTheme.shapes.small
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
                ) {
                    TaskFilterOption.entries.forEach { option ->
                        FilterChip(
                            selected = uiState.selectedFilter == option,
                            onClick = { onFilterSelected(option) },
                            label = { Text(option.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sort:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TaskSortOption.entries.forEach { sort ->
                        FilterChip(
                            selected = uiState.selectedSort == sort,
                            onClick = { onSortSelected(sort) },
                            label = { Text(sort.label) }
                        )
                    }
                }

                if (uiState.tasks.isNotEmpty()) {
                    DailyMindCard {
                        uiState.tasks.forEachIndexed { index, relation ->
                            RoomTaskRow(
                                relation = relation,
                                timezone = uiState.timezone,
                                onToggleComplete = { onToggleTaskCompleted(relation.task) },
                                onClick = { editingTaskId = relation.task.id }
                            )
                            if (index < uiState.tasks.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                } else if (uiState.demoItems.isNotEmpty()) {
                    DailyMindCard {
                        uiState.demoItems.forEachIndexed { index, item ->
                            Surface(
                                onClick = {
                                    selectedDemoItem = SelectedSourcePayload(
                                        title = item.title,
                                        detail = "${item.dueLabel} · ${item.priorityLabel} · ${item.statusLabel}",
                                        source = item.source
                                    )
                                },
                                color = Color.Transparent
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = DailyMindSpacing.sm),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            "${item.dueLabel} · ${item.statusLabel} · ${item.category}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        SourceMetadataLine(item.source)
                                    }
                                    DailyMindStatusChip(label = item.priorityLabel)
                                }
                            }
                            if (index < uiState.demoItems.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                } else {
                    DailyMindEmptyState(
                        icon = Icons.Outlined.CheckCircle,
                        title = "No tasks yet",
                        description = "Tap + to create a task with subtasks, due date, tags, and custom reminders—even offline."
                    )
                    DailyMindSecondaryButton(
                        text = "Open Inbox",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onOpenInboxClick
                    )
                }

                Spacer(Modifier.height(76.dp))
            }
        }

        FloatingActionButton(
            onClick = { showCreateSheet = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(DailyMindSpacing.md)
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Create task")
        }
    }

    if (showCreateSheet) {
        TaskEditorSheet(
            timezone = uiState.timezone,
            existing = null,
            onDismiss = { showCreateSheet = false },
            onSaveNew = { title, desc, priority, status, dueMs, category, tags, subtasks, reminders ->
                onCreateTask(title, desc, priority, status, dueMs, category, tags, subtasks, reminders)
                showCreateSheet = false
            },
            onSaveExisting = { _, _, _, _, _, _, _ -> },
            onDelete = {},
            onAddSubtask = {},
            onToggleSubtask = {},
            onDeleteSubtask = {},
            onAddReminder = { _, _ -> },
            onDeleteReminder = {}
        )
    }

    activeEditingTask?.let { relation ->
        TaskEditorSheet(
            timezone = uiState.timezone,
            existing = relation,
            onDismiss = { editingTaskId = null },
            onSaveNew = { _, _, _, _, _, _, _, _, _ -> },
            onSaveExisting = { title, desc, priority, status, dueMs, category, tags ->
                onUpdateTask(relation.task.id, title, desc, priority, status, dueMs, category, tags)
                editingTaskId = null
            },
            onDelete = {
                onDeleteTask(relation.task.id)
                editingTaskId = null
            },
            onAddSubtask = { stTitle -> onAddSubtask(relation.task.id, stTitle) },
            onToggleSubtask = onToggleSubtask,
            onDeleteSubtask = { stId -> onDeleteSubtask(relation.task.id, stId) },
            onAddReminder = { remTitle, remMs ->
                onAddReminder(relation.task.id, remTitle, remMs, null)
            },
            onDeleteReminder = onDeleteReminder
        )
    }

    selectedDemoItem?.let { payload ->
        SourceDetailDialog(
            payload = payload,
            onDismiss = { selectedDemoItem = null }
        )
    }
}

@Composable
private fun RoomTaskRow(
    relation: TaskWithRelations,
    timezone: String,
    onToggleComplete: () -> Unit,
    onClick: () -> Unit
) {
    val task = relation.task
    val isDone = task.status == TaskStatusEntity.COMPLETED
    val zone = remember(timezone) {
        runCatching { ZoneId.of(timezone) }.getOrElse { ZoneId.of("Asia/Kolkata") }
    }
    val nowMs = System.currentTimeMillis()
    val isOverdue = !isDone && task.dueAtEpochMs != null && task.dueAtEpochMs < nowMs

    val priorityColor = when {
        isDone -> SemanticSuccess
        isOverdue || task.priority == TaskPriorityEntity.URGENT -> MaterialTheme.colorScheme.error
        task.priority == TaskPriorityEntity.HIGH -> SemanticWarning
        else -> MaterialTheme.colorScheme.primary
    }

    val dueLabel = task.dueAtEpochMs?.let { ms ->
        val dt = Instant.ofEpochMilli(ms).atZone(zone)
        val formatted = dt.format(DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH))
        if (isOverdue) "Overdue · $formatted" else "Due $formatted"
    } ?: "No due date"

    val completedSubtasks = relation.subtasks.count { it.isCompleted }

    Surface(onClick = onClick, color = Color.Transparent, shape = MaterialTheme.shapes.small) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = DailyMindSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isDone,
                onCheckedChange = { onToggleComplete() }
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (isDone) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(dueLabel)
                        task.category?.let { append(" · $it") }
                        if (relation.subtasks.isNotEmpty()) {
                            append(" · $completedSubtasks/${relation.subtasks.size} subtasks")
                        }
                        if (relation.reminders.isNotEmpty()) {
                            append(" · ${relation.reminders.size} reminder(s)")
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (task.syncState != SyncState.SYNCED) {
                    Text(
                        text = "Saved offline (pending sync)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.width(DailyMindSpacing.xs))
            DailyMindStatusChip(
                label = task.priority.name.lowercase().replaceFirstChar { it.uppercase() },
                containerColor = priorityColor.copy(alpha = 0.14f),
                contentColor = priorityColor
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TaskEditorSheet(
    timezone: String,
    existing: TaskWithRelations?,
    onDismiss: () -> Unit,
    onSaveNew: (String, String?, TaskPriorityEntity, TaskStatusEntity, Long?, String?, String, List<String>, List<NewReminderDraft>) -> Unit,
    onSaveExisting: (String, String?, TaskPriorityEntity, TaskStatusEntity, Long?, String?, String) -> Unit,
    onDelete: () -> Unit,
    onAddSubtask: (String) -> Unit,
    onToggleSubtask: (SubtaskEntity) -> Unit,
    onDeleteSubtask: (String) -> Unit,
    onAddReminder: (String, Long) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit
) {
    val zone = remember(timezone) {
        runCatching { ZoneId.of(timezone) }.getOrElse { ZoneId.of("Asia/Kolkata") }
    }
    var title by remember(existing?.task?.id) { mutableStateOf(existing?.task?.title ?: "") }
    var description by remember(existing?.task?.id) { mutableStateOf(existing?.task?.description ?: "") }
    var priority by remember(existing?.task?.id) { mutableStateOf(existing?.task?.priority ?: TaskPriorityEntity.MEDIUM) }
    var status by remember(existing?.task?.id) { mutableStateOf(existing?.task?.status ?: TaskStatusEntity.TODO) }
    var category by remember(existing?.task?.id) { mutableStateOf(existing?.task?.category ?: "") }
    var tagsCsv by remember(existing?.task?.id) { mutableStateOf(existing?.task?.tagsCsv ?: "") }
    var dueAtMs by remember(existing?.task?.id) { mutableStateOf(existing?.task?.dueAtEpochMs) }
    var titleError by remember { mutableStateOf<String?>(null) }

    var newSubtaskTitle by remember { mutableStateOf("") }
    val draftSubtasks = remember { mutableStateListOf<String>() }
    val draftReminders = remember { mutableStateListOf<NewReminderDraft>() }

    var showDueDatePicker by remember { mutableStateOf(false) }
    var showDueTimePicker by remember { mutableStateOf(false) }
    var pendingPickedDate by remember { mutableStateOf<LocalDate?>(null) }

    var showReminderDatePicker by remember { mutableStateOf(false) }
    var showReminderTimePicker by remember { mutableStateOf(false) }
    var pendingReminderDate by remember { mutableStateOf<LocalDate?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DailyMindSpacing.md)
                .padding(bottom = DailyMindSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "Create task" else "Edit task",
                    style = MaterialTheme.typography.titleLarge
                )
                if (existing != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete task",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            DailyMindTextField(
                value = title,
                onValueChange = { title = it; titleError = null },
                label = "Title",
                placeholder = "e.g., Submit OS Lab Report",
                errorMessage = titleError
            )

            DailyMindTextField(
                value = description,
                onValueChange = { description = it },
                label = "Description (Optional)",
                singleLine = false
            )

            Text("Priority", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)
            ) {
                TaskPriorityEntity.entries.forEach { p ->
                    FilterChip(
                        selected = priority == p,
                        onClick = { priority = p },
                        label = { Text(p.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            Text("Status", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)
            ) {
                TaskStatusEntity.entries.forEach { s ->
                    FilterChip(
                        selected = status == s,
                        onClick = { status = s },
                        label = {
                            Text(
                                when (s) {
                                    TaskStatusEntity.TODO -> "Todo"
                                    TaskStatusEntity.IN_PROGRESS -> "In progress"
                                    TaskStatusEntity.COMPLETED -> "Completed"
                                    TaskStatusEntity.CANCELLED -> "Cancelled"
                                }
                            )
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Due date & time", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = dueAtMs?.let {
                            Instant.ofEpochMilli(it).atZone(zone)
                                .format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy · h:mm a", Locale.ENGLISH))
                        } ?: "Not set",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    if (dueAtMs != null) {
                        TextButton(onClick = { dueAtMs = null }) { Text("Clear") }
                    }
                    TextButton(onClick = { showDueDatePicker = true }) {
                        Icon(Icons.Outlined.Event, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pick")
                    }
                }
            }

            DailyMindTextField(
                value = category,
                onValueChange = { category = it },
                label = "Category (Optional)",
                placeholder = "e.g., Academics, Client, Product"
            )

            DailyMindTextField(
                value = tagsCsv,
                onValueChange = { tagsCsv = it },
                label = "Tags (comma-separated)",
                placeholder = "e.g., exam, urgent"
            )

            // Subtasks section
            Text("Subtasks", style = MaterialTheme.typography.labelLarge)
            if (existing != null) {
                existing.subtasks.forEach { st ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = st.isCompleted,
                            onCheckedChange = { onToggleSubtask(st) }
                        )
                        Text(
                            text = st.title,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onDeleteSubtask(st.id) }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Delete subtask", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            } else {
                draftSubtasks.forEachIndexed { idx, stTitle ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("• $stTitle", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { draftSubtasks.removeAt(idx) }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Remove subtask", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newSubtaskTitle,
                    onValueChange = { newSubtaskTitle = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("Add subtask") },
                    shape = MaterialTheme.shapes.small
                )
                TextButton(
                    onClick = {
                        val clean = newSubtaskTitle.trim()
                        if (clean.isNotEmpty()) {
                            if (existing != null) onAddSubtask(clean) else draftSubtasks.add(clean)
                            newSubtaskTitle = ""
                        }
                    }
                ) { Text("Add") }
            }

            // Reminders section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Reminders", style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = { showReminderDatePicker = true }) {
                    Icon(Icons.Outlined.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add reminder")
                }
            }
            if (existing != null) {
                existing.reminders.forEach { rem ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = Instant.ofEpochMilli(rem.remindAtEpochMs).atZone(zone)
                                .format(DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        IconButton(onClick = { onDeleteReminder(rem) }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Delete reminder", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            } else {
                draftReminders.forEachIndexed { idx, rem ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = Instant.ofEpochMilli(rem.remindAtEpochMs).atZone(zone)
                                .format(DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        IconButton(onClick = { draftReminders.removeAt(idx) }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Remove reminder", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            DailyMindPrimaryButton(
                text = if (existing == null) "Save task" else "Update task",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (title.trim().isEmpty()) {
                        titleError = "Task title is required"
                        return@DailyMindPrimaryButton
                    }
                    if (existing == null) {
                        onSaveNew(
                            title,
                            description,
                            priority,
                            status,
                            dueAtMs,
                            category,
                            tagsCsv,
                            draftSubtasks.toList(),
                            draftReminders.toList()
                        )
                    } else {
                        onSaveExisting(title, description, priority, status, dueAtMs, category, tagsCsv)
                    }
                }
            )
        }
    }

    if (showDueDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dueAtMs ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDueDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            pendingPickedDate = Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate()
                            showDueDatePicker = false
                            showDueTimePicker = true
                        } ?: run { showDueDatePicker = false }
                    }
                ) { Text("Next") }
            },
            dismissButton = {
                TextButton(onClick = { showDueDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showDueTimePicker && pendingPickedDate != null) {
        val timeState = rememberTimePickerState(initialHour = 18, initialMinute = 0)
        AlertDialog(
            onDismissRequest = { showDueTimePicker = false },
            title = { Text("Select due time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val zdt = ZonedDateTime.of(
                            pendingPickedDate,
                            LocalTime.of(timeState.hour, timeState.minute),
                            zone
                        )
                        dueAtMs = zdt.toInstant().toEpochMilli()
                        showDueTimePicker = false
                    }
                ) { Text("Done") }
            },
            dismissButton = {
                TextButton(onClick = { showDueTimePicker = false }) { Text("Cancel") }
            }
        )
    }

    if (showReminderDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dueAtMs ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showReminderDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            pendingReminderDate = Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate()
                            showReminderDatePicker = false
                            showReminderTimePicker = true
                        } ?: run { showReminderDatePicker = false }
                    }
                ) { Text("Next") }
            },
            dismissButton = {
                TextButton(onClick = { showReminderDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showReminderTimePicker && pendingReminderDate != null) {
        val timeState = rememberTimePickerState(initialHour = 9, initialMinute = 0)
        AlertDialog(
            onDismissRequest = { showReminderTimePicker = false },
            title = { Text("Reminder time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val zdt = ZonedDateTime.of(
                            pendingReminderDate,
                            LocalTime.of(timeState.hour, timeState.minute),
                            zone
                        )
                        val remMs = zdt.toInstant().toEpochMilli()
                        if (existing != null) {
                            onAddReminder(title.ifBlank { existing.task.title }, remMs)
                        } else {
                            draftReminders.add(NewReminderDraft(title = title.ifBlank { null }, remindAtEpochMs = remMs))
                        }
                        showReminderTimePicker = false
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showReminderTimePicker = false }) { Text("Cancel") }
            }
        )
    }
}
