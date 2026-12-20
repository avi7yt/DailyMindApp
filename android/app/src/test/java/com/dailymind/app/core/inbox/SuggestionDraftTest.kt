package com.dailymind.app.core.inbox

import com.dailymind.app.core.network.ExtractionDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class SuggestionDraftTest {
    private val zone = ZoneId.of("Asia/Kolkata")

    private fun dto(kind: String, start: String?, end: String? = null, allDay: Boolean = false) = ExtractionDto(
        id = "x", inboxItemId = "i", kind = kind, title = "Physics lab", suggestedDate = start,
        suggestedEndDate = end, isAllDay = allDay, isAmbiguous = true, ambiguityReason = "No year given"
    )

    @Test
    fun `timed event round-trips and keeps a custom end`() {
        // 10:00–12:00 IST on 22 Dec
        val original = dto("EVENT", "2026-12-22T04:30:00Z", "2026-12-22T06:30:00Z")
        val draft = SuggestionDraft.from(original, zone)
        assertEquals(LocalDate.of(2026, 12, 22), draft.date)
        assertEquals(LocalTime.of(10, 0), draft.time)
        assertEquals(LocalTime.of(12, 0), draft.endTime)

        val moved = draft.copy(date = LocalDate.of(2026, 12, 23), time = LocalTime.of(14, 0), endTime = LocalTime.of(15, 30))
            .applyTo(original, zone)
        assertEquals("2026-12-23T08:30:00Z", moved.suggestedDate)
        assertEquals("2026-12-23T10:00:00Z", moved.suggestedEndDate)
        assertFalse(moved.isAllDay)
        assertFalse(moved.isAmbiguous)
        assertNull(moved.ambiguityReason)
    }

    @Test
    fun `one-hour event has no explicit end and defaults to plus one hour`() {
        val original = dto("EVENT", "2026-12-22T04:30:00Z", "2026-12-22T05:30:00Z")
        val draft = SuggestionDraft.from(original, zone)
        assertNull(draft.endTime)
        assertEquals("2026-12-22T05:30:00Z", draft.applyTo(original, zone).suggestedEndDate)
    }

    @Test
    fun `date-only task stays due at 23_59 and gains a time when set`() {
        val original = dto("DEADLINE", "2026-12-25T18:29:00Z", allDay = true) // 23:59 IST
        val draft = SuggestionDraft.from(original, zone)
        assertNull(draft.time)
        assertEquals(LocalDate.of(2026, 12, 25), draft.date)
        assertEquals("2026-12-25T18:29:00Z", draft.applyTo(original, zone).suggestedDate)

        val timed = draft.copy(time = LocalTime.of(17, 0)).applyTo(original, zone)
        assertEquals("2026-12-25T11:30:00Z", timed.suggestedDate)
        assertFalse(timed.isAllDay)
    }

    @Test
    fun `task turned into an all-day event spans the whole day`() {
        val original = dto("TASK", "2026-12-25T18:29:00Z", allDay = true)
        val event = SuggestionDraft.from(original, zone).copy(kind = SuggestionKind.EVENT).applyTo(original, zone)
        assertEquals("EVENT", event.kind)
        assertTrue(event.isAllDay)
        assertEquals("2026-12-24T18:30:00Z", event.suggestedDate)
        assertEquals("2026-12-25T18:30:00Z", event.suggestedEndDate)
    }

    @Test
    fun `problems block adding`() {
        val draft = SuggestionDraft.from(dto("TASK", null), zone)
        assertNull(draft.problem)
        assertEquals("Add a title", draft.copy(title = " ").problem)
        assertEquals("Events need a date", draft.copy(kind = SuggestionKind.EVENT).problem)
        assertEquals("Reminders need a date and time", draft.copy(kind = SuggestionKind.REMINDER, date = LocalDate.now()).problem)
        assertEquals(
            "End time must be after the start",
            draft.copy(kind = SuggestionKind.EVENT, date = LocalDate.now(), time = LocalTime.of(10, 0), endTime = LocalTime.of(9, 0)).problem
        )
    }
}
