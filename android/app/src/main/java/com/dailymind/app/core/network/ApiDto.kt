package com.dailymind.app.core.network

import kotlinx.serialization.Serializable

@Serializable
data class ApiEnvelope<T>(
    val success: Boolean,
    val data: T? = null,
    val error: ApiErrorDto? = null
)

@Serializable
data class ApiErrorDto(
    val code: String = "UNKNOWN",
    val message: String = "Unexpected error"
)

@Serializable
data class DevAuthRequest(
    val email: String,
    val fullName: String,
    val platform: String = "ANDROID",
    val deviceName: String? = null
)

@Serializable
data class GoogleAuthRequest(
    val idToken: String,
    val platform: String = "ANDROID",
    val deviceName: String? = null
)

@Serializable
data class RefreshTokenRequest(
    val refreshToken: String
)

@Serializable
data class UserProfileDto(
    val id: String,
    val fullName: String,
    val roleTag: String? = null,
    val institution: String? = null,
    val timezone: String = "Asia/Kolkata"
)

@Serializable
data class UserDto(
    val id: String,
    val email: String,
    val profile: UserProfileDto? = null
)

@Serializable
data class AuthSessionDto(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "Bearer",
    val expiresIn: String = "15m",
    val user: UserDto? = null
)

@Serializable
data class UpdateProfileRequest(
    val fullName: String? = null,
    val roleTag: String? = null,
    val institution: String? = null,
    val timezone: String? = null
)

