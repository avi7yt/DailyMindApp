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

    /**
     * Has the server check recent Gmail now and waits for it. Returns how many emails produced
     * suggestions, or null when Gmail isn't connected.
     */
    suspend fun checkGmail(): Int? =
        api.syncGmail(wait = true).data?.takeIf { it.connected && !it.needsReconnect }?.found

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
                    DefaultReminders.forEvent(start, extraction.isAllDay, nowMs)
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
                reminders = listOfNotNull(
                    DefaultReminders.forTask(
                        due = start,
                        dateOnly = extraction.isAllDay,
                        isReminder = extraction.kindEnum == SuggestionKind.REMINDER,
                        nowMs = nowMs
                    )
                )
            )
        }
        SyncScheduler.syncSoon(context)
        // The item exists locally either way; if this fails the suggestion just stays in review.
        runCatching {
            api.reviewExtraction(extraction.id, ReviewExtractionRequest("APPROVED", approvedTargetId = createdId))
        }
        return createdId
    }

}
