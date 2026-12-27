package com.dailymind.app.feature.profile

import com.dailymind.app.core.profile.ActivityHistory
import com.dailymind.app.core.profile.StatsPeriod
import com.dailymind.app.core.profile.WeeklyGoalCalculator
import com.dailymind.app.core.profile.WeeklyGoalProgress
import com.dailymind.app.core.inbox.SharedTextBus
import com.dailymind.app.core.profile.WeekStats
import com.dailymind.app.core.profile.WeekStatsCalculator
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.ZonedDateTime
import com.dailymind.app.core.network.ConnectGoogleCalendarRequest
import com.dailymind.app.core.network.GoogleCalendarStatusDto
import com.dailymind.app.core.network.GmailStatusDto
import com.dailymind.app.core.network.NotionDatabaseDto
import com.dailymind.app.core.network.NotionStatusDto
import com.dailymind.app.core.network.SelectNotionDatabaseRequest
import android.content.Intent
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import kotlinx.coroutines.flow.combine
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailymind.app.core.auth.GoogleSignInClient
import com.dailymind.app.core.datastore.AppPreferencesRepository
import com.dailymind.app.core.datastore.AppSessionPreferences
import com.dailymind.app.core.datastore.AuthTokenStore
import com.dailymind.app.core.network.DailyMindApiService
import com.dailymind.app.core.network.UpdateProfileRequest
import com.dailymind.app.core.profile.DataExporter
import com.dailymind.app.core.profile.NotificationPreferences
import com.dailymind.app.core.profile.ProfilePhotoStore
import com.dailymind.app.data.repository.ProductivityRepository
import com.dailymind.app.designsystem.theme.ColorTheme
import com.dailymind.app.designsystem.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

enum class ConnectableApp(val displayName: String, val brandColor: Color) {
    NOTION("Notion", Color(0xFF191919)),
    GOOGLE_CALENDAR("Google Calendar", Color(0xFF4285F4)),
    GMAIL("Gmail", Color(0xFFEA4335))
}

data class ConnectedAppState(
    val app: ConnectableApp,
    val isConnected: Boolean,
    /** False while the integration has no real connection flow ("coming soon"). */
    val isAvailable: Boolean = false,
    val accountLabel: String? = null,
    val lastSyncedAt: Instant? = null,
    val needsReconnect: Boolean = false,
    /** Notion: the database being imported, how many tasks came from it, and whether it vanished. */
    val databaseTitle: String? = null,
    val importedCount: Int = 0,
    val databaseMissing: Boolean = false,
    /** Gmail: emails with suggestions waiting in Inbox, a scan in progress, and the server's AI being off. */
    val pendingCount: Int = 0,
    val scanning: Boolean = false,
    val aiUnavailable: Boolean = false
)

/** The Notion database picker: not opened, loading, or the databases shared with DailyMind. */
sealed interface NotionDatabasesState {
    data object Closed : NotionDatabasesState
    data object Loading : NotionDatabasesState
    data class Loaded(val databases: List<NotionDatabaseDto>) : NotionDatabasesState
}

enum class BusyAction { SAVING, EXPORTING, DELETING }

