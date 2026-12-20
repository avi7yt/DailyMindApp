package com.dailymind.app.core.demo

import com.dailymind.app.BuildConfig
import com.dailymind.app.core.model.CalendarScheduleItem
import com.dailymind.app.core.model.CapturedInboxItem
import com.dailymind.app.core.model.InboxReviewState
import com.dailymind.app.core.model.IntegrationConnectionState
import com.dailymind.app.core.model.IntegrationItem
import com.dailymind.app.core.model.SourceReference
import com.dailymind.app.core.model.WorkItem
import com.dailymind.app.core.model.WorkUrgency
import com.dailymind.app.core.profile.DashboardConfiguration
import com.dailymind.app.core.profile.UserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Explicit debug-only demo toggle shared across Today, Work, Calendar, Inbox, and Assistant.
 * Release builds always remain false so production never injects sample items.
 */
@Singleton
class DemoModeController @Inject constructor() {
    private val _isEnabled = MutableStateFlow(false)
    val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    fun toggle() {
        if (!BuildConfig.DEBUG) return
        _isEnabled.update { !it }
    }
}

object RoleDemoCatalog {

    fun integrationsFor(configuration: DashboardConfiguration): List<IntegrationItem> =
        configuration.recommendedIntegrations.mapIndexed { index, integration ->
            IntegrationItem(
                integration = integration,
                state = IntegrationConnectionState.NOT_CONNECTED,
                detail = if (index < 3) {
                    "Recommended for ${configuration.role.displayName} · ${integration.capabilitySummary}"
                } else {
                    integration.capabilitySummary
                },
                isRecommended = index < 3
            )
        }

    fun workItemsFor(role: UserRole): List<WorkItem> = when (role) {
        UserRole.STUDENT -> listOf(
            work("st-1", "Operating Systems Lab Report", "Overdue · Yesterday", "Urgent", "Needs attention", "Academics", WorkUrgency.OVERDUE, false, "Manual"),
            work("st-2", "Prepare Capstone Project Sync", "Today · 4:30 PM", "High", "In progress", "Projects", WorkUrgency.TODAY, false, "Manual"),
            work("st-3", "Database Systems Assignment", "Due 23 Dec", "High", "Not started", "Academics", WorkUrgency.UPCOMING, false, "Notion", "Database Systems"),
            work("st-4", "Exam registration confirmation", "Due 26 Dec", "Medium", "Pending check", "Announcements", WorkUrgency.UPCOMING, false, "Gmail", "Registrar Office Notice")
        )
        UserRole.FREELANCER -> listOf(
            work("fl-1", "Website redesign delivery", "Due tomorrow", "Urgent", "In progress", "Deliverables", WorkUrgency.TODAY, true, "Notion", "Acme website scope"),
            work("fl-2", "Reply to Morgan's revision request", "Waiting since yesterday", "High", "Needs reply", "Client response", WorkUrgency.OVERDUE, false, "Gmail", "Morgan — homepage revisions"),
            work("fl-3", "Send December invoice", "Due 23 Dec", "Medium", "Not started", "Invoices", WorkUrgency.UPCOMING, false, "Manual"),
            work("fl-4", "Finalize mobile prototype feedback", "Due 24 Dec", "High", "In review", "Deliverables", WorkUrgency.UPCOMING, false, "Slack", "#acme-design")
        )
        UserRole.STARTUP_FOUNDER -> listOf(
            work("sf-1", "Confirm beta launch scope", "Due today", "Urgent", "Decision needed", "Product", WorkUrgency.TODAY, true, "Linear", "Beta launch milestone"),
            work("sf-2", "Review onboarding funnel blocker", "Updated 2h ago", "High", "Blocked", "Blockers", WorkUrgency.OVERDUE, true, "Slack", "#growth — onboarding blocker"),
            work("sf-3", "Approve Q1 hiring plan", "Due Friday", "High", "Pending approval", "Operations", WorkUrgency.UPCOMING, false, "Notion", "Q1 operating plan"),
            work("sf-4", "Follow up on seed partner deck", "Due Monday", "Medium", "Follow-up", "Commitments", WorkUrgency.UPCOMING, false, "Gmail", "Partner intro thread")
        )
        UserRole.PROFESSIONAL -> listOf(
            work("pr-1", "Approve design handoff", "Due today · 2:00 PM", "High", "Pending approval", "Approvals", WorkUrgency.TODAY, false, "Notion", "Mobile handoff"),
            work("pr-2", "Share project status update", "Due today", "High", "In progress", "Commitments", WorkUrgency.TODAY, false, "Slack", "#project-alpha"),
            work("pr-3", "Complete quarterly review", "Due Friday", "Medium", "Not started", "Work", WorkUrgency.UPCOMING, false, "Manual"),
            work("pr-4", "Respond to security checklist thread", "Due Monday", "Medium", "Pending reply", "Email", WorkUrgency.UPCOMING, false, "Gmail", "Q4 Security Review")
        )
        UserRole.TEAM_MANAGER -> listOf(
            work("tm-1", "Resolve API delivery risk", "Overdue · Yesterday", "Urgent", "At risk", "Delivery risk", WorkUrgency.OVERDUE, true, "Linear", "API reliability milestone"),
            work("tm-2", "Confirm team sprint commitments", "Due today", "High", "Awaiting update", "Team", WorkUrgency.TODAY, false, "Slack", "#team-delivery"),
            work("tm-3", "Unblock QA release sign-off", "Due tomorrow", "High", "Pending decision", "Releases", WorkUrgency.TODAY, true, "Trello", "Release v2.4 Board"),
            work("tm-4", "Review next sprint capacity", "Due Friday", "Medium", "Not started", "Planning", WorkUrgency.UPCOMING, false, "Manual")
        )
    }

