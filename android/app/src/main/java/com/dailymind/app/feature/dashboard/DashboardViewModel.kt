package com.dailymind.app.feature.dashboard

import com.dailymind.app.core.database.EventStatusEntity
import com.dailymind.app.core.inbox.InboxRepository
import com.dailymind.app.core.notion.NotionTasks
import com.dailymind.app.core.time.DueLabels
import com.dailymind.app.designsystem.component.initialsFor
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailymind.app.BuildConfig
import com.dailymind.app.core.database.EventWithReminders
import com.dailymind.app.core.database.TaskPriorityEntity
import com.dailymind.app.core.database.TaskStatusEntity
import com.dailymind.app.core.database.TaskWithRelations
import com.dailymind.app.core.datastore.AppPreferencesRepository
import com.dailymind.app.core.datastore.AppSessionPreferences
import com.dailymind.app.core.demo.DemoModeController
import com.dailymind.app.core.demo.RoleDemoCatalog
import com.dailymind.app.core.model.CalendarScheduleItem
import com.dailymind.app.core.model.CapturedInboxItem
import com.dailymind.app.core.model.IntegrationItem
import com.dailymind.app.core.model.SourceReference
import com.dailymind.app.core.model.WorkItem
import com.dailymind.app.core.model.WorkUrgency
import com.dailymind.app.core.profile.DashboardConfiguration
import com.dailymind.app.core.profile.RoleDashboardDefaults
import com.dailymind.app.core.profile.TodayProgress
import com.dailymind.app.core.profile.TodayProgressCalculator
import com.dailymind.app.core.profile.UserRole
import com.dailymind.app.data.repository.ProductivityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

data class DashboardBriefing(
    val headline: String,
    val summary: String,
    val isAiGenerated: Boolean,
    val explanation: String? = null
)

enum class ImportantSource { EMAIL, NOTION }

/** One row of Today's "Important" section: a deadline or an email that needs the user now. */
data class ImportantItem(
    val key: String,
    val source: ImportantSource,
    val title: String,
    val meta: String,
    val dueAtEpochMs: Long? = null,
    val urgent: Boolean = false,
    /** Notion: the page link, for "Open in Notion". */
    val url: String? = null
)

data class DashboardUiState(
    /** First load only (shows skeletons). */
    val isLoading: Boolean = false,
    /** Pull-to-refresh sync in progress (content stays visible). */
    val isRefreshing: Boolean = false,
    val greeting: String = "Good morning",
    val userName: String = "",
    /** Up to two initials for the profile avatar, e.g. "RK". */
    val userInitials: String = "",
    val userPhotoPath: String = "",
    val formattedDate: String = "",
    /** Today's title pieces: "Tuesday" over "22 December". */
    val weekdayLabel: String = "",
    val dateTitle: String = "",
    val timezone: String = "Asia/Kolkata",
    val institution: String = "",
    val configuration: DashboardConfiguration,
    val isDebugBuild: Boolean = BuildConfig.DEBUG,
    val isDemoModeEnabled: Boolean = false,
    /** True when the dashboard is populated from the sample catalog rather than the user's data. */
    val isShowingDemoData: Boolean = false,
    val briefing: DashboardBriefing? = null,
    val todayProgress: TodayProgress = TodayProgress(),
    val priorities: List<WorkItem> = emptyList(),
    val todaySchedule: List<CalendarScheduleItem> = emptyList(),
    val recentInformation: List<CapturedInboxItem> = emptyList(),
    val integrations: List<IntegrationItem> = emptyList(),
    /** At most a few things that need attention now: email deadlines, urgent Notion tasks, fresh important email. */
    val important: List<ImportantItem> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    /** The big heading: "3 tasks left today". */
    val heading: String = "",
    /** This week, Monday first, for the strip under the heading. */
    val week: List<WeekStripDay> = emptyList(),
    /** Set when the user picked another day on the strip; Today then shows that day's items. */
    val selectedDay: SelectedDayItems? = null
) {
    val role: UserRole get() = configuration.role

    /** One-line summary of the day for the greeting, e.g. "2 due today · 1 overdue · 3 events". */
    val daySummary: String
        get() {
            val overdue = priorities.count { it.urgency == WorkUrgency.OVERDUE }
            val dueToday = priorities.count { it.urgency == WorkUrgency.TODAY }
            val events = todaySchedule.size
            val parts = buildList {
                if (dueToday > 0) add("$dueToday due today")
                if (overdue > 0) add("$overdue overdue")
                if (events > 0) add(if (events == 1) "1 event" else "$events events")
            }
            return parts.joinToString(" · ").ifEmpty { "Nothing due today" }
        }
    /** Priorities that started in DailyMind; Notion tasks get their own section. */
    val ownPriorities: List<WorkItem>
        get() = priorities.filter { it.source?.application != NotionTasks.SOURCE_NAME }

    val hasWorkContent: Boolean
        get() = priorities.isNotEmpty() || todaySchedule.isNotEmpty() || recentInformation.isNotEmpty() || important.isNotEmpty()
}

