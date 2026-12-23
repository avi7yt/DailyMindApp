package com.dailymind.app.core.inbox

import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import android.content.Context
import com.dailymind.app.core.database.ReminderTargetTypeEntity
import com.dailymind.app.core.database.TaskPriorityEntity
import com.dailymind.app.core.database.TaskStatusEntity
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

/**
 * Inbox: important email from Gmail (and suggestions from text pasted before the Assistant took
 * that over). The list is shared, so Today and Inbox show the same thing.
 *
 * The server runs AI (Gemini by default) over email and returns summaries and suggestions.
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

    private val _items = MutableStateFlow<List<InboxItemDto>>(emptyList())
    /** The last list loaded from the server, kept up to date with changes made here. */
    val items: StateFlow<List<InboxItemDto>> = _items.asStateFlow()

    suspend fun list(): List<InboxItemDto> = api.getInbox().data.orEmpty().also { _items.value = it }

    /**
     * Whether email (Gmail or forwarding) and Notion are connected; null when the server can't
     * be reached.
     */
    suspend fun connections(): Pair<Boolean, Boolean>? = runCatching {
        // An older server without forwarding answers 404 here; that just means "not set up".
        val forwarding = runCatching { api.getEmailForwardStatus().data?.address != null }.getOrDefault(false)
        val gmail = forwarding || api.getGmailStatus().data?.connected == true
        val notion = api.getNotionStatus().data?.connected == true
        gmail to notion
    }.getOrNull()

    /**
     * Has the server check recent Gmail now and waits for it. Returns how many emails produced
     * suggestions, or null when Gmail isn't connected.
     */
    suspend fun checkGmail(): Int? =
        api.syncGmail(wait = true).data?.takeIf { it.connected && !it.needsReconnect }?.found

    suspend fun retry(itemId: String): InboxItemDto =
        (api.retryInboxItem(itemId).data ?: error("Empty response")).also { updated ->
            _items.update { list -> list.map { if (it.id == updated.id) updated else it } }
        }

    suspend fun delete(itemId: String) {
        api.deleteInboxItem(itemId)
        _items.update { list -> list.filterNot { it.id == itemId } }
    }

    suspend fun dismiss(extraction: ExtractionDto) {
        api.reviewExtraction(extraction.id, ReviewExtractionRequest(reviewStatus = "REJECTED"))
        markReviewed(extraction, "REJECTED")
    }

    private fun markReviewed(extraction: ExtractionDto, status: String) {
        _items.update { list ->
            list.map { item ->
                if (item.id != extraction.inboxItemId) item
                else item.copy(extractions = item.extractions.map { if (it.id == extraction.id) it.copy(reviewStatus = status) else it })
            }
        }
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
        markReviewed(extraction, "APPROVED")
        return createdId
    }

}
