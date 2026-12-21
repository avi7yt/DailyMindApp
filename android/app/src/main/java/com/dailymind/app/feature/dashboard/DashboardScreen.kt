package com.dailymind.app.feature.dashboard

import com.dailymind.app.designsystem.component.LocalBottomBarInset
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.dailymind.app.core.profile.WeekStats
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import com.composables.icons.lucide.ChevronRight
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.CalendarPlus
import com.composables.icons.lucide.ClipboardPaste
import com.composables.icons.lucide.FlaskConical
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.ListPlus
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MessagesSquare
import com.composables.icons.lucide.Sun
import com.dailymind.app.core.model.CalendarScheduleItem
import com.dailymind.app.core.model.CapturedInboxItem
import com.dailymind.app.core.model.IntegrationConnectionState
import com.dailymind.app.core.model.IntegrationItem
import com.dailymind.app.core.model.WorkItem
import com.dailymind.app.core.model.WorkUrgency
import com.dailymind.app.core.profile.DashboardSection
import com.dailymind.app.designsystem.component.DailyMindCard
import com.dailymind.app.designsystem.component.DailyMindIconTile
import com.dailymind.app.designsystem.component.DailyMindListCard
import com.dailymind.app.designsystem.component.DailyMindPrimaryButton
import com.dailymind.app.designsystem.component.DailyMindSkeletonCard
import com.dailymind.app.designsystem.component.DailyMindStatusChip
import com.dailymind.app.designsystem.component.Postmark
import com.dailymind.app.designsystem.component.ProfileAvatar
import com.dailymind.app.designsystem.component.SelectedSourcePayload
import com.dailymind.app.designsystem.component.SourceDetailDialog
import com.dailymind.app.designsystem.theme.ButtonShape
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.DailyMindTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onRefresh: () -> Unit,
    onToggleDemoMode: () -> Unit,
    onCreateTaskClick: () -> Unit,
    onCreateEventClick: () -> Unit,
    onAddInfoClick: () -> Unit,
    onAskAiClick: () -> Unit,
    onOpenWorkClick: () -> Unit,
    onOpenInboxClick: () -> Unit,
    onOpenProfileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSourceItem by remember { mutableStateOf<SelectedSourcePayload?>(null) }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 720.dp
            val contentWidth = if (isWideScreen) 1040.dp else 640.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // The date is the title.
                Column(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .widthIn(max = contentWidth)
                        .fillMaxWidth()
                        .padding(horizontal = DailyMindSpacing.md)
                        .padding(top = DailyMindSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
                ) {
                    DashboardHeader(uiState = uiState, onProfileClick = onOpenProfileClick)
                    QuickActionsRow(
                        actions = uiState.quickActions,
                        onAction = { action ->
                            when (action.type) {
                                DashboardQuickActionType.ADD_INFORMATION -> onAddInfoClick()
                                DashboardQuickActionType.CREATE_TASK -> onCreateTaskClick()
                                DashboardQuickActionType.CREATE_EVENT -> onCreateEventClick()
                                DashboardQuickActionType.ASK_ASSISTANT -> onAskAiClick()
                            }
                        }
                    )
                }

                Column(
                    modifier = Modifier
                        .widthIn(max = contentWidth)
                        .fillMaxWidth()
                        .padding(horizontal = DailyMindSpacing.md)
                        .padding(top = DailyMindSpacing.lg, bottom = DailyMindSpacing.xl + LocalBottomBarInset.current),
                    verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.lg)
                ) {
                    if (uiState.isShowingDemoData) {
                        DemoDataBanner(onTurnOff = onToggleDemoMode)
                    }
                    if (uiState.isLoading) {
                        DashboardSkeletonLayout(isWideScreen = isWideScreen)
                    } else {
                        DashboardContent(
                            uiState = uiState,
                            isWideScreen = isWideScreen,
                            onItemClick = { selectedSourceItem = it },
                            onOpenWorkClick = onOpenWorkClick,
                            onOpenInboxClick = onOpenInboxClick,
                            onAskAiClick = onAskAiClick,
                            onOpenProfileClick = onOpenProfileClick
                        )
                    }
                }
            }
        }
    }

    selectedSourceItem?.let { payload ->
        SourceDetailDialog(
            payload = payload,
            onDismiss = { selectedSourceItem = null },
            fallbackActionLabel = "Open Work",
            onFallbackAction = onOpenWorkClick
        )
    }
}

