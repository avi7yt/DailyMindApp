package com.dailymind.app.core.assistant

import com.dailymind.app.core.network.AssistantActionDto
import com.dailymind.app.core.network.ExtractionDto
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Lets the person edit a proposed new task or event before applying it, using the same sheet
 * the Inbox uses for suggestions. Only new items can be edited; changes to existing ones can't.
 */

/** The proposed task or event as an editable suggestion, or null when it can't be edited. */
fun AssistantActionDto.toEditable(): ExtractionDto? = when (type) {
    "CREATE_TASK" -> ExtractionDto(
        id = id, inboxItemId = "", kind = "TASK", title = title.orEmpty(),
        suggestedDate = dueAt, priority = priority ?: "MEDIUM"
    )
    "CREATE_EVENT" -> ExtractionDto(
        id = id, inboxItemId = "", kind = "EVENT", title = title.orEmpty(),
        suggestedDate = startsAt, suggestedEndDate = endsAt, isAllDay = isAllDay == true
    )
    else -> null
}

/** This action with the person's edits, ready to apply; its summary describes the edited item. */
fun AssistantActionDto.withEdits(edited: ExtractionDto, zone: ZoneId): AssistantActionDto {
    val isEvent = edited.kind == "EVENT"
    val title = edited.title.trim()
    val base = copy(
        type = if (isEvent) "CREATE_EVENT" else "CREATE_TASK",
        title = title,
        priority = if (isEvent) null else edited.priority,
        dueAt = if (isEvent) null else edited.suggestedDate,
        startsAt = if (isEvent) edited.suggestedDate else null,
        endsAt = if (isEvent) edited.suggestedEndDate else null,
        isAllDay = if (isEvent) edited.isAllDay else null
    )
    val whenText = edited.suggestedDate?.let { iso ->
        runCatching { Instant.parse(iso).atZone(zone) }.getOrNull()?.let { time ->
            // Date-only tasks are due at 23:59; all-day events start at midnight.
            val dateOnly = if (isEvent) edited.isAllDay else time.hour == 23 && time.minute == 59
            time.format(if (dateOnly) DAY else DAY_TIME)
        }
    }
    val label = if (isEvent) "New event" else "New task"
    return base.copy(summary = listOfNotNull("$label: $title", whenText).joinToString(" · "))
}

private val DAY = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)
private val DAY_TIME = DateTimeFormatter.ofPattern("EEE, d MMM, h:mm a", Locale.ENGLISH)
