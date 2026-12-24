package com.dailymind.app.core.network

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.PUT
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Path

interface DailyMindApiService {

    @POST("auth/dev-session")
    suspend fun createDevSession(@Body request: DevAuthRequest): ApiEnvelope<AuthSessionDto>

    @POST("auth/google")
    suspend fun authenticateWithGoogle(@Body request: GoogleAuthRequest): ApiEnvelope<AuthSessionDto>

    @POST("auth/refresh")
    suspend fun refreshToken(@Body request: RefreshTokenRequest): ApiEnvelope<AuthSessionDto>

    /** Takes the token explicitly: sign-out clears the token store before this call finishes. */
    @POST("auth/logout")
    suspend fun logout(@Header("Authorization") authorization: String): ApiEnvelope<Map<String, Boolean>>

    @GET("inbox/status")
    suspend fun getInboxStatus(): ApiEnvelope<InboxStatusDto>

    @GET("inbox")
    suspend fun getInbox(): ApiEnvelope<List<InboxItemDto>>

    /** Runs AI extraction on the server; can take a while. */
    @LongRunning
    @POST("inbox")
    suspend fun captureToInbox(@Body request: CaptureRequest): ApiEnvelope<InboxItemDto>

    @LongRunning
    @POST("inbox/{id}/retry")
    suspend fun retryInboxItem(@Path("id") id: String): ApiEnvelope<InboxItemDto>

    @PATCH("inbox/extractions/{id}")
    suspend fun reviewExtraction(
        @Path("id") id: String,
        @Body request: ReviewExtractionRequest
    ): ApiEnvelope<ExtractionDto>

    @DELETE("inbox/{id}")
    suspend fun deleteInboxItem(@Path("id") id: String): ApiEnvelope<Map<String, Boolean>>

    // Assistant: answers from the user's own items; proposed changes are applied on the device.
    @GET("assistant/status")
    suspend fun getAssistantStatus(): ApiEnvelope<InboxStatusDto>

    @LongRunning
    @POST("assistant/ask")
    suspend fun askAssistant(@Body request: AssistantAskRequest): ApiEnvelope<AssistantReplyDto>

    // Google Calendar two-way sync (runs on the server)
    @GET("integrations/google-calendar")
    suspend fun getGoogleCalendarStatus(): ApiEnvelope<GoogleCalendarStatusDto>

    @LongRunning
    @POST("integrations/google-calendar/connect")
    suspend fun connectGoogleCalendar(@Body request: ConnectGoogleCalendarRequest): ApiEnvelope<GoogleCalendarStatusDto>

    // Gmail: read-only scan of recent email into Inbox suggestions (runs on the server)
    @GET("integrations/gmail")
    suspend fun getGmailStatus(): ApiEnvelope<GmailStatusDto>

    @LongRunning
    @POST("integrations/gmail/connect")
    suspend fun connectGmail(@Body request: ConnectGoogleCalendarRequest): ApiEnvelope<GmailStatusDto>

    /** wait = true runs a full scan before answering (Scan now, Inbox refresh); false only starts one. */
    @LongRunning
    @POST("integrations/gmail/sync")
    suspend fun syncGmail(@Query("wait") wait: Boolean = false): ApiEnvelope<GmailStatusDto>

    @DELETE("integrations/gmail")
    suspend fun disconnectGmail(): ApiEnvelope<GmailStatusDto>

    // Email forwarding: a private address the user forwards mail to (no Gmail access needed)
    @GET("integrations/email-forward")
    suspend fun getEmailForwardStatus(): ApiEnvelope<EmailForwardStatusDto>

    @POST("integrations/email-forward")
    suspend fun enableEmailForward(): ApiEnvelope<EmailForwardStatusDto>

    @POST("integrations/email-forward/confirmed")
    suspend fun confirmEmailForward(): ApiEnvelope<EmailForwardStatusDto>

    @POST("integrations/email-forward/regenerate")
    suspend fun regenerateEmailForward(): ApiEnvelope<EmailForwardStatusDto>

    @DELETE("integrations/email-forward")
    suspend fun disableEmailForward(): ApiEnvelope<Map<String, Boolean>>

    @LongRunning
    @POST("integrations/google-calendar/sync")
    suspend fun syncGoogleCalendar(): ApiEnvelope<GoogleCalendarStatusDto>

