package com.dailymind.app.feature.profile

import com.dailymind.app.core.database.EventEntity
import com.dailymind.app.core.database.EventStatusEntity
import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.profile.CategoryCount
import com.dailymind.app.feature.calendar.DayStatus
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/** What the month card counts. */
enum class MonthFilter(val label: String) {
    ALL("All"),
    TASKS("Tasks"),
    EVENTS("Events")
}

/** A Monday-to-Sunday week, clipped to its month, and how much was done in it. */
data class BestWeek(val start: LocalDate, val end: LocalDate, val done: Int)

/**
 * One month on Profile. Tasks count on their due day and events on their start day, the same as
 * the calendar; an event that has ended counts as done.
 */
data class MonthSummary(
    val month: YearMonth,
    val mix: DayStatus,
    val days: Map<LocalDate, DayStatus>,
    val bestWeek: BestWeek?,
    val topCategories: List<CategoryCount>
) {
    /** Items that still count: cancelling something is not failing it. */
    val counted: Int get() = mix.total - mix.cancelled

    /** Done share of the items that still count, as a whole percent; null when there are none. */
    val donePercent: Int? get() = if (counted == 0) null else Math.round(mix.done * 100f / counted)
}

data class MonthStats(
    val filter: MonthFilter = MonthFilter.ALL,
    /** Newest first; the first entry is the current month. */
    val months: List<MonthSummary> = emptyList()
) {
    /** "You're up 15 points on November", or null when there is nothing to compare. */
    val comparison: String?
        get() {
            val current = months.getOrNull(0)?.donePercent ?: return null
            val previous = months.getOrNull(1) ?: return null
            val before = previous.donePercent ?: return null
            val name = previous.month.month.name.lowercase().replaceFirstChar { it.uppercase() }
            return when {
                current > before -> "You're up ${current - before} points on $name"
                current < before -> "You're down ${before - current} points on $name"
                else -> "Level with $name"
            }
        }
}

object MonthStatsCalculator {

    fun compute(
        tasks: List<TaskEntity>,
        events: List<EventEntity>,
        now: ZonedDateTime,
        filter: MonthFilter = MonthFilter.ALL,
        monthCount: Int = 4
    ): MonthStats {
        val zone = now.zone
        val nowMs = now.toInstant().toEpochMilli()
        fun day(epochMs: Long) = Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()

        // (day, status, category) for every item the filter keeps.
        data class Item(val day: LocalDate, val status: DayStatus, val category: String?)

        val items = buildList {
            if (filter != MonthFilter.EVENTS) {
                tasks.filter { it.deletedAtEpochMs == null && it.dueAtEpochMs != null }.forEach {
                    add(Item(day(it.dueAtEpochMs!!), DayStatus.of(it.status), it.category))
                }
            }
            if (filter != MonthFilter.TASKS) {
                events.filter { it.deletedAtEpochMs == null }.forEach {
                    val state: EventStatusEntity = DayStatus.eventState(it.status, it.endsAtEpochMs, nowMs)
                    add(Item(day(it.startsAtEpochMs), DayStatus.of(state), it.categoryName))
                }
            }
        }

        val thisMonth = YearMonth.from(now)
        val months = (0 until monthCount).map { back ->
            val month = thisMonth.minusMonths(back.toLong())
            val inMonth = items.filter { YearMonth.from(it.day) == month }
            val days = inMonth.groupBy { it.day }.mapValues { (_, list) -> list.fold(DayStatus()) { acc, i -> acc + i.status } }
            MonthSummary(
                month = month,
                mix = days.values.fold(DayStatus(), DayStatus::plus),
                days = days,
                bestWeek = bestWeek(month, days),
                topCategories = inMonth
                    .filter { it.status.done > 0 }
                    .mapNotNull { it.category?.trim()?.takeIf(String::isNotEmpty) }
                    .groupingBy { it }
                    .eachCount()
                    .entries
                    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                    .take(3)
                    .map { CategoryCount(it.key, it.value) }
            )
        }
        return MonthStats(filter, months)
    }

    private fun bestWeek(month: YearMonth, days: Map<LocalDate, DayStatus>): BestWeek? {
        var weekStart = month.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        var best: BestWeek? = null
        while (!weekStart.isAfter(month.atEndOfMonth())) {
            val start = maxOf(weekStart, month.atDay(1))
            val end = minOf(weekStart.plusDays(6), month.atEndOfMonth())
            val done = generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }
                .sumOf { days[it]?.done ?: 0 }
            if (done > 0 && (best == null || done > best.done)) best = BestWeek(start, end, done)
            weekStart = weekStart.plusWeeks(1)
        }
        return best
    }
}
