package com.dailymind.app.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.dailymind.app.designsystem.theme.DailyMindTheme

@Immutable
data class StatusColors(val container: Color, val content: Color)

/**
 * One color per status, from the theme's semantic pairs, so they read in light and dark:
 * ink Upcoming, amber Active, red Overdue, blue In progress, green Done, grey for the rest.
 */
@Composable
fun statusColors(status: TaskDisplayStatus): StatusColors {
    val extra = DailyMindTheme.colors
    val scheme = MaterialTheme.colorScheme
    return when (status) {
        TaskDisplayStatus.ACTIVE -> StatusColors(extra.warningContainer, extra.warning)
        TaskDisplayStatus.OVERDUE -> StatusColors(scheme.tertiaryContainer, scheme.onTertiaryContainer)
        TaskDisplayStatus.IN_PROGRESS -> StatusColors(extra.infoContainer, extra.info)
        TaskDisplayStatus.DONE -> StatusColors(extra.successContainer, extra.success)
        TaskDisplayStatus.UPCOMING -> StatusColors(scheme.primaryContainer, scheme.onPrimaryContainer)
        TaskDisplayStatus.TODO, TaskDisplayStatus.CANCELLED ->
            StatusColors(scheme.surfaceContainerHighest, scheme.onSurfaceVariant)
    }
}

/** Small tinted pill with a dot: the task's status at a glance. */
@Composable
fun TaskStatusBadge(status: TaskDisplayStatus, modifier: Modifier = Modifier) {
    val colors = statusColors(status)
    Surface(modifier = modifier, shape = RoundedCornerShape(6.dp), color = colors.container) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            StatusDot(colors.content)
            Text(status.label, style = MaterialTheme.typography.labelMedium, color = colors.content)
        }
    }
}

@Composable
fun StatusDot(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(6.dp).background(color, CircleShape))
}
