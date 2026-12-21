package com.dailymind.app.feature.workspace

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailymind.app.BuildConfig
import com.dailymind.app.core.demo.DemoModeController
import com.dailymind.app.core.demo.RoleDemoCatalog
import com.dailymind.app.core.datastore.AppPreferencesRepository
import com.dailymind.app.core.model.CalendarScheduleItem
import com.dailymind.app.core.model.CapturedInboxItem
import com.dailymind.app.core.model.IntegrationItem
import com.dailymind.app.core.model.WorkItem
import com.dailymind.app.core.profile.DashboardConfiguration
import com.dailymind.app.core.profile.RoleDashboardDefaults
import com.dailymind.app.core.profile.UserRole
import com.dailymind.app.designsystem.component.initialsFor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class WorkspaceUiState(
    val configuration: DashboardConfiguration = RoleDashboardDefaults.forRole(UserRole.STUDENT),
    val timezone: String = "Asia/Kolkata",
    val isDebugBuild: Boolean = BuildConfig.DEBUG,
    val isDemoModeEnabled: Boolean = false,
    val workItems: List<WorkItem> = emptyList(),
    val scheduleItems: List<CalendarScheduleItem> = emptyList(),
    val inboxItems: List<CapturedInboxItem> = emptyList(),
    val integrations: List<IntegrationItem> = emptyList(),
    val assistantPrompts: List<String> = emptyList(),
    val userInitials: String = "",
    val userPhotoPath: String = ""
) {
    val role: UserRole get() = configuration.role
}

@HiltViewModel
class WorkspaceViewModel @Inject constructor(
    preferencesRepository: AppPreferencesRepository,
    private val demoModeController: DemoModeController
) : ViewModel() {

    val uiState: StateFlow<WorkspaceUiState> = combine(
        preferencesRepository.preferencesFlow,
        demoModeController.isEnabled
    ) { prefs, isDemo ->
        val config = prefs.dashboardConfiguration
        val role = config.role
        WorkspaceUiState(
            configuration = config,
            timezone = prefs.timezone,
            isDemoModeEnabled = isDemo,
            workItems = if (isDemo) RoleDemoCatalog.workItemsFor(role) else emptyList(),
            scheduleItems = if (isDemo) RoleDemoCatalog.scheduleFor(role) else emptyList(),
            inboxItems = if (isDemo) RoleDemoCatalog.inboxItemsFor(role) else emptyList(),
            integrations = RoleDemoCatalog.integrationsFor(config),
            assistantPrompts = RoleDemoCatalog.assistantPromptsFor(role),
            userInitials = initialsFor(prefs.fullName, prefs.email),
            userPhotoPath = prefs.photoPath
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WorkspaceUiState()
    )

    fun toggleDemoMode() {
        demoModeController.toggle()
    }
}
