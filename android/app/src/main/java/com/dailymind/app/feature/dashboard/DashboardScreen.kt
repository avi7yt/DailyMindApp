package com.dailymind.app.feature.dashboard

import com.dailymind.app.designsystem.theme.ButtonShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import com.dailymind.app.designsystem.component.ProfileAvatar
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.dailymind.app.core.model.IntegrationConnectionState
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.foundation.layout.PaddingValues
import com.dailymind.app.designsystem.component.DailyMindPrimaryButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dailymind.app.core.model.CalendarScheduleItem
import com.dailymind.app.core.model.CapturedInboxItem
import com.dailymind.app.core.model.IntegrationItem
import com.dailymind.app.core.model.WorkItem
import com.dailymind.app.core.model.WorkUrgency
import com.dailymind.app.core.profile.DashboardSection
import com.dailymind.app.designsystem.component.DailyMindCard
import com.dailymind.app.designsystem.component.DailyMindSkeletonCard
import com.dailymind.app.designsystem.component.DailyMindStatusChip
import com.dailymind.app.designsystem.component.SelectedSourcePayload
import com.dailymind.app.designsystem.component.SourceDetailDialog
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.SemanticWarning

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
                    .widthIn(max = if (isWideScreen) 1040.dp else 640.dp),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
            ) {
                DashboardHeader(
                    uiState = uiState,
                    onProfileClick = onOpenProfileClick
                )

                if (uiState.isShowingDemoData) {
                    DemoDataBanner(onTurnOff = onToggleDemoMode)
                }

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
                Spacer(modifier = Modifier.height(DailyMindSpacing.sm))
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = DailyMindSpacing.xs),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)
        ) {
            Text(
                text = uiState.formattedDate,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${uiState.greeting}, ${uiState.userName}",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!uiState.isLoading) {
                Text(
                    text = uiState.daySummary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(DailyMindSpacing.sm))
        ProfileAvatar(
            initials = uiState.userInitials,
            photoPath = uiState.userPhotoPath,
            size = 44.dp,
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
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(start = DailyMindSpacing.md, end = DailyMindSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)
        ) {
            Icon(
                Icons.Outlined.Science,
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
            FilledTonalIconButton(
                onClick = { onAction(action) },
                // Same height and corner radius as the primary button beside it.
                modifier = Modifier.size(48.dp),
                shape = ButtonShape,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Icon(actionIcon(action.type), contentDescription = action.label)
            }
        }
    }
}

private fun actionIcon(type: DashboardQuickActionType): ImageVector = when (type) {
    DashboardQuickActionType.ADD_INFORMATION -> Icons.Outlined.Inbox
    DashboardQuickActionType.CREATE_TASK -> Icons.Outlined.AddTask
    DashboardQuickActionType.CREATE_EVENT -> Icons.Outlined.Event
    DashboardQuickActionType.ASK_ASSISTANT -> Icons.Outlined.AutoAwesome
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
    // Only show the apps card once something is actually connected; the full list lives in Settings.
    val hasConnectedApps = uiState.integrations.any { it.state != IntegrationConnectionState.NOT_CONNECTED }

    if (!uiState.hasWorkContent) {
        TodayEmptyState()
        if (hasConnectedApps && DashboardSection.INTEGRATIONS in uiState.configuration.visibleSections) {
            IntegrationsSection(uiState.integrations, onOpenProfileClick)
        }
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
            DashboardSection.INTEGRATIONS ->
                if (hasConnectedApps) IntegrationsSection(uiState.integrations, onOpenProfileClick)
        }
    }

    if (!isWideScreen) {
        uiState.configuration.sectionOrder.forEach { section ->
            renderSection(section)
        }
    } else {
        // Primary intelligence (Briefing, Priorities, Recent info) left; Schedule & Apps right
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
            horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.md),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1.2f),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
            ) {
                primaryColumnSections.forEach { renderSection(it) }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
            ) {
                secondaryColumnSections.forEach { renderSection(it) }
            }
        }
    }
}

