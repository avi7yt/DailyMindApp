package com.dailymind.app.navigation

import com.dailymind.app.core.auth.GoogleCalendarAuthorizer
import com.dailymind.app.core.auth.rememberGoogleCalendarConnector
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.dailymind.app.R
import android.widget.Toast
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavDestination
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import com.dailymind.app.feature.profile.BusyAction
import com.dailymind.app.feature.profile.EditProfileScreen
import com.dailymind.app.feature.profile.ProfileScreen
import com.dailymind.app.feature.profile.ProfileViewModel
import com.dailymind.app.feature.settings.DataAccessScreen
import com.dailymind.app.feature.settings.HelpScreen
import com.dailymind.app.feature.assistant.AssistantScreen
import com.dailymind.app.feature.assistant.AssistantViewModel
import com.dailymind.app.feature.calendar.CalendarScreen
import com.dailymind.app.feature.calendar.CalendarViewModel
import com.dailymind.app.feature.dashboard.DashboardScreen
import com.dailymind.app.feature.dashboard.DashboardViewModel
import com.dailymind.app.feature.inbox.InboxScreen
import com.dailymind.app.feature.inbox.InboxViewModel
import com.dailymind.app.core.briefing.BriefingScheduler
import com.dailymind.app.core.inbox.SharedTextBus
import com.dailymind.app.feature.settings.SettingsScreen
import com.dailymind.app.feature.work.WorkScreen
import com.dailymind.app.feature.work.WorkViewModel
import com.dailymind.app.feature.workspace.WorkspaceViewModel
import kotlinx.serialization.Serializable

@Serializable
sealed interface DailyMindRoute {
    @Serializable data object Dashboard : DailyMindRoute
    @Serializable data object Calendar : DailyMindRoute
    @Serializable data object Work : DailyMindRoute
    @Serializable data object Inbox : DailyMindRoute
    @Serializable data object Assistant : DailyMindRoute
    @Serializable data object Settings : DailyMindRoute
    @Serializable data object Profile : DailyMindRoute
    @Serializable data object EditProfile : DailyMindRoute
    @Serializable data object DataAccess : DailyMindRoute
    @Serializable data object Help : DailyMindRoute
}

/** Screens pushed on top of a tab (they get a back arrow and are closed when switching tabs). */
private val pushedRoutes = listOf(
    DailyMindRoute.Profile::class,
    DailyMindRoute.EditProfile::class,
    DailyMindRoute.Settings::class,
    DailyMindRoute.DataAccess::class,
    DailyMindRoute.Help::class
)

private fun NavDestination.pushedTitle(): String? = when {
    hasRoute(DailyMindRoute.Profile::class) -> "Profile"
    hasRoute(DailyMindRoute.EditProfile::class) -> "Edit profile"
    hasRoute(DailyMindRoute.Settings::class) -> "Settings"
    hasRoute(DailyMindRoute.DataAccess::class) -> "What DailyMind reads"
    hasRoute(DailyMindRoute.Help::class) -> "Help"
    else -> null
}

