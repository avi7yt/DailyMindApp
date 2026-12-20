package com.dailymind.app.feature.profile

import com.dailymind.app.core.profile.WeekStats
import com.dailymind.app.core.profile.WeekStatsCalculator
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.ZonedDateTime
import com.dailymind.app.core.network.ConnectGoogleCalendarRequest
import com.dailymind.app.core.network.GoogleCalendarStatusDto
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
    val needsReconnect: Boolean = false
)

enum class BusyAction { SAVING, EXPORTING, DELETING }

@HiltViewModel
class ProfileViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val preferencesRepository: AppPreferencesRepository,
    private val apiService: DailyMindApiService,
    private val authTokenStore: AuthTokenStore,
    private val productivityRepository: ProductivityRepository,
    private val photoStore: ProfilePhotoStore,
    private val dataExporter: DataExporter
) : ViewModel() {

    val preferences: StateFlow<AppSessionPreferences> = preferencesRepository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSessionPreferences(isLoaded = false)
    )

    /** Real stats from local tasks; recomputed whenever tasks change. */
    val weekStats: StateFlow<WeekStats> = productivityRepository.observeTasks()
        .map { rels -> WeekStatsCalculator.compute(rels.map { it.task }, ZonedDateTime.now()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeekStats(0, 0, 0, 0))

    private val calendarStatus = MutableStateFlow<GoogleCalendarStatusDto?>(null)

    private val _calendarBusy = MutableStateFlow(false)
    val calendarBusy: StateFlow<Boolean> = _calendarBusy.asStateFlow()

    /** Google Calendar is real; Notion and Gmail are still "coming soon". */
    val connectedApps: StateFlow<List<ConnectedAppState>> = calendarStatus
        .map { status -> ConnectableApp.entries.map { app -> appState(app, status) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ConnectableApp.entries.map { appState(it, null) })

    private fun appState(app: ConnectableApp, calendar: GoogleCalendarStatusDto?): ConnectedAppState =
        if (app == ConnectableApp.GOOGLE_CALENDAR && calendar != null) {
            ConnectedAppState(
                app = app,
                isConnected = calendar.connected,
                isAvailable = calendar.available,
                accountLabel = calendar.googleEmail,
                lastSyncedAt = calendar.lastSyncedAt?.let { runCatching { Instant.parse(it) }.getOrNull() },
                needsReconnect = calendar.needsReconnect
            )
        } else {
            ConnectedAppState(app, isConnected = false)
        }

    init {
        refreshCalendarStatus()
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

    fun disconnectGoogleCalendar() = calendarAction("Google Calendar disconnected") {
        apiService.disconnectGoogleCalendar().data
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
    }
}
