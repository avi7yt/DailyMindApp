package com.dailymind.app.core.time

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class DueLabelsTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 21)
    private fun at(day: Int, h: Int, m: Int) = ZonedDateTime.of(2026, 12, day, h, m, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `date-only due dates hide 11_59 PM`() {
        assertEquals("28 Dec", DueLabels.format(at(28, 23, 59), zone, today))
        assertEquals("today", DueLabels.format(at(21, 23, 59), zone, today))
        assertEquals("tomorrow", DueLabels.format(at(22, 23, 59), zone, today))
    }

    @Test
    fun `timed due dates keep the time`() {
        assertEquals("today, 3:00 PM", DueLabels.format(at(21, 15, 0), zone, today))
        assertEquals("yesterday, 5:30 PM", DueLabels.format(at(20, 17, 30), zone, today))
        assertEquals("28 Dec, 9:00 AM", DueLabels.format(at(28, 9, 0), zone, today))
    }
}