@Serializable
data class SubtaskDto(
    val id: String,
    val taskId: String,
    val title: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0,
    val syncVersion: Int = 1,
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class ReminderDto(
    val id: String,
    val targetType: String,
    val taskId: String? = null,
    val eventId: String? = null,
    val title: String,
    val remindAt: String,
    val status: String = "SCHEDULED",
    val snoozedUntil: String? = null,
    val minutesBefore: Int? = null,
    val syncVersion: Int = 1,
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class TaskDto(
    val id: String,
    val title: String,
    val description: String? = null,
    val status: String = "TODO",
    val priority: String = "MEDIUM",
    val dueAt: String? = null,
    val completedAt: String? = null,
    val category: String? = null,
    val tags: List<String> = emptyList(),
    val subtasks: List<SubtaskDto> = emptyList(),
    val reminders: List<ReminderDto> = emptyList(),
    val syncVersion: Int = 1,
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class CreateSubtaskInputDto(
    val id: String? = null,
    val title: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0
)

@Serializable
data class CreateReminderInputDto(
    val id: String? = null,
    val title: String? = null,
    val remindAt: String,
    val minutesBefore: Int? = null
)

@Serializable
data class CreateTaskRequest(
    val id: String? = null,
    val title: String,
    val description: String? = null,
    val status: String = "TODO",
    val priority: String = "MEDIUM",
    val dueAt: String? = null,
    val category: String? = null,
    val tags: List<String> = emptyList(),
    val subtasks: List<CreateSubtaskInputDto>? = null,
    val reminders: List<CreateReminderInputDto>? = null
)

@Serializable
data class UpdateTaskRequest(
    val title: String? = null,
    val description: String? = null,
    val status: String? = null,
    val priority: String? = null,
    val dueAt: String? = null,
    val category: String? = null,
    val tags: List<String>? = null
)

@Serializable
data class UpdateSubtaskRequest(
    val title: String? = null,
    val isCompleted: Boolean? = null,
    val sortOrder: Int? = null
)

@Serializable
data class EventCategoryDto(
    val id: String,
    val name: String,
    val colorHex: String = "#3F51B5",
    val syncVersion: Int = 1
)

@Serializable
data class CreateCategoryRequest(
    val id: String? = null,
    val name: String,
    val colorHex: String = "#3F51B5"
)

@Serializable
data class EventDto(
    val id: String,
    val categoryId: String? = null,
    val category: EventCategoryDto? = null,
    val title: String,
    val description: String? = null,
    val location: String? = null,
    val startsAt: String,
    val endsAt: String,
    val isAllDay: Boolean = false,
    val timezone: String = "Asia/Kolkata",
    val recurrenceRule: String? = null,
    val status: String = "SCHEDULED",
    val cancelReason: String? = null,
    val statusAt: String? = null,
    val reminders: List<ReminderDto> = emptyList(),
    val syncVersion: Int = 1,
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class CreateEventRequest(
    val id: String? = null,
    val categoryId: String? = null,
    val title: String,
    val description: String? = null,
    val location: String? = null,
    val startsAt: String,
    val endsAt: String,
    val isAllDay: Boolean = false,
    val timezone: String = "Asia/Kolkata",
    val recurrenceRule: String? = null,
    val reminders: List<CreateReminderInputDto>? = null,
    val status: String? = null,
    val cancelReason: String? = null
)

@Serializable
data class UpdateEventRequest(
    val categoryId: String? = null,
    val title: String? = null,
    val description: String? = null,
    val location: String? = null,
    val startsAt: String? = null,
    val endsAt: String? = null,
    val isAllDay: Boolean? = null,
    val timezone: String? = null,
    val recurrenceRule: String? = null,
    val status: String? = null,
    val cancelReason: String? = null
)

@Serializable
data class CreateReminderRequest(
    val id: String? = null,
    val targetType: String,
    val taskId: String? = null,
    val eventId: String? = null,
    val title: String,
    val remindAt: String,
    val minutesBefore: Int? = null
)

@Serializable
data class UpdateReminderRequest(
    val title: String? = null,
    val remindAt: String? = null,
    val status: String? = null,
    val snoozedUntil: String? = null
)

@Serializable
data class DeleteResultDto(
    val id: String,
    val deleted: Boolean
)

// ---- Inbox / AI capture ----

@Serializable
data class CaptureRequest(
    val text: String,
    val sourceType: String = "PASTE",
    val sourceLabel: String? = null,
    val timezone: String? = null
)

@Serializable
data class InboxStatusDto(val aiEnabled: Boolean = false)

@Serializable
data class InboxItemDto(
    val id: String,
    val sourceType: String = "PASTE",
    val rawContent: String? = null,
    val sourceLabel: String? = null,
    /** Email only: sender name, a short summary, and a link that opens it in Gmail. */
    val sender: String? = null,
    val summary: String? = null,
    val externalUrl: String? = null,
    val processingStatus: String = "PENDING",
    val reviewStatus: String = "PENDING_REVIEW",
    val errorMessage: String? = null,
    val submittedAt: String,
    val extractions: List<ExtractionDto> = emptyList()
) {
    /** Mail from the Gmail scan or forwarded to the user's DailyMind address. */
    val isEmail: Boolean get() = sourceType == "GMAIL" || sourceType == "EMAIL_FORWARD"
}

@Serializable
data class ExtractionDto(
    val id: String,
    val inboxItemId: String,
    val kind: String,
    val title: String,
    val description: String? = null,
    val suggestedDate: String? = null,
    val suggestedEndDate: String? = null,
    val isAllDay: Boolean = false,
    val timezone: String = "Asia/Kolkata",
    val priority: String = "MEDIUM",
    val confidenceScore: Double = 1.0,
    val isAmbiguous: Boolean = false,
    val ambiguityReason: String? = null,
    val hasConflict: Boolean = false,
    val possibleDuplicateOfId: String? = null,
    val reviewStatus: String = "PENDING_REVIEW"
)

@Serializable
data class ReviewExtractionRequest(
    val reviewStatus: String,
    val approvedTargetId: String? = null
)

@Serializable
data class GoogleCalendarStatusDto(
    val available: Boolean = false,
    val connected: Boolean = false,
    val googleEmail: String? = null,
    val lastSyncedAt: String? = null,
    val needsReconnect: Boolean = false
)

@Serializable
data class EmailForwardStatusDto(
    /** The server has a forwarding domain and AI set up. */
    val available: Boolean = false,
    /** The user's private address, e.g. k7f3q9xw2m4p@in.example.com; null until turned on. */
    val address: String? = null,
    /** Gmail's forwarding confirmation code, shown while the user confirms it in Gmail. */
    val confirmationCode: String? = null,
    /** Gmail's confirmation link (Gmail now sends a link instead of a code); opened in the browser. */
    val confirmationUrl: String? = null,
    val confirmationReceivedAt: String? = null,
    /** Gmail forwarding is set up: the user confirmed it, or their mail has arrived. */
    val confirmed: Boolean = false,
    val lastReceivedAt: String? = null,
    val dailyLimit: Int = 200
)

@Serializable
data class GmailStatusDto(
    val available: Boolean = false,
    val connected: Boolean = false,
    val googleEmail: String? = null,
    val lastSyncedAt: String? = null,
    val needsReconnect: Boolean = false,
    /** The server's AI is off, so email can't be scanned. */
    val aiUnavailable: Boolean = false,
    val scanning: Boolean = false,
    /** Emails with suggestions still waiting in Inbox. */
    val pendingCount: Int = 0,
    /** Only after a scan the app waited for: emails in that scan that produced suggestions. */
    val found: Int? = null
)

@Serializable
data class ConnectGoogleCalendarRequest(val serverAuthCode: String)

/** Notion import (read-only): tasks with a due date from one chosen database. */
@Serializable
data class NotionStatusDto(
    val available: Boolean = false,
    val connected: Boolean = false,
    val workspaceName: String? = null,
    /** The Notion account's email; null for links made before the server stored it. */
    val ownerEmail: String? = null,
    val databaseId: String? = null,
    val databaseTitle: String? = null,
    val lastSyncedAt: String? = null,
    val needsReconnect: Boolean = false,
    val databaseMissing: Boolean = false,
    val importedCount: Int = 0
)

@Serializable
data class NotionDatabaseDto(
    val id: String,
    val title: String,
    /** The date property used as the due date; null when the database can't be imported. */
    val dateProperty: String? = null,
    val statusProperty: String? = null,
    val priorityProperty: String? = null
)

@Serializable
data class NotionAuthorizeDto(val url: String)

@Serializable
data class SelectNotionDatabaseRequest(val databaseId: String)

@Serializable
data class ChatTurnDto(val role: String, val text: String)

@Serializable
data class AssistantAskRequest(
    val message: String,
    val history: List<ChatTurnDto>,
    val timezone: String,
    /** A photo for the assistant to read; null for a plain question. */
    val image: AssistantImageDto? = null
)

/** A shrunk JPEG, base64 without line breaks. */
@Serializable
data class AssistantImageDto(val mimeType: String, val data: String)

@Serializable
data class AssistantReplyDto(
    val reply: String,
    val actions: List<AssistantActionDto> = emptyList()
)

/** A change the assistant proposes. Nothing happens until the user taps Apply. */
@Serializable
data class AssistantActionDto(
    val id: String,
    /** CREATE_TASK, CREATE_EVENT, UPDATE_TASK, UPDATE_EVENT or COMPLETE_TASK. */
    val type: String,
    val summary: String,
    val targetId: String? = null,
    val targetTitle: String? = null,
    /** New title (creates), or a rename (updates); null means unchanged. */
    val title: String? = null,
    val priority: String? = null,
    /** Tasks: due time. In UPDATE_TASK, null means unchanged. */
    val dueAt: String? = null,
    val startsAt: String? = null,
    val endsAt: String? = null,
    val isAllDay: Boolean? = null
)