    fun scheduleFor(role: UserRole): List<CalendarScheduleItem> = when (role) {
        UserRole.STUDENT -> listOf(
            event("sc-1", "Database Systems Lecture", "10:30 AM – 11:30 AM", "Today", "Room CS-204", "Class", false, "Google Calendar"),
            event("sc-2", "Capstone Project Sync", "4:30 PM – 5:15 PM", "Today", "Google Meet", "Project", false, "Google Calendar"),
            event("sc-3", "Viva Examination", "10:00 AM – 12:00 PM", "Upcoming · 23 Dec", "Seminar Hall B", "Exam", true, "Manual")
        )
        UserRole.FREELANCER -> listOf(
            event("fl-s1", "Design review with Morgan", "2:00 PM – 2:45 PM", "Today", "Video call", "Client meeting", false, "Google Calendar"),
            event("fl-s2", "Acme Website Handoff", "5:00 PM", "Upcoming · Tomorrow", null, "Client deadline", true, "Notion")
        )
        UserRole.STARTUP_FOUNDER -> listOf(
            event("sf-s1", "Product launch check-in", "11:00 AM – 11:30 AM", "Today", "Google Meet", "Leadership", false, "Google Calendar"),
            event("sf-s2", "Pricing decision review", "4:00 PM – 4:30 PM", "Today", "Board room", "Decision", false, "Google Calendar"),
            event("sf-s3", "Beta Launch Milestone", "All day", "Upcoming · Friday", null, "Milestone", true, "Linear")
        )
        UserRole.PROFESSIONAL -> listOf(
            event("pr-s1", "Project Alpha planning", "1:30 PM – 2:00 PM", "Today", "Video call", "Meeting", false, "Google Calendar"),
            event("pr-s2", "Design Handoff Cutoff", "2:00 PM", "Today", null, "Deadline", true, "Notion")
        )
        UserRole.TEAM_MANAGER -> listOf(
            event("tm-s1", "Delivery health check-in", "3:00 PM – 3:30 PM", "Today", "Video call", "Team", false, "Google Calendar"),
            event("tm-s2", "Release v2.4 Go/No-Go", "11:00 AM – 11:30 AM", "Upcoming · Tomorrow", "Video call", "Milestone", true, "Google Calendar")
        )
    }