@HiltViewModel
class ProfileViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val preferencesRepository: AppPreferencesRepository,
    private val apiService: DailyMindApiService,
    private val authTokenStore: AuthTokenStore,
    private val productivityRepository: ProductivityRepository,
    private val photoStore: ProfilePhotoStore,
    private val dataExporter: DataExporter,
    private val sharedTextBus: SharedTextBus
) : ViewModel() {

    val preferences: StateFlow<AppSessionPreferences> = preferencesRepository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSessionPreferences(isLoaded = false)
    )

    /** Real stats from local tasks; recomputed whenever tasks change. */
    private val statsPeriod = MutableStateFlow(StatsPeriod.WEEK)

    val weekStats: StateFlow<WeekStats> = combine(productivityRepository.observeTasks(), statsPeriod) { rels, period ->
        WeekStatsCalculator.compute(rels.map { it.task }, ZonedDateTime.now(), period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeekStats(0, 0, 0, 0))

    fun setStatsPeriod(period: StatsPeriod) {
        statsPeriod.value = period
    }

    /** Profile → Weekly goal: progress against the user's own target, and this week's records. */
    val weeklyGoal: StateFlow<WeeklyGoalProgress> = combine(
        productivityRepository.observeTasks(),
        preferencesRepository.preferencesFlow
    ) { rels, prefs ->
        WeeklyGoalCalculator.compute(rels.map { it.task }, ZonedDateTime.now(), prefs.weeklyGoal, prefs.weeklyGoalSetWeekStart)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeeklyGoalProgress(null, 0, null, 3, emptyList()))

    /** Sets the weekly goal, or removes it when [target] is null. */
    fun setWeeklyGoal(target: Int?) {
        val monday = java.time.LocalDate.now().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        viewModelScope.launch { preferencesRepository.setWeeklyGoal(target, monday) }
    }

    /** The last 16 weeks of finished tasks, for Profile → Activity. */
    val activity: StateFlow<ActivityHistory> = productivityRepository.observeTasks().map { rels ->
        ActivityHistory.compute(rels.map { it.task }, ZonedDateTime.now())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ActivityHistory(emptyList()))

    private val monthFilter = MutableStateFlow(MonthFilter.ALL)

    /** The last four months side by side, for Profile → Months. */
    val monthStats: StateFlow<MonthStats> = combine(
        productivityRepository.observeTasks(),
        productivityRepository.observeEvents(),
        monthFilter
    ) { tasks, events, filter ->
        MonthStatsCalculator.compute(tasks.map { it.task }, events.map { it.event }, ZonedDateTime.now(), filter)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthStats())

    fun setMonthFilter(filter: MonthFilter) {
        monthFilter.value = filter
    }

    /** Shows [day] in the Calendar tab. */
    fun openCalendarDay(day: java.time.LocalDate) {
        sharedTextBus.requestCalendarDay(day)
    }

    private val calendarStatus = MutableStateFlow<GoogleCalendarStatusDto?>(null)

    private val _calendarBusy = MutableStateFlow(false)
    val calendarBusy: StateFlow<Boolean> = _calendarBusy.asStateFlow()

    private val notionStatus = MutableStateFlow<NotionStatusDto?>(null)

    private val _notionBusy = MutableStateFlow(false)
    val notionBusy: StateFlow<Boolean> = _notionBusy.asStateFlow()

    private val _notionDatabases = MutableStateFlow<NotionDatabasesState>(NotionDatabasesState.Closed)
    val notionDatabases: StateFlow<NotionDatabasesState> = _notionDatabases.asStateFlow()

    private val gmailStatus = MutableStateFlow<GmailStatusDto?>(null)

    private val _gmailBusy = MutableStateFlow(false)
    val gmailBusy: StateFlow<Boolean> = _gmailBusy.asStateFlow()

    /** Each app shows "coming soon" until the server reports it as available. */
    val connectedApps: StateFlow<List<ConnectedAppState>> = combine(calendarStatus, notionStatus, gmailStatus) { calendar, notion, gmail ->
        ConnectableApp.entries.map { app -> appState(app, calendar, notion, gmail) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ConnectableApp.entries.map { appState(it, null, null, null) })

    private fun appState(
        app: ConnectableApp,
        calendar: GoogleCalendarStatusDto?,
        notion: NotionStatusDto?,
        gmail: GmailStatusDto?
    ): ConnectedAppState =
        when {
            app == ConnectableApp.GMAIL && gmail != null -> ConnectedAppState(
                app = app,
                isConnected = gmail.connected,
                isAvailable = gmail.available,
                accountLabel = gmail.googleEmail,
                lastSyncedAt = gmail.lastSyncedAt.toInstantOrNull(),
                needsReconnect = gmail.needsReconnect,
                pendingCount = gmail.pendingCount,
                scanning = gmail.scanning,
                aiUnavailable = gmail.aiUnavailable
            )
            app == ConnectableApp.GOOGLE_CALENDAR && calendar != null -> ConnectedAppState(
                app = app,
                isConnected = calendar.connected,
                isAvailable = calendar.available,
                accountLabel = calendar.googleEmail,
                lastSyncedAt = calendar.lastSyncedAt.toInstantOrNull(),
                needsReconnect = calendar.needsReconnect
            )
            app == ConnectableApp.NOTION && notion != null -> ConnectedAppState(
                app = app,
                isConnected = notion.connected,
                isAvailable = notion.available,
                // "sam@example.com · Sam's workspace"; older links only know the workspace.
                accountLabel = listOfNotNull(notion.ownerEmail, notion.workspaceName)
                    .joinToString(" · ").ifBlank { null },
                lastSyncedAt = notion.lastSyncedAt.toInstantOrNull(),
                needsReconnect = notion.needsReconnect,
                databaseTitle = notion.databaseTitle,
                importedCount = notion.importedCount,
                databaseMissing = notion.databaseMissing
            )
            else -> ConnectedAppState(app, isConnected = false)
        }

    private fun String?.toInstantOrNull(): Instant? = this?.let { runCatching { Instant.parse(it) }.getOrNull() }

    init {
        refreshCalendarStatus()
        refreshNotionStatus()
        refreshGmailStatus()
    }

    fun refreshCalendarStatus() = launch {
        if (!productivityRepository.hasBackendSession()) return@launch
        runCatching { apiService.getGoogleCalendarStatus().data }
            .onSuccess { status -> if (status != null) calendarStatus.value = status }
            .onFailure { Log.w(TAG, "Calendar status unavailable: ${it.message}") }
    }

    /** Sends Google's one-time code to the server, then pulls the imported events. */
    fun connectGoogleCalendar(serverAuthCode: String) = calendarAction("Google Calendar connected") {
        apiService.connectGoogleCalendar(ConnectGoogleCalendarRequest(serverAuthCode)).data
    }

    fun syncGoogleCalendarNow() = calendarAction("Calendar synced") {
        apiService.syncGoogleCalendar().data
    }

    /**
     * Switches to another Google account: the old link (and the events imported from it) goes first,
     * so the two accounts' calendars never mix. [serverAuthCode] is for the newly picked account.
     */
    fun switchGoogleCalendarAccount(serverAuthCode: String) = calendarAction("Google Calendar switched to the new account") {
        apiService.disconnectGoogleCalendar()
        apiService.connectGoogleCalendar(ConnectGoogleCalendarRequest(serverAuthCode)).data
    }

    fun disconnectGoogleCalendar() = calendarAction("Google Calendar disconnected") {
        apiService.disconnectGoogleCalendar().data
    }

    // ---- Notion ----

    /**
     * Re-reads the Notion status, e.g. when the user comes back from Notion's consent page.
     * A fresh connection without a database opens the picker straight away.
     */
    fun refreshNotionStatus() = launch {
        if (!productivityRepository.hasBackendSession()) return@launch
        val before = notionStatus.value
        runCatching { apiService.getNotionStatus().data }
            .onSuccess { status ->
                if (status == null) return@onSuccess
                notionStatus.value = status
                val newlyConnected = before != null && !before.connected && status.connected
                if (newlyConnected) {
                    _messages.tryEmit("Notion connected")
                    if (status.databaseId == null) loadNotionDatabases()
                    else productivityRepository.syncWithBackend()
                }
            }
            .onFailure { Log.w(TAG, "Notion status unavailable: ${it.message}") }
    }

    /**
     * Opens Notion's consent page in a Chrome tab. It shares Chrome's logins, so "Continue with
     * Google" lists the phone's Google accounts. Notion sends the user back to the app.
     */
    fun connectNotion() = notionAction(null) {
        openInBrowserTab(apiService.getNotionAuthorizeUrl().data?.url ?: error("No Notion link"))
        null
    }

    /**
     * Opens [url] in a Custom Tab of the default browser, or the browser itself if it has no tabs.
     * Both share the browser's logins, so the logout and the consent page see the same Notion session.
     */
    private fun openInBrowserTab(link: String) {
        val url = Uri.parse(link)
        val browser = CustomTabsClient.getPackageName(appContext, emptyList())
        if (browser != null) {
            val tab = CustomTabsIntent.Builder().build()
            tab.intent.setPackage(browser).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            tab.launchUrl(appContext, url)
        } else {
            appContext.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun loadNotionDatabases() {
        _notionDatabases.value = NotionDatabasesState.Loading
        viewModelScope.launch {
            runCatching { apiService.getNotionDatabases().data.orEmpty() }
                .onSuccess { _notionDatabases.value = NotionDatabasesState.Loaded(it) }
                .onFailure {
                    Log.w(TAG, "Notion databases unavailable", it)
                    _notionDatabases.value = NotionDatabasesState.Closed
                    _messages.tryEmit(serverMessage(it) ?: "Couldn't load your Notion databases. Try again.")
                    refreshNotionStatus()
                }
        }
    }

    fun closeNotionDatabases() {
        _notionDatabases.value = NotionDatabasesState.Closed
    }

    fun selectNotionDatabase(databaseId: String) {
        _notionDatabases.value = NotionDatabasesState.Closed
        notionAction("Notion tasks imported") {
            apiService.selectNotionDatabase(SelectNotionDatabaseRequest(databaseId)).data
        }
    }

    fun syncNotionNow() = notionAction("Notion synced") { apiService.syncNotion().data }

    fun disconnectNotion() = notionAction("Notion disconnected") { apiService.disconnectNotion().data }

    /**
     * Switches to another Notion account: the current link and its imported tasks go first. Then
     * Notion's logout page opens, because the browser stays signed in to the old account and Notion's
     * consent page has no account switch. The user signs in with the other account and taps Connect.
     */
    fun switchNotionAccount() = notionAction(null) {
        apiService.disconnectNotion()
        openInBrowserTab(NOTION_LOGOUT_URL)
        _messages.tryEmit("Log in to Notion with the other account, then come back and tap Connect.")
        apiService.getNotionStatus().data
    }

    private fun notionAction(successMessage: String?, call: suspend () -> NotionStatusDto?) {
        if (_notionBusy.value) return
        viewModelScope.launch {
            _notionBusy.value = true
            runCatching { call() }
                .onSuccess { status ->
                    if (status != null) {
                        notionStatus.value = status
                        productivityRepository.syncWithBackend()
                    }
                    successMessage?.let { _messages.tryEmit(it) }
                }
                .onFailure {
                    Log.w(TAG, "Notion action failed", it)
                    _messages.tryEmit(serverMessage(it) ?: "Couldn't reach DailyMind. Try again.")
                }
            _notionBusy.value = false
        }
    }

    // ---- Gmail ----

    fun refreshGmailStatus() = launch {
        if (!productivityRepository.hasBackendSession()) return@launch
        runCatching { apiService.getGmailStatus().data }
            .onSuccess { status -> if (status != null) gmailStatus.value = status }
            .onFailure { Log.w(TAG, "Gmail status unavailable: ${it.message}") }
    }

    /** Sends Google's one-time code to the server; the first scan then runs in the background. */
    fun connectGmail(serverAuthCode: String) = gmailAction("Gmail connected. Important email will appear in Inbox.") {
        apiService.connectGmail(ConnectGoogleCalendarRequest(serverAuthCode)).data
    }

    fun scanGmailNow() = gmailAction(null) {
        apiService.syncGmail(wait = true).data?.also { status ->
            val found = status.found ?: 0
            _messages.tryEmit(
                when {
                    found == 1 -> "1 new important email in Inbox"
                    found > 1 -> "$found new important emails in Inbox"
                    else -> "No new important email"
                }
            )
        }
    }

    fun disconnectGmail() = gmailAction("Gmail disconnected") { apiService.disconnectGmail().data }

    /** Switches Gmail to another Google account; the old account's Inbox suggestions are removed first. */
    fun switchGmailAccount(serverAuthCode: String) = gmailAction("Gmail switched to the new account") {
        apiService.disconnectGmail()
        apiService.connectGmail(ConnectGoogleCalendarRequest(serverAuthCode)).data
    }

    private fun gmailAction(successMessage: String?, call: suspend () -> GmailStatusDto?) {
        if (_gmailBusy.value) return
        viewModelScope.launch {
            _gmailBusy.value = true
            runCatching { call() }
                .onSuccess { status ->
                    if (status != null) gmailStatus.value = status
                    successMessage?.let { _messages.tryEmit(it) }
                }
                .onFailure {
                    Log.w(TAG, "Gmail action failed", it)
                    _messages.tryEmit(serverMessage(it) ?: "Couldn't reach DailyMind. Try again.")
                }
            _gmailBusy.value = false
        }
    }

    fun reportCalendarProblem(message: String) {
        _messages.tryEmit(message)
    }

    private fun calendarAction(successMessage: String, call: suspend () -> GoogleCalendarStatusDto?) {
        if (_calendarBusy.value) return
        viewModelScope.launch {
            _calendarBusy.value = true
            runCatching { call() }
                .onSuccess { status ->
                    if (status != null) calendarStatus.value = status
                    productivityRepository.syncWithBackend()
                    _messages.tryEmit(successMessage)
                }
                .onFailure {
                    Log.w(TAG, "Calendar action failed", it)
                    _messages.tryEmit(serverMessage(it) ?: "Couldn't reach DailyMind. Try again.")
                }
            _calendarBusy.value = false
        }
    }

    /** The server's own error text, e.g. "Calendar access was not granted…". */
    private fun serverMessage(error: Throwable): String? {
        val body = (error as? HttpException)?.response()?.errorBody()?.string() ?: return null
        return Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.get(1)
    }

    private val _busy = MutableStateFlow<BusyAction?>(null)
    val busy: StateFlow<BusyAction?> = _busy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun saveProfile(
        fullName: String,
        roleTag: String,
        newPhoto: Uri?,
        removePhoto: Boolean,
        onSaved: () -> Unit
    ) {
        if (_busy.value != null) return
        viewModelScope.launch {
            _busy.value = BusyAction.SAVING
            val current = preferencesRepository.preferencesFlow.first()
            val photoPath = when {
                newPhoto != null -> runCatching { photoStore.importPhoto(newPhoto) }
                    .onFailure { Log.w(TAG, "Photo import failed", it) }
                    .getOrElse {
                        _messages.tryEmit("Couldn't use that photo")
                        current.photoPath
                    }
                removePhoto -> "".also { photoStore.deleteAll() }
                else -> current.photoPath
            }
            preferencesRepository.saveProfileBasics(fullName, photoPath)
            if (roleTag != current.roleTag) preferencesRepository.setRole(roleTag)
            _busy.value = null
            onSaved()
            // Best effort: the local copy is the source of truth for the app.
            runCatching { apiService.updateProfile(UpdateProfileRequest(fullName = fullName.trim(), roleTag = roleTag)) }
        }
    }

    fun setThemeMode(mode: ThemeMode) = launch { preferencesRepository.setThemeMode(mode) }

    fun setColorTheme(theme: ColorTheme) = launch { preferencesRepository.setColorTheme(theme) }

    fun setWorkHours(startMinutes: Int, endMinutes: Int) =
        launch { preferencesRepository.setWorkHours(startMinutes, endMinutes) }

    fun setBriefingTime(minutes: Int) = launch { preferencesRepository.setBriefingTime(minutes) }

    fun setAiPaused(paused: Boolean) = launch { preferencesRepository.setAiPaused(paused) }

    fun updateNotifications(transform: (NotificationPreferences) -> NotificationPreferences) = launch {
        val current = preferencesRepository.preferencesFlow.first().notificationPreferences
        preferencesRepository.updateNotificationPreferences(transform(current))
    }

    fun exportData(target: Uri) {
        if (_busy.value != null) return
        viewModelScope.launch {
            _busy.value = BusyAction.EXPORTING
            runCatching { dataExporter.exportTo(target) }
                .onSuccess { _messages.tryEmit("Data exported") }
                .onFailure {
                    Log.w(TAG, "Export failed", it)
                    _messages.tryEmit("Export failed")
                }
            _busy.value = null
        }
    }

    /** Deletes the account on the server, then wipes this device and returns to sign-in. */
    fun deleteAccount() {
        if (_busy.value != null) return
        viewModelScope.launch {
            _busy.value = BusyAction.DELETING
            val result = runCatching { apiService.deleteAccount() }
            val deleted = result.isSuccess ||
                (result.exceptionOrNull() as? HttpException)?.code() == 404 // already gone
            if (!deleted) {
                Log.w(TAG, "Account deletion failed", result.exceptionOrNull())
                _messages.tryEmit("Couldn't delete account. Check your connection.")
                _busy.value = null
                return@launch
            }
            GoogleSignInClient.clearCredentialState(appContext)
            authTokenStore.clear()
            productivityRepository.clearLocalUserData()
            photoStore.deleteAll()
            preferencesRepository.signOut()
            // The app shell switches to the sign-in screen once isSignedIn turns false.
        }
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private companion object {
        const val TAG = "DailyMindProfile"

        /** Signs the browser out of Notion so the next login can use another account. */
        const val NOTION_LOGOUT_URL = "https://www.notion.so/logout"
    }
}