/** Another day's tasks and events, picked on the week strip. */
data class SelectedDayItems(
    val date: LocalDate,
    /** "Tomorrow", "Yesterday" or "Sunday 3 January". */
    val title: String,
    val tasks: List<WorkItem>,
    val events: List<CalendarScheduleItem>
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    preferencesRepository: AppPreferencesRepository,
    private val productivityRepository: ProductivityRepository,
    private val demoModeController: DemoModeController,
    private val inboxRepository: InboxRepository
) : ViewModel() {

    private val isRefreshing = MutableStateFlow(false)
    /** The day picked on the week strip; null is today. */
    private val selectedDate = MutableStateFlow<LocalDate?>(null)

    val uiState: StateFlow<DashboardUiState> = combine(
        preferencesRepository.preferencesFlow,
        productivityRepository.observeTasks(),
        productivityRepository.observeEvents(),
        demoModeController.isEnabled,
        combine(isRefreshing, inboxRepository.items, selectedDate) { refreshing, inbox, day -> Triple(refreshing, inbox, day) }
    ) { preferences, tasks, events, isDemo, (refreshing, inbox, day) ->
        val state = buildUiState(preferences, tasks, events, isDemo, refreshing, day)
        if (state.isShowingDemoData) state
        else state.copy(important = ImportantPicker.pick(state.priorities, inbox, System.currentTimeMillis()))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState(
            isLoading = true,
            configuration = RoleDashboardDefaults.forRole(UserRole.STUDENT)
        )
    )

    init {
        // Quietly push anything saved offline and pull the latest server data when Today opens.
        // No loading state here: if the backend is unreachable the local data stays on screen.
        viewModelScope.launch {
            productivityRepository.syncWithBackend()
            loadInbox()
        }
    }

    /** Important email lives on the server; Today shows the latest list Inbox also uses. */
    private suspend fun loadInbox() {
        if (productivityRepository.hasBackendSession()) runCatching { inboxRepository.list() }
    }

    /** Shows [date]'s items on Today; picking today goes back to the normal view. */
    fun selectDay(date: LocalDate) {
        selectedDate.value = date
    }

    fun showToday() {
        selectedDate.value = null
    }

    fun refreshDashboard() {
        viewModelScope.launch {
            isRefreshing.value = true
            productivityRepository.syncWithBackend()
            loadInbox()
            isRefreshing.value = false
        }
    }

    /** Demo data is a debug-only visual test harness; production starts empty. */
    fun toggleDemoMode() {
        demoModeController.toggle()
    }

    private fun buildUiState(
        preferences: AppSessionPreferences,
        tasks: List<TaskWithRelations>,
        events: List<EventWithReminders>,
        isDemoMode: Boolean,
        refreshing: Boolean,
        pickedDay: LocalDate? = null
    ): DashboardUiState {
        val zone = runCatching { ZoneId.of(preferences.timezone.ifBlank { "Asia/Kolkata" }) }
            .getOrElse { ZoneId.of("Asia/Kolkata") }
        val now = ZonedDateTime.now(zone)
        val today = now.toLocalDate()
        val nowMs = now.toInstant().toEpochMilli()
        val role = preferences.role
        val configuration = preferences.dashboardConfiguration

        val progress = TodayProgressCalculator.compute(tasks.map { it.task }, now)
        val counts = TodayWeek.itemCounts(tasks.map { it.task }, events.map { it.event }, zone)
        val eventsToday = events.count { rel ->
            rel.event.status != EventStatusEntity.CANCELLED && today in TodayWeek.eventDays(rel.event, zone)
        }
        val shownDay = pickedDay?.takeIf { it != today }
        val base = DashboardUiState(
            isRefreshing = refreshing,
            greeting = greetingForHour(now.hour),
            userName = preferences.fullName.trim().substringBefore(" ").ifBlank { "there" },
            userInitials = initialsFor(preferences.fullName, preferences.email),
            userPhotoPath = preferences.photoPath,
            formattedDate = now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)),
            weekdayLabel = now.format(DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH)),
            dateTitle = now.format(DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)),
            timezone = zone.id,
            institution = preferences.institution,
            configuration = configuration,
            isDemoModeEnabled = isDemoMode,
            todayProgress = progress,
            heading = TodayWeek.heading(progress, eventsToday),
            week = TodayWeek.week(today, shownDay ?: today, counts),
            selectedDay = shownDay?.let { day -> dayItems(day, today, tasks, events, zone, nowMs) },
            integrations = RoleDemoCatalog.integrationsFor(configuration),
            today = today
        )

        val activeTasks = tasks.filter {
            it.task.status == TaskStatusEntity.TODO || it.task.status == TaskStatusEntity.IN_PROGRESS
        }
        // Cancelled events leave Today; done ones stay, marked "Done".
        val todayEvents = events.filter { rel ->
            if (rel.event.status == EventStatusEntity.CANCELLED) return@filter false
            val startDate = Instant.ofEpochMilli(rel.event.startsAtEpochMs).atZone(zone).toLocalDate()
            // Ends are exclusive: an all-day event ending at the next midnight doesn't cover that day.
            val endDate = Instant.ofEpochMilli(maxOf(rel.event.startsAtEpochMs, rel.event.endsAtEpochMs - 1)).atZone(zone).toLocalDate()
            !today.isBefore(startDate) && !today.isAfter(endDate)
        }

        if (activeTasks.isNotEmpty() || todayEvents.isNotEmpty()) {
            val mappedPriorities = mapLocalTasks(activeTasks, zone, today, nowMs)
            val mappedSchedule = mapLocalEvents(todayEvents, zone)
            val overdueCount = mappedPriorities.count { it.urgency == WorkUrgency.OVERDUE }
            val todayCount = mappedPriorities.count { it.urgency == WorkUrgency.TODAY }
            val upcomingCount = mappedPriorities.count { it.urgency == WorkUrgency.UPCOMING }

            return base.copy(
                briefing = DashboardBriefing(
                    headline = buildLiveHeadline(overdueCount, todayCount, mappedSchedule.size, upcomingCount),
                    summary = buildLiveSummary(mappedPriorities.firstOrNull(), mappedSchedule.firstOrNull()),
                    isAiGenerated = false,
                    explanation = "Made on your phone from your saved tasks and today's calendar."
                ),
                priorities = mappedPriorities,
                todaySchedule = mappedSchedule
            )
        }

        if (!isDemoMode) {
            return base.copy(
                briefing = DashboardBriefing(
                    headline = "Your ${role.focusLabel.lowercase(Locale.ENGLISH)} are ready to organize",
                    summary = emptyWorkspaceMessage(role),
                    isAiGenerated = false,
                    explanation = "Workspace status only (not an AI prediction). DailyMind generates briefings strictly from work you add or explicitly authorize."
                )
            )
        }

        return base.copy(
            isShowingDemoData = true,
            briefing = demoBriefing(role),
            priorities = RoleDemoCatalog.workItemsFor(role),
            todaySchedule = RoleDemoCatalog.scheduleFor(role).filter { it.dayGroup == "Today" },
            recentInformation = RoleDemoCatalog.inboxItemsFor(role)
        )
    }

    private fun dayItems(
        day: LocalDate,
        today: LocalDate,
        tasks: List<TaskWithRelations>,
        events: List<EventWithReminders>,
        zone: ZoneId,
        nowMs: Long
    ): SelectedDayItems {
        val dayTasks = tasks.filter { rel ->
            val due = rel.task.dueAtEpochMs ?: return@filter false
            rel.task.status != TaskStatusEntity.CANCELLED &&
                Instant.ofEpochMilli(due).atZone(zone).toLocalDate() == day
        }
        val dayEvents = events.filter { rel ->
            rel.event.status != EventStatusEntity.CANCELLED && day in TodayWeek.eventDays(rel.event, zone)
        }
        return SelectedDayItems(
            date = day,
            title = TodayWeek.dayTitle(day, today),
            // Open first, then by due time; finished ones last.
            tasks = mapLocalTasks(dayTasks, zone, today, nowMs).sortedWith(
                compareBy<WorkItem> { it.statusLabel == "Completed" }.thenBy { it.dueAtEpochMs ?: Long.MAX_VALUE }
            ),
            events = mapLocalEvents(dayEvents, zone).sortedBy { it.startsAtEpochMs ?: Long.MAX_VALUE }
        )
    }

    private fun mapLocalTasks(
        tasks: List<TaskWithRelations>,
        zone: ZoneId,
        today: LocalDate,
        nowMs: Long
    ): List<WorkItem> {
        return tasks.map { rel ->
            val task = rel.task
            val dueMs = task.dueAtEpochMs
            val urgency = when {
                dueMs != null && dueMs < nowMs -> WorkUrgency.OVERDUE
                dueMs != null && Instant.ofEpochMilli(dueMs).atZone(zone).toLocalDate() == today -> WorkUrgency.TODAY
                else -> WorkUrgency.UPCOMING
            }
            val dueLabel = dueMs?.let {
                val formatted = DueLabels.format(it, zone, today)
                if (urgency == WorkUrgency.OVERDUE) "Overdue · $formatted" else "Due $formatted"
            } ?: "No due date"

            WorkItem(
                id = task.id,
                title = task.title,
                dueLabel = dueLabel,
                priorityLabel = task.priority.name.lowercase().replaceFirstChar { it.uppercase() },
                statusLabel = when (task.status) {
                    TaskStatusEntity.TODO -> "Todo"
                    TaskStatusEntity.IN_PROGRESS -> "In progress"
                    TaskStatusEntity.COMPLETED -> "Completed"
                    TaskStatusEntity.CANCELLED -> "Cancelled"
                },
                category = task.category ?: "Work",
                categoryIsPlaceholder = task.category.isNullOrBlank(),
                urgency = urgency,
                isProjectRisk = urgency == WorkUrgency.OVERDUE && task.priority == TaskPriorityEntity.URGENT,
                source = if (NotionTasks.isFromNotion(task.description)) {
                    SourceReference(
                        application = NotionTasks.SOURCE_NAME,
                        originalUrl = NotionTasks.pageUrl(task.description)
                    )
                } else {
                    SourceReference(application = "DailyMind")
                },
                dueAtEpochMs = dueMs
            )
        }.sortedWith(
            compareBy<WorkItem> {
                when (it.urgency) {
                    WorkUrgency.OVERDUE -> 0
                    WorkUrgency.TODAY -> 1
                    WorkUrgency.UPCOMING -> 2
                }
            }.thenBy { it.priorityLabel != "Urgent" }
        )
    }

    private fun mapLocalEvents(
        events: List<EventWithReminders>,
        zone: ZoneId
    ): List<CalendarScheduleItem> {
        val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
        return events.map { rel ->
            val event = rel.event
            val startZdt = Instant.ofEpochMilli(event.startsAtEpochMs).atZone(zone)
            val endZdt = Instant.ofEpochMilli(event.endsAtEpochMs).atZone(zone)
            val time = if (event.isAllDay) {
                "All day"
            } else {
                "${startZdt.format(timeFmt)} – ${endZdt.format(timeFmt)}"
            }
            val timeLabel = if (event.status == EventStatusEntity.COMPLETED) "Done · $time" else time
            CalendarScheduleItem(
                id = event.id,
                title = event.title,
                timeLabel = timeLabel,
                dayGroup = "Today",
                location = event.location,
                category = event.categoryName ?: "Event",
                categoryIsPlaceholder = event.categoryName.isNullOrBlank(),
                source = SourceReference(application = "DailyMind"),
                startsAtEpochMs = event.startsAtEpochMs,
                isAllDay = event.isAllDay
            )
        }
    }

    private fun buildLiveHeadline(overdue: Int, dueToday: Int, eventsToday: Int, upcoming: Int): String = when {
        overdue > 0 -> if (overdue == 1) "1 overdue task needs your attention" else "$overdue overdue tasks need your attention"
        dueToday > 0 && eventsToday > 0 -> "${plural(dueToday, "task")} due and ${plural(eventsToday, "event")} today"
        dueToday > 0 -> "${plural(dueToday, "task")} due today"
        eventsToday > 0 -> "${plural(eventsToday, "event")} today"
        upcoming > 0 -> "Nothing due today · ${plural(upcoming, "task")} coming up"
        else -> "Nothing due today"
    }

    private fun plural(count: Int, noun: String) = if (count == 1) "1 $noun" else "$count ${noun}s"

    private fun buildLiveSummary(topTask: WorkItem?, nextEvent: CalendarScheduleItem?): String = buildString {
        if (topTask != null) {
            append("Top priority: ${topTask.title} (${topTask.dueLabel}).")
        }
        if (nextEvent != null) {
            if (isNotEmpty()) append(" ")
            append("On your schedule: ${nextEvent.title} (${nextEvent.timeLabel}).")
        }
    }.ifBlank { "Your schedule and work items are up to date." }

    private fun emptyWorkspaceMessage(role: UserRole): String = when (role) {
        UserRole.STUDENT -> "Add an assignment, class, or notice to see today's academic priorities here."
        UserRole.FREELANCER -> "Add a deliverable, meeting, or client note to build your focused day."
        UserRole.STARTUP_FOUNDER -> "Add a commitment or connect an approved source when integrations become available."
        UserRole.PROFESSIONAL -> "Add assigned work, meetings, or approved information to organize your day."
        UserRole.TEAM_MANAGER -> "Add team commitments or project updates to surface delivery risks here."
    }

    private fun demoBriefing(role: UserRole): DashboardBriefing = when (role) {
        UserRole.STUDENT -> DashboardBriefing(
            headline = "Focus on your Operating Systems Lab Report first.",
            summary = "Your Database Systems lecture is approaching, and Capstone Project Sync is scheduled for 4:30 PM.",
            isAiGenerated = true,
            explanation = "Demo AI suggestion prioritizing 1 overdue assignment alongside today's scheduled events."
        )
        UserRole.FREELANCER -> DashboardBriefing(
            headline = "Your website delivery is approaching.",
            summary = "One client response is still pending, and the design review needs your attention.",
            isAiGenerated = true,
            explanation = "Demo AI suggestion based on a high-priority deliverable and an unanswered client email."
        )
        UserRole.STARTUP_FOUNDER -> DashboardBriefing(
            headline = "Your product launch milestone is approaching.",
            summary = "Two team commitments are pending, and one project has a potential delivery risk.",
            isAiGenerated = true,
            explanation = "Demo AI suggestion combining milestone status, a #growth Slack blocker, and pending approvals."
        )
        UserRole.PROFESSIONAL -> DashboardBriefing(
            headline = "Two work items need attention before your afternoon meeting.",
            summary = "A design handoff approval and a project status update are due today.",
            isAiGenerated = true,
            explanation = "Demo AI suggestion prioritizing today's pending approval before your 1:30 PM planning call."
        )
        UserRole.TEAM_MANAGER -> DashboardBriefing(
            headline = "One deliverable may miss its milestone.",
            summary = "Review the API delivery risk before the team check-in at 3:00 PM.",
            isAiGenerated = true,
            explanation = "Demo AI suggestion highlighting a delayed Linear work item ahead of today's delivery check-in."
        )
    }

    companion object {
        fun greetingForHour(hour: Int): String = when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Working late"
        }
    }
}
