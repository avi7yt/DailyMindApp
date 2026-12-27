package com.dailymind.app.feature.work

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.CheckboxDefaults
import com.dailymind.app.designsystem.component.CategoryCircle
import com.dailymind.app.designsystem.component.colourCardColors
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.draw.alpha
import com.dailymind.app.designsystem.component.CategoryDot
import com.dailymind.app.designsystem.component.CategoryTile
import com.dailymind.app.designsystem.component.DailyMindBadge
import com.dailymind.app.designsystem.component.toneColors
import com.dailymind.app.designsystem.component.StatusDot
import com.dailymind.app.designsystem.component.keepHorizontalScroll
import com.dailymind.app.designsystem.component.LocalBottomBarInset
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.CalendarDays
import com.composables.icons.lucide.AlarmClock
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.composables.icons.lucide.ArrowUpDown
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ListTodo
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.X
import com.dailymind.app.designsystem.component.Postmark
import com.dailymind.app.designsystem.theme.DailyMindTheme
import com.dailymind.app.designsystem.component.DailyMindFieldDefaults
import androidx.compose.material3.OutlinedTextField
import com.dailymind.app.core.time.DueLabels
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.dailymind.app.designsystem.component.DailyMindFilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import com.dailymind.app.designsystem.component.DailyMindListCard
import com.dailymind.app.designsystem.component.DailyMindSearchField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import com.dailymind.app.designsystem.component.DailyMindTextField
import com.dailymind.app.designsystem.component.SelectedSourcePayload
import com.dailymind.app.designsystem.component.SourceDetailDialog
import com.dailymind.app.designsystem.component.SourceMetadataLine
import com.dailymind.app.designsystem.theme.ButtonShape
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkScreen(
    uiState: WorkUiState,
    openCreateOnEntry: Boolean = false,
    onCreateSheetConsumed: () -> Unit = {},
    onSearchQueryChanged: (String) -> Unit,
    onFilterSelected: (TaskFilterOption) -> Unit,
    onSortSelected: (TaskSortOption) -> Unit,
    onSyncClick: () -> Unit,
    onCreateTask: (String, String?, TaskPriorityEntity, TaskStatusEntity, Long?, String?, String, List<String>, List<NewReminderDraft>) -> Unit,
    onUpdateTask: (String, String, String?, TaskPriorityEntity, TaskStatusEntity, Long?, String?, String) -> Unit,
    onToggleTaskCompleted: (TaskEntity) -> Unit,
    onSetTaskStatus: (TaskEntity, TaskStatusEntity) -> Unit,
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
    var sortMenuOpen by remember { mutableStateOf(false) }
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

    PullToRefreshBox(
        isRefreshing = uiState.isSyncing,
        onRefresh = onSyncClick,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DailyMindSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .padding(top = DailyMindSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
            ) {
                DailyMindSearchField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChanged,
                    placeholder = "Search tasks"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .keepHorizontalScroll()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
                ) {
                    TaskFilterOption.entries.forEach { option ->
                        val count = uiState.filterCounts[option] ?: 0
                        DailyMindFilterChip(
                            selected = uiState.selectedFilter == option,
                            onClick = { onFilterSelected(option) },
                            label = { Text(if (count > 0) "${option.label} $count" else option.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (val n = uiState.tasks.size) {
                            0 -> "Tasks"
                            1 -> "1 task"
                            else -> "$n tasks"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Box {
                        TextButton(onClick = { sortMenuOpen = true }) {
                            Icon(Lucide.ArrowUpDown, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(uiState.selectedSort.label)
                        }
                        DropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false },
                            containerColor = DailyMindTheme.colors.cardSurface,
                            border = DailyMindTheme.cardBorder,
                            shape = ButtonShape
                        ) {
                            TaskSortOption.entries.forEach { sort ->
                                DropdownMenuItem(
                                    text = { Text(sort.label) },
                                    trailingIcon = if (uiState.selectedSort == sort) {
                                        { Icon(Lucide.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    onClick = {
                                        onSortSelected(sort)
                                        sortMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (uiState.tasks.isNotEmpty()) {
                    // Each task is its own colour card.
                    Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) { uiState.tasks.forEach { relation ->
                        TaskSlip(
                            relation = relation,
                            timezone = uiState.timezone,
                            nowMs = uiState.nowMs,
                            onToggleComplete = { onToggleTaskCompleted(relation.task) },
                            onSetStatus = { onSetTaskStatus(relation.task, it) },
                            onClick = { editingTaskId = relation.task.id }
                        )
                    } }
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
                                    DailyMindBadge(label = item.priorityLabel)
                                }
                            }
                            if (index < uiState.demoItems.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                } else if (uiState.searchQuery.isNotBlank() || uiState.selectedFilter != TaskFilterOption.CURRENT) {
                    DailyMindEmptyState(
                        icon = Lucide.Search,
                        title = "No matching tasks",
                        description = "Try another search or filter.",
                        actionLabel = "Show current tasks",
                        onAction = {
                            onSearchQueryChanged("")
                            onFilterSelected(TaskFilterOption.CURRENT)
                        }
                    )
                } else if (uiState.filterCounts.values.any { it > 0 }) {
                    // Everything is finished: the list is clear, the history is under Done.
                    DailyMindEmptyState(
                        icon = Lucide.Check,
                        title = "All clear",
                        description = "Nothing open right now. Finished tasks are under Done and Cancelled.",
                        actionLabel = "Show done",
                        onAction = { onFilterSelected(TaskFilterOption.COMPLETED) }
                    )
                } else {
                    DailyMindEmptyState(
                        icon = Lucide.ListTodo,
                        title = "No tasks yet",
                        description = "Tap + to add a task with a due date, subtasks and reminders. Works offline.",
                        actionLabel = "Open Inbox",
                        onAction = onOpenInboxClick
                    )
                }

                Spacer(Modifier.height(DailyMindSpacing.md + LocalBottomBarInset.current))
            }
        }

    }

    if (showCreateSheet) {
        TaskEditorSheet(
            timezone = uiState.timezone,
            categorySuggestions = uiState.categorySuggestions,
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
            categorySuggestions = uiState.categorySuggestions,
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

/**
 * A task as a colour card in its category's colour: checkbox, category circle, title, a status
 * badge with one meta line, and the due time as a postmark in the card's ink.
 * Long press opens a quick status menu; tap opens the editor.
 */
@Composable
private fun TaskSlip(
    relation: TaskWithRelations,
    timezone: String,
    nowMs: Long,
    onToggleComplete: () -> Unit,
    onSetStatus: (TaskStatusEntity) -> Unit,
    onClick: () -> Unit
) {
    val task = relation.task
    val zone = remember(timezone) {
        runCatching { ZoneId.of(timezone) }.getOrElse { ZoneId.of("Asia/Kolkata") }
    }
    val status = TaskDisplayStatus.of(task, nowMs, zone)
    val isDone = status == TaskDisplayStatus.DONE
    val isCancelled = status == TaskDisplayStatus.CANCELLED
    val urgent = status == TaskDisplayStatus.OVERDUE || (status.isOpen && task.priority == TaskPriorityEntity.URGENT)
    val completedSubtasks = relation.subtasks.count { it.isCompleted }
    var menuOpen by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    // Finishing a task gives its tile a short pop; only on the change, never when the list loads.
    val tileScale = remember { Animatable(1f) }
    var wasDone by remember(task.id) { mutableStateOf(isDone) }
    LaunchedEffect(isDone) {
        if (isDone && !wasDone) {
            tileScale.animateTo(1.15f, tween(durationMillis = 110, easing = FastOutSlowInEasing))
            tileScale.animateTo(1f, tween(durationMillis = 140, easing = FastOutSlowInEasing))
        }
        wasDone = isDone
    }
    val tileAlpha by animateFloatAsState(if (status.isOpen) 1f else 0.5f, tween(200), label = "tileAlpha")

    val meta = listOfNotNull(
        when (task.priority) {
            TaskPriorityEntity.URGENT -> "Urgent"
            TaskPriorityEntity.HIGH -> "High priority"
            TaskPriorityEntity.LOW -> "Low priority"
            else -> null
        },
        task.category?.takeIf(String::isNotBlank),
        relation.subtasks.takeIf { it.isNotEmpty() }?.let { "$completedSubtasks/${it.size} subtasks" },
        relation.reminders.size.takeIf { it > 0 }?.let { if (it == 1) "1 reminder" else "$it reminders" }
    ).joinToString(" · ")

    val colors = colourCardColors(task.category)
    val textAlpha = if (status.isOpen) 1f else 0.6f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(colors.container)
            .then(
                if (colors.plain) Modifier.border(1.dp, DailyMindTheme.colors.cardBorder, MaterialTheme.shapes.medium)
                else Modifier
            )
            .combinedClickable(
                onClick = onClick,
                onLongClickLabel = "Change status",
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuOpen = true
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(start = 4.dp, end = DailyMindSpacing.sm, top = DailyMindSpacing.sm, bottom = DailyMindSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isDone,
                onCheckedChange = {
                    if (!isDone) haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                    onToggleComplete()
                },
                colors = if (colors.plain) CheckboxDefaults.colors() else CheckboxDefaults.colors(
                    checkedColor = colors.content,
                    uncheckedColor = colors.content,
                    checkmarkColor = colors.container
                )
            )
            // Finished and cancelled tasks keep their colour, faded, so the list stays readable.
            CategoryCircle(
                task.category,
                colors = colors,
                modifier = Modifier.graphicsLayer {
                    scaleX = tileScale.value
                    scaleY = tileScale.value
                    alpha = tileAlpha
                }
            )
            Spacer(Modifier.width(DailyMindSpacing.sm))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        textDecoration = if (isDone || isCancelled) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.content.copy(alpha = textAlpha),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
                ) {
                    TaskStatusBadge(status)
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.meta,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (task.syncState != SyncState.SYNCED) {
                    Text(
                        text = "Not synced yet",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.meta
                    )
                }
            }
            if (status.isOpen && task.dueAtEpochMs != null) {
                Spacer(Modifier.width(DailyMindSpacing.sm))
                Postmark(epochMs = task.dueAtEpochMs, urgent = urgent, zone = zone, color = colors.content)
            }
        }

        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            containerColor = DailyMindTheme.colors.cardSurface,
            border = DailyMindTheme.cardBorder,
            shape = ButtonShape
        ) {
            TaskStatusEntity.entries.forEach { option ->
                val shown = when (option) {
                    TaskStatusEntity.TODO -> TaskDisplayStatus.of(task.copy(status = TaskStatusEntity.TODO), nowMs, zone)
                    TaskStatusEntity.IN_PROGRESS -> TaskDisplayStatus.IN_PROGRESS
                    TaskStatusEntity.COMPLETED -> TaskDisplayStatus.DONE
                    TaskStatusEntity.CANCELLED -> TaskDisplayStatus.CANCELLED
                }
                DropdownMenuItem(
                    text = { Text(if (option == TaskStatusEntity.TODO) "Not started (${shown.label})" else shown.label) },
                    leadingIcon = { StatusDot(toneColors(shown.tone).content, Modifier.size(10.dp)) },
                    trailingIcon = if (task.status == option) {
                        { Icon(Lucide.Check, contentDescription = "Current", modifier = Modifier.size(16.dp)) }
                    } else null,
                    onClick = {
                        menuOpen = false
                        onSetStatus(option)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TaskEditorSheet(
    timezone: String,
    categorySuggestions: List<String>,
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
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete && existing != null) {
        DeleteTaskDialog(
            title = existing.task.title,
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false }
        )
    }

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
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(
                            Lucide.Trash2,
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
                    DailyMindFilterChip(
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
                    DailyMindFilterChip(
                        selected = status == s,
                        onClick = { status = s },
                        label = {
                            Text(
                                when (s) {
                                    TaskStatusEntity.TODO -> "To do"
                                    TaskStatusEntity.IN_PROGRESS -> "In progress"
                                    TaskStatusEntity.COMPLETED -> "Completed"
                                    TaskStatusEntity.CANCELLED -> "Cancelled"
                                }
                            )
                        }
                    )
                }
            }

            // Show the badge the task will get, and why: To do turns Active on its due day.
            val previewStatus = TaskDisplayStatus.of(
                (existing?.task ?: placeholderTask).copy(status = status, dueAtEpochMs = dueAtMs),
                System.currentTimeMillis(),
                zone
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
            ) {
                Text("Shows as", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TaskStatusBadge(previewStatus)
                Text(
                    TaskDisplayStatus.explain(previewStatus),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                        Icon(Lucide.CalendarDays, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pick")
                    }
                }
            }

            DailyMindTextField(
                value = category,
                onValueChange = { category = it },
                label = "Category (Optional)",
                placeholder = "e.g., " + (categorySuggestions.take(2).joinToString(", ").ifEmpty { "Work" })
            )
            if (categorySuggestions.isNotEmpty()) {
                // Quick picks fill the field; typing your own still works.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .keepHorizontalScroll()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
                ) {
                    categorySuggestions.forEach { name ->
                        val selected = category.trim().equals(name, ignoreCase = true)
                        DailyMindFilterChip(
                            selected = selected,
                            onClick = { category = if (selected) "" else name },
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CategoryDot(name)
                                    Text(name)
                                }
                            }
                        )
                    }
                }
            }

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
                            Icon(Lucide.X, contentDescription = "Delete subtask", modifier = Modifier.size(18.dp))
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
                            Icon(Lucide.X, contentDescription = "Remove subtask", modifier = Modifier.size(18.dp))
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
                    shape = MaterialTheme.shapes.medium,
                    colors = DailyMindFieldDefaults.outlinedColors()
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
                    Icon(Lucide.AlarmClock, contentDescription = null, modifier = Modifier.size(16.dp))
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
                            Icon(Lucide.X, contentDescription = "Delete reminder", modifier = Modifier.size(18.dp))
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
                            Icon(Lucide.X, contentDescription = "Remove reminder", modifier = Modifier.size(18.dp))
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

/** Stand-in for a task that isn't saved yet, only used to preview its badge. */
private val placeholderTask = TaskEntity(
    id = "",
    title = "",
    createdAtEpochMs = 0L,
    updatedAtEpochMs = 0L
)

@Composable
private fun DeleteTaskDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete \"$title\"?") },
        text = {
            Text(
                "This removes the task with its subtasks and reminders. To keep a record instead, mark it cancelled.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Keep it") }
        }
    )
}
