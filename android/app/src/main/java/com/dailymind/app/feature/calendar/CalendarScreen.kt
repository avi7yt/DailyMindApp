package com.dailymind.app.feature.calendar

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
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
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
import com.dailymind.app.designsystem.component.DailyMindStatusChip
import com.dailymind.app.designsystem.component.DailyMindTextField
import com.dailymind.app.designsystem.component.SelectedSourcePayload
import com.dailymind.app.designsystem.component.SourceDetailDialog
import com.dailymind.app.designsystem.component.SourceMetadataLine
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

private val recurrenceOptions = listOf(
    null to "None",
    "FREQ=DAILY" to "Daily",
    "FREQ=WEEKLY" to "Weekly",
    "FREQ=MONTHLY" to "Monthly"
)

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
    onToggleDemoMode: () -> Unit,
    onCreateEvent: (String, String?, String?, Long, Long, Boolean, String, EventCategoryEntity?, String?, List<NewReminderDraft>) -> Unit,
    onUpdateEvent: (String, String, String?, String?, Long, Long, Boolean, String, EventCategoryEntity?, String?) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onAddEventReminder: (String, String, Long) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit,
    onOpenSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateSheet by remember { mutableStateOf(false) }
    var editingEventId by remember { mutableStateOf<String?>(null) }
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
                    DailyMindStatusChip(label = "Unified timeline · ${uiState.timezone}")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (uiState.isDebugBuild) {
                            FilterChip(
                                selected = uiState.isDemoModeEnabled,
                                onClick = onToggleDemoMode,
                                label = { Text(if (uiState.isDemoModeEnabled) "Demo on" else "Demo") }
                            )
                        }
                        IconButton(onClick = onSyncClick) {
                            Icon(Icons.Outlined.Sync, contentDescription = "Sync calendar")
                        }
                    }
                }

                DailyMindSectionHeader(
                    title = "Calendar",
                    subtitle = "Events, classes, meetings, and milestones stored offline-first."
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
                ) {
                    CalendarViewMode.entries.forEach { mode ->
                        FilterChip(
                            selected = uiState.viewMode == mode,
                            onClick = { onViewModeChanged(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }

                when (uiState.viewMode) {
                    CalendarViewMode.MONTH -> {
                        MonthGridCard(
                            selectedMonth = uiState.selectedMonth,
                            selectedDate = uiState.selectedDate,
                            eventDates = uiState.eventDates,
                            onPreviousMonth = onPreviousMonth,
                            onNextMonth = onNextMonth,
                            onDateSelected = onDateSelected
                        )
                    }
                    CalendarViewMode.WEEK -> {
                        WeekStripCard(
                            selectedDate = uiState.selectedDate,
                            eventDates = uiState.eventDates,
                            onDateSelected = onDateSelected
                        )
                    }
                    CalendarViewMode.DAY -> {
                        DailyMindCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { onDateSelected(uiState.selectedDate.minusDays(1)) }) {
                                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous day")
                                }
                                Text(
                                    text = uiState.selectedDate.format(
                                        DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)
                                    ),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                IconButton(onClick = { onDateSelected(uiState.selectedDate.plusDays(1)) }) {
                                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next day")
                                }
                            }
                        }
                    }
                    CalendarViewMode.AGENDA -> Unit
                }

                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChanged,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search events or locations") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = if (uiState.searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { onSearchQueryChanged("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear")
                            }
                        }
                    } else null,
                    shape = MaterialTheme.shapes.small
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = uiState.selectedCategoryId == null,
                        onClick = { onCategoryFilterChanged(null) },
                        label = { Text("All categories") }
                    )
                    uiState.categories.forEach { cat ->
                        FilterChip(
                            selected = uiState.selectedCategoryId == cat.id,
                            onClick = { onCategoryFilterChanged(cat.id) },
                            label = { Text(cat.name) }
                        )
                    }
                    TextButton(onClick = { showAddCategoryDialog = true }) {
                        Text("+ Category")
                    }
                }

                if (uiState.events.isNotEmpty()) {
                    DailyMindCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when (uiState.viewMode) {
                                    CalendarViewMode.AGENDA -> "All upcoming & past events"
                                    CalendarViewMode.WEEK -> "Events this week"
                                    else -> uiState.selectedDate.format(
                                        DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)
                                    )
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                            DailyMindStatusChip(label = "${uiState.events.size}")
                        }
                        Spacer(Modifier.height(DailyMindSpacing.xs))
                        uiState.events.forEachIndexed { index, relation ->
                            RoomEventRow(
                                relation = relation,
                                timezone = uiState.timezone,
                                onClick = { editingEventId = relation.event.id }
                            )
                            if (index < uiState.events.lastIndex) {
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
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(item.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                        DailyMindStatusChip(label = item.category)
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
                } else {
                    DailyMindEmptyState(
                        icon = Icons.Outlined.CalendarMonth,
                        title = "No events for this view",
                        description = "Tap + to schedule a class, meeting, or deadline with optional recurrence and reminders."
                    )
                    DailyMindSecondaryButton(
                        text = "Check Calendar Connection in Settings",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onOpenSettingsClick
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
            Icon(Icons.Outlined.Add, contentDescription = "Create event")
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
            existing = relation,
            onDismiss = { editingEventId = null },
            onSaveNew = { _, _, _, _, _, _, _, _, _ -> },
            onSaveExisting = { title, desc, loc, startMs, endMs, allDay, cat, rrule ->
                onUpdateEvent(relation.event.id, title, desc, loc, startMs, endMs, allDay, uiState.timezone, cat, rrule)
                editingEventId = null
            },
            onDelete = {
                onDeleteEvent(relation.event.id)
                editingEventId = null
            },
            onAddReminder = { remTitle, remMs ->
                onAddEventReminder(relation.event.id, remTitle, remMs)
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
private fun MonthGridCard(
    selectedMonth: YearMonth,
    selectedDate: LocalDate,
    eventDates: Set<LocalDate>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDateSelected: (LocalDate) -> Unit
) {
    val firstDay = selectedMonth.atDay(1)
    val leadingEmpty = (firstDay.dayOfWeek.value - 1) // Monday = 0
    val daysInMonth = selectedMonth.lengthOfMonth()
    val totalCells = ((leadingEmpty + daysInMonth + 6) / 7) * 7
    val today = LocalDate.now()

    DailyMindCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPreviousMonth) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous month")
            }
            Text(
                text = "${selectedMonth.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${selectedMonth.year}",
                style = MaterialTheme.typography.titleMedium
            )
            IconButton(onClick = onNextMonth) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next month")
            }
        }
        Spacer(Modifier.height(DailyMindSpacing.xs))
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { day ->
                Text(
                    text = day,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(DailyMindSpacing.xs))
        for (rowStart in 0 until totalCells step 7) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val cellIndex = rowStart + col
                    val dayNum = cellIndex - leadingEmpty + 1
                    if (dayNum in 1..daysInMonth) {
                        val date = selectedMonth.atDay(dayNum)
                        val isSelected = date == selectedDate
                        val isToday = date == today
                        val hasEvent = date in eventDates

                        Surface(
                            onClick = { onDateSelected(date) },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                                .padding(2.dp),
                            shape = MaterialTheme.shapes.small,
                            color = when {
                                isSelected -> MaterialTheme.colorScheme.primary
                                isToday -> MaterialTheme.colorScheme.primaryContainer
                                else -> Color.Transparent
                            }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = dayNum.toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                if (hasEvent) {
                                    Spacer(Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.primary
                                            )
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f).height(44.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekStripCard(
    selectedDate: LocalDate,
    eventDates: Set<LocalDate>,
    onDateSelected: (LocalDate) -> Unit
) {
    val weekStart = selectedDate.minusDays(selectedDate.dayOfWeek.value.toLong() - 1L)
    DailyMindCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            for (i in 0..6) {
                val date = weekStart.plusDays(i.toLong())
                val selected = date == selectedDate
                val hasEvent = date in eventDates
                Surface(
                    onClick = { onDateSelected(date) },
                    modifier = Modifier.weight(1f).padding(2.dp),
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).take(2),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = date.dayOfMonth.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                        if (hasEvent) {
                            Spacer(Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.primary
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomEventRow(
    relation: EventWithReminders,
    timezone: String,
    onClick: () -> Unit
) {
    val event = relation.event
    val zone = remember(timezone) {
        runCatching { ZoneId.of(timezone) }.getOrElse { ZoneId.of("Asia/Kolkata") }
    }
    val startZdt = Instant.ofEpochMilli(event.startsAtEpochMs).atZone(zone)
    val endZdt = Instant.ofEpochMilli(event.endsAtEpochMs).atZone(zone)
    val timeLabel = if (event.isAllDay) {
        startZdt.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)) + " · All day"
    } else {
        val fmt = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)
        val endFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
        "${startZdt.format(fmt)} – ${endZdt.format(endFmt)}"
    }

    Surface(onClick = onClick, shape = MaterialTheme.shapes.small, color = Color.Transparent) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = DailyMindSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                event.categoryName?.let { cat ->
                    Spacer(Modifier.width(DailyMindSpacing.xs))
                    DailyMindStatusChip(label = cat)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(timeLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            event.location?.takeIf(String::isNotBlank)?.let { loc ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.LocationOn, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(loc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (!event.recurrenceRule.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Repeat, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        recurrenceOptions.firstOrNull { it.first == event.recurrenceRule }?.second ?: "Recurring",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (relation.reminders.isNotEmpty()) {
                Text(
                    text = "${relation.reminders.size} reminder(s) set",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (event.syncState != SyncState.SYNCED) {
                Text(
                    text = "Saved offline (pending sync)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EventEditorSheet(
    initialDate: LocalDate,
    timezone: String,
    categories: List<EventCategoryEntity>,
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
                            Icons.Outlined.DeleteOutline,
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

            if (categories.isNotEmpty()) {
                Text("Category", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)
                ) {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null },
                        label = { Text("None") }
                    )
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text(cat.name) }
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
                    FilterChip(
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
                            Instant.ofEpochMilli(rem.remindAtEpochMs).atZone(zone)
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
                            Instant.ofEpochMilli(rem.remindAtEpochMs).atZone(zone)
                                .format(DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        IconButton(onClick = { draftReminders.removeAt(idx) }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Remove reminder", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            val chosenCat = categories.firstOrNull { it.id == selectedCategoryId }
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