    @DELETE("integrations/google-calendar")
    suspend fun disconnectGoogleCalendar(): ApiEnvelope<GoogleCalendarStatusDto>

    // Notion task import (read-only, runs on the server)
    @GET("integrations/notion")
    suspend fun getNotionStatus(): ApiEnvelope<NotionStatusDto>

    @GET("integrations/notion/authorize")
    suspend fun getNotionAuthorizeUrl(): ApiEnvelope<NotionAuthorizeDto>

    @LongRunning
    @GET("integrations/notion/databases")
    suspend fun getNotionDatabases(): ApiEnvelope<List<NotionDatabaseDto>>

    @LongRunning
    @PUT("integrations/notion/database")
    suspend fun selectNotionDatabase(@Body request: SelectNotionDatabaseRequest): ApiEnvelope<NotionStatusDto>

    @LongRunning
    @POST("integrations/notion/sync")
    suspend fun syncNotion(): ApiEnvelope<NotionStatusDto>

    @DELETE("integrations/notion")
    suspend fun disconnectNotion(): ApiEnvelope<NotionStatusDto>

    @DELETE("users/me")
    suspend fun deleteAccount(): ApiEnvelope<Map<String, Boolean>>

    @PATCH("users/me")
    suspend fun updateProfile(@Body request: UpdateProfileRequest): ApiEnvelope<UserDto>

    // Tasks & Subtasks
    @GET("tasks")
    suspend fun getTasks(): ApiEnvelope<List<TaskDto>>

    @POST("tasks")
    suspend fun createTask(@Body request: CreateTaskRequest): ApiEnvelope<TaskDto>

    @PATCH("tasks/{id}")
    suspend fun updateTask(
        @Path("id") id: String,
        @Body request: UpdateTaskRequest
    ): ApiEnvelope<TaskDto>

    @DELETE("tasks/{id}")
    suspend fun deleteTask(@Path("id") id: String): ApiEnvelope<DeleteResultDto>

    @POST("tasks/{id}/subtasks")
    suspend fun createSubtask(
        @Path("id") taskId: String,
        @Body request: CreateSubtaskInputDto
    ): ApiEnvelope<SubtaskDto>

    @PATCH("tasks/{id}/subtasks/{subtaskId}")
    suspend fun updateSubtask(
        @Path("id") taskId: String,
        @Path("subtaskId") subtaskId: String,
        @Body request: UpdateSubtaskRequest
    ): ApiEnvelope<SubtaskDto>

    @DELETE("tasks/{id}/subtasks/{subtaskId}")
    suspend fun deleteSubtask(
        @Path("id") taskId: String,
        @Path("subtaskId") subtaskId: String
    ): ApiEnvelope<DeleteResultDto>

    // Events & Categories
    @GET("events/categories")
    suspend fun getCategories(): ApiEnvelope<List<EventCategoryDto>>

    @POST("events/categories")
    suspend fun createCategory(@Body request: CreateCategoryRequest): ApiEnvelope<EventCategoryDto>

    @GET("events")
    suspend fun getEvents(): ApiEnvelope<List<EventDto>>

    @POST("events")
    suspend fun createEvent(@Body request: CreateEventRequest): ApiEnvelope<EventDto>

    @PATCH("events/{id}")
    suspend fun updateEvent(
        @Path("id") id: String,
        @Body request: UpdateEventRequest
    ): ApiEnvelope<EventDto>

    @DELETE("events/{id}")
    suspend fun deleteEvent(@Path("id") id: String): ApiEnvelope<DeleteResultDto>

    // Reminders
    @GET("reminders")
    suspend fun getReminders(): ApiEnvelope<List<ReminderDto>>

    @POST("reminders")
    suspend fun createReminder(@Body request: CreateReminderRequest): ApiEnvelope<ReminderDto>

    @PATCH("reminders/{id}")
    suspend fun updateReminder(
        @Path("id") id: String,
        @Body request: UpdateReminderRequest
    ): ApiEnvelope<ReminderDto>

    @DELETE("reminders/{id}")
    suspend fun deleteReminder(@Path("id") id: String): ApiEnvelope<DeleteResultDto>
}

/** Marks a call that may take up to ~90 s (AI work); see the timeout interceptor in NetworkModule. */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class LongRunning
