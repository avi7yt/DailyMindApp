package com.dailymind.app.core.assistant

import com.dailymind.app.core.network.AssistantActionDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId

class ActionDraftTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val task = AssistantActionDto(
        id = "a1", type = "CREATE_TASK", summary = "Add task", title = "Call bank",
        priority = "HIGH", dueAt = "2026-12-27T04:30:00Z"
    )
    private val event = AssistantActionDto(
        id = "a2", type = "CREATE_EVENT", summary = "Add event", title = "Standup",
        startsAt = "2026-12-27T04:30:00Z", endsAt = "2026-12-27T05:00:00Z", isAllDay = false
    )

    @Test
    fun `a new task opens as an editable task`() {
        val e = task.toEditable()!!
        assertEquals("TASK", e.kind)
        assertEquals("Call bank", e.title)
        assertEquals("HIGH", e.priority)
        assertEquals("2026-12-27T04:30:00Z", e.suggestedDate)
    }

    @Test
    fun `a new event opens with its start and end`() {
        val e = event.toEditable()!!
        assertEquals("EVENT", e.kind)
        assertEquals("2026-12-27T04:30:00Z", e.suggestedDate)
        assertEquals("2026-12-27T05:00:00Z", e.suggestedEndDate)
    }

    @Test
    fun `changes to existing items are not editable`() {
        assertNull(task.copy(type = "UPDATE_TASK").toEditable())
        assertNull(task.copy(type = "COMPLETE_TASK").toEditable())
    }

    @Test
    fun `edits come back on the same action`() {
        val edited = task.toEditable()!!.copy(title = "Call the bank", priority = "LOW", suggestedDate = "2026-12-28T05:30:00Z")
        val out = task.withEdits(edited, zone)
        assertEquals("a1", out.id)
        assertEquals("CREATE_TASK", out.type)
        assertEquals("Call the bank", out.title)
        assertEquals("LOW", out.priority)
        assertEquals("2026-12-28T05:30:00Z", out.dueAt)
        assertEquals("New task: Call the bank · Mon, 28 Dec, 11:00 AM", out.summary)
    }

    @Test
    fun `a task with no date stays undated`() {
        val out = task.withEdits(task.toEditable()!!.copy(suggestedDate = null), zone)
        assertNull(out.dueAt)
        assertEquals("New task: Call bank", out.summary)
    }

    @Test
    fun `a task turned into an event becomes a new event`() {
        val edited = task.toEditable()!!.copy(kind = "EVENT", suggestedEndDate = "2026-12-27T05:30:00Z", isAllDay = false)
        val out = task.withEdits(edited, zone)
        assertEquals("CREATE_EVENT", out.type)
        assertEquals("2026-12-27T04:30:00Z", out.startsAt)
        assertEquals("2026-12-27T05:30:00Z", out.endsAt)
        assertNull(out.dueAt)
        assertEquals("New event: Call bank · Sun, 27 Dec, 10:00 AM", out.summary)
    }

    @Test
    fun `an all-day event shows only the day`() {
        val edited = event.toEditable()!!.copy(suggestedDate = "2026-12-26T18:30:00Z", suggestedEndDate = "2026-12-27T18:30:00Z", isAllDay = true)
        val out = event.withEdits(edited, zone)
        assertEquals(true, out.isAllDay)
        assertEquals("New event: Standup · Sun, 27 Dec", out.summary)
    }
}
