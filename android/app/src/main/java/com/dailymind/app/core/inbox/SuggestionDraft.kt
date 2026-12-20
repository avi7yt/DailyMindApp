package com.dailymind.app.core.inbox

import com.dailymind.app.core.network.ExtractionDto
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * An AI suggestion as the user edits it: plain local date and times instead of UTC instants.
 * [time] null means "no time": an all-day event, or a task due some time that day.
 */
data class SuggestionDraft(
    val kind: SuggestionKind,
    val title: String,
    val notes: String,
    val date: LocalDate?,
    val time: LocalTime?,
    /** Events only. Null means one hour after [time]. */
    val endTime: LocalTime?,
    val priority: String,
    /** Days an all-day event spans; kept so editing a 3-day event doesn't shrink it to one. */
    private val allDaySpanDays: Long = 1
) {
    val isEvent: Boolean get() = kind == SuggestionKind.EVENT

    /** Why the draft can't be added yet, or null if it can. */
    val problem: String?
        get() = when {
            title.isBlank() -> "Add a title"
            isEvent && date == null -> "Events need a date"
            kind == SuggestionKind.REMINDER && (date == null || time == null) -> "Reminders need a date and time"
            isEvent && time != null && endTime != null && !endTime.isAfter(time) -> "End time must be after the start"
            else -> null
        }

    /** The suggestion with the user's edits, in the shape [InboxRepository.approve] expects. */
    fun applyTo(original: ExtractionDto, zone: ZoneId): ExtractionDto {
        val base = original.copy(
            kind = kind.name,
            title = title.trim(),
            description = notes.trim().ifEmpty { null },
            priority = priority,
            // The user has looked at it now; the AI's doubts no longer apply.
            isAmbiguous = false,
            ambiguityReason = null
        )
        if (date == null) return base.copy(suggestedDate = null, suggestedEndDate = null, isAllDay = false)

        return if (isEvent) {
            if (time == null) {
                val start = date.atStartOfDay(zone)
                base.copy(
                    suggestedDate = start.toInstant().toString(),
                    suggestedEndDate = date.plusDays(allDaySpanDays).atStartOfDay(zone).toInstant().toString(),
                    isAllDay = true
                )
            } else {
                val start = date.atTime(time).atZone(zone)
                val end = endTime?.takeIf { it.isAfter(time) }?.let { date.atTime(it).atZone(zone) } ?: start.plusHours(1)
                base.copy(
                    suggestedDate = start.toInstant().toString(),
                    suggestedEndDate = end.toInstant().toString(),
                    isAllDay = false
                )
            }
        } else {
            // Date-only tasks are due at 23:59 local, matching what the server stores.
            val due = date.atTime(time ?: END_OF_DAY).atZone(zone)
            base.copy(suggestedDate = due.toInstant().toString(), suggestedEndDate = null, isAllDay = time == null)
        }
    }

    companion object {
        private val END_OF_DAY: LocalTime = LocalTime.of(23, 59)

        fun from(extraction: ExtractionDto, zone: ZoneId): SuggestionDraft {
            val kind = extraction.kindEnum
            val start = extraction.startMs?.let { Instant.ofEpochMilli(it).atZone(zone) }
            val end = extraction.endMs?.let { Instant.ofEpochMilli(it).atZone(zone) }
            val noTime = extraction.isAllDay
            val span = if (kind == SuggestionKind.EVENT && noTime && start != null && end != null) {
                maxOf(1, ChronoUnit.DAYS.between(start.toLocalDate(), end.toLocalDate()))
            } else 1
            val endTime = if (kind == SuggestionKind.EVENT && !noTime && start != null && end != null &&
                end.toLocalDate() == start.toLocalDate() && Duration.between(start, end) != Duration.ofHours(1)
            ) end.toLocalTime() else null
            return SuggestionDraft(
                kind = kind,
                title = extraction.title,
                notes = extraction.description.orEmpty(),
                date = start?.toLocalDate(),
                time = if (noTime) null else start?.toLocalTime()?.truncatedTo(ChronoUnit.MINUTES),
                endTime = endTime?.truncatedTo(ChronoUnit.MINUTES),
                priority = extraction.priority,
                allDaySpanDays = span
            )
        }
    }
}