@Composable
private fun DashboardHeader(
    uiState: DashboardUiState,
    onProfileClick: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = uiState.weekdayLabel,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = uiState.dateTitle,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!uiState.isLoading) {
                Spacer(Modifier.height(DailyMindSpacing.xxs))
                Text(
                    text = uiState.briefing?.headline ?: uiState.daySummary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(DailyMindSpacing.sm))
        ProfileAvatar(
            initials = uiState.userInitials,
            photoPath = uiState.userPhotoPath,
            size = 40.dp,
            contentDescription = "Profile",
            onClick = onProfileClick
        )
    }
}

@Composable
private fun DemoDataBanner(onTurnOff: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(start = DailyMindSpacing.md, end = DailyMindSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)
        ) {
            Icon(
                Lucide.FlaskConical,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                "Showing sample data",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onTurnOff) { Text("Turn off") }
        }
    }
}

@Composable
private fun QuickActionsRow(
    actions: List<DashboardQuickAction>,
    onAction: (DashboardQuickAction) -> Unit
) {
    val primary = actions.firstOrNull { it.isPrimary } ?: actions.firstOrNull() ?: return
    val secondary = actions.filter { it != primary }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DailyMindPrimaryButton(
            text = primary.label,
            icon = actionIcon(primary.type),
            onClick = { onAction(primary) },
            modifier = Modifier.weight(1f)
        )
        secondary.forEach { action ->
            OutlinedIconButton(
                onClick = { onAction(action) },
                modifier = Modifier.size(48.dp),
                shape = ButtonShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = IconButtonDefaults.outlinedIconButtonColors(
                    containerColor = DailyMindTheme.colors.cardSurface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Icon(actionIcon(action.type), contentDescription = action.label, modifier = Modifier.size(20.dp))
            }
        }
    }
}

private fun actionIcon(type: DashboardQuickActionType): ImageVector = when (type) {
    DashboardQuickActionType.ADD_INFORMATION -> Lucide.ClipboardPaste
    DashboardQuickActionType.CREATE_TASK -> Lucide.ListPlus
    DashboardQuickActionType.CREATE_EVENT -> Lucide.CalendarPlus
    DashboardQuickActionType.ASK_ASSISTANT -> Lucide.MessagesSquare
}

@Composable
private fun DashboardContent(
    uiState: DashboardUiState,
    isWideScreen: Boolean,
    onItemClick: (SelectedSourcePayload) -> Unit,
    onOpenWorkClick: () -> Unit,
    onOpenInboxClick: () -> Unit,
    onAskAiClick: () -> Unit,
    onOpenProfileClick: () -> Unit
) {
    // Week stats lead the page whenever there is any task history; connected apps live in Settings.
    uiState.weekStats?.let { stats ->
        WeekStatsSection(
            stats = stats,
            overdue = uiState.priorities.count { it.urgency == WorkUrgency.OVERDUE },
            today = uiState.today,
            onOpenWorkClick = onOpenWorkClick
        )
    }

    if (!uiState.hasWorkContent) {
        TodayEmptyState()
        return
    }

    val renderSection: @Composable (DashboardSection) -> Unit = { section ->
        when (section) {
            DashboardSection.BRIEFING -> uiState.briefing?.let { BriefingCard(it, onAskAiClick) }
            DashboardSection.PRIORITIES -> PrioritiesSection(
                priorities = uiState.priorities,
                onItemClick = onItemClick,
                onOpenWorkClick = onOpenWorkClick
            )
            DashboardSection.SCHEDULE -> ScheduleSection(uiState.todaySchedule, onItemClick)
            DashboardSection.RECENT_INFORMATION -> RecentInformationSection(
                information = uiState.recentInformation,
                onItemClick = onItemClick,
                onOpenInboxClick = onOpenInboxClick
            )
            // Connected apps are managed in Settings, not on Today.
            DashboardSection.INTEGRATIONS -> Unit
        }
    }

    if (!isWideScreen) {
        uiState.configuration.sectionOrder.forEach { section -> renderSection(section) }
    } else {
        // Briefing, priorities and recent information on the left; schedule and apps on the right.
        val primaryColumnSections = uiState.configuration.sectionOrder.filter {
            it == DashboardSection.BRIEFING ||
                it == DashboardSection.PRIORITIES ||
                it == DashboardSection.RECENT_INFORMATION
        }
        val secondaryColumnSections = uiState.configuration.sectionOrder.filter {
            it == DashboardSection.SCHEDULE || it == DashboardSection.INTEGRATIONS
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.lg),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1.2f),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.lg)
            ) {
                primaryColumnSections.forEach { renderSection(it) }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.lg)
            ) {
                secondaryColumnSections.forEach { renderSection(it) }
            }
        }
    }
}

