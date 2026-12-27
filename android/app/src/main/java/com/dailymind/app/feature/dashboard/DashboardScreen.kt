package com.dailymind.app.feature.dashboard

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.text.font.FontWeight
import com.dailymind.app.designsystem.component.ColourCard
import com.dailymind.app.designsystem.theme.PillShape
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedContent
import com.composables.icons.lucide.Check
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import com.dailymind.app.designsystem.component.CategoryTile
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.dailymind.app.designsystem.component.DailyMindCard
import com.dailymind.app.feature.profile.tabular
import com.dailymind.app.core.profile.TodayProgress
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import com.dailymind.app.designsystem.component.BadgeTone
import com.dailymind.app.designsystem.component.DailyMindBadge
import com.dailymind.app.designsystem.component.LocalBottomBarInset
import androidx.compose.ui.semantics.contentDescription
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
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import com.composables.icons.lucide.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.FlaskConical
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lucide
import com.dailymind.app.core.notion.NotionTasks
import com.dailymind.app.core.model.SourceReference
import com.composables.icons.lucide.NotebookText
import com.composables.icons.lucide.Mail
import com.composables.icons.lucide.Sun
import com.dailymind.app.core.model.CalendarScheduleItem
import com.dailymind.app.core.model.CapturedInboxItem
import com.dailymind.app.core.model.WorkItem
import com.dailymind.app.core.model.WorkUrgency
import com.dailymind.app.core.profile.DashboardSection
import com.dailymind.app.designsystem.component.DailyMindIconTile
import com.dailymind.app.designsystem.component.DailyMindListCard
import com.dailymind.app.designsystem.component.DailyMindSkeletonCard
import com.dailymind.app.designsystem.component.Postmark
import com.dailymind.app.designsystem.component.ProfileAvatar
import com.dailymind.app.designsystem.component.SelectedSourcePayload
import com.dailymind.app.designsystem.component.SourceDetailDialog
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.DailyMindTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onRefresh: () -> Unit,
    onToggleDemoMode: () -> Unit,
    /** Sends the briefing to the Assistant with a request to plan the day. */
    onPlanDayClick: (briefingSummary: String) -> Unit,
    onOpenWorkClick: () -> Unit,
    onOpenInboxClick: () -> Unit,
    onOpenProfileClick: () -> Unit,
    onSelectDay: (LocalDate) -> Unit,
    onShowToday: () -> Unit,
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
                // A greeting, the day in one line, and this week.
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
                    if (uiState.week.isNotEmpty()) {
                        WeekStrip(
                            days = uiState.week,
                            onDayClick = { day -> if (day.isToday) onShowToday() else onSelectDay(day.date) }
                        )
                    }
                    if (!uiState.isLoading && uiState.selectedDay == null && uiState.todayProgress.visible) {
                        TodayProgressCard(uiState.todayProgress, onClick = onOpenProfileClick)
                    }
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
                    val picked = uiState.selectedDay
                    if (uiState.isLoading) {
                        DashboardSkeletonLayout(isWideScreen = isWideScreen)
                    } else if (picked != null) {
                        PickedDayContent(picked, onShowToday = onShowToday, onItemClick = { selectedSourceItem = it })
                    } else {
                        DashboardContent(
                            uiState = uiState,
                            isWideScreen = isWideScreen,
                            onItemClick = { selectedSourceItem = it },
                            onOpenWorkClick = onOpenWorkClick,
                            onOpenInboxClick = onOpenInboxClick,
                            onPlanDayClick = onPlanDayClick,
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
        Column(modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(
                text = "${uiState.greeting}, ${uiState.userName}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(DailyMindSpacing.xxs))
            Text(
                text = if (uiState.isLoading) uiState.formattedDate else uiState.heading.ifBlank { uiState.daySummary },
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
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

/**
 * This week, Monday first. Today is outlined, the picked day is filled with the ink, and a day
 * with items carries up to three dots.
 */
@Composable
private fun WeekStrip(days: List<WeekStripDay>, onDayClick: (WeekStripDay) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        days.forEach { day ->
            val selected = day.isSelected
            val container = when {
                selected -> MaterialTheme.colorScheme.primary
                else -> DailyMindTheme.colors.cardSurface
            }
            val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            val spoken = buildString {
                append(day.date.format(SpokenDay))
                if (day.isToday) append(", today")
                append(", ")
                append(if (day.itemCount == 1) "1 item" else "${day.itemCount} items")
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 72.dp)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onDayClick(day) })
                    .semantics { contentDescription = spoken },
                shape = PillShape,
                color = container,
                border = when {
                    selected -> null
                    day.isToday -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    else -> DailyMindTheme.cardBorder
                }
            ) {
                Column(
                    modifier = Modifier.padding(vertical = DailyMindSpacing.xs),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        day.date.format(ShortWeekday),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) content else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        day.date.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = content,
                        maxLines = 1
                    )
                    Row(Modifier.height(6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(day.itemCount.coerceAtMost(3)) {
                            Box(
                                Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) content else MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }
    }
}

private val ShortWeekday = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
private val SpokenDay = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)

/** Another day's tasks and events, picked on the week strip, with a way back to today. */
@Composable
private fun PickedDayContent(
    day: SelectedDayItems,
    onShowToday: () -> Unit,
    onItemClick: (SelectedSourcePayload) -> Unit
) {
    SlipSection(
        title = day.title,
        trailing = { TextButton(onClick = onShowToday) { Text("Back to today") } }
    ) {
        if (day.tasks.isEmpty() && day.events.isEmpty()) {
            Text(
                "Nothing on this day",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = DailyMindSpacing.md)
            )
        }
        day.events.forEach { event -> EventCard(event, onItemClick) }
        day.tasks.forEach { task -> TaskSlip(task, onItemClick) }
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

/** How today is going: a ring of tasks done out of today's, and the day streak. Opens Profile. */
@Composable
private fun TodayProgressCard(progress: TodayProgress, onClick: () -> Unit) {
    DailyMindCard(onClick = onClick) {
        Row(
            Modifier.semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
        ) {
            progress.ringLabel?.let { label -> ProgressRing(progress, label) }
            Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)) {
                progress.headline?.let { headline ->
                    Text(
                        headline,
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    progress.streakLine,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = if (progress.streak > 0) DailyMindTheme.colors.success
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** 56dp ring that fills as today's tasks get done; a check in the done colour once all are. */
@Composable
private fun ProgressRing(progress: TodayProgress, label: String) {
    // The ring fills to its new value; the last task of the day turns it green and pops the check in.
    val fraction by animateFloatAsState(
        progress.fraction.coerceIn(0f, 1f),
        tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "ringFill"
    )
    val fill by animateColorAsState(
        if (progress.allDone) DailyMindTheme.colors.success else MaterialTheme.colorScheme.primary,
        tween(durationMillis = 300, delayMillis = if (progress.allDone) 450 else 0),
        label = "ringColour"
    )
    val track = MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier = Modifier
            .size(56.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(progress.doneToday.toFloat(), 0f..progress.total.toFloat())
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 6.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, 0f, 360f, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
            val sweep = 360f * fraction
            if (sweep > 0f) {
                drawArc(fill, -90f, sweep, useCenter = false, topLeft = Offset(inset, inset), size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        AnimatedContent(
            targetState = progress.allDone,
            transitionSpec = {
                (scaleIn(tween(250, delayMillis = 450), initialScale = 0.6f) + fadeIn(tween(250, delayMillis = 450)))
                    .togetherWith(fadeOut(tween(150)))
            },
            label = "ringCentre"
        ) { done ->
            if (done) {
                Icon(Lucide.Check, contentDescription = null, tint = fill, modifier = Modifier.size(22.dp))
            } else {
                Text(label, style = MaterialTheme.typography.labelLarge.tabular(), color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun DashboardContent(
    uiState: DashboardUiState,
    isWideScreen: Boolean,
    onItemClick: (SelectedSourcePayload) -> Unit,
    onOpenWorkClick: () -> Unit,
    onOpenInboxClick: () -> Unit,
    onPlanDayClick: (String) -> Unit,
    onOpenProfileClick: () -> Unit
) {
    // Week stats live on Profile and connected apps in Settings. What needs attention now leads.
    ImportantSection(
        items = uiState.important,
        onEmailClick = onOpenInboxClick,
        onNotionClick = { item ->
            onItemClick(
                SelectedSourcePayload(
                    title = item.title,
                    detail = item.meta,
                    source = SourceReference(application = NotionTasks.SOURCE_NAME, originalUrl = item.url)
                )
            )
        }
    )
    if (!uiState.hasWorkContent) {
        TodayEmptyState()
        return
    }

    val renderSection: @Composable (DashboardSection) -> Unit = { section ->
        when (section) {
            DashboardSection.BRIEFING -> uiState.briefing?.let { BriefingCard(it) { onPlanDayClick(it.summary) } }
            DashboardSection.PRIORITIES -> {
                PrioritiesSection(
                    priorities = uiState.ownPriorities,
                    onItemClick = onItemClick,
                    onOpenWorkClick = onOpenWorkClick
                )
            }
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
                .heightIn(min = 40.dp),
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
    leading: @Composable (() -> Unit)? = null,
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
            leading?.invoke()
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
            "Send the Assistant a message or a photo, or add a task, and it shows up here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun BriefingCard(
    briefing: DashboardBriefing,
    onPlanDayClick: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val hasExplanation = !briefing.explanation.isNullOrBlank()
    SlipSection(
        title = "Daily briefing",
        trailing = {
            if (briefing.isAiGenerated) DailyMindBadge(label = "AI suggestion", tone = BadgeTone.Accent)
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
                        .clickable(role = Role.Button, onClick = onPlanDayClick)
                        .heightIn(min = 56.dp)
                        .padding(horizontal = DailyMindSpacing.md, vertical = DailyMindSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Plan my day",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Assistant suggests what to do first and reminders to add",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
        priorities.take(3).forEach { task -> TaskSlip(task, onItemClick) }
    }
}

/**
 * "Important": at most five things that need the user now (email deadlines, urgent Notion tasks,
 * fresh important email). Everything else from email and Notion lives in Inbox.
 */
@Composable
private fun ImportantSection(
    items: List<ImportantItem>,
    onEmailClick: () -> Unit,
    onNotionClick: (ImportantItem) -> Unit
) {
    if (items.isEmpty()) return
    SlipSection(
        title = "Important",
        trailing = { TextButton(onClick = onEmailClick) { Text("Open Inbox") } }
    ) {
        DailyMindListCard(items) { item ->
            Surface(
                onClick = { if (item.source == ImportantSource.EMAIL) onEmailClick() else onNotionClick(item) },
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
                    Icon(
                        if (item.source == ImportantSource.EMAIL) Lucide.Mail else Lucide.NotebookText,
                        contentDescription = if (item.source == ImportantSource.EMAIL) "Email" else "Notion",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            item.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            item.meta,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (item.urgent) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    item.dueAtEpochMs?.let { due -> Postmark(epochMs = due, urgent = item.urgent) }
                }
            }
        }
    }
}

/** A task as a colour card: the postmark carries the due date, the meta line adds priority and status. */
@Composable
private fun TaskSlip(task: WorkItem, onItemClick: (SelectedSourcePayload) -> Unit) {
    val urgent = task.urgency == WorkUrgency.OVERDUE || task.priorityLabel == "Urgent"
    val done = task.statusLabel == "Completed"
    val meta = listOfNotNull(
        if (task.urgency == WorkUrgency.OVERDUE && !done) "Overdue" else null,
        when (task.priorityLabel) {
            "Urgent" -> "Urgent"
            "High" -> "High priority"
            "Low" -> "Low priority"
            else -> null
        },
        task.statusLabel.takeIf { it == "In progress" || it == "Completed" },
        task.dueLabel.takeIf { task.dueAtEpochMs == null }
    ).joinToString(" · ")
    ColourCard(
        title = task.title,
        category = task.category.takeUnless { task.categoryIsPlaceholder },
        meta = meta,
        metaIsAlert = task.urgency == WorkUrgency.OVERDUE && !done,
        faded = done,
        struck = done,
        onClick = {
            onItemClick(
                SelectedSourcePayload(
                    title = task.title,
                    detail = "${task.dueLabel} · ${task.priorityLabel} · ${task.statusLabel}",
                    source = task.source
                )
            )
        },
        trailing = task.dueAtEpochMs?.let { due ->
            { colors -> Postmark(epochMs = due, urgent = urgent && !done, color = colors.content) }
        }
    )
}

/** An event as a colour card; the postmark carries its start time. */
@Composable
private fun EventCard(event: CalendarScheduleItem, onItemClick: (SelectedSourcePayload) -> Unit) {
    ColourCard(
        title = event.title,
        category = event.category.takeUnless { event.categoryIsPlaceholder },
        meta = listOfNotNull(
            event.timeLabel.takeIf { event.startsAtEpochMs == null || event.isAllDay || it.startsWith("Done") },
            event.location?.takeIf(String::isNotBlank),
            event.category.takeIf { !event.categoryIsPlaceholder }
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
            { colors -> Postmark(epochMs = start, dateOnly = false, color = colors.content) }
        }
    )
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
        events.forEach { event -> EventCard(event, onItemClick) }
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
