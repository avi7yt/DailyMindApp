package com.dailymind.app.feature.calendar

import com.dailymind.app.core.inbox.SharedTextBus

import com.dailymind.app.core.profile.RoleCategoryDefaults
import com.dailymind.app.core.database.EventStatusEntity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailymind.app.BuildConfig
import com.dailymind.app.core.database.EventCategoryEntity
import com.dailymind.app.core.database.EventWithReminders
import com.dailymind.app.core.database.ReminderEntity
import com.dailymind.app.core.database.ReminderTargetTypeEntity
import com.dailymind.app.core.datastore.AppPreferencesRepository
import com.dailymind.app.core.demo.DemoModeController
import com.dailymind.app.core.demo.RoleDemoCatalog
import com.dailymind.app.core.model.CalendarScheduleItem
import com.dailymind.app.core.profile.UserRole
import com.dailymind.app.data.repository.NewReminderDraft
import com.dailymind.app.data.repository.ProductivityRepository
import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.network.DailyMindApiService
import android.util.Log
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

enum class CalendarViewMode(val label: String) {
    MONTH("Month"),
    WEEK("Week"),
    DAY("Day"),
    AGENDA("List")
}

data class CalendarUiState(
    val role: UserRole = UserRole.STUDENT,
    val timezone: String = "Asia/Kolkata",
    val viewMode: CalendarViewMode = CalendarViewMode.MONTH,
    val selectedMonth: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val searchQuery: String = "",
    val selectedCategoryId: String? = null,
    val categories: List<EventCategoryEntity> = emptyList(),
    /** Role-suggested category names the user doesn't have yet; picking one creates it on save. */
    val suggestedCategories: List<String> = emptyList(),
    val events: List<EventWithReminders> = emptyList(),
    val eventDates: Set<LocalDate> = emptySet(),
    /** Each date's tasks (by due date) and events (by start) by state, for the bar in day cells. */
    val dayStatus: Map<LocalDate, DayStatus> = emptyMap(),
    /** Tasks due on the selected day (week view: that week), so the day bar's counts can be seen. */
    val dayTasks: List<TaskEntity> = emptyList(),
    /** Google Calendar link: null until known (or offline), so "Connect" is offered only when false. */
    val calendarConnected: Boolean? = null,
    val demoItems: List<CalendarScheduleItem> = emptyList(),
    val isDemoModeEnabled: Boolean = false,
    /** Pull-to-refresh sync in progress (content stays visible). */
    val isSyncing: Boolean = false,
    val isDebugBuild: Boolean = BuildConfig.DEBUG
)

