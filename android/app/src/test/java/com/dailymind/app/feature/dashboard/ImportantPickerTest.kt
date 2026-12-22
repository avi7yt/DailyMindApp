package com.dailymind.app.feature.dashboard

import com.dailymind.app.core.model.SourceReference
import com.dailymind.app.core.model.WorkItem
import com.dailymind.app.core.model.WorkUrgency
import com.dailymind.app.core.network.ExtractionDto
import com.dailymind.app.core.network.InboxItemDto
import com.dailymind.app.core.notion.NotionTasks
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportantPickerTest {
    private val now = Instant.parse("2026-12-23T09:00:00Z").toEpochMilli()
    private val hour = 3_600_000L

    private fun task(id: String, dueInHours: Long?, urgency: WorkUrgency, fromNotion: Boolean = true) = WorkItem(
        id = id,
        title = "Task $id",
        dueLabel = "",
        priorityLabel = "Medium",
        statusLabel = "Open",
        category = "Work",
        urgency = urgency,
        source = if (fromNotion) SourceReference(application = NotionTasks.SOURCE_NAME, originalUrl = "https://notion.so/$id") else null,
        dueAtEpochMs = dueInHours?.let { now + it * hour }
    )

    private fun email(id: String, ageHours: Long, vararg extractions: ExtractionDto) = InboxItemDto(
        id = id,
        sourceType = "GMAIL",
        sourceLabel = "Subject $id",
        sender = "Sender $id",
        submittedAt = Instant.ofEpochMilli(now - ageHours * hour).toString(),
        extractions = extractions.toList()
    )

    private fun deadline(id: String, inHours: Long, status: String = "PENDING_REVIEW") = ExtractionDto(
        id = id,
        inboxItemId = "x",
        kind = "TASK",
        title = "Deadline $id",
        suggestedDate = Instant.ofEpochMilli(now + inHours * hour).toString(),
        reviewStatus = status
    )

    @Test
    fun ordersOverdueNotionThenEmailDeadlinesThenSoonNotionThenFreshEmail() {
        val picked = ImportantPicker.pick(
            tasks = listOf(task("soon", 30, WorkUrgency.UPCOMING), task("late", -5, WorkUrgency.OVERDUE)),
            inbox = listOf(email("fresh", 2), email("dated", 40, deadline("d1", 20))),
            nowMs = now
        )
        assertEquals(listOf("n-late", "e-d1", "n-soon", "m-fresh"), picked.map { it.key })
    }

    @Test
    fun skipsFarNotionTasksOwnTasksOldEmailAndHandledDeadlines() {
        val picked = ImportantPicker.pick(
            tasks = listOf(task("far", 24 * 7, WorkUrgency.UPCOMING), task("mine", -5, WorkUrgency.OVERDUE, fromNotion = false)),
            inbox = listOf(email("old", 30), email("done", 1, deadline("d2", 10, status = "APPROVED"))),
            nowMs = now
        )
        // "done" has no pending deadline, so it counts only as a fresh important email.
        assertEquals(listOf("m-done"), picked.map { it.key })
    }

    @Test
    fun capsAtFiveRows() {
        val tasks = (1..8).map { task("t$it", -it.toLong(), WorkUrgency.OVERDUE) }
        val picked = ImportantPicker.pick(tasks, emptyList(), now)
        assertEquals(ImportantPicker.MAX_ITEMS, picked.size)
        assertTrue(picked.all { it.source == ImportantSource.NOTION && it.urgent })
    }
}
