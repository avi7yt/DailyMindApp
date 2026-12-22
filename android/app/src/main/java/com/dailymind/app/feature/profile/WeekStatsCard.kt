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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dailymind.app.core.profile.WeekStats
import com.dailymind.app.designsystem.component.DailyMindCard
import com.dailymind.app.designsystem.component.SettingsSectionTitle
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * "This week" on Profile: four figures in one card (done, on time, streak, overdue), then how many
 * tasks were finished on each of the last 7 days. Overdue is the only figure that can turn red.
 */
@Composable
fun WeekStatsCard(
    stats: WeekStats,
    today: LocalDate,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingsSectionTitle("This week", Modifier.weight(1f))
            Text(
                "Last 7 days",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = DailyMindSpacing.xs)
            )
        }
        DailyMindCard {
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
                    stats.overdue.toString(),
                    "Overdue",
                    Modifier.weight(1f),
                    valueColor = if (stats.overdue > 0) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurface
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
