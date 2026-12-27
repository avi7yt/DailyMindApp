package com.dailymind.app.core.model

import com.dailymind.app.core.profile.SupportedIntegration

enum class WorkUrgency(val label: String) {
    OVERDUE("Overdue"),
    TODAY("Today"),
    UPCOMING("Upcoming")
}

/**
 * Cross-application provenance attached to any captured or synced item.
 * Fields stay nullable until a real integration supplies them.
 */
data class SourceReference(
    val application: String,
    val sourceTitle: String? = null,
    val originalUrl: String? = null,
    val lastSyncedLabel: String? = null,
    val syncStatus: String? = null
)

enum class IntegrationConnectionState(val label: String) {
    CONNECTED("Connected"),
    NOT_CONNECTED("Not connected"),
    SYNCING("Syncing"),
    NEEDS_ATTENTION("Needs attention")
}

data class IntegrationItem(
    val integration: SupportedIntegration,
    val state: IntegrationConnectionState,
    val detail: String,
    val isRecommended: Boolean
) {
    val id: String get() = integration.id
    val name: String get() = integration.displayName
}

data class WorkItem(
    val id: String,
    val title: String,
    val dueLabel: String,
    val priorityLabel: String,
    val statusLabel: String,
    val category: String,
    /** True when [category] is a stand-in label ("Work") because the task has none. */
    val categoryIsPlaceholder: Boolean = false,
    val urgency: WorkUrgency,
    val isProjectRisk: Boolean = false,
    val source: SourceReference? = null,
    /** Due time for the postmark; null for demo items and tasks without a due date. */
    val dueAtEpochMs: Long? = null
)

data class CalendarScheduleItem(
    val id: String,
    val title: String,
    val timeLabel: String,
    val dayGroup: String,
    val location: String? = null,
    val category: String,
    /** True when [category] is a stand-in label ("Event") because the event has none. */
    val categoryIsPlaceholder: Boolean = false,
    val isDeadlineMarker: Boolean = false,
    val source: SourceReference? = null,
    /** Start time for the postmark; null for demo items. */
    val startsAtEpochMs: Long? = null,
    val isAllDay: Boolean = false
)

enum class InboxReviewState(val label: String) {
    PENDING_REVIEW("Needs review"),
    APPROVED("Approved"),
    SAVED_FOR_LATER("Saved")
}

data class CapturedInboxItem(
    val id: String,
    val title: String,
    val summary: String,
    val extractedAction: String,
    val timeLabel: String,
    val confidencePercent: Int,
    val reviewState: InboxReviewState,
    val source: SourceReference
)