enum class TopLevelDestination(
    val route: DailyMindRoute,
    val labelRes: Int,
    val icon: ImageVector
) {
    TODAY(DailyMindRoute.Dashboard, R.string.nav_dashboard, Icons.Outlined.Today),
    CALENDAR(DailyMindRoute.Calendar, R.string.nav_calendar, Icons.Outlined.CalendarMonth),
    WORK(DailyMindRoute.Work, R.string.nav_work, Icons.Outlined.CheckCircle),
    INBOX(DailyMindRoute.Inbox, R.string.nav_inbox, Icons.Outlined.Inbox),
    ASSISTANT(DailyMindRoute.Assistant, R.string.nav_assistant, Icons.Outlined.AutoAwesome)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyMindAppShell(
    sharedTextBus: SharedTextBus,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val workspaceViewModel: WorkspaceViewModel = hiltViewModel()
    val workspaceUiState by workspaceViewModel.uiState.collectAsStateWithLifecycle()

    var pendingOpenWorkCreate by remember { mutableStateOf(false) }
    var pendingOpenCalendarCreate by remember { mutableStateOf(false) }

    val currentTopLevel = TopLevelDestination.entries.firstOrNull { destination ->
        currentDestination?.hierarchy?.any { it.hasRoute(destination.route::class) } == true
    } ?: TopLevelDestination.TODAY

    val navigateTopLevel: (DailyMindRoute) -> Unit = { route ->
        // Profile/Settings are pushed screens, not tabs. Close them first; otherwise they get saved
        // into the tab's back stack (saveState) and restored straight away (restoreState), so
        // tapping a tab — especially Today, the start destination — would show them again.
        while (navController.currentDestination?.let { d -> pushedRoutes.any { d.hasRoute(it) } } == true) {
            if (!navController.popBackStack()) break
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val openSettings = {
        navController.navigate(DailyMindRoute.Settings) { launchSingleTop = true }
    }
    // Text shared from another app (or a "New tasks found" tap) lands on the Inbox tab.
    val openInboxRequested by sharedTextBus.openInbox.collectAsStateWithLifecycle()
    LaunchedEffect(openInboxRequested) {
        if (openInboxRequested) {
            sharedTextBus.consumeOpenInbox()
            navigateTopLevel(DailyMindRoute.Inbox)
        }
    }
    // A tap on the daily briefing notification lands on Today.
    val openTodayRequested by sharedTextBus.openToday.collectAsStateWithLifecycle()
    LaunchedEffect(openTodayRequested) {
        if (openTodayRequested) {
            sharedTextBus.consumeOpenToday()
            navigateTopLevel(DailyMindRoute.Dashboard)
        }
    }
    val openProfile = {
        navController.navigate(DailyMindRoute.Profile) { launchSingleTop = true }
    }
    val isToday = currentDestination?.hasRoute(DailyMindRoute.Dashboard::class) == true
    val pushedTitle = currentDestination?.pushedTitle()

    val navItemColors = NavigationSuiteDefaults.itemColors(
        navigationBarItemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        navigationRailItemColors = NavigationRailItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )

    NavigationSuiteScaffold(
        navigationSuiteColors = NavigationSuiteDefaults.colors(
            navigationBarContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            navigationRailContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        containerColor = MaterialTheme.colorScheme.background,
        navigationSuiteItems = {
            TopLevelDestination.entries.forEach { destination ->
                val selected = currentDestination?.hierarchy?.any {
                    it.hasRoute(destination.route::class)
                } == true
                item(
                    selected = selected,
                    onClick = { navigateTopLevel(destination.route) },
                    colors = navItemColors,
                    icon = {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = stringResource(destination.labelRes)
                        )
                    },
                    label = { Text(stringResource(destination.labelRes)) }
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                if (!isToday) {
                    TopAppBar(
                        title = {
                            Text(
                                text = pushedTitle ?: stringResource(currentTopLevel.labelRes),
                                style = MaterialTheme.typography.titleLarge
                            )
                        },
                        navigationIcon = {
                            if (pushedTitle != null) {
                                IconButton(onClick = { navController.popBackStack() }) {
                                    Icon(Lucide.ArrowLeft, contentDescription = "Back")
                                }
                            }
                        },
                        actions = {
                            if (pushedTitle == null) {
                                IconButton(onClick = openSettings) {
                                    Icon(
                                        Icons.Outlined.Settings,
                                        contentDescription = stringResource(R.string.nav_settings)
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                }
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = DailyMindRoute.Dashboard,
                enterTransition = { fadeIn(animationSpec = tween(180)) },
                exitTransition = { fadeOut(animationSpec = tween(140)) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                composable<DailyMindRoute.Dashboard> {
                    val dashboardViewModel: DashboardViewModel = hiltViewModel()
                    val dashboardUiState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
                    DashboardScreen(
                        uiState = dashboardUiState,
                        onRefresh = dashboardViewModel::refreshDashboard,
                        onToggleDemoMode = dashboardViewModel::toggleDemoMode,
                        onCreateTaskClick = {
                            pendingOpenWorkCreate = true
                            navigateTopLevel(DailyMindRoute.Work)
                        },
                        onCreateEventClick = {
                            pendingOpenCalendarCreate = true
                            navigateTopLevel(DailyMindRoute.Calendar)
                        },
                        onAddInfoClick = { navigateTopLevel(DailyMindRoute.Inbox) },
                        onAskAiClick = { navigateTopLevel(DailyMindRoute.Assistant) },
                        onOpenWorkClick = { navigateTopLevel(DailyMindRoute.Work) },
                        onOpenInboxClick = { navigateTopLevel(DailyMindRoute.Inbox) },
                        onOpenProfileClick = openProfile
                    )
                }
                composable<DailyMindRoute.Calendar> {
                    val calendarViewModel: CalendarViewModel = hiltViewModel()
                    val calendarUiState by calendarViewModel.uiState.collectAsStateWithLifecycle()
                    CalendarScreen(
                        uiState = calendarUiState,
                        openCreateOnEntry = pendingOpenCalendarCreate,
                        onCreateSheetConsumed = { pendingOpenCalendarCreate = false },
                        onViewModeChanged = calendarViewModel::onViewModeChanged,
                        onDateSelected = calendarViewModel::onDateSelected,
                        onPreviousMonth = calendarViewModel::onPreviousMonth,
                        onNextMonth = calendarViewModel::onNextMonth,
                        onSearchQueryChanged = calendarViewModel::onSearchQueryChanged,
                        onCategoryFilterChanged = calendarViewModel::onCategoryFilterChanged,
                        onCreateCategory = calendarViewModel::createCategory,
                        onSyncClick = calendarViewModel::syncCalendar,
                        onCreateEvent = calendarViewModel::createEvent,
                        onUpdateEvent = calendarViewModel::updateEvent,
                        onDeleteEvent = calendarViewModel::deleteEvent,
                        onAddEventReminder = calendarViewModel::addEventReminder,
                        onDeleteReminder = calendarViewModel::deleteReminder,
                        onOpenSettingsClick = openSettings
                    )
                }
                composable<DailyMindRoute.Work> {
                    val workViewModel: WorkViewModel = hiltViewModel()
                    val workUiState by workViewModel.uiState.collectAsStateWithLifecycle()
                    WorkScreen(
                        uiState = workUiState,
                        openCreateOnEntry = pendingOpenWorkCreate,
                        onCreateSheetConsumed = { pendingOpenWorkCreate = false },
                        onSearchQueryChanged = workViewModel::onSearchQueryChanged,
                        onFilterSelected = workViewModel::onFilterSelected,
                        onSortSelected = workViewModel::onSortSelected,
                        onSyncClick = workViewModel::syncTasks,
                        onCreateTask = workViewModel::createTask,
                        onUpdateTask = workViewModel::updateTask,
                        onToggleTaskCompleted = workViewModel::toggleTaskCompleted,
                        onDeleteTask = workViewModel::deleteTask,
                        onAddSubtask = workViewModel::addSubtask,
                        onToggleSubtask = workViewModel::toggleSubtask,
                        onDeleteSubtask = workViewModel::deleteSubtask,
                        onAddReminder = workViewModel::addTaskReminder,
                        onDeleteReminder = workViewModel::deleteReminder,
                        onOpenInboxClick = { navigateTopLevel(DailyMindRoute.Inbox) }
                    )
                }
                composable<DailyMindRoute.Inbox> {
                    val inboxViewModel: InboxViewModel = hiltViewModel()
                    val inboxState by inboxViewModel.state.collectAsStateWithLifecycle()
                    val context = LocalContext.current
                    LaunchedEffect(inboxViewModel) {
                        inboxViewModel.messages.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                    }
                    InboxScreen(
                        state = inboxState,
                        onDraftChanged = inboxViewModel::onDraftChanged,
                        onCapture = { inboxViewModel.capture() },
                        onApprove = inboxViewModel::approve,
                        onDismiss = inboxViewModel::dismiss,
                        onRetry = inboxViewModel::retry,
                        onDelete = inboxViewModel::delete,
                        onResumeAi = inboxViewModel::resumeAi
                    )
                }
                composable<DailyMindRoute.Assistant> {
                    val assistantViewModel: AssistantViewModel = hiltViewModel()
                    val assistantState by assistantViewModel.state.collectAsStateWithLifecycle()
                    AssistantScreen(
                        state = assistantState,
                        onAsk = assistantViewModel::ask,
                        onApply = assistantViewModel::apply,
                        onApplyAll = assistantViewModel::applyAll,
                        onDismiss = assistantViewModel::dismiss,
                        onRetry = assistantViewModel::retry,
                        onClear = assistantViewModel::clearChat,
                        onOpenSettings = openSettings
                    )
                }
                composable<DailyMindRoute.Profile> {
                    val profileViewModel: ProfileViewModel = hiltViewModel()
                    val prefs by profileViewModel.preferences.collectAsStateWithLifecycle()
                    ProfileMessagesToasts(profileViewModel)
                    val connectGoogleCalendar = rememberGoogleCalendarConnector { outcome ->
                        when (outcome) {
                            is GoogleCalendarAuthorizer.Outcome.Code ->
                                profileViewModel.connectGoogleCalendar(outcome.serverAuthCode)
                            is GoogleCalendarAuthorizer.Outcome.Failed ->
                                profileViewModel.reportCalendarProblem(outcome.message)
                            GoogleCalendarAuthorizer.Outcome.Cancelled -> Unit
                        }
                    }
                    ProfileScreen(
                        preferences = prefs,
                        weekStats = profileViewModel.weekStats.collectAsStateWithLifecycle().value,
                        connectedApps = profileViewModel.connectedApps.collectAsStateWithLifecycle().value,
                        calendarBusy = profileViewModel.calendarBusy.collectAsStateWithLifecycle().value,
                        onConnectGoogleCalendar = connectGoogleCalendar,
                        onSyncGoogleCalendar = profileViewModel::syncGoogleCalendarNow,
                        onDisconnectGoogleCalendar = profileViewModel::disconnectGoogleCalendar,
                        onEditProfileClick = {
                            navController.navigate(DailyMindRoute.EditProfile) { launchSingleTop = true }
                        },
                        onOpenSettingsClick = openSettings
                    )
                }
                composable<DailyMindRoute.EditProfile> {
                    val profileViewModel: ProfileViewModel = hiltViewModel()
                    val prefs by profileViewModel.preferences.collectAsStateWithLifecycle()
                    val busy by profileViewModel.busy.collectAsStateWithLifecycle()
                    ProfileMessagesToasts(profileViewModel)
                    if (prefs.isLoaded) {
                        EditProfileScreen(
                            preferences = prefs,
                            isSaving = busy == BusyAction.SAVING,
                            onSave = { name, role, photo, removePhoto ->
                                profileViewModel.saveProfile(name, role, photo, removePhoto) {
                                    navController.popBackStack()
                                }
                            }
                        )
                    }
                }
                composable<DailyMindRoute.Settings> {
                    val context = LocalContext.current
                    val profileViewModel: ProfileViewModel = hiltViewModel()
                    val prefs by profileViewModel.preferences.collectAsStateWithLifecycle()
                    val busy by profileViewModel.busy.collectAsStateWithLifecycle()
                    ProfileMessagesToasts(profileViewModel)
                    SettingsScreen(
                        preferences = prefs,
                        isExporting = busy == BusyAction.EXPORTING,
                        isDeleting = busy == BusyAction.DELETING,
                        onThemeModeSelected = profileViewModel::setThemeMode,
                        onWorkHoursChanged = profileViewModel::setWorkHours,
                        onBriefingTimeChanged = profileViewModel::setBriefingTime,
                        onNotificationsChanged = profileViewModel::updateNotifications,
                        onAiPausedChanged = profileViewModel::setAiPaused,
                        onExportData = profileViewModel::exportData,
                        onDeleteAccount = profileViewModel::deleteAccount,
                        onOpenDataAccess = {
                            navController.navigate(DailyMindRoute.DataAccess) { launchSingleTop = true }
                        },
                        onOpenHelp = {
                            navController.navigate(DailyMindRoute.Help) { launchSingleTop = true }
                        },
                        onSignOut = onSignOut,
                        isDemoModeEnabled = workspaceUiState.isDemoModeEnabled,
                        onToggleDemoMode = workspaceViewModel::toggleDemoMode,
                        onSendTestBriefing = { BriefingScheduler.sendTestNow(context) }
                    )
                }
                composable<DailyMindRoute.DataAccess> { DataAccessScreen() }
                composable<DailyMindRoute.Help> { HelpScreen() }
            }
        }
    }
}

/** Shows the profile view model's one-off messages (export done, delete failed, ...) as toasts. */
@Composable
private fun ProfileMessagesToasts(viewModel: ProfileViewModel) {
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }
}
