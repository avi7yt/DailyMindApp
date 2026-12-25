package com.dailymind.app.feature.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Lucide
import com.dailymind.app.designsystem.component.DailyMindCard
import com.dailymind.app.designsystem.component.DailyMindFilterChip
import com.dailymind.app.designsystem.component.SettingsSectionTitle
import com.dailymind.app.designsystem.component.StatusColors
import com.dailymind.app.designsystem.component.statusColors
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.DailyMindTheme
import com.dailymind.app.feature.calendar.DayStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * "Months" on Profile: one bar per month (done, active, to do, cancelled), newest first, so
 * months can be compared at a glance. Tapping a month opens it in place: its counts, its days in
 * the calendar's colours, the best week and the categories with most done. A tap on a day opens
 * the Calendar there.
 */
@Composable
fun MonthsCard(
    stats: MonthStats,
    today: LocalDate,
    onFilterChange: (MonthFilter) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    var openMonth by rememberSaveable { mutableStateOf<String?>(null) }
    Column(modifier) {
        Row(
            modifier = Modifier.padding(bottom = DailyMindSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingsSectionTitle("Months", Modifier.weight(1f))
            Text(
                "Last ${stats.months.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DailyMindCard {
            Row(horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
                MonthFilter.entries.forEach { filter ->
                    DailyMindFilterChip(
                        selected = stats.filter == filter,
                        onClick = { onFilterChange(filter) },
                        label = { Text(filter.label) }
                    )
                }
            }
            stats.comparison?.let { line ->
                Spacer(Modifier.height(DailyMindSpacing.xs))
                Text(
                    line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (line.startsWith("You're up")) DailyMindTheme.colors.success
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(DailyMindSpacing.sm))
            Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)) {
                stats.months.forEachIndexed { index, summary ->
                    val key = summary.month.toString()
                    MonthRow(
                        summary = summary,
                        isCurrent = index == 0,
                        isOpen = openMonth == key,
                        today = today,
                        onToggle = { openMonth = if (openMonth == key) null else key },
                        onOpenDay = onOpenDay
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthRow(
    summary: MonthSummary,
    isCurrent: Boolean,
    isOpen: Boolean,
    today: LocalDate,
    onToggle: () -> Unit,
    onOpenDay: (LocalDate) -> Unit
) {
    val name = summary.month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    val hasItems = summary.mix.total > 0
    val figures = when {
        !hasItems -> "Nothing due"
        summary.donePercent == null -> "All cancelled"
        else -> "${summary.mix.done} / ${summary.counted} · ${summary.donePercent}%"
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(
                if (isOpen) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) else Color.Transparent
            )
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = hasItems, role = Role.Button, onClickLabel = if (isOpen) "Close" else "Open", onClick = onToggle)
                .semantics(mergeDescendants = true) {
                    contentDescription = "$name: " + if (hasItems) "${summary.mix.describe()}. $figures" else figures
                    if (hasItems) stateDescription = if (isOpen) "Open" else "Closed"
                }
                .padding(horizontal = DailyMindSpacing.sm, vertical = DailyMindSpacing.sm)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (isCurrent) {
                    Text(
                        " · so far",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    figures,
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (hasItems) {
                    Icon(
                        Lucide.ChevronDown,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(start = DailyMindSpacing.xxs)
                            .size(16.dp)
                            .rotate(if (isOpen) 180f else 0f),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(DailyMindSpacing.xs))
            MixBar(summary.mix)
        }
        AnimatedVisibility(
            visible = isOpen,
            enter = expandVertically(tween(200)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
        ) {
            OpenMonth(summary, today, onOpenDay)
        }
    }
}

/** One bar split by ratio; an empty month shows only the track. */
@Composable
private fun MixBar(mix: DayStatus) {
    val colors = statusColors()
    val parts = listOf(mix.done to colors.done, mix.inProgress to colors.inProgress, mix.toDo to colors.toDo, mix.cancelled to colors.cancelled)
        .filter { it.first > 0 }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (parts.isEmpty()) MaterialTheme.colorScheme.outlineVariant else Color.Transparent),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        parts.forEach { (count, color) -> Box(Modifier.weight(count.toFloat()).fillMaxHeight().background(color)) }
    }
}

@Composable
private fun OpenMonth(summary: MonthSummary, today: LocalDate, onOpenDay: (LocalDate) -> Unit) {
    val colors = statusColors()
    Column(Modifier.padding(start = DailyMindSpacing.sm, end = DailyMindSpacing.sm, bottom = DailyMindSpacing.sm)) {
        Row(Modifier.fillMaxWidth()) {
            listOf(
                Triple("done", summary.mix.done, colors.done),
                Triple("active", summary.mix.inProgress, colors.inProgress),
                Triple("to do", summary.mix.toDo, colors.toDo),
                Triple("cancelled", summary.mix.cancelled, colors.cancelled)
            ).forEach { (label, count, color) ->
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(width = 10.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(color))
                        Text(count.toString(), style = MaterialTheme.typography.titleMedium.tabular(), color = MaterialTheme.colorScheme.onSurface)
                    }
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(DailyMindSpacing.md))
        DayGrid(summary.month, summary.days, today, colors, onOpenDay)
        val details = listOfNotNull(
            summary.bestWeek?.let { week ->
                val range = if (week.start == week.end) week.start.format(DAY_MONTH)
                else "${week.start.dayOfMonth}–${week.end.format(DAY_MONTH)}"
                "Best week" to "$range · ${week.done} done"
            },
            summary.topCategories.takeIf { it.isNotEmpty() }?.let { list ->
                "Most done" to list.joinToString(" · ") { "${it.name} ${it.done}" }
            }
        )
        if (details.isNotEmpty()) {
            Spacer(Modifier.height(DailyMindSpacing.md))
            Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)) {
                details.forEach { (label, value) ->
                    Row {
                        Text(
                            label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(0.32f)
                        )
                        Text(
                            value,
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(0.68f)
                        )
                    }
                }
            }
        }
    }
}

/** Monday-first month grid; each day takes the colour of what most of its items are. */
@Composable
private fun DayGrid(
    month: YearMonth,
    days: Map<LocalDate, DayStatus>,
    today: LocalDate,
    colors: StatusColors,
    onOpenDay: (LocalDate) -> Unit
) {
    Row(Modifier.fillMaxWidth()) {
        DayOfWeek.entries.forEach { dow ->
            Text(
                dow.getDisplayName(TextStyle.NARROW, Locale.ENGLISH),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
    Spacer(Modifier.height(DailyMindSpacing.xxs))
    val lead = month.atDay(1).dayOfWeek.value - 1
    val cells: List<LocalDate?> = List(lead) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        cells.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (0 until 7).forEach { i ->
                    val date = week.getOrNull(i)
                    Box(Modifier.weight(1f).height(40.dp)) {
                        if (date != null) DayCell(date, days[date], date == today, date.isAfter(today), colors) { onOpenDay(date) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    status: DayStatus?,
    isToday: Boolean,
    isFuture: Boolean,
    colors: StatusColors,
    onClick: () -> Unit
) {
    val total = status?.total ?: 0
    // The state most of the day's items are in; ties go to the more finished state.
    val lead = status?.let {
        listOf(it.done to colors.done, it.inProgress to colors.inProgress, it.toDo to colors.toDo, it.cancelled to colors.cancelled)
            .maxByOrNull { (count, _) -> count }
    }
    val share = if (total == 0 || lead == null) 0f else lead.first.toFloat() / total
    val solid = lead != null && lead.second == colors.done && share >= 0.75f && total > 0
    val fill = when {
        total == 0 || lead == null -> Color.Transparent
        solid -> colors.done
        else -> lead.second.copy(alpha = 0.18f + 0.3f * share)
    }
    val border = when {
        isToday -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        total == 0 -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isFuture) 0.6f else 1f))
        else -> null
    }
    val spoken = date.format(DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)) +
        (if (total == 0) ": nothing due" else ": ${status!!.describe()}")
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .background(fill)
            .then(if (border != null) Modifier.border(border, RoundedCornerShape(8.dp)) else Modifier)
            .clickable(role = Role.Button, onClickLabel = "Open in Calendar", onClick = onClick)
            .semantics { contentDescription = spoken },
        contentAlignment = Alignment.Center
    ) {
        Text(
            date.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelMedium.tabular(),
            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
            color = when {
                solid -> DailyMindTheme.colors.cardSurface
                total == 0 && isFuture -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
