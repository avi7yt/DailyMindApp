package com.dailymind.app.feature.dashboard

import com.dailymind.app.core.inbox.SuggestionKind
import com.dailymind.app.core.inbox.kindEnum
import com.dailymind.app.core.inbox.startMs
import com.dailymind.app.core.inbox.submittedAtMs
import com.dailymind.app.core.model.WorkItem
import com.dailymind.app.core.model.WorkUrgency
import com.dailymind.app.core.network.InboxItemDto
import com.dailymind.app.core.notion.NotionTasks

/**
 * Chooses what Today's "Important" section shows: only the few things that need the user now.
 * Order: overdue Notion tasks, email deadlines without a reminder yet, Notion tasks due within
 * two days, then important email that arrived in the last day.
 */
object ImportantPicker {
    const val MAX_ITEMS = 5
    private const val HOUR_MS = 60 * 60 * 1000L
    private const val NOTION_SOON_MS = 48 * HOUR_MS
    private const val FRESH_EMAIL_MS = 24 * HOUR_MS

    fun pick(tasks: List<WorkItem>, inbox: List<InboxItemDto>, nowMs: Long): List<ImportantItem> {
        val notion = tasks.filter { it.source?.application == NotionTasks.SOURCE_NAME }
        val notionOverdue = notion.filter { it.urgency == WorkUrgency.OVERDUE }
        val notionSoon = notion.filter {
            it.urgency != WorkUrgency.OVERDUE && it.dueAtEpochMs != null && it.dueAtEpochMs - nowMs <= NOTION_SOON_MS
        }
        val emails = inbox.filter { it.sourceType == "GMAIL" }

        // Email deadlines: dated suggestions not yet set as a reminder or dismissed, and not long past.
        val emailDeadlines = emails.flatMap { email ->
            email.extractions
                .filter { it.reviewStatus == "PENDING_REVIEW" }
                .filter { (it.startMs ?: Long.MAX_VALUE) > nowMs - 24 * HOUR_MS }
                .map { extraction -> email to extraction }
        }.sortedBy { (_, e) -> e.startMs ?: Long.MAX_VALUE }
        val withDeadline = emailDeadlines.map { it.first.id }.toSet()
        val freshEmails = emails
            .filter { it.id !in withDeadline && nowMs - it.submittedAtMs <= FRESH_EMAIL_MS }
            .sortedByDescending { it.submittedAtMs }

        val rows = buildList {
            notionOverdue.forEach { add(notionRow(it, overdue = true)) }
            emailDeadlines.forEach { (email, e) ->
                val due = e.startMs
                add(
                    ImportantItem(
                        key = "e-${e.id}",
                        source = ImportantSource.EMAIL,
                        title = e.title,
                        meta = listOfNotNull(
                            if (e.kindEnum == SuggestionKind.EVENT) "Event" else "Deadline",
                            "from ${email.sender ?: "email"}"
                        ).joinToString(" "),
                        dueAtEpochMs = due,
                        urgent = due != null && due - nowMs < 24 * HOUR_MS
                    )
                )
            }
            notionSoon.forEach { add(notionRow(it, overdue = false)) }
            freshEmails.forEach { email ->
                add(
                    ImportantItem(
                        key = "m-${email.id}",
                        source = ImportantSource.EMAIL,
                        title = email.sourceLabel.orEmpty().removePrefix("Gmail · ").ifBlank { "Email" },
                        meta = listOfNotNull(email.sender, email.summary?.takeIf { it.isNotBlank() }).joinToString(" · ")
                    )
                )
            }
        }
        return rows.distinctBy { it.key }.take(MAX_ITEMS)
    }

    private fun notionRow(task: WorkItem, overdue: Boolean) = ImportantItem(
        key = "n-${task.id}",
        source = ImportantSource.NOTION,
        title = task.title,
        meta = if (overdue) "Overdue · Notion" else "Notion",
        dueAtEpochMs = task.dueAtEpochMs,
        urgent = overdue || task.priorityLabel == "Urgent",
        url = task.source?.originalUrl
    )
}
