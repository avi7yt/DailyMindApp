package com.dailymind.app.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dailymind.app.core.profile.CategoryCount
import com.dailymind.app.core.profile.StatsPeriod
import com.dailymind.app.core.profile.StatusMix
import com.dailymind.app.core.profile.WeekStats
import com.dailymind.app.designsystem.component.DailyMindCard
import com.dailymind.app.designsystem.component.DailyMindFilterChip
import com.dailymind.app.designsystem.component.SettingsSectionTitle
import com.dailymind.app.designsystem.component.statusColors
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * "Your stats" on Profile, over 7 or 30 days: tasks done with a daily chart, then on time,
 * streak and overdue, what happened to the tasks that were due, and the busiest categories.
 */
@Composable
fun WeekStatsCard(
    stats: WeekStats,
    today: LocalDate,
    onPeriodChange: (StatsPeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        Row(
            modifier = Modifier.padding(bottom = DailyMindSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingsSectionTitle("Your stats", Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
                StatsPeriod.entries.forEach { period ->
                    DailyMindFilterChip(
                        selected = stats.period == period,
                        onClick = { onPeriodChange(period) },
                        label = { Text(period.label) }
                    )
                }
            }
        }
        DailyMindCard {
            DoneHeadline(stats)
            Spacer(Modifier.height(DailyMindSpacing.md))
            DoneByDayChart(stats.doneByDay, today)

            SectionDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                StatCell(
                    value = stats.onTimePercent?.let { "$it%" } ?: "–",
                    label = "On time",
                    caption = if (stats.dueTotal == 0) "Nothing due" else "${stats.onTime} of ${stats.dueTotal}",
                    modifier = Modifier.weight(1f)
                )
                StatDivider()
                StatCell(
                    value = stats.dayStreak.toString(),
                    label = "Day streak",
                    caption = "Best ${stats.bestStreak}",
                    modifier = Modifier.weight(1f)
                )
                StatDivider()
                StatCell(
                    value = stats.overdue.toString(),
                    label = "Overdue",
                    caption = if (stats.overdue == 0) "All caught up" else "Still open",
                    modifier = Modifier.weight(1f),
                    valueColor = if (stats.overdue > 0) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurface
                )
            }

            if (stats.statusMix.total > 0) {
                SectionDivider()
                StatusMixBlock(stats.statusMix)
            }

            if (stats.topCategories.isNotEmpty()) {
                SectionDivider()
                TopCategories(stats.topCategories)
            }
        }
    }
}

@Composable
private fun SectionDivider() {
    Spacer(Modifier.height(DailyMindSpacing.md))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(Modifier.height(DailyMindSpacing.md))
}

/** The one big figure: tasks done in the period, with how it compares to the period before. */
@Composable
private fun DoneHeadline(stats: WeekStats) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            stats.tasksDone.toString(),
            style = MaterialTheme.typography.displaySmall.tabular(),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.width(DailyMindSpacing.xs))
        Text(
            if (stats.tasksDone == 1) "task done" else "tasks done",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = DailyMindSpacing.xs)
        )
    }
    Text(
        periodComparison(stats.tasksDone, stats.previousWeekDone, stats.period),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun StatCell(
    value: String,
    label: String,
    caption: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(
        modifier = modifier.padding(horizontal = DailyMindSpacing.xxs),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.headlineSmall.tabular(), color = valueColor, maxLines = 1)
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Text(
            caption,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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

/**
 * One column per day, oldest first; today's bar is ink, the rest are muted. Seven days get
 * counts and weekday letters; thirty days are too narrow for that, so only the ends are dated.
 */
@Composable
private fun DoneByDayChart(doneByDay: List<Int>, today: LocalDate) {
    val max = (doneByDay.maxOrNull() ?: 0).coerceAtLeast(1)
    val days = (doneByDay.lastIndex downTo 0).map { today.minusDays(it.toLong()) }
    val compact = doneByDay.size <= 7
    val best = doneByDay.maxOrNull() ?: 0
    val spoken = if (compact) {
        days.zip(doneByDay).joinToString(", ") { (day, count) ->
            "${day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} $count"
        }
    } else {
        "${doneByDay.count { it > 0 }} of ${doneByDay.size} days with tasks done, best day $best"
    }
    Column(Modifier.semantics(mergeDescendants = true) { contentDescription = "Tasks done per day: $spoken" }) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (compact) DailyMindSpacing.xs else 2.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            days.zip(doneByDay).forEachIndexed { index, (day, count) ->
                val isToday = index == days.lastIndex
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (compact) {
                        Text(
                            if (count > 0) count.toString() else "",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(2.dp))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (count == 0) 2.dp else 48.dp * count / max)
                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                            .background(
                                when {
                                    count == 0 -> MaterialTheme.colorScheme.outlineVariant
                                    isToday -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                }
                            )
                    )
                    if (compact) {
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
        if (!compact) {
            Spacer(Modifier.height(DailyMindSpacing.xxs))
            Row(Modifier.fillMaxWidth()) {
                Text(
                    days.first().format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "Today",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/** Tasks due in the period, split by where they stand now; same colours as the calendar. */
@Composable
private fun StatusMixBlock(mix: StatusMix) {
    val colors = statusColors()
    val parts = listOf(
        Triple("Done", mix.done, colors.done),
        Triple("In progress", mix.inProgress, colors.inProgress),
        Triple("To do", mix.toDo, colors.toDo),
        Triple("Cancelled", mix.cancelled, colors.cancelled)
    )
    val spoken = parts.filter { it.second > 0 }.joinToString(", ") { "${it.second} ${it.first.lowercase()}" }
    Column(Modifier.semantics(mergeDescendants = true) { contentDescription = "${mix.total} tasks due: $spoken" }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Tasks due",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                mix.total.toString(),
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(DailyMindSpacing.xs))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            parts.filter { it.second > 0 }.forEach { (_, count, color) ->
                Box(Modifier.weight(count.toFloat()).fillMaxHeight().background(color))
            }
        }
        Spacer(Modifier.height(DailyMindSpacing.sm))
        Row(Modifier.fillMaxWidth()) {
            parts.forEach { (label, count, color) ->
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(width = 10.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(color))
                        Text(
                            count.toString(),
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Categories with the most tasks finished, as a short ranked list with thin bars. */
@Composable
private fun TopCategories(categories: List<CategoryCount>) {
    val max = categories.maxOf { it.done }.coerceAtLeast(1)
    Text(
        "Most done",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface
    )
    Spacer(Modifier.height(DailyMindSpacing.xs))
    Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)) {
        categories.forEachIndexed { index, category ->
            Column(Modifier.semantics(mergeDescendants = true) {
                contentDescription = "${category.name}: ${category.done} done"
            }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        category.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        category.done.toString(),
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(category.done.toFloat() / max)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                if (index == 0) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            )
                    )
                }
            }
        }
    }
}

private fun periodComparison(done: Int, previous: Int, period: StatsPeriod): String {
    val span = "the ${period.days} days before"
    return when {
        done == 0 && previous == 0 -> "Nothing finished yet in this period or $span"
        done > previous -> "${done - previous} more than $span"
        done < previous -> "${previous - done} fewer than $span"
        else -> "Same as $span"
    }
}

/** Digits of equal width, so figures don't shift sideways when they change. */
internal fun ComposeTextStyle.tabular() = copy(fontFeatureSettings = "tnum")
