package com.dailymind.app.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Due dates in one consistent style, written to follow "Due": "today, 3:00 PM", "tomorrow",
 * "23 Dec, 5:00 PM", "28 Dec".
 *
 * Tasks with only a date (no time) are stored as due at 23:59 local, so that time is never
 * shown: "28 Dec", not "28 Dec, 11:59 PM".
 */
object DueLabels {
    private val dayFormat = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val timeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

    fun isDateOnly(epochMs: Long, zone: ZoneId): Boolean =
        Instant.ofEpochMilli(epochMs).atZone(zone).let { it.hour == 23 && it.minute == 59 }

    fun format(epochMs: Long, zone: ZoneId, today: LocalDate = LocalDate.now(zone)): String {
        val at = Instant.ofEpochMilli(epochMs).atZone(zone)
        val day = when (at.toLocalDate()) {
            today -> "today"
            today.plusDays(1) -> "tomorrow"
            today.minusDays(1) -> "yesterday"
            else -> at.format(dayFormat)
        }
        return if (isDateOnly(epochMs, zone)) day else "$day, ${at.format(timeFormat)}"
    }
}