    fun inboxItemsFor(role: UserRole): List<CapturedInboxItem> = when (role) {
        UserRole.STUDENT -> listOf(
            inbox("in-1", "Assignment notice captured from PDF", "Database Systems submission moved to 23 December with viva prep guidelines.", "Create deadline: 23 Dec (94% confidence)", "35m ago", 94, InboxReviewState.PENDING_REVIEW, "Uploaded PDF", "CS302_Notice.pdf"),
            inbox("in-2", "Lab group message shared", "Team agreed to meet at 4:30 PM for Capstone sync.", "Schedule event: Today 4:30 PM", "2h ago", 89, InboxReviewState.APPROVED, "Share Intent", "Capstone Group")
        )
        UserRole.FREELANCER -> listOf(
            inbox("in-f1", "Client requested revised delivery date", "Morgan asked to review hero typography before final handoff tomorrow.", "Add deliverable check: Tomorrow", "1h ago", 91, InboxReviewState.PENDING_REVIEW, "Gmail", "Morgan — delivery timeline"),
            inbox("in-f2", "Invoice reminder note pasted", "Send December retainer invoice before 23 Dec.", "Create task: Send December invoice", "Yesterday", 88, InboxReviewState.SAVED_FOR_LATER, "Manual Paste", "Client notes")
        )
        UserRole.STARTUP_FOUNDER -> listOf(
            inbox("in-sf1", "Onboarding blocker raised in #growth", "Drop-off observed on step 2 OAuth redirect during beta testing.", "Flag blocker & review with team", "2h ago", 92, InboxReviewState.PENDING_REVIEW, "Slack", "#growth"),
            inbox("in-sf2", "Beta launch scope checklist", "Updated launch criteria shared in Notion product spec.", "Link to Beta launch milestone", "4h ago", 87, InboxReviewState.APPROVED, "Notion", "Beta Launch Spec")
        )
        UserRole.PROFESSIONAL -> listOf(
            inbox("in-pr1", "Project requirement updated", "Mobile handoff spec now requires accessibility sign-off before 2:00 PM.", "Add approval checklist item", "48m ago", 90, InboxReviewState.PENDING_REVIEW, "Notion", "Mobile project brief"),
            inbox("in-pr2", "Security review email forwarded", "Complete Q4 security checklist by Monday.", "Create task: Monday", "3h ago", 86, InboxReviewState.APPROVED, "Gmail", "Q4 Security Review")
        )
        UserRole.TEAM_MANAGER -> listOf(
            inbox("in-tm1", "Delivery estimate changed in Linear", "API reliability work item shifted 2 days past planned milestone.", "Surface delivery risk on Today", "28m ago", 95, InboxReviewState.PENDING_REVIEW, "Linear", "API reliability"),
            inbox("in-tm2", "QA sign-off thread in #team-delivery", "Release v2.4 awaits final approval tomorrow morning.", "Schedule check-in reminder", "2h ago", 88, InboxReviewState.APPROVED, "Slack", "#team-delivery")
        )
    }

    fun assistantPromptsFor(role: UserRole): List<String> = when (role) {
        UserRole.STUDENT -> listOf(
            "What assignments are overdue?",
            "What is my schedule today?",
            "What should I study next?"
        )
        UserRole.FREELANCER -> listOf(
            "Which client needs a reply?",
            "What deliverables are due this week?",
            "Summarize my upcoming meetings"
        )
        UserRole.STARTUP_FOUNDER -> listOf(
            "Which projects are at risk?",
            "What decisions need my attention?",
            "Summarize pending team commitments"
        )
        UserRole.PROFESSIONAL -> listOf(
            "What approvals are waiting on me?",
            "What is my workload today?",
            "Summarize unread captured updates"
        )
        UserRole.TEAM_MANAGER -> listOf(
            "Which deliverables are delayed?",
            "Summarize team commitments today",
            "What milestones are at risk?"
        )
    }

    private fun work(
        id: String,
        title: String,
        due: String,
        priority: String,
        status: String,
        category: String,
        urgency: WorkUrgency,
        isProjectRisk: Boolean,
        sourceApp: String,
        sourceTitle: String? = null
    ) = WorkItem(
        id = id,
        title = title,
        dueLabel = due,
        priorityLabel = priority,
        statusLabel = status,
        category = category,
        urgency = urgency,
        isProjectRisk = isProjectRisk,
        source = SourceReference(
            application = sourceApp,
            sourceTitle = sourceTitle,
            lastSyncedLabel = "Demo data"
        )
    )

    private fun event(
        id: String,
        title: String,
        time: String,
        dayGroup: String,
        location: String?,
        category: String,
        isDeadlineMarker: Boolean,
        sourceApp: String
    ) = CalendarScheduleItem(
        id = id,
        title = title,
        timeLabel = time,
        dayGroup = dayGroup,
        location = location,
        category = category,
        isDeadlineMarker = isDeadlineMarker,
        source = SourceReference(
            application = sourceApp,
            sourceTitle = title,
            lastSyncedLabel = "Demo data"
        )
    )

    private fun inbox(
        id: String,
        title: String,
        summary: String,
        extractedAction: String,
        time: String,
        confidencePercent: Int,
        reviewState: InboxReviewState,
        sourceApp: String,
        sourceTitle: String
    ) = CapturedInboxItem(
        id = id,
        title = title,
        summary = summary,
        extractedAction = extractedAction,
        timeLabel = time,
        confidencePercent = confidencePercent,
        reviewState = reviewState,
        source = SourceReference(
            application = sourceApp,
            sourceTitle = sourceTitle,
            lastSyncedLabel = "Demo data"
        )
    )
}
