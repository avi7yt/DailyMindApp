package com.dailymind.app.feature.profile

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Minus
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Trophy
import com.dailymind.app.core.profile.WeeklyGoalProgress
import com.dailymind.app.designsystem.component.DailyMindCard
import com.dailymind.app.designsystem.component.DailyMindPrimaryButton
import com.dailymind.app.designsystem.component.SettingsSectionTitle
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.DailyMindTheme

/**
 * "Weekly goal" on Profile: a target the user sets for tasks done this week, their progress, last
 * week's result, and up to two records set this week. Never red: being behind is not a failure.
 */
@Composable
fun WeeklyGoalCard(
    progress: WeeklyGoalProgress,
    onSetGoal: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val target = progress.target
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingsSectionTitle("Weekly goal", Modifier.weight(1f))
            if (target != null) TextButton(onClick = { editing = true }) { Text("Edit") }
        }
        DailyMindCard {
            if (target == null) {
                Text(
                    "Set a weekly goal for tasks done. Based on your last 4 weeks, try ${progress.suggestedTarget}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(DailyMindSpacing.md))
                DailyMindPrimaryButton(
                    text = "Set goal of ${progress.suggestedTarget}",
                    onClick = { onSetGoal(progress.suggestedTarget) },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { editing = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Choose another number")
                }
            } else {
                GoalProgress(progress.doneThisWeek, target, progress.reached, progress.remaining)
                progress.lastWeekDone?.let { last ->
                    Spacer(Modifier.height(DailyMindSpacing.xs))
                    Text(
                        "Last week: $last of $target",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (progress.newBests.isNotEmpty()) {
                Spacer(Modifier.height(DailyMindSpacing.md))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(DailyMindSpacing.sm))
                Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
                    progress.newBests.forEach { line ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Lucide.Trophy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(DailyMindSpacing.xs))
                            Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
    if (editing) {
        GoalDialog(
            initial = target ?: progress.suggestedTarget,
            canRemove = target != null,
            onSave = { onSetGoal(it); editing = false },
            onRemove = { onSetGoal(null); editing = false },
            onDismiss = { editing = false }
        )
    }
}

@Composable
private fun GoalProgress(done: Int, target: Int, reached: Boolean, remaining: Int) {
    val accent = if (reached) DailyMindTheme.colors.success else MaterialTheme.colorScheme.primary
    // The texts speak for themselves ("Goal reached", "4 to go"); the bar adds its range.
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                if (reached) "Goal reached · $done of $target" else "$done of $target tasks done",
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = if (reached) accent else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (!reached) {
                Text(
                    "$remaining to go",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(DailyMindSpacing.xs))
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.outlineVariant)
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(done.coerceAtMost(target).toFloat(), 0f..target.toFloat())
                }
        ) {
            Box(
                Modifier
                    .fillMaxWidth((done.toFloat() / target).coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(accent)
            )
        }
    }
}

@Composable
private fun GoalDialog(
    initial: Int,
    canRemove: Boolean,
    onSave: (Int) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    var value by rememberSaveable { mutableIntStateOf(initial.coerceIn(1, 100)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Weekly goal") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Tasks to finish each week",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(DailyMindSpacing.sm))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { value-- }, enabled = value > 1) { Icon(Lucide.Minus, "Fewer") }
                    Text(
                        value.toString(),
                        style = MaterialTheme.typography.headlineMedium.tabular(),
                        modifier = Modifier.padding(horizontal = DailyMindSpacing.lg)
                    )
                    IconButton(onClick = { value++ }, enabled = value < 100) { Icon(Lucide.Plus, "More") }
                }
                if (canRemove) {
                    Spacer(Modifier.height(DailyMindSpacing.xs))
                    TextButton(onClick = onRemove) { Text("Remove goal", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(value) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