/** Quiet, card-less empty state for a day with nothing scheduled. */
@Composable
private fun TodayEmptyState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = DailyMindSpacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.WbSunny,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(Modifier.height(DailyMindSpacing.xxs))
        Text(
            "Your day is clear",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            "Add a task or event and it will show up here.",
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
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    ) {
        Column(
            modifier = Modifier.padding(
                start = 18.dp,
                end = DailyMindSpacing.xxs,
                top = DailyMindSpacing.xxs,
                bottom = DailyMindSpacing.xxs
            ),
            verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
            ) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (briefing.isAiGenerated) "AI daily briefing" else "Workspace status",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (briefing.isAiGenerated) {
                    DailyMindStatusChip(label = "AI suggestion")
                }
                if (hasExplanation) {
                    IconButton(onClick = { expanded = !expanded }) {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = if (expanded) "Hide explanation" else "Why am I seeing this?",
                            tint = if (expanded) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Spacer(Modifier.height(48.dp))
                }
            }
            Column(
                modifier = Modifier.padding(end = 14.dp),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)
            ) {
                Text(briefing.headline, style = MaterialTheme.typography.titleMedium)
                Text(
                    briefing.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AnimatedVisibility(visible = expanded && hasExplanation) {
                    Text(
                        briefing.explanation.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = DailyMindSpacing.xxs)
                    )
                }
            }
            TextButton(
                onClick = onAskAiClick,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp)
            ) {
                Text("Ask Assistant")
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
    val visibleItems = priorities.take(3)
    DailyMindCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Priorities",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onOpenWorkClick) { Text("View work") }
        }
        Spacer(Modifier.height(DailyMindSpacing.xs))
        visibleItems.forEachIndexed { index, task ->
            PriorityItem(
                task = task,
                onClick = {
                    onItemClick(
                        SelectedSourcePayload(
                            title = task.title,
                            detail = "${task.dueLabel} · ${task.priorityLabel} · ${task.statusLabel}",
                            source = task.source
                        )
                    )
                }
            )
            if (index < visibleItems.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun PriorityItem(task: WorkItem, onClick: () -> Unit) {
    val accent = when (task.urgency) {
        WorkUrgency.OVERDUE -> MaterialTheme.colorScheme.error
        WorkUrgency.TODAY -> SemanticWarning
        WorkUrgency.UPCOMING -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    // The badge already conveys urgency, so the status is only shown when it adds information.
    val meta = listOfNotNull(
        task.dueLabel,
        task.statusLabel.takeIf { it == "In progress" }
    ).joinToString(" · ")
    Surface(onClick = onClick, shape = MaterialTheme.shapes.small, color = Color.Transparent) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = DailyMindSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)
        ) {
            Icon(
                imageVector = if (task.urgency == WorkUrgency.OVERDUE || task.isProjectRisk) {
                    Icons.Outlined.WarningAmber
                } else {
                    Icons.Outlined.TaskAlt
                },
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    meta,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (task.urgency == WorkUrgency.OVERDUE) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (task.urgency == WorkUrgency.UPCOMING) {
                DailyMindStatusChip(label = task.priorityLabel)
            } else {
                DailyMindStatusChip(
                    label = task.priorityLabel,
                    containerColor = accent.copy(alpha = 0.14f),
                    contentColor = accent
                )
            }
        }
    }
}

@Composable
private fun ScheduleSection(
    events: List<CalendarScheduleItem>,
    onItemClick: (SelectedSourcePayload) -> Unit
) {
    if (events.isEmpty()) return
    DailyMindCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Today's schedule", style = MaterialTheme.typography.titleMedium)
            DailyMindStatusChip(label = events.size.toString())
        }
        Spacer(Modifier.height(DailyMindSpacing.xs))
        events.forEachIndexed { index, event ->
            ScheduleItem(
                event = event,
                onClick = {
                    onItemClick(
                        SelectedSourcePayload(
                            title = event.title,
                            detail = listOfNotNull(event.timeLabel, event.location).joinToString(" · "),
                            source = event.source
                        )
                    )
                }
            )
            if (index < events.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun ScheduleItem(event: CalendarScheduleItem, onClick: () -> Unit) {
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
                    event.title,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(DailyMindSpacing.xs))
                DailyMindStatusChip(label = event.category)
            }
            MetadataRow(
                Icons.Outlined.Schedule,
                listOfNotNull(event.timeLabel, event.location?.takeIf(String::isNotBlank))
                    .joinToString(" · ")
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
    val visible = information.take(3)
    DailyMindCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Recent information", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onOpenInboxClick) { Text("Open Inbox") }
        }
        Spacer(Modifier.height(DailyMindSpacing.xs))
        visible.forEachIndexed { index, item ->
            Surface(
                onClick = {
                    onItemClick(
                        SelectedSourcePayload(
                            title = item.title,
                            detail = item.summary,
                            source = item.source
                        )
                    )
                },
                shape = MaterialTheme.shapes.small,
                color = Color.Transparent
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = DailyMindSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        listOfNotNull(item.source.application, item.timeLabel).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (index < visible.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun IntegrationsSection(
    integrations: List<IntegrationItem>,
    onOpenProfileClick: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val visible = if (expanded) integrations else integrations.take(3)
    DailyMindCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Connected applications", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Only approved connections appear here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onOpenProfileClick) { Text("Manage") }
        }
        Spacer(Modifier.height(DailyMindSpacing.xs))
        visible.forEach { integration ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = DailyMindSpacing.xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(integration.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        integration.detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(DailyMindSpacing.xs))
                DailyMindStatusChip(
                    label = integration.state.label,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (integrations.size > 3) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Show less" else "Show all applications")
            }
        }
    }
}

@Composable
private fun MetadataRow(icon: ImageVector, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp)
        )
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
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
            horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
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
