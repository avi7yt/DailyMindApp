package com.dailymind.app.core.network

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface DailyMindApiService {

    @POST("auth/dev-session")
    suspend fun createDevSession(@Body request: DevAuthRequest): ApiEnvelope<AuthSessionDto>

    @POST("auth/google")
    suspend fun authenticateWithGoogle(@Body request: GoogleAuthRequest): ApiEnvelope<AuthSessionDto>

    @POST("auth/refresh")
    suspend fun refreshToken(@Body request: RefreshTokenRequest): ApiEnvelope<AuthSessionDto>

    @POST("auth/logout")
    suspend fun logout(): ApiEnvelope<Map<String, Boolean>>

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
