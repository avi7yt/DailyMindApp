package com.dailymind.app.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dailymind.app.core.profile.ActivityDay
import com.dailymind.app.core.profile.ActivityHistory
import com.dailymind.app.designsystem.component.DailyMindCard
import com.dailymind.app.designsystem.component.SettingsSectionTitle
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.DailyMindTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CellGap = 3.dp
private val DayLabelWidth = 28.dp

/**
 * "Activity" on Profile: the last 16 weeks, one square per day, shaded in the theme's done colour
 * by how much was finished. Tap a day to see its count; tap it again to open it in Calendar.
 */
@Composable
fun ActivityCard(history: ActivityHistory, onOpenDay: (LocalDate) -> Unit) {
    var selected by remember { mutableStateOf<ActivityDay?>(null) }
    Column {
        Row(
            modifier = Modifier.padding(bottom = DailyMindSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingsSectionTitle("Activity", Modifier.weight(1f))
            Text(
                "Last ${ActivityHistory.WEEKS} weeks",
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DailyMindCard {
            ActivityGrid(history, selected?.date) { day ->
                if (selected?.date == day.date) onOpenDay(day.date) else selected = day
            }
            Spacer(Modifier.height(DailyMindSpacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val pick = selected
                Text(
                    text = if (pick == null) "${history.totalDone} done in ${ActivityHistory.WEEKS} weeks"
                    else "${pick.date.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH))} · ${doneText(pick.done)}",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (pick != null) {
                    TextButton(onClick = { onOpenDay(pick.date) }) { Text("Open day") }
                } else {
                    Legend()
                }
            }
        }
    }
}

private fun doneText(done: Int) = when (done) {
    0 -> "nothing done"
    1 -> "1 done"
    else -> "$done done"
}

@Composable
private fun levelColor(level: Int): Color {
    val done = DailyMindTheme.colors.success
    return when (level) {
        0 -> MaterialTheme.colorScheme.surfaceContainer
        1 -> done.copy(alpha = 0.3f)
        2 -> done.copy(alpha = 0.6f)
        else -> done
    }
}

@Composable
private fun ActivityGrid(history: ActivityHistory, selectedDate: LocalDate?, onTap: (ActivityDay) -> Unit) {
    BoxWithConstraints {
        val columns = history.weeks.size
        val cell = (maxWidth - DayLabelWidth - CellGap * (columns - 1)) / columns
        Row {
            // Mon, Wed and Fri are enough to read the rows.
            Column(Modifier.width(DayLabelWidth), verticalArrangement = Arrangement.spacedBy(CellGap)) {
                listOf("Mon", "", "Wed", "", "Fri", "", "").forEach { label ->
                    Box(Modifier.height(cell), contentAlignment = Alignment.CenterStart) {
                        if (label.isNotEmpty()) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(CellGap)) {
                history.weeks.forEach { week ->
                    Column(verticalArrangement = Arrangement.spacedBy(CellGap)) {
                        week.forEach { day ->
                            if (day.isFuture) {
                                Spacer(Modifier.size(cell))
                            } else {
                                val ring = when {
                                    day.date == selectedDate -> MaterialTheme.colorScheme.onSurface
                                    day.isToday -> MaterialTheme.colorScheme.outline
                                    else -> Color.Transparent
                                }
                                Box(
                                    Modifier
                                        .size(cell)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(levelColor(day.level))
                                        .border(1.5.dp, ring, RoundedCornerShape(3.dp))
                                        .clickable(role = Role.Button) { onTap(day) }
                                        .semantics {
                                            contentDescription =
                                                "${day.date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH))}, ${doneText(day.done)}"
                                        }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Legend() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        (0..3).forEach { level ->
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(levelColor(level)))
        }
        Text("More", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