@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val repository: ProductivityRepository,
    preferencesRepository: AppPreferencesRepository,
    private val demoModeController: DemoModeController,
    private val api: DailyMindApiService,
    private val sharedTextBus: SharedTextBus
) : ViewModel() {

    private val calendarConnectedState = MutableStateFlow<Boolean?>(null)

    init {
        refreshCalendarConnection()
    }

    private fun refreshCalendarConnection() {
        viewModelScope.launch {
            runCatching { api.getGoogleCalendarStatus().data }
                .onSuccess { status -> if (status != null) calendarConnectedState.value = status.connected }
                .onFailure { Log.w("CalendarViewModel", "Calendar status unavailable: ${it.message}") }
        }
    }

    private val viewModeState = MutableStateFlow(CalendarViewMode.MONTH)
    private val selectedMonthState = MutableStateFlow(YearMonth.now())
    private val selectedDateState = MutableStateFlow(LocalDate.now())
    private val searchState = MutableStateFlow("")
    private val selectedCategoryState = MutableStateFlow<String?>(null)
    private val syncState = MutableStateFlow(false)

    init {
        // A day tapped on Profile → Months opens here in the month view.
        viewModelScope.launch {
            sharedTextBus.calendarDay.filterNotNull().collect { day ->
                viewModeState.value = CalendarViewMode.MONTH
                onDateSelected(day)
                sharedTextBus.consumeCalendarDay()
            }
        }
    }

    val uiState: StateFlow<CalendarUiState> = combine(
        preferencesRepository.preferencesFlow,
        repository.observeEvents(),
        repository.observeCategories(),
        demoModeController.isEnabled,
        viewModeState,
        selectedMonthState,
        selectedDateState,
        searchState,
        selectedCategoryState,
        syncState,
        repository.observeTasks(),
        calendarConnectedState
    ) { values ->
        val prefs = values[0] as com.dailymind.app.core.datastore.AppSessionPreferences
        @Suppress("UNCHECKED_CAST")
        val allEvents = values[1] as List<EventWithReminders>
        @Suppress("UNCHECKED_CAST")
        val categories = values[2] as List<EventCategoryEntity>
        val isDemo = values[3] as Boolean
        val viewMode = values[4] as CalendarViewMode
        val month = values[5] as YearMonth
        val selectedDate = values[6] as LocalDate
        val query = values[7] as String
        val categoryId = values[8] as String?
        val syncing = values[9] as Boolean
        @Suppress("UNCHECKED_CAST")
        val allTasks = values[10] as List<com.dailymind.app.core.database.TaskWithRelations>
        val calendarConnected = values[11] as Boolean?

        val zone = runCatching { ZoneId.of(prefs.timezone.ifBlank { "Asia/Kolkata" }) }
            .getOrElse { ZoneId.of("Asia/Kolkata") }

        // Day marks count only events that are still happening.
        val startDates = allEvents.filter { it.event.status != EventStatusEntity.CANCELLED }.map { rel ->
            Instant.ofEpochMilli(rel.event.startsAtEpochMs).atZone(zone).toLocalDate()
        }
        val eventDates = startDates.toSet()
        val dayStatus = DayStatus.byDay(
            tasks = allTasks.filter { it.task.deletedAtEpochMs == null }
                .map { it.task.dueAtEpochMs to it.task.status },
            events = System.currentTimeMillis().let { nowMs ->
                allEvents.map { it.event.startsAtEpochMs to DayStatus.eventState(it.event.status, it.event.endsAtEpochMs, nowMs) }
            },
            zone = zone
        )

        val filtered = allEvents
            .filter { rel ->
                categoryId == null || rel.event.categoryId == categoryId
            }
            .filter { rel ->
                if (query.isBlank()) true
                else {
                    val q = query.trim()
                    rel.event.title.contains(q, ignoreCase = true) ||
                        (rel.event.description?.contains(q, ignoreCase = true) == true) ||
                        (rel.event.location?.contains(q, ignoreCase = true) == true)
                }
            }
            .filter { rel ->
                when (viewMode) {
                    CalendarViewMode.MONTH, CalendarViewMode.DAY -> {
                        val startDate = Instant.ofEpochMilli(rel.event.startsAtEpochMs).atZone(zone).toLocalDate()
                        val endDate = Instant.ofEpochMilli(rel.event.endsAtEpochMs).atZone(zone).toLocalDate()
                        !selectedDate.isBefore(startDate) && !selectedDate.isAfter(endDate)
                    }
                    CalendarViewMode.WEEK -> {
                        val weekStart = selectedDate.minusDays(selectedDate.dayOfWeek.value.toLong() - 1L)
                        val weekEnd = weekStart.plusDays(6)
                        val startDate = Instant.ofEpochMilli(rel.event.startsAtEpochMs).atZone(zone).toLocalDate()
                        !startDate.isBefore(weekStart) && !startDate.isAfter(weekEnd)
                    }
                    CalendarViewMode.AGENDA -> true
                }
            }

        // Tasks for the list under the calendar: the selected day (or week), like the events.
        // A category filter is for events only, so it hides tasks.
        val dayTasks = if (categoryId != null || viewMode == CalendarViewMode.AGENDA) emptyList() else {
            val weekStart = selectedDate.minusDays(selectedDate.dayOfWeek.value.toLong() - 1L)
            allTasks.asSequence()
                .map { it.task }
                .filter { it.deletedAtEpochMs == null && it.dueAtEpochMs != null }
                .filter { task ->
                    val due = Instant.ofEpochMilli(task.dueAtEpochMs!!).atZone(zone).toLocalDate()
                    if (viewMode == CalendarViewMode.WEEK) !due.isBefore(weekStart) && !due.isAfter(weekStart.plusDays(6))
                    else due == selectedDate
                }
                .filter { query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) }
                .sortedBy { it.dueAtEpochMs }
                .toList()
        }

        CalendarUiState(
            role = prefs.role,
            timezone = zone.id,
            viewMode = viewMode,
            selectedMonth = month,
            selectedDate = selectedDate,
            searchQuery = query,
            selectedCategoryId = categoryId,
            categories = categories,
            suggestedCategories = RoleCategoryDefaults.merge(
                own = emptyList(),
                roleDefaults = RoleCategoryDefaults.eventCategories(prefs.role).filter { name ->
                    categories.none { it.name.equals(name, ignoreCase = true) }
                }
            ),
            events = filtered,
            eventDates = eventDates,
            dayStatus = dayStatus,
            dayTasks = dayTasks,
            calendarConnected = calendarConnected,
            demoItems = if (allEvents.isEmpty() && isDemo) RoleDemoCatalog.scheduleFor(prefs.role) else emptyList(),
            isDemoModeEnabled = isDemo,
            isSyncing = syncing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState()
    )

    fun onViewModeChanged(mode: CalendarViewMode) {
        viewModeState.value = mode
    }

    fun onDateSelected(date: LocalDate) {
        selectedDateState.value = date
        selectedMonthState.value = YearMonth.from(date)
    }

    fun onPreviousMonth() {
        selectedMonthState.value = selectedMonthState.value.minusMonths(1)
    }

    fun onNextMonth() {
        selectedMonthState.value = selectedMonthState.value.plusMonths(1)
    }

    fun onSearchQueryChanged(query: String) {
        searchState.value = query
    }

    fun onCategoryFilterChanged(categoryId: String?) {
        selectedCategoryState.value = categoryId
    }

    fun toggleDemoMode() {
        demoModeController.toggle()
    }

    fun syncCalendar() {
        viewModelScope.launch {
            syncState.value = true
            refreshCalendarConnection()
            repository.syncWithBackend()
            syncState.value = false
        }
    }

    fun createCategory(name: String) {
        if (name.trim().isEmpty()) return
        viewModelScope.launch {
            repository.createCategory(name)
        }
    }

    fun createEvent(
        title: String,
        description: String?,
        location: String?,
        startsAtEpochMs: Long,
        endsAtEpochMs: Long,
        isAllDay: Boolean,
        timezone: String,
        category: EventCategoryEntity?,
        recurrenceRule: String?,
        reminders: List<NewReminderDraft>
    ) {
        if (title.trim().isEmpty()) return
        viewModelScope.launch {
            repository.createEvent(
                title = title,
                description = description,
                location = location,
                startsAtEpochMs = startsAtEpochMs,
                endsAtEpochMs = endsAtEpochMs,
                isAllDay = isAllDay,
                timezone = timezone,
                category = resolveCategory(category),
                recurrenceRule = recurrenceRule,
                reminders = reminders
            )
        }
    }

    fun updateEvent(
        eventId: String,
        title: String,
        description: String?,
        location: String?,
        startsAtEpochMs: Long,
        endsAtEpochMs: Long,
        isAllDay: Boolean,
        timezone: String,
        category: EventCategoryEntity?,
        recurrenceRule: String?
    ) {
        if (title.trim().isEmpty()) return
        viewModelScope.launch {
            repository.updateEvent(
                eventId = eventId,
                title = title,
                description = description,
                location = location,
                startsAtEpochMs = startsAtEpochMs,
                endsAtEpochMs = endsAtEpochMs,
                isAllDay = isAllDay,
                timezone = timezone,
                category = resolveCategory(category),
                recurrenceRule = recurrenceRule
            )
        }
    }

    /**
     * A suggested category arrives as a draft with an empty id: create it now (or reuse one with
     * the same name), so it only exists once the user saves an event with it.
     */
    private suspend fun resolveCategory(category: EventCategoryEntity?): EventCategoryEntity? {
        if (category == null || category.id.isNotEmpty()) return category
        val existing = uiState.value.categories.firstOrNull { it.name.equals(category.name, ignoreCase = true) }
        return existing ?: repository.createCategory(category.name)
    }

    fun deleteEvent(eventId: String) {
        viewModelScope.launch {
            repository.deleteEvent(eventId)
        }
    }

    fun setEventStatus(eventId: String, status: EventStatusEntity, cancelReason: String? = null) {
        viewModelScope.launch {
            repository.setEventStatus(eventId, status, cancelReason)
        }
    }

    fun addEventReminder(eventId: String, title: String, remindAtEpochMs: Long) {
        viewModelScope.launch {
            repository.addReminder(
                targetType = ReminderTargetTypeEntity.EVENT,
                taskId = null,
                eventId = eventId,
                title = title,
                remindAtEpochMs = remindAtEpochMs
            )
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            repository.deleteReminder(reminder.id)
        }
    }
}
