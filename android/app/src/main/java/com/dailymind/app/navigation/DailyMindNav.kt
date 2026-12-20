package com.dailymind.app.navigation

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
import com.dailymind.app.core.datastore.AppSessionPreferences
import com.dailymind.app.core.profile.DashboardSection
import com.dailymind.app.core.profile.InformationCategory
import com.dailymind.app.core.profile.NotificationPreferences
import com.dailymind.app.designsystem.theme.ThemeMode
import com.dailymind.app.feature.assistant.AssistantScreen
import com.dailymind.app.feature.calendar.CalendarScreen
import com.dailymind.app.feature.calendar.CalendarViewModel
import com.dailymind.app.feature.dashboard.DashboardScreen
import com.dailymind.app.feature.dashboard.DashboardViewModel
import com.dailymind.app.feature.inbox.InboxScreen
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
    sessionPreferences: AppSessionPreferences,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onRoleSelected: (String) -> Unit,
    onDashboardSectionsChanged: (List<DashboardSection>) -> Unit,
    onPreferredCategoriesChanged: (List<InformationCategory>) -> Unit,
    onNotificationPreferencesChanged: (NotificationPreferences) -> Unit,
    onDashboardConfigurationReset: () -> Unit,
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
        // Settings is a pushed screen, not a tab. Close it first; otherwise it gets saved into
        // the tab's back stack (saveState) and restored straight away (restoreState), so tapping
        // a tab — especially Today, the start destination — would just show Settings again.
        navController.popBackStack(DailyMindRoute.Settings, inclusive = true)
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val openSettings = {
        navController.navigate(DailyMindRoute.Settings) { launchSingleTop = true }
    }
    val isToday = currentDestination?.hasRoute(DailyMindRoute.Dashboard::class) == true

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
                                text = if (currentDestination?.hasRoute(DailyMindRoute.Settings::class) == true) {
                                    stringResource(R.string.nav_settings)
                                } else {
                                    stringResource(currentTopLevel.labelRes)
                                },
                                style = MaterialTheme.typography.titleLarge
                            )
                        },
                        actions = {
                            if (currentDestination?.hasRoute(DailyMindRoute.Settings::class) != true) {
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
                        onOpenSettingsClick = openSettings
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
                        onToggleDemoMode = calendarViewModel::toggleDemoMode,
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
                        onToggleDemoMode = workViewModel::toggleDemoMode,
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
                    InboxScreen(
                        uiState = workspaceUiState,
                        onToggleDemoMode = workspaceViewModel::toggleDemoMode
                    )
                }
                composable<DailyMindRoute.Assistant> {
                    AssistantScreen(
                        uiState = workspaceUiState,
                        onToggleDemoMode = workspaceViewModel::toggleDemoMode
                    )
                }
                composable<DailyMindRoute.Settings> {
                    SettingsScreen(
                        sessionPreferences = sessionPreferences,
                        onThemeModeSelected = onThemeModeSelected,
                        onRoleSelected = onRoleSelected,
                        onDashboardSectionsChanged = onDashboardSectionsChanged,
                        onPreferredCategoriesChanged = onPreferredCategoriesChanged,
                        onNotificationPreferencesChanged = onNotificationPreferencesChanged,
                        onDashboardConfigurationReset = onDashboardConfigurationReset,
                        onSignOut = onSignOut
                    )
                }
            }
        }
    }
}
