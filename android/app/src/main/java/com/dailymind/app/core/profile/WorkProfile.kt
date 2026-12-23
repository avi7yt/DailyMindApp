package com.dailymind.app.core.profile

/**
 * A person's primary work context. This is deliberately a profile preference, not a
 * permission or an authorization role. Access to connected data must always be decided
 * by the integration that supplied it.
 */
enum class UserRole(
    val tag: String,
    val displayName: String,
    val shortDescription: String,
    val focusLabel: String,
    val organizationLabel: String
) {
    STUDENT(
        tag = "college_student",
        displayName = "Student",
        shortDescription = "Classes, assignments, exams, and project deadlines",
        focusLabel = "Academic priorities",
        organizationLabel = "College / institution"
    ),
    FREELANCER(
        tag = "freelancer",
        displayName = "Freelancer",
        shortDescription = "Client deliverables, responses, meetings, and invoices",
        focusLabel = "Client work",
        organizationLabel = "Studio / business"
    ),
    STARTUP_FOUNDER(
        tag = "startup_founder",
        displayName = "Startup Founder",
        shortDescription = "Milestones, critical decisions, blockers, and team commitments",
        focusLabel = "Company priorities",
        organizationLabel = "Company"
    ),
    PROFESSIONAL(
        tag = "professional",
        displayName = "Employee / Professional",
        shortDescription = "Assigned work, approvals, meetings, and follow-ups",
        focusLabel = "Work priorities",
        organizationLabel = "Organization"
    ),
    TEAM_MANAGER(
        tag = "team_manager",
        displayName = "Team Manager",
        shortDescription = "Team workload, delayed deliverables, milestones, and risks",
        focusLabel = "Team delivery",
        organizationLabel = "Organization"
    );

    companion object {
        fun fromTag(value: String?): UserRole = entries.firstOrNull { it.tag == value } ?: STUDENT
    }
}

/** Dashboard modules are persisted by id so new modules can be added safely later. */
enum class DashboardSection(val id: String, val label: String) {
    BRIEFING("briefing", "Daily briefing"),
    PRIORITIES("priorities", "Priority overview"),
    SCHEDULE("schedule", "Today's schedule"),
    RECENT_INFORMATION("recent_information", "Recent information"),
    INTEGRATIONS("integrations", "Connected applications");

    companion object {
        fun fromId(value: String): DashboardSection? = entries.firstOrNull { it.id == value }
    }
}

enum class InformationCategory(val id: String, val label: String) {
    DEADLINES("deadlines", "Deadlines"),
    MEETINGS("meetings", "Meetings & classes"),
    COMMITMENTS("commitments", "Team & client commitments"),
    APPROVALS("approvals", "Approvals & decisions"),
    ANNOUNCEMENTS("announcements", "Notices & updates"),
    FINANCE("finance", "Invoices & fees");

    companion object {
        fun fromId(value: String): InformationCategory? = entries.firstOrNull { it.id == value }
    }
}

enum class SupportedIntegration(
    val id: String,
    val displayName: String,
    val capabilitySummary: String
) {
    NOTION("notion", "Notion", "Project docs, deliverables, and specs"),
    SLACK("slack", "Slack", "Channel commitments, blockers, and mentions"),
    GMAIL("gmail", "Gmail", "Client threads, approvals, and notices"),
    GOOGLE_CALENDAR("calendar", "Google Calendar", "Meetings, lectures, and milestones"),
    TRELLO("trello", "Trello", "Board cards and due dates"),
    LINEAR("linear", "Linear", "Issues, sprint milestones, and delivery risks");
}

data class NotificationPreferences(
    val dailyBriefingEnabled: Boolean = true,
    val deadlineAlertsEnabled: Boolean = true,
    val hideSensitiveLockScreen: Boolean = false,
    val newTasksFoundEnabled: Boolean = true
)

/**
 * A role supplies sensible defaults, while the stored ordered section ids and preferred
 * categories represent lightweight customization. Work data never belongs to this
 * configuration, so changing role cannot delete a person's tasks, events, or connected content.
 */
