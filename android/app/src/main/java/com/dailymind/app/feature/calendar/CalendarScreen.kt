package com.dailymind.app.feature.calendar

import androidx.compose.ui.draw.alpha
import com.dailymind.app.designsystem.component.CategoryDot
import com.dailymind.app.designsystem.component.CategoryTile
import com.dailymind.app.designsystem.component.BadgeTone
import com.dailymind.app.designsystem.component.DailyMindBadge
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.style.TextDecoration
import com.dailymind.app.core.database.EventStatusEntity
import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskStatusEntity
import com.dailymind.app.designsystem.component.keepHorizontalScroll
import com.dailymind.app.designsystem.component.LocalBottomBarInset
import androidx.compose.ui.text.font.FontWeight
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.AlarmClock
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.CalendarDays
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.X
import com.dailymind.app.designsystem.component.Postmark
import com.dailymind.app.designsystem.theme.DailyMindTheme
import com.dailymind.app.designsystem.component.DailyMindFieldDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.dailymind.app.designsystem.component.DailyMindFilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import com.dailymind.app.designsystem.component.DailyMindListCard
import com.dailymind.app.designsystem.component.DailyMindSearchField
import com.dailymind.app.designsystem.component.DailyMindTabs
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dailymind.app.core.database.EventCategoryEntity
import com.dailymind.app.core.database.EventWithReminders
import com.dailymind.app.core.database.ReminderEntity
import com.dailymind.app.core.database.SyncState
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
import com.dailymind.app.designsystem.component.statusColors
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

