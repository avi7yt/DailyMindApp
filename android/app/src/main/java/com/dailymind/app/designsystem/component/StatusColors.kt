package com.dailymind.app.designsystem.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.dailymind.app.designsystem.theme.DailyMindTheme

/** One colour per task state, shared by the calendar day bar and the Profile stats. */
data class StatusColors(val done: Color, val inProgress: Color, val toDo: Color, val cancelled: Color)

@Composable
fun statusColors() = StatusColors(
    done = DailyMindTheme.colors.success,
    inProgress = DailyMindTheme.colors.warning,
    toDo = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
    cancelled = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
)
