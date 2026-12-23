package com.dailymind.app.feature.calendar

import com.dailymind.app.designsystem.component.BadgeTone
import com.dailymind.app.designsystem.component.DailyMindBadge
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.CalendarX
import com.composables.icons.lucide.CircleCheck
import com.composables.icons.lucide.Clock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MapPin
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Repeat
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.Tag
import com.composables.icons.lucide.Trash2
import com.dailymind.app.core.database.EventStatusEntity
import com.dailymind.app.core.database.EventWithReminders
import com.dailymind.app.designsystem.component.DailyMindFilterChip
import com.dailymind.app.designsystem.component.DailyMindPrimaryButton
import com.dailymind.app.designsystem.component.DailyMindSecondaryButton
import com.dailymind.app.designsystem.component.DailyMindTextField
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val CANCEL_REASON_MAX = 300
private val quickReasons = listOf("Rescheduled", "Not needed anymore", "Clashes with another plan")

/**
 * What a tap on an event opens: the details, then what to do with it.
 * Mark done, cancel (with an optional reason), edit, or delete.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EventDetailSheet(
    relation: EventWithReminders,
    timezone: String,
    onDismiss: () -> Unit,
    onMarkDone: () -> Unit,
    onRestore: () -> Unit,
    onCancel: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val event = relation.event
    val zone = remember(timezone) {
        runCatching { ZoneId.of(timezone) }.getOrElse { ZoneId.of("Asia/Kolkata") }
    }
    val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
    val start = Instant.ofEpochMilli(event.startsAtEpochMs).atZone(zone)
    val end = Instant.ofEpochMilli(event.endsAtEpochMs).atZone(zone)
    val whenText = when {
        event.isAllDay -> "${start.format(dayFmt)} · All day"
        start.toLocalDate() == end.toLocalDate() -> "${start.format(dayFmt)} · ${start.format(timeFmt)} – ${end.format(timeFmt)}"
        else -> "${start.format(dayFmt)} ${start.format(timeFmt)} – ${end.format(dayFmt)} ${end.format(timeFmt)}"
    }
    val cancelled = event.status == EventStatusEntity.CANCELLED
    val done = event.status == EventStatusEntity.COMPLETED
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DailyMindSpacing.md)
                .padding(bottom = DailyMindSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
                if (cancelled || done) {
                    DailyMindBadge(
                        label = if (cancelled) "Cancelled" else "Done",
                        tone = if (cancelled) BadgeTone.Neutral else BadgeTone.Success,
                        dot = true
                    )
                }
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = if (cancelled) muted else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (cancelled) TextDecoration.LineThrough else null
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)) {
                DetailLine(Lucide.Clock, whenText)
                event.location?.takeIf(String::isNotBlank)?.let { DetailLine(Lucide.MapPin, it) }
                event.categoryName?.let { DetailLine(Lucide.Tag, it) }
                event.recurrenceRule?.takeIf(String::isNotBlank)?.let { rule ->
                    DetailLine(Lucide.Repeat, recurrenceOptions.firstOrNull { it.first == rule }?.second ?: "Repeats")
                }
                if (relation.reminders.isNotEmpty()) {
                    val count = relation.reminders.size
                    val label = if (count == 1) "1 reminder" else "$count reminders"
                    DetailLine(Lucide.Bell, if (event.isActive) label else "$label · won't ring")
                }
                if (cancelled) {
                    DetailLine(Lucide.CalendarX, event.cancelReason?.let { "Reason: $it" } ?: "No reason given")
                }
            }

            event.description?.takeIf(String::isNotBlank)?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = muted)
            }

            Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)) {
                when {
                    cancelled -> DailyMindPrimaryButton(
                        text = "Restore event",
                        onClick = onRestore,
                        icon = Lucide.RotateCcw,
                        modifier = Modifier.fillMaxWidth()
                    )
                    done -> DailyMindSecondaryButton(
                        text = "Mark as not done",
                        onClick = onRestore,
                        icon = Lucide.RotateCcw,
                        modifier = Modifier.fillMaxWidth()
                    )
                    else -> DailyMindPrimaryButton(
                        text = "Mark as done",
                        onClick = onMarkDone,
                        icon = Lucide.CircleCheck,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)) {
                    DailyMindSecondaryButton(
                        text = "Edit",
                        onClick = onEdit,
                        icon = Lucide.Pencil,
                        modifier = Modifier.weight(1f)
                    )
                    if (!cancelled) {
                        DailyMindSecondaryButton(
                            text = "Cancel event",
                            onClick = onCancel,
                            icon = Lucide.CalendarX,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Icon(Lucide.Trash2, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(DailyMindSpacing.xs))
                    Text("Delete event", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun DetailLine(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(DailyMindSpacing.sm))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Asks why the event is cancelled. The reason is optional; quick picks fill the field. */
@Composable
internal fun CancelEventDialog(
    title: String,
    onConfirm: (reason: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cancel \"$title\"?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)) {
                Text(
                    "It stays on your calendar as cancelled, and its reminders won't ring. You can restore it later.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
                ) {
                    quickReasons.forEach { option ->
                        DailyMindFilterChip(
                            selected = reason == option,
                            onClick = { reason = if (reason == option) "" else option },
                            label = { Text(option) }
                        )
                    }
                }
                DailyMindTextField(
                    value = reason,
                    onValueChange = { reason = it.take(CANCEL_REASON_MAX) },
                    label = "Reason (optional)",
                    placeholder = "Why is it cancelled?",
                    singleLine = false
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(reason.trim().ifBlank { null }) }) { Text("Cancel event") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Keep it") }
        }
    )
}

@Composable
internal fun DeleteEventDialog(
    title: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete \"$title\"?") },
        text = {
            Text(
                "This removes the event and its reminders. To keep a record instead, cancel it.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Keep it") }
        }
    )
}
