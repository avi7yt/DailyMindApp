package com.dailymind.app.feature.inbox

import com.dailymind.app.designsystem.component.DailyMindPrimaryButton
import com.dailymind.app.designsystem.theme.ButtonShape
import com.dailymind.app.designsystem.component.DailyMindFieldDefaults
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.dailymind.app.designsystem.component.DailyMindFilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Calendar
import com.composables.icons.lucide.Clock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.TriangleAlert
import com.composables.icons.lucide.X
import com.dailymind.app.core.inbox.SuggestionDraft
import com.dailymind.app.core.inbox.SuggestionKind
import com.dailymind.app.core.network.ExtractionDto
import com.dailymind.app.designsystem.component.LineIconSize
import com.dailymind.app.designsystem.component.SettingsDivider
import com.dailymind.app.designsystem.component.SettingsRow
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.DailyMindTheme
import com.dailymind.app.feature.settings.TimePickerDialog
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class Picker { Date, Time, End }

/**
 * Lets the user fix a suggestion (title, kind, date, time, priority, notes) before adding it.
 * The Assistant reuses it for proposed tasks and events, with its own [heading], [confirmLabel]
 * and [kinds], and without notes.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditSuggestionSheet(
    extraction: ExtractionDto,
    onDismissRequest: () -> Unit,
    onAdd: (ExtractionDto) -> Unit,
    heading: String = "Edit suggestion",
    confirmLabel: String = "Add",
    kinds: List<SuggestionKind> = SuggestionKind.entries,
    showNotes: Boolean = true
) {
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val is24h = DateFormat.is24HourFormat(context)
    var draft by remember(extraction.id) { mutableStateOf(SuggestionDraft.from(extraction, zone)) }
    var picker by remember { mutableStateOf<Picker?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val dayFormat = remember { DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault()) }
    val timeFormat = remember(is24h) { DateTimeFormatter.ofPattern(if (is24h) "HH:mm" else "h:mm a", Locale.getDefault()) }

    ModalBottomSheet(onDismissRequest = onDismissRequest, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = DailyMindSpacing.md)
                .padding(bottom = DailyMindSpacing.md),
            verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)
        ) {
            Text(heading, style = MaterialTheme.typography.titleLarge)

            // The AI's doubt, so the user knows what to check.
            if (extraction.isAmbiguous || extraction.hasConflict) {
                val reason = listOfNotNull(
                    extraction.ambiguityReason ?: if (extraction.isAmbiguous) "Check the details" else null,
                    if (extraction.hasConflict) "Overlaps an event" else null
                ).joinToString(" · ")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Lucide.TriangleAlert, null, Modifier.size(16.dp), tint = DailyMindTheme.colors.warning)
                    Spacer(Modifier.size(DailyMindSpacing.xs))
                    Text(reason, style = MaterialTheme.typography.bodyMedium, color = DailyMindTheme.colors.warning)
                }
            }

            OutlinedTextField(
                value = draft.title,
                onValueChange = { draft = draft.copy(title = it.take(200)) },
                label = { Text("Title") },
                maxLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = MaterialTheme.shapes.medium,
                colors = DailyMindFieldDefaults.outlinedColors(),
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
                kinds.forEach { kind ->
                    DailyMindFilterChip(
                        selected = draft.kind == kind,
                        onClick = { draft = draft.copy(kind = kind) },
                        label = { Text(kind.label) }
                    )
                }
            }

            Column {
                SettingsRow(
                    icon = Lucide.Calendar,
                    title = "Date",
                    value = draft.date?.format(dayFormat) ?: "No date",
                    onClick = { picker = Picker.Date },
                    trailingContent = if (draft.date != null && !draft.isEvent) {
                        { ClearButton("Clear date") { draft = draft.copy(date = null, time = null) } }
                    } else null
                )
                SettingsDivider()
                SettingsRow(
                    icon = Lucide.Clock,
                    title = if (draft.isEvent) "Starts" else "Time",
                    value = draft.time?.format(timeFormat) ?: if (draft.isEvent) "All day" else "Any time",
                    enabled = draft.date != null,
                    onClick = { picker = Picker.Time },
                    trailingContent = if (draft.time != null) {
                        { ClearButton("Clear time") { draft = draft.copy(time = null, endTime = null) } }
                    } else null
                )
                if (draft.isEvent && draft.time != null) {
                    SettingsDivider()
                    SettingsRow(
                        icon = null,
                        // Empty slot the width of an icon keeps "Ends" lined up with "Starts".
                        leadingContent = { Spacer(Modifier.size(LineIconSize)) },
                        title = "Ends",
                        value = (draft.endTime ?: draft.time!!.plusHours(1)).format(timeFormat),
                        onClick = { picker = Picker.End }
                    )
                }
            }

            if (!draft.isEvent) {
                Text("Priority", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
                    listOf("LOW" to "Low", "MEDIUM" to "Medium", "HIGH" to "High", "URGENT" to "Urgent").forEach { (value, label) ->
                        DailyMindFilterChip(
                            selected = draft.priority == value,
                            onClick = { draft = draft.copy(priority = value) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            if (showNotes) OutlinedTextField(
                value = draft.notes,
                onValueChange = { draft = draft.copy(notes = it.take(1000)) },
                label = { Text("Notes") },
                minLines = 1,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = MaterialTheme.shapes.medium,
                colors = DailyMindFieldDefaults.outlinedColors(),
                modifier = Modifier.fillMaxWidth()
            )

            val problem = draft.problem
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    problem.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismissRequest) { Text("Cancel") }
                Spacer(Modifier.size(DailyMindSpacing.xs))
                DailyMindPrimaryButton(text = confirmLabel, onClick = { onAdd(draft.applyTo(extraction, zone)) }, enabled = problem == null)
            }
        }
    }

    when (picker) {
        Picker.Date -> DateDialog(
            initial = draft.date ?: LocalDate.now(zone),
            onDismiss = { picker = null },
            onPick = { draft = draft.copy(date = it); picker = null }
        )
        Picker.Time -> TimePickerDialog(
            title = if (draft.isEvent) "Starts at" else "Time",
            initialMinutes = (draft.time ?: LocalTime.of(9, 0)).let { it.hour * 60 + it.minute },
            is24h = is24h,
            confirmLabel = "Set",
            onDismiss = { picker = null },
            onConfirm = { minutes ->
                val time = LocalTime.of(minutes / 60, minutes % 60)
                // Keep the end after the start when the start moves.
                val end = draft.endTime?.takeIf { it.isAfter(time) }
                draft = draft.copy(time = time, endTime = end)
                picker = null
            }
        )
        Picker.End -> TimePickerDialog(
            title = "Ends at",
            initialMinutes = (draft.endTime ?: draft.time?.plusHours(1) ?: LocalTime.of(10, 0)).let { it.hour * 60 + it.minute },
            is24h = is24h,
            confirmLabel = "Set",
            onDismiss = { picker = null },
            onConfirm = { minutes -> draft = draft.copy(endTime = LocalTime.of(minutes / 60, minutes % 60)); picker = null }
        )
        null -> Unit
    }
}

@Composable
private fun ClearButton(label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Lucide.X, contentDescription = label, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(initial: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    // The Material date picker works in UTC midnight millis.
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    ?: onDismiss()
            }) { Text("Set") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        DatePicker(state = state)
    }
}
