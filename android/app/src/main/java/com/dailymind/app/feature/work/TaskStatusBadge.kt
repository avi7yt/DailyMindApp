package com.dailymind.app.feature.work

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.dailymind.app.designsystem.component.BadgeTone
import com.dailymind.app.designsystem.component.DailyMindBadge

/**
 * Ink Upcoming, amber Active, red Overdue, blue In progress, green Done, grey To do and Cancelled.
 */
val TaskDisplayStatus.tone: BadgeTone
    get() = when (this) {
        TaskDisplayStatus.ACTIVE -> BadgeTone.Warning
        TaskDisplayStatus.OVERDUE -> BadgeTone.Danger
        TaskDisplayStatus.IN_PROGRESS -> BadgeTone.Info
        TaskDisplayStatus.DONE -> BadgeTone.Success
        TaskDisplayStatus.UPCOMING -> BadgeTone.Accent
        TaskDisplayStatus.TODO, TaskDisplayStatus.CANCELLED -> BadgeTone.Neutral
    }

@Composable
fun TaskStatusBadge(status: TaskDisplayStatus, modifier: Modifier = Modifier) {
    DailyMindBadge(label = status.label, tone = status.tone, dot = true, modifier = modifier)
}