internal val recurrenceOptions = listOf(
    null to "None",
    "FREQ=DAILY" to "Daily",
    "FREQ=WEEKLY" to "Weekly",
    "FREQ=MONTHLY" to "Monthly"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    uiState: CalendarUiState,
    openCreateOnEntry: Boolean = false,
    onCreateSheetConsumed: () -> Unit = {},
    onViewModeChanged: (CalendarViewMode) -> Unit,
    onDateSelected: (LocalDate) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onCategoryFilterChanged: (String?) -> Unit,
    onCreateCategory: (String) -> Unit,
    onSyncClick: () -> Unit,
    onCreateEvent: (String, String?, String?, Long, Long, Boolean, String, EventCategoryEntity?, String?, List<NewReminderDraft>) -> Unit,
    onUpdateEvent: (String, String, String?, String?, Long, Long, Boolean, String, EventCategoryEntity?, String?) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onSetEventStatus: (String, EventStatusEntity, String?) -> Unit,
    onAddEventReminder: (String, String, Long) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit,
    onConnectCalendarClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateSheet by remember { mutableStateOf(false) }
    var editingEventId by remember { mutableStateOf<String?>(null) }
    // A tap opens the details first; Edit, Cancel and Delete start from there.
    var viewingEventId by rememberSaveable { mutableStateOf<String?>(null) }
    var cancellingEventId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingEventId by rememberSaveable { mutableStateOf<String?>(null) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }
    var selectedDemoItem by remember { mutableStateOf<SelectedSourcePayload?>(null) }

    val activeEditingEvent = remember(uiState.events, editingEventId) {
        editingEventId?.let { id -> uiState.events.firstOrNull { it.event.id == id } }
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
                    .padding(top = DailyMindSpacing.xs, bottom = 96.dp + LocalBottomBarInset.current),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
            ) {
                DailyMindTabs(
                    options = CalendarViewMode.entries,
                    selected = uiState.viewMode,
                    onSelect = onViewModeChanged,
                    label = { it.label }
                )

                when (uiState.viewMode) {
                    CalendarViewMode.MONTH -> MonthSheet(
                        selectedMonth = uiState.selectedMonth,
                        selectedDate = uiState.selectedDate,
                        dayStatus = uiState.dayStatus,
                        onPreviousMonth = onPreviousMonth,
                        onNextMonth = onNextMonth,
                        onDateSelected = onDateSelected
                    )
                    CalendarViewMode.WEEK -> WeekStrip(
                        selectedDate = uiState.selectedDate,
                        dayStatus = uiState.dayStatus,
                        onDateSelected = onDateSelected
                    )
                    CalendarViewMode.DAY -> DailyMindCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { onDateSelected(uiState.selectedDate.minusDays(1)) }) {
                                Icon(Lucide.ChevronLeft, contentDescription = "Previous day", modifier = Modifier.size(20.dp))
                            }
                            Text(
                                text = uiState.selectedDate.format(
                                    DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDateSelected(uiState.selectedDate.plusDays(1)) }) {
                                Icon(Lucide.ChevronRight, contentDescription = "Next day", modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    CalendarViewMode.AGENDA -> Unit
                }

                // Search looks across all events, so it belongs to the List view; elsewhere it only
                // stays while a query is active, so a filter is never hidden.
                if (uiState.viewMode == CalendarViewMode.AGENDA || uiState.searchQuery.isNotEmpty()) {
                    DailyMindSearchField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChanged,
                        placeholder = "Search events"
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .keepHorizontalScroll()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DailyMindFilterChip(
                        selected = uiState.selectedCategoryId == null,
                        onClick = { onCategoryFilterChanged(null) },
                        label = { Text("All") }
                    )
                    uiState.categories.forEach { cat ->
                        DailyMindFilterChip(
                            selected = uiState.selectedCategoryId == cat.id,
                            onClick = { onCategoryFilterChanged(cat.id) },
                            label = { Text(cat.name) }
                        )
                    }
                    TextButton(onClick = { showAddCategoryDialog = true }) {
                        Icon(Lucide.Plus, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Category")
                    }
                }

                if (uiState.events.isNotEmpty() || uiState.dayTasks.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when (uiState.viewMode) {
                                    CalendarViewMode.AGENDA -> "All events"
                                    CalendarViewMode.WEEK -> "This week"
                                    else -> uiState.selectedDate.format(
                                        DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.ENGLISH)
                                    )
                                },
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = (uiState.events.size + uiState.dayTasks.size).toString(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (uiState.events.isNotEmpty()) {
                            DailyMindListCard(uiState.events) { relation ->
                                EventSlip(
                                    relation = relation,
                                    timezone = uiState.timezone,
                                    onClick = { viewingEventId = relation.event.id }
                                )
                            }
                        }
                        if (uiState.dayTasks.isNotEmpty()) {
                            Text(
                                "Tasks due",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = DailyMindSpacing.xs)
                            )
                            DailyMindListCard(uiState.dayTasks) { task ->
                                DayTaskRow(task, uiState.timezone, showDay = uiState.viewMode == CalendarViewMode.WEEK)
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
                                        detail = listOfNotNull(item.dayGroup, item.timeLabel, item.location).joinToString(" · "),
                                        source = item.source
                                    )
                                },
                                color = Color.Transparent
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = DailyMindSpacing.sm),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Text(item.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                        DailyMindBadge(label = item.category)
                                    }
                                    Text("${item.dayGroup} · ${item.timeLabel}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    SourceMetadataLine(item.source)
                                }
                            }
                            if (index < uiState.demoItems.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                } else if (uiState.searchQuery.isNotBlank() || uiState.selectedCategoryId != null) {
                    DailyMindEmptyState(
                        icon = Lucide.Search,
                        title = "No matching events",
                        description = "Try another search or category.",
                        actionLabel = "Clear filters",
                        onAction = {
                            onSearchQueryChanged("")
                            onCategoryFilterChanged(null)
                        }
                    )
                } else {
                    DailyMindEmptyState(
                        icon = Lucide.CalendarDays,
                        title = when (uiState.viewMode) {
                            CalendarViewMode.AGENDA -> "No events yet"
                            CalendarViewMode.WEEK -> "Nothing this week"
                            else -> "Nothing on this day"
                        },
                        description = "Tap + to add a class, meeting or deadline, with reminders and repeats.",
                        // Offer to connect only when the server says no calendar is linked.
                        actionLabel = if (uiState.calendarConnected == false) "Connect a calendar" else null,
                        onAction = if (uiState.calendarConnected == false) onConnectCalendarClick else null
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateSheet = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = MaterialTheme.shapes.large,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp, pressedElevation = 1.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(DailyMindSpacing.md)
                .padding(bottom = LocalBottomBarInset.current)
        ) {
            Icon(Lucide.Plus, contentDescription = "Create event")
        }
    }

    if (showAddCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showAddCategoryDialog = false },
            title = { Text("New event category") },
            text = {
                DailyMindTextField(
                    value = newCategoryName,
                    onValueChange = { newCategoryName = it },
                    label = "Category name",
                    placeholder = "e.g., Classes, Client Calls"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreateCategory(newCategoryName)
                        newCategoryName = ""
                        showAddCategoryDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showAddCategoryDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCreateSheet) {
        EventEditorSheet(
            initialDate = uiState.selectedDate,
            timezone = uiState.timezone,
            categories = uiState.categories,
            suggestedCategories = uiState.suggestedCategories,
            existing = null,
            onDismiss = { showCreateSheet = false },
            onSaveNew = { title, desc, loc, startMs, endMs, allDay, cat, rrule, reminders ->
                onCreateEvent(title, desc, loc, startMs, endMs, allDay, uiState.timezone, cat, rrule, reminders)
                showCreateSheet = false
            },
            onSaveExisting = { _, _, _, _, _, _, _, _ -> },
            onDelete = {},
            onAddReminder = { _, _ -> },
            onDeleteReminder = {}
        )
    }

    activeEditingEvent?.let { relation ->
        EventEditorSheet(
            initialDate = uiState.selectedDate,
            timezone = uiState.timezone,
            categories = uiState.categories,
            suggestedCategories = uiState.suggestedCategories,
            existing = relation,
            onDismiss = { editingEventId = null },
            onSaveNew = { _, _, _, _, _, _, _, _, _ -> },
            onSaveExisting = { title, desc, loc, startMs, endMs, allDay, cat, rrule ->
                onUpdateEvent(relation.event.id, title, desc, loc, startMs, endMs, allDay, uiState.timezone, cat, rrule)
                editingEventId = null
            },
            onDelete = { deletingEventId = relation.event.id },
            onAddReminder = { remTitle, remMs ->
                onAddEventReminder(relation.event.id, remTitle, remMs)
            },
            onDeleteReminder = onDeleteReminder
        )
    }

    uiState.events.firstOrNull { it.event.id == viewingEventId }?.let { relation ->
        val id = relation.event.id
        EventDetailSheet(
            relation = relation,
            timezone = uiState.timezone,
            onDismiss = { viewingEventId = null },
            onMarkDone = {
                onSetEventStatus(id, EventStatusEntity.COMPLETED, null)
                viewingEventId = null
            },
            onRestore = { onSetEventStatus(id, EventStatusEntity.SCHEDULED, null) },
            onCancel = { cancellingEventId = id },
            onEdit = {
                viewingEventId = null
                editingEventId = id
            },
            onDelete = { deletingEventId = id }
        )
    }

    uiState.events.firstOrNull { it.event.id == cancellingEventId }?.let { relation ->
        CancelEventDialog(
            title = relation.event.title,
            onConfirm = { reason ->
                onSetEventStatus(relation.event.id, EventStatusEntity.CANCELLED, reason)
                cancellingEventId = null
            },
            onDismiss = { cancellingEventId = null }
        )
    }

    uiState.events.firstOrNull { it.event.id == deletingEventId }?.let { relation ->
        DeleteEventDialog(
            title = relation.event.title,
            onConfirm = {
                onDeleteEvent(relation.event.id)
                deletingEventId = null
                viewingEventId = null
                editingEventId = null
            },
            onDismiss = { deletingEventId = null }
        )
    }

    selectedDemoItem?.let { payload ->
        SourceDetailDialog(
            payload = payload,
            onDismiss = { selectedDemoItem = null }
        )
    }
}

/** Colours for the day bar's parts, shared with the legend. */
@Composable
private fun dayBarColors() = statusColors()

/**
 * One thin bar under the day number, split by ratio into done, in progress, to do and
 * cancelled. On the selected (ink) tile it sits on a small surface pill so the colours keep
 * their contrast whatever the theme.
 */
@Composable
private fun DayBar(status: DayStatus, onInk: Boolean) {
    val colors = dayBarColors()
    val parts = listOf(
        status.done to colors.done,
        status.inProgress to colors.inProgress,
        status.toDo to colors.toDo,
        status.cancelled to colors.cancelled
    ).filter { it.first > 0 }
    Box(
        modifier = Modifier
            .fillMaxWidth(0.66f)
            .height(if (onInk) 6.dp else 4.dp)
            .then(
                if (onInk) Modifier.clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surface).padding(1.dp)
                else Modifier
            )
    ) {
        if (parts.isEmpty()) return@Box
        Row(
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(2.dp)),
            horizontalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            parts.forEach { (count, color) ->
                Box(Modifier.weight(count.toFloat()).fillMaxHeight().background(color))
            }
        }
    }
}