data class DashboardConfiguration(
    val role: UserRole,
    val sectionOrder: List<DashboardSection>,
    val priorityLabels: List<String>,
    val preferredCategories: List<InformationCategory>,
    val recommendedIntegrations: List<SupportedIntegration>
) {
    val visibleSections: List<DashboardSection>
        get() = sectionOrder
}

object RoleDashboardDefaults {
    fun forRole(role: UserRole): DashboardConfiguration = DashboardConfiguration(
        role = role,
        sectionOrder = when (role) {
            UserRole.STUDENT -> listOf(
                DashboardSection.BRIEFING,
                DashboardSection.PRIORITIES,
                DashboardSection.SCHEDULE,
                DashboardSection.RECENT_INFORMATION,
                DashboardSection.INTEGRATIONS
            )
            UserRole.FREELANCER -> listOf(
                DashboardSection.BRIEFING,
                DashboardSection.PRIORITIES,
                DashboardSection.SCHEDULE,
                DashboardSection.INTEGRATIONS,
                DashboardSection.RECENT_INFORMATION
            )
            UserRole.STARTUP_FOUNDER, UserRole.TEAM_MANAGER -> listOf(
                DashboardSection.BRIEFING,
                DashboardSection.PRIORITIES,
                DashboardSection.RECENT_INFORMATION,
                DashboardSection.SCHEDULE,
                DashboardSection.INTEGRATIONS
            )
            UserRole.PROFESSIONAL -> listOf(
                DashboardSection.BRIEFING,
                DashboardSection.PRIORITIES,
                DashboardSection.SCHEDULE,
                DashboardSection.RECENT_INFORMATION,
                DashboardSection.INTEGRATIONS
            )
        },
        priorityLabels = when (role) {
            UserRole.STUDENT -> listOf("Needs attention", "Today", "Upcoming")
            UserRole.FREELANCER -> listOf("Client attention", "Today", "Upcoming")
            UserRole.STARTUP_FOUNDER -> listOf("Critical decisions", "This week", "Upcoming")
            UserRole.PROFESSIONAL -> listOf("Needs attention", "Today", "Upcoming")
            UserRole.TEAM_MANAGER -> listOf("Delivery risks", "Team commitments", "Upcoming")
        },
        preferredCategories = when (role) {
            UserRole.STUDENT -> listOf(
                InformationCategory.DEADLINES,
                InformationCategory.MEETINGS,
                InformationCategory.ANNOUNCEMENTS
            )
            UserRole.FREELANCER -> listOf(
                InformationCategory.DEADLINES,
                InformationCategory.COMMITMENTS,
                InformationCategory.MEETINGS,
                InformationCategory.FINANCE
            )
            UserRole.STARTUP_FOUNDER -> listOf(
                InformationCategory.APPROVALS,
                InformationCategory.COMMITMENTS,
                InformationCategory.DEADLINES,
                InformationCategory.MEETINGS
            )
            UserRole.PROFESSIONAL -> listOf(
                InformationCategory.DEADLINES,
                InformationCategory.APPROVALS,
                InformationCategory.MEETINGS,
                InformationCategory.COMMITMENTS
            )
            UserRole.TEAM_MANAGER -> listOf(
                InformationCategory.COMMITMENTS,
                InformationCategory.DEADLINES,
                InformationCategory.APPROVALS,
                InformationCategory.MEETINGS
            )
        },
        recommendedIntegrations = when (role) {
            UserRole.STUDENT -> listOf(
                SupportedIntegration.GOOGLE_CALENDAR,
                SupportedIntegration.NOTION,
                SupportedIntegration.GMAIL,
                SupportedIntegration.TRELLO,
                SupportedIntegration.SLACK,
                SupportedIntegration.LINEAR
            )
            UserRole.FREELANCER -> listOf(
                SupportedIntegration.GMAIL,
                SupportedIntegration.NOTION,
                SupportedIntegration.GOOGLE_CALENDAR,
                SupportedIntegration.SLACK,
                SupportedIntegration.TRELLO,
                SupportedIntegration.LINEAR
            )
            UserRole.STARTUP_FOUNDER -> listOf(
                SupportedIntegration.SLACK,
                SupportedIntegration.LINEAR,
                SupportedIntegration.NOTION,
                SupportedIntegration.GMAIL,
                SupportedIntegration.GOOGLE_CALENDAR,
                SupportedIntegration.TRELLO
            )
            UserRole.PROFESSIONAL -> listOf(
                SupportedIntegration.SLACK,
                SupportedIntegration.GMAIL,
                SupportedIntegration.GOOGLE_CALENDAR,
                SupportedIntegration.NOTION,
                SupportedIntegration.LINEAR,
                SupportedIntegration.TRELLO
            )
            UserRole.TEAM_MANAGER -> listOf(
                SupportedIntegration.LINEAR,
                SupportedIntegration.SLACK,
                SupportedIntegration.NOTION,
                SupportedIntegration.GOOGLE_CALENDAR,
                SupportedIntegration.TRELLO,
                SupportedIntegration.GMAIL
            )
        }
    )

