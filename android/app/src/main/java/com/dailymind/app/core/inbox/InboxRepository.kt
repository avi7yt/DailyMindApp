package com.dailymind.app.core.inbox

import android.content.Context
import com.dailymind.app.core.database.ReminderTargetTypeEntity
import com.dailymind.app.core.database.TaskPriorityEntity
import com.dailymind.app.core.database.TaskStatusEntity
import com.dailymind.app.core.network.CaptureRequest
import com.dailymind.app.core.network.DailyMindApiService
import com.dailymind.app.core.network.ExtractionDto
import com.dailymind.app.core.network.InboxItemDto
import com.dailymind.app.core.network.ReviewExtractionRequest
import com.dailymind.app.core.sync.SyncScheduler
import com.dailymind.app.data.repository.NewReminderDraft
import com.dailymind.app.data.repository.ProductivityRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Kinds the AI can suggest (mirrors the backend's ExtractionKind). */
enum class SuggestionKind { TASK, EVENT, DEADLINE, REMINDER;
    companion object {
        fun of(raw: String) = entries.firstOrNull { it.name == raw } ?: TASK
    }
}

val ExtractionDto.kindEnum: SuggestionKind get() = SuggestionKind.of(kind)
val ExtractionDto.startMs: Long? get() = suggestedDate.toEpochMs()
val ExtractionDto.endMs: Long? get() = suggestedEndDate.toEpochMs()
val InboxItemDto.submittedAtMs: Long get() = submittedAt.toEpochMs() ?: 0L

private fun String?.toEpochMs(): Long? =
    this?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }

class AiUnavailableException : Exception("AI capture is not available")

/**
 * AI capture: the server runs AI (Gemini by default) over pasted/shared text and returns suggestions.
 * Approving a suggestion creates the task/event locally (offline-first, with a reminder),
 * then tells the server which item it became.
 */
@Singleton
class InboxRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: DailyMindApiService,
    private val productivityRepository: ProductivityRepository
) {
    fun hasSession(): Boolean = productivityRepository.hasBackendSession()

    suspend fun aiEnabled(): Boolean = api.getInboxStatus().data?.aiEnabled == true

    suspend fun list(): List<InboxItemDto> = api.getInbox().data.orEmpty()

    suspend fun capture(text: String, shared: Boolean, timezone: String): InboxItemDto = try {
        api.captureToInbox(
            CaptureRequest(
                text = text,
                sourceType = if (shared) "SHARE_INTENT" else "PASTE",
                timezone = timezone
            )
        ).data ?: error("Empty response")
    } catch (e: retrofit2.HttpException) {
        if (e.code() == 503) throw AiUnavailableException() else throw e
    }

    suspend fun retry(itemId: String): InboxItemDto =
        api.retryInboxItem(itemId).data ?: error("Empty response")

    suspend fun delete(itemId: String) {
        api.deleteInboxItem(itemId)
    }

    suspend fun dismiss(extraction: ExtractionDto) {
        api.reviewExtraction(extraction.id, ReviewExtractionRequest(reviewStatus = "REJECTED"))
    }

    /** Creates the task or event on this device, then marks the suggestion approved on the server. */
    suspend fun approve(extraction: ExtractionDto, nowMs: Long = System.currentTimeMillis()): String {
        val start = extraction.startMs
        val end = extraction.endMs
        val createdId = if (extraction.kindEnum == SuggestionKind.EVENT && start != null && end != null) {
            productivityRepository.createEvent(
                title = extraction.title,
                description = extraction.description,
                location = null,
                startsAtEpochMs = start,
                endsAtEpochMs = end,
                isAllDay = extraction.isAllDay,
                timezone = extraction.timezone,
                category = null,
                recurrenceRule = null,
                reminders = listOfNotNull(
                    eventReminder(start, extraction.isAllDay, nowMs)
                )
            )
        } else {
            productivityRepository.createTask(
                title = extraction.title,
                description = extraction.description,
                priority = runCatching { TaskPriorityEntity.valueOf(extraction.priority) }
                    .getOrDefault(TaskPriorityEntity.MEDIUM),
                status = TaskStatusEntity.TODO,
                dueAtEpochMs = start,
                category = null,
                tags = emptyList(),
                subtaskTitles = emptyList(),
                reminders = listOfNotNull(taskReminder(extraction, start, nowMs))
            )
        }
        SyncScheduler.syncSoon(context)
        // The item exists locally either way; if this fails the suggestion just stays in review.
        runCatching {
            api.reviewExtraction(extraction.id, ReviewExtractionRequest("APPROVED", approvedTargetId = createdId))
        }
        return createdId
    }

    private fun eventReminder(start: Long, allDay: Boolean, nowMs: Long): NewReminderDraft? {
        // All-day events (e.g. an exam day): 09:00 the day before. Timed events: 30 minutes before.
        val at = if (allDay) start + NINE_AM_OFFSET_MS - DAY_MS else start - 30 * MINUTE_MS
        return if (at > nowMs) NewReminderDraft(remindAtEpochMs = at, minutesBefore = if (allDay) null else 30) else null
    }

    private fun taskReminder(extraction: ExtractionDto, due: Long?, nowMs: Long): NewReminderDraft? {
        if (due == null) return null
        val at = when {
            extraction.kindEnum == SuggestionKind.REMINDER -> due
            // Date-only due dates are stored as 23:59 local; remind at 09:00 that morning.
            extraction.isAllDay -> due - (END_OF_DAY_OFFSET_MS - NINE_AM_OFFSET_MS)
            else -> due - 60 * MINUTE_MS
        }
        return if (at > nowMs) NewReminderDraft(remindAtEpochMs = at) else null
    }

    private companion object {
        const val MINUTE_MS = 60_000L
        const val DAY_MS = 24 * 60 * MINUTE_MS
        const val NINE_AM_OFFSET_MS = 9 * 60 * MINUTE_MS
        const val END_OF_DAY_OFFSET_MS = (23 * 60 + 59) * MINUTE_MS
    }
}