/** A task due on the selected day, with its state in the same colour as the day bar. */
@Composable
private fun DayTaskRow(task: TaskEntity, timezone: String, showDay: Boolean) {
    val colors = dayBarColors()
    val (label, color) = when (task.status) {
        TaskStatusEntity.COMPLETED -> "Done" to colors.done
        TaskStatusEntity.IN_PROGRESS -> "In progress" to colors.inProgress
        TaskStatusEntity.TODO -> "To do" to colors.toDo
        TaskStatusEntity.CANCELLED -> "Cancelled" to colors.cancelled
    }
    val zone = runCatching { java.time.ZoneId.of(timezone) }.getOrDefault(java.time.ZoneId.systemDefault())
    val due = java.time.Instant.ofEpochMilli(task.dueAtEpochMs ?: 0L).atZone(zone)
    val dueText = due.format(DateTimeFormatter.ofPattern(if (showDay) "EEE d MMM · h:mm a" else "h:mm a", Locale.ENGLISH))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = DailyMindSpacing.md, vertical = DailyMindSpacing.sm)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)
    ) {
        Box(Modifier.size(width = 4.dp, height = 32.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Column(Modifier.weight(1f)) {
            Text(
                task.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (task.status == TaskStatusEntity.CANCELLED) TextDecoration.LineThrough else null
            )
            Text("Due $dueText", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Key for the day bar, under the month grid. */
@Composable
private fun DayBarLegend() {
    val colors = dayBarColors()
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = DailyMindSpacing.xs, bottom = DailyMindSpacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(
            "Done" to colors.done,
            "In progress" to colors.inProgress,
            "To do" to colors.toDo,
            "Cancelled" to colors.cancelled
        ).forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(width = 10.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(color))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * One day cell. Selected: an ink tile. Today: a muted tile. The bar shows that day's tasks and
 * events by state.
 */
@Composable
private fun DayCell(
    date: LocalDate,
    label: String?,
    isSelected: Boolean,
    isToday: Boolean,
    status: DayStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ink = MaterialTheme.colorScheme.primary
    val description = buildString {
        append(date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)))
        if (isToday) append(", today")
        if (status.total > 0) append(", ").append(status.describe())
    }
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(if (label != null) 64.dp else 48.dp)
            .padding(2.dp)
            .semantics { contentDescription = description },
        shape = MaterialTheme.shapes.small,
        color = when {
            isSelected -> ink
            isToday -> MaterialTheme.colorScheme.surfaceContainer
            else -> Color.Transparent
        }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
        ) {
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurface
            )
            DayBar(status = status, onInk = isSelected && status.total > 0)
        }
    }
}

@Composable
private fun MonthSheet(
    selectedMonth: YearMonth,
    selectedDate: LocalDate,
    dayStatus: Map<LocalDate, DayStatus>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDateSelected: (LocalDate) -> Unit
) {
    val firstDay = selectedMonth.atDay(1)
    val leadingEmpty = firstDay.dayOfWeek.value - 1 // Monday first
    val daysInMonth = selectedMonth.lengthOfMonth()
    val totalCells = ((leadingEmpty + daysInMonth + 6) / 7) * 7
    val today = LocalDate.now()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = DailyMindTheme.colors.cardSurface,
        border = DailyMindTheme.cardBorder
    ) {
        Column(modifier = Modifier.padding(horizontal = DailyMindSpacing.xs, vertical = DailyMindSpacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPreviousMonth) {
                    Icon(Lucide.ChevronLeft, contentDescription = "Previous month", modifier = Modifier.size(20.dp))
                }
                Text(
                    text = "${selectedMonth.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${selectedMonth.year}",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onNextMonth) {
                    Icon(Lucide.ChevronRight, contentDescription = "Next month", modifier = Modifier.size(20.dp))
                }
            }
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = DailyMindSpacing.xxs)) {
                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { day ->
                    Text(
                        text = day,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            for (rowStart in 0 until totalCells step 7) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val dayNum = rowStart + col - leadingEmpty + 1
                        if (dayNum in 1..daysInMonth) {
                            val date = selectedMonth.atDay(dayNum)
                            DayCell(
                                date = date,
                                label = null,
                                isSelected = date == selectedDate,
                                isToday = date == today,
                                status = dayStatus[date] ?: DayStatus(),
                                onClick = { onDateSelected(date) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f).height(48.dp))
                        }
                    }
                }
            }
            if ((1..daysInMonth).any { (dayStatus[selectedMonth.atDay(it)]?.total ?: 0) > 0 }) DayBarLegend()
        }
    }
}

