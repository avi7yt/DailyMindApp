package com.dailymind.app.core.profile

import android.content.Context
import android.net.Uri
import com.dailymind.app.core.database.DailyMindDao
import com.dailymind.app.core.datastore.AppPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Writes everything DailyMind stores on this device to a JSON file the user picked. */
@Singleton
class DataExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: DailyMindDao,
    private val preferencesRepository: AppPreferencesRepository
) {
    private val json = Json { prettyPrint = true }

    suspend fun exportTo(target: Uri) = withContext(Dispatchers.IO) {
        val text = json.encodeToString(JsonObject.serializer(), buildSnapshot())
        val stream = context.contentResolver.openOutputStream(target, "wt") ?: error("Can't open file")
        stream.use { it.write(text.toByteArray()) }
    }

    private suspend fun buildSnapshot(): JsonObject {
        val prefs = preferencesRepository.preferencesFlow.first()
        val tasks = dao.observeTasksWithRelations().first()
        val events = dao.observeEventsWithReminders().first()
        val categories = dao.observeEventCategories().first()
        return buildJsonObject {
            put("exportedAt", Instant.now().toString())
            putJsonObject("profile") {
                put("name", prefs.fullName)
                put("email", prefs.email)
                put("role", prefs.role.displayName)
                put("timezone", prefs.timezone)
            }
            putJsonArray("tasks") {
                tasks.forEach { t ->
                    add(buildJsonObject {
                        put("id", t.task.id)
                        put("title", t.task.title)
                        put("description", t.task.description)
                        put("status", t.task.status.name)
                        put("priority", t.task.priority.name)
                        put("category", t.task.category)
                        put("dueAt", t.task.dueAtEpochMs?.iso())
                        put("completedAt", t.task.completedAtEpochMs?.iso())
                        put("createdAt", t.task.createdAtEpochMs.iso())
                        putJsonArray("subtasks") {
                            t.subtasks.filter { it.deletedAtEpochMs == null }.forEach { s ->
                                add(buildJsonObject {
                                    put("title", s.title)
                                    put("completed", s.isCompleted)
                                })
                            }
                        }
                        putJsonArray("reminders") {
                            t.reminders.filter { it.deletedAtEpochMs == null }.forEach { r ->
                                add(buildJsonObject {
                                    put("remindAt", r.remindAtEpochMs.iso())
                                    put("status", r.status.name)
                                })
                            }
                        }
                    })
                }
            }
            putJsonArray("events") {
                events.forEach { e ->
                    add(buildJsonObject {
                        put("id", e.event.id)
                        put("title", e.event.title)
                        put("description", e.event.description)
                        put("location", e.event.location)
                        put("category", e.event.categoryName)
                        put("startsAt", e.event.startsAtEpochMs.iso())
                        put("endsAt", e.event.endsAtEpochMs.iso())
                        put("allDay", e.event.isAllDay)
                        put("timezone", e.event.timezone)
                        putJsonArray("reminders") {
                            e.reminders.filter { it.deletedAtEpochMs == null }.forEach { r ->
                                add(buildJsonObject {
                                    put("remindAt", r.remindAtEpochMs.iso())
                                    put("status", r.status.name)
                                })
                            }
                        }
                    })
                }
            }
            putJsonArray("eventCategories") {
                categories.forEach { c ->
                    add(buildJsonObject {
                        put("name", c.name)
                        put("color", c.colorHex)
                    })
                }
            }
        }
    }

    private fun Long.iso(): String = Instant.ofEpochMilli(this).toString()
}