    fun fromStoredPreferences(
        role: UserRole,
        rawSectionOrder: String,
        rawCategoryOrder: String
    ): DashboardConfiguration {
        val default = forRole(role)
        val savedSections = if (rawSectionOrder.isBlank()) {
            emptyList()
        } else {
            rawSectionOrder.split(',').mapNotNull(DashboardSection::fromId).distinct()
        }
        val savedCategories = if (rawCategoryOrder.isBlank()) {
            emptyList()
        } else {
            rawCategoryOrder.split(',').mapNotNull(InformationCategory::fromId).distinct()
        }

        return default.copy(
            sectionOrder = savedSections.ifEmpty { default.sectionOrder },
            preferredCategories = savedCategories.ifEmpty { default.preferredCategories }
        )
    }

    fun encodeOrder(sections: List<DashboardSection>): String =
        sections.distinct().joinToString(separator = ",") { it.id }

    fun encodeCategories(categories: List<InformationCategory>): String =
        categories.distinct().joinToString(separator = ",") { it.id }
}

/**
 * Category suggestions per role, so a new user sees relevant choices first. They are only
 * suggestions: nothing is created until the user picks one, and the user's own categories
 * always come before these.
 */
object RoleCategoryDefaults {
    fun taskCategories(role: UserRole): List<String> = when (role) {
        UserRole.STUDENT -> listOf("Assignments", "Exams", "Projects", "Personal")
        UserRole.FREELANCER -> listOf("Client work", "Invoices", "Proposals", "Admin")
        UserRole.STARTUP_FOUNDER -> listOf("Product", "Hiring", "Fundraising", "Operations")
        UserRole.PROFESSIONAL -> listOf("Work", "Follow-ups", "Reviews", "Personal")
        UserRole.TEAM_MANAGER -> listOf("Team", "Approvals", "Reports", "Hiring")
    }

    fun eventCategories(role: UserRole): List<String> = when (role) {
        UserRole.STUDENT -> listOf("Classes", "Exams", "Labs", "Clubs")
        UserRole.FREELANCER -> listOf("Client calls", "Deadlines", "Meetings")
        UserRole.STARTUP_FOUNDER -> listOf("Investor meetings", "Team syncs", "Demos")
        UserRole.PROFESSIONAL -> listOf("Meetings", "1:1s", "Training")
        UserRole.TEAM_MANAGER -> listOf("1:1s", "Team meetings", "Reviews")
    }

    /**
     * The user's own categories first (most used first, as given), then the role's suggestions
     * that aren't already there (case-insensitive), up to [limit].
     */
    fun merge(own: List<String>, roleDefaults: List<String>, limit: Int = 8): List<String> {
        val seen = mutableSetOf<String>()
        return (own + roleDefaults)
            .map(String::trim)
            .filter { it.isNotEmpty() && seen.add(it.lowercase()) }
            .take(limit)
    }
}