@Composable
private fun WeekStrip(
    selectedDate: LocalDate,
    dayStatus: Map<LocalDate, DayStatus>,
    onDateSelected: (LocalDate) -> Unit
) {
    val weekStart = selectedDate.minusDays(selectedDate.dayOfWeek.value.toLong() - 1L)
    val today = LocalDate.now()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = DailyMindTheme.colors.cardSurface,
        border = DailyMindTheme.cardBorder
    ) {
        Column(modifier = Modifier.padding(DailyMindSpacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onDateSelected(selectedDate.minusWeeks(1)) }) {
                    Icon(Lucide.ChevronLeft, contentDescription = "Previous week", modifier = Modifier.size(20.dp))
                }
                Text(
                    text = weekRangeLabel(weekStart),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onDateSelected(selectedDate.plusWeeks(1)) }) {
                    Icon(Lucide.ChevronRight, contentDescription = "Next week", modifier = Modifier.size(20.dp))
                }
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                for (i in 0..6) {
                    val date = weekStart.plusDays(i.toLong())
                    DayCell(
                        date = date,
                        label = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                        isSelected = date == selectedDate,
                        isToday = date == today,
                        status = dayStatus[date] ?: DayStatus(),
                        onClick = { onDateSelected(date) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private fun weekRangeLabel(weekStart: LocalDate): String {
    val end = weekStart.plusDays(6)
    val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    return if (weekStart.month == end.month) {
        "${weekStart.dayOfMonth} – ${end.format(dayMonth)}"
    } else {
        "${weekStart.format(dayMonth)} – ${end.format(dayMonth)}"
    }
}

/** An event row: title, one meta line, and its start time stamped as a postmark. */
@Composable
private fun EventSlip(
    relation: EventWithReminders,
    timezone: String,
    onClick: () -> Unit
) {
    val event = relation.event
    val zone = remember(timezone) {
        runCatching { ZoneId.of(timezone) }.getOrElse { ZoneId.of("Asia/Kolkata") }
    }
    val endZdt = Instant.ofEpochMilli(event.endsAtEpochMs).atZone(zone)
    val cancelled = event.status == EventStatusEntity.CANCELLED
    val done = event.status == EventStatusEntity.COMPLETED
    val meta = listOfNotNull(
        if (cancelled) event.cancelReason else null,
        if (event.isAllDay) "All day" else "until ${endZdt.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))}",
        event.location?.takeIf(String::isNotBlank),
        event.categoryName,
        event.recurrenceRule?.takeIf(String::isNotBlank)?.let { rule ->
            recurrenceOptions.firstOrNull { it.first == rule }?.second ?: "Repeats"
        },
        relation.reminders.size.takeIf { it > 0 }?.let { if (it == 1) "1 reminder" else "$it reminders" }
    ).joinToString(" · ")

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(start = DailyMindSpacing.md, end = DailyMindSpacing.sm, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)
        ) {
            CategoryTile(event.categoryName, modifier = Modifier.alpha(if (cancelled || done) 0.5f else 1f))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (cancelled || done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (cancelled) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
                ) {
                    if (cancelled || done) {
                        DailyMindBadge(
                            label = if (cancelled) "Cancelled" else "Done",
                            tone = if (cancelled) BadgeTone.Neutral else BadgeTone.Success,
                            dot = true
                        )
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (event.syncState != SyncState.SYNCED) {
                    Text(
                        text = "Not synced yet",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Postmark(epochMs = event.startsAtEpochMs, zone = zone, dateOnly = event.isAllDay)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EventEditorSheet(
    initialDate: LocalDate,
    timezone: String,
    categories: List<EventCategoryEntity>,
    suggestedCategories: List<String>,
    existing: EventWithReminders?,
    onDismiss: () -> Unit,
    onSaveNew: (String, String?, String?, Long, Long, Boolean, EventCategoryEntity?, String?, List<NewReminderDraft>) -> Unit,
    onSaveExisting: (String, String?, String?, Long, Long, Boolean, EventCategoryEntity?, String?) -> Unit,
    onDelete: () -> Unit,
    onAddReminder: (String, Long) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit
) {
    val zone = remember(timezone) {
        runCatching { ZoneId.of(timezone) }.getOrElse { ZoneId.of("Asia/Kolkata") }
    }
    val defaultStartMs = remember(existing?.event?.id, initialDate) {
        existing?.event?.startsAtEpochMs
            ?: ZonedDateTime.of(initialDate, LocalTime.of(10, 0), zone).toInstant().toEpochMilli()
    }
    val defaultEndMs = remember(existing?.event?.id, initialDate) {
        existing?.event?.endsAtEpochMs
            ?: ZonedDateTime.of(initialDate, LocalTime.of(11, 0), zone).toInstant().toEpochMilli()
    }

    var title by remember(existing?.event?.id) { mutableStateOf(existing?.event?.title ?: "") }
    var description by remember(existing?.event?.id) { mutableStateOf(existing?.event?.description ?: "") }
    var location by remember(existing?.event?.id) { mutableStateOf(existing?.event?.location ?: "") }
    var isAllDay by remember(existing?.event?.id) { mutableStateOf(existing?.event?.isAllDay ?: false) }
    var startsAtMs by remember(existing?.event?.id) { mutableStateOf(defaultStartMs) }
    var endsAtMs by remember(existing?.event?.id) { mutableStateOf(defaultEndMs) }
    var selectedCategoryId by remember(existing?.event?.id) { mutableStateOf(existing?.event?.categoryId) }
    // A role suggestion the user picked; it becomes a real category when the event is saved.
    var selectedSuggestion by remember(existing?.event?.id) { mutableStateOf<String?>(null) }
    var recurrenceRule by remember(existing?.event?.id) { mutableStateOf(existing?.event?.recurrenceRule) }
    var titleError by remember { mutableStateOf<String?>(null) }

    val draftReminders = remember { mutableStateListOf<NewReminderDraft>() }
    var pickingStart by remember { mutableStateOf(true) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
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
                    text = if (existing == null) "Create event" else "Edit event",
                    style = MaterialTheme.typography.titleLarge
                )
                if (existing != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Lucide.Trash2,
                            contentDescription = "Delete event",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            DailyMindTextField(
                value = title,
                onValueChange = { title = it; titleError = null },
                label = "Title",
                placeholder = "e.g., Capstone Project Sync",
                errorMessage = titleError
            )

            DailyMindTextField(
                value = location,
                onValueChange = { location = it },
                label = "Location or meeting link (Optional)",
                placeholder = "Room CS-204 / Google Meet"
            )

            DailyMindTextField(
                value = description,
                onValueChange = { description = it },
                label = "Description (Optional)",
                singleLine = false
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("All-day event", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = isAllDay, onCheckedChange = { isAllDay = it })
            }

            val dateTimeFmt = remember { DateTimeFormatter.ofPattern("EEE, d MMM · h:mm a", Locale.ENGLISH) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Starts", style = MaterialTheme.typography.labelLarge)
                    Text(
                        Instant.ofEpochMilli(startsAtMs).atZone(zone).format(dateTimeFmt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { pickingStart = true; showDatePicker = true }) { Text("Change") }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Ends", style = MaterialTheme.typography.labelLarge)
                    Text(
                        Instant.ofEpochMilli(endsAtMs).atZone(zone).format(dateTimeFmt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { pickingStart = false; showDatePicker = true }) { Text("Change") }
            }

            if (categories.isNotEmpty() || suggestedCategories.isNotEmpty()) {
                Text("Category", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)
                ) {
                    DailyMindFilterChip(
                        selected = selectedCategoryId == null && selectedSuggestion == null,
                        onClick = { selectedCategoryId = null; selectedSuggestion = null },
                        label = { Text("None") }
                    )
                    // Your own categories first, then suggestions for your role.
                    categories.forEach { cat ->
                        DailyMindFilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id; selectedSuggestion = null },
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CategoryDot(cat.name)
                                    Text(cat.name)
                                }
                            }
                        )
                    }
                    suggestedCategories.forEach { name ->
                        DailyMindFilterChip(
                            selected = selectedSuggestion == name,
                            onClick = { selectedSuggestion = name; selectedCategoryId = null },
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

            Text("Repeat", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)
            ) {
                recurrenceOptions.forEach { (rule, label) ->
                    DailyMindFilterChip(
                        selected = recurrenceRule == rule,
                        onClick = { recurrenceRule = rule },
                        label = { Text(label) }
                    )
                }
            }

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
                            Instant.ofEpochMilli(rem.remindAtEpochMs).atZone(zone)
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
                            Instant.ofEpochMilli(rem.remindAtEpochMs).atZone(zone)
                                .format(DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        IconButton(onClick = { draftReminders.removeAt(idx) }) {
                            Icon(Lucide.X, contentDescription = "Remove reminder", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            val chosenCat = categories.firstOrNull { it.id == selectedCategoryId }
                ?: selectedSuggestion?.let { name ->
                    // Draft (empty id): the view model creates it when saving.
                    EventCategoryEntity(id = "", name = name, createdAtEpochMs = 0L, updatedAtEpochMs = 0L)
                }
            DailyMindPrimaryButton(
                text = if (existing == null) "Save event" else "Update event",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (title.trim().isEmpty()) {
                        titleError = "Event title is required"
                        return@DailyMindPrimaryButton
                    }
                    val safeEnd = maxOf(endsAtMs, startsAtMs)
                    if (existing == null) {
                        onSaveNew(
                            title,
                            description,
                            location,
                            startsAtMs,
                            safeEnd,
                            isAllDay,
                            chosenCat,
                            recurrenceRule,
                            draftReminders.toList()
                        )
                    } else {
                        onSaveExisting(
                            title,
                            description,
                            location,
                            startsAtMs,
                            safeEnd,
                            isAllDay,
                            chosenCat,
                            recurrenceRule
                        )
                    }
                }
            )
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = if (pickingStart) startsAtMs else endsAtMs
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate()
                            pendingPickedDate = picked
                            showDatePicker = false
                            if (isAllDay) {
                                val startDayMs = ZonedDateTime.of(picked, LocalTime.MIDNIGHT, zone).toInstant().toEpochMilli()
                                if (pickingStart) {
                                    startsAtMs = startDayMs
                                    if (endsAtMs < startsAtMs) endsAtMs = startsAtMs
                                } else {
                                    endsAtMs = maxOf(startDayMs, startsAtMs)
                                }
                            } else {
                                showTimePicker = true
                            }
                        } ?: run { showDatePicker = false }
                    }
                ) { Text(if (isAllDay) "Done" else "Next") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showTimePicker && pendingPickedDate != null) {
        val baseTime = Instant.ofEpochMilli(if (pickingStart) startsAtMs else endsAtMs).atZone(zone).toLocalTime()
        val timeState = rememberTimePickerState(initialHour = baseTime.hour, initialMinute = baseTime.minute)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(if (pickingStart) "Start time" else "End time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val ms = ZonedDateTime.of(
                            pendingPickedDate,
                            LocalTime.of(timeState.hour, timeState.minute),
                            zone
                        ).toInstant().toEpochMilli()
                        if (pickingStart) {
                            val duration = (endsAtMs - startsAtMs).coerceAtLeast(30 * 60 * 1000L)
                            startsAtMs = ms
                            endsAtMs = ms + duration
                        } else {
                            endsAtMs = maxOf(ms, startsAtMs)
                        }
                        showTimePicker = false
                    }
                ) { Text("Done") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }

    if (showReminderDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = startsAtMs)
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
                        val remMs = ZonedDateTime.of(
                            pendingReminderDate,
                            LocalTime.of(timeState.hour, timeState.minute),
                            zone
                        ).toInstant().toEpochMilli()
                        if (existing != null) {
                            onAddReminder(title.ifBlank { existing.event.title }, remMs)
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