/** A titled group: heading with an optional action, then its card. */
@Composable
private fun SlipSection(
    title: String,
    trailing: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            trailing?.invoke()
        }
        content()
    }
}

/** One row in a list card: title, meta line and an optional postmark. */
@Composable
private fun Slip(
    title: String,
    meta: String,
    onClick: () -> Unit,
    metaIsAlert: Boolean = false,
    trailing: @Composable (() -> Unit)? = null
) {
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
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (meta.isNotBlank()) {
                    Text(
                        meta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (metaIsAlert) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            trailing?.invoke()
        }
    }
}

/** Quiet, card-less empty state for a day with nothing scheduled. */
@Composable
private fun TodayEmptyState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = DailyMindSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
    ) {
        DailyMindIconTile(Lucide.Sun)
        Spacer(Modifier.height(DailyMindSpacing.xxs))
        Text(
            "Your day is clear",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            "Paste a message or add a task, and it shows up here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun BriefingCard(
    briefing: DashboardBriefing,
    onAskAiClick: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val hasExplanation = !briefing.explanation.isNullOrBlank()
    SlipSection(
        title = "Daily briefing",
        trailing = {
            if (briefing.isAiGenerated) DailyMindStatusChip(label = "AI suggestion")
            if (hasExplanation) {
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        Lucide.Info,
                        contentDescription = if (expanded) "Hide explanation" else "Why am I seeing this?",
                        tint = if (expanded) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().animateContentSize(),
            shape = MaterialTheme.shapes.medium,
            color = DailyMindTheme.colors.cardSurface,
            border = DailyMindTheme.cardBorder
        ) {
            Column {
                Column(Modifier.padding(DailyMindSpacing.md)) {
                    Text(
                        briefing.summary,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    AnimatedVisibility(visible = expanded && hasExplanation) {
                        Text(
                            briefing.explanation.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = DailyMindSpacing.xs)
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClick = onAskAiClick)
                        .heightIn(min = 48.dp)
                        .padding(horizontal = DailyMindSpacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Ask Assistant",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        Lucide.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PrioritiesSection(
    priorities: List<WorkItem>,
    onItemClick: (SelectedSourcePayload) -> Unit,
    onOpenWorkClick: () -> Unit
) {
    if (priorities.isEmpty()) return
    SlipSection(
        title = "Priorities",
        trailing = { TextButton(onClick = onOpenWorkClick) { Text("View work") } }
    ) {
        DailyMindListCard(priorities.take(3)) { task ->
            val urgent = task.urgency == WorkUrgency.OVERDUE || task.priorityLabel == "Urgent"
            // The postmark carries the due date, so the meta line only adds priority and status.
            val meta = listOfNotNull(
                if (task.urgency == WorkUrgency.OVERDUE) "Overdue" else null,
                when (task.priorityLabel) {
                    "Urgent" -> "Urgent"
                    "High" -> "High priority"
                    "Low" -> "Low priority"
                    else -> null
                },
                task.statusLabel.takeIf { it == "In progress" },
                task.dueLabel.takeIf { task.dueAtEpochMs == null }
            ).joinToString(" · ")
            Slip(
                title = task.title,
                meta = meta,
                metaIsAlert = task.urgency == WorkUrgency.OVERDUE,
                onClick = {
                    onItemClick(
                        SelectedSourcePayload(
                            title = task.title,
                            detail = "${task.dueLabel} · ${task.priorityLabel} · ${task.statusLabel}",
                            source = task.source
                        )
                    )
                },
                trailing = task.dueAtEpochMs?.let { due -> { Postmark(epochMs = due, urgent = urgent) } }
            )
        }
    }
}

@Composable
private fun ScheduleSection(
    events: List<CalendarScheduleItem>,
    onItemClick: (SelectedSourcePayload) -> Unit
) {
    if (events.isEmpty()) return
    SlipSection(
        title = "Today's schedule",
        trailing = {
            Text(
                events.size.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    ) {
        DailyMindListCard(events) { event ->
            Slip(
                title = event.title,
                meta = listOfNotNull(
                    event.timeLabel.takeIf { event.startsAtEpochMs == null || event.isAllDay },
                    event.location?.takeIf(String::isNotBlank),
                    event.category
                ).joinToString(" · "),
                onClick = {
                    onItemClick(
                        SelectedSourcePayload(
                            title = event.title,
                            detail = listOfNotNull(event.timeLabel, event.location).joinToString(" · "),
                            source = event.source
                        )
                    )
                },
                trailing = event.startsAtEpochMs?.takeIf { !event.isAllDay }?.let { start ->
                    { Postmark(epochMs = start, dateOnly = false) }
                }
            )
        }
    }
}

@Composable
private fun RecentInformationSection(
    information: List<CapturedInboxItem>,
    onItemClick: (SelectedSourcePayload) -> Unit,
    onOpenInboxClick: () -> Unit
) {
    if (information.isEmpty()) return
    SlipSection(
        title = "Recent information",
        trailing = { TextButton(onClick = onOpenInboxClick) { Text("Open Inbox") } }
    ) {
        DailyMindListCard(information.take(3)) { item ->
            Slip(
                title = item.title,
                meta = listOfNotNull(item.source.application, item.timeLabel).joinToString(" · "),
                onClick = {
                    onItemClick(
                        SelectedSourcePayload(title = item.title, detail = item.summary, source = item.source)
                    )
                }
            )
        }
    }
}

/**
 * "This week": four figures in one card (done, on time, streak, overdue), then how many tasks
 * were finished on each of the last 7 days. Overdue is the only figure that can turn red.
 */
@Composable
private fun WeekStatsSection(
    stats: WeekStats,
    overdue: Int,
    today: LocalDate,
    onOpenWorkClick: () -> Unit
) {
    SlipSection(
        title = "This week",
        trailing = {
            Text(
                "Last 7 days",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    ) {
        DailyMindCard(onClick = onOpenWorkClick) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                StatCell(stats.tasksDone.toString(), "Done", Modifier.weight(1f))
                StatDivider()
                StatCell(
                    // Nothing was due: a dash reads better than "0/0".
                    if (stats.dueTotal == 0) "–" else "${stats.onTime}/${stats.dueTotal}",
                    "On time",
                    Modifier.weight(1f)
                )
                StatDivider()
                StatCell(stats.dayStreak.toString(), "Day streak", Modifier.weight(1f))
                StatDivider()
                StatCell(
                    overdue.toString(),
                    "Overdue",
                    Modifier.weight(1f),
                    valueColor = if (overdue > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(DailyMindSpacing.md))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(DailyMindSpacing.md))
            DoneByDayStrip(stats.doneByDay, today)
            Spacer(Modifier.height(DailyMindSpacing.sm))
            Text(
                weekComparison(stats.tasksDone, stats.previousWeekDone),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(
        modifier = modifier.padding(horizontal = DailyMindSpacing.xxs),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = valueColor, maxLines = 1)
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

@Composable
private fun StatDivider() {
    VerticalDivider(
        modifier = Modifier.fillMaxHeight().padding(vertical = DailyMindSpacing.xxs),
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

/** Seven columns, oldest day first; today's bar is ink, the rest are muted. */
@Composable
private fun DoneByDayStrip(doneByDay: List<Int>, today: LocalDate) {
    val max = (doneByDay.maxOrNull() ?: 0).coerceAtLeast(1)
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val spoken = days.zip(doneByDay).joinToString(", ") { (day, count) ->
        "${day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} $count"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = "Tasks done per day: $spoken" },
        horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
        verticalAlignment = Alignment.Bottom
    ) {
        days.zip(doneByDay).forEachIndexed { index, (day, count) ->
            val isToday = index == days.lastIndex
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    if (count > 0) count.toString() else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (count == 0) 2.dp else 40.dp * count / max)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(
                            when {
                                count == 0 -> MaterialTheme.colorScheme.outlineVariant
                                isToday -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                            }
                        )
                )
                Spacer(Modifier.height(DailyMindSpacing.xxs))
                Text(
                    day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isToday) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun weekComparison(done: Int, previous: Int): String = when {
    done == 0 && previous == 0 -> "Nothing finished in the last two weeks yet"
    done > previous -> "${done - previous} more than the week before"
    done < previous -> "${previous - done} fewer than the week before"
    else -> "Same as the week before"
}

@Composable
private fun DashboardSkeletonLayout(isWideScreen: Boolean) {
    if (!isWideScreen) {
        Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)) {
            DailyMindSkeletonCard(lines = 2)
            DailyMindSkeletonCard(lines = 3)
            DailyMindSkeletonCard(lines = 3)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.lg)
        ) {
            Column(
                modifier = Modifier.weight(1.2f),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
            ) {
                DailyMindSkeletonCard(lines = 3)
                DailyMindSkeletonCard(lines = 3)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
            ) {
                DailyMindSkeletonCard(lines = 3)
                DailyMindSkeletonCard(lines = 2)
            }
        }
    }
}
