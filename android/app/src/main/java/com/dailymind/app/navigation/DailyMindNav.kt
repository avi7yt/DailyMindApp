package com.dailymind.app.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import com.dailymind.app.designsystem.component.AddButton
import com.dailymind.app.feature.profile.GmailCallbacks
import com.dailymind.app.feature.profile.NotionCallbacks
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import com.dailymind.app.designsystem.component.LocalBottomBarInset
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.CalendarDays
import com.composables.icons.lucide.Inbox
import com.composables.icons.lucide.ListTodo
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MessagesSquare
import com.composables.icons.lucide.Sun
import com.dailymind.app.R
import com.dailymind.app.core.auth.GoogleCalendarAuthorizer
import com.dailymind.app.core.auth.rememberGoogleCalendarConnector
import com.dailymind.app.core.auth.rememberGmailConnector
import com.dailymind.app.core.auth.rememberGoogleAccountSwitcher
import com.dailymind.app.core.briefing.BriefingScheduler
import com.dailymind.app.core.inbox.SharedTextBus
import com.dailymind.app.designsystem.component.FloatingTab
import com.dailymind.app.designsystem.component.FloatingTabBar
import com.dailymind.app.designsystem.component.FloatingTabBarHeight
import com.dailymind.app.designsystem.component.FloatingTabBarMargin
import com.dailymind.app.designsystem.component.ProfileAvatar
import com.dailymind.app.feature.assistant.AssistantScreen
import com.dailymind.app.feature.assistant.AssistantViewModel
import com.dailymind.app.feature.calendar.CalendarScreen
import com.dailymind.app.feature.calendar.CalendarViewModel
import com.dailymind.app.feature.dashboard.DashboardScreen
import com.dailymind.app.feature.dashboard.DashboardViewModel
import com.dailymind.app.feature.inbox.InboxScreen
import com.dailymind.app.feature.inbox.InboxViewModel
import com.dailymind.app.feature.profile.BusyAction
import com.dailymind.app.feature.profile.EditProfileScreen
import com.dailymind.app.feature.profile.ProfileScreen
import com.dailymind.app.feature.profile.ProfileViewModel
import com.dailymind.app.feature.settings.DataAccessScreen
import com.dailymind.app.feature.settings.HelpScreen
import com.dailymind.app.feature.settings.SettingsScreen
import com.dailymind.app.feature.work.WorkScreen
import com.dailymind.app.feature.work.WorkViewModel
import com.dailymind.app.feature.workspace.WorkspaceViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
sealed interface DailyMindRoute {
    /** The five tabs live in one destination, side by side in a pager. */
    @Serializable data object Tabs : DailyMindRoute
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

enum class TopLevelDestination(
    val route: DailyMindRoute,
    val labelRes: Int,
    val icon: ImageVector
) {
    TODAY(DailyMindRoute.Dashboard, R.string.nav_dashboard, Lucide.Sun),
    CALENDAR(DailyMindRoute.Calendar, R.string.nav_calendar, Lucide.CalendarDays),
    WORK(DailyMindRoute.Work, R.string.nav_work, Lucide.ListTodo),
    INBOX(DailyMindRoute.Inbox, R.string.nav_inbox, Lucide.Inbox),
    ASSISTANT(DailyMindRoute.Assistant, R.string.nav_assistant, Lucide.MessagesSquare)
}

/** One easing for the whole app: a quick start that settles softly (emphasized decelerate). */
private val SettleEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

private fun NavBackStackEntry.isPushed(): Boolean = pushedRoutes.any { destination.hasRoute(it) }

/** Pushed screens (Profile, Settings) slide in from the side and back out on Back; tabs swipe in a pager. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.enterFor() =
    if (targetState.isPushed()) {
        slideInHorizontally(tween(300, easing = SettleEasing)) { it / 4 } + fadeIn(tween(200))
    } else {
        fadeIn(tween(220, delayMillis = 60, easing = SettleEasing)) +
            scaleIn(tween(260, delayMillis = 60, easing = SettleEasing), initialScale = 0.97f)
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.exitFor() =
    if (targetState.isPushed()) fadeOut(tween(120)) else fadeOut(tween(90))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.popEnterFor() =
    fadeIn(tween(220, easing = SettleEasing))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.popExitFor() =
    if (initialState.isPushed()) {
        slideOutHorizontally(tween(240, easing = SettleEasing)) { it / 4 } + fadeOut(tween(180))
    } else {
        fadeOut(tween(90))
    }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    val scope = rememberCoroutineScope()

    val tabs = TopLevelDestination.entries
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val onTabs = currentDestination == null || currentDestination.hasRoute(DailyMindRoute.Tabs::class)

    var pendingOpenWorkCreate by remember { mutableStateOf(false) }
    var pendingOpenCalendarCreate by remember { mutableStateOf(false) }
    var pendingAssistantPhoto by remember { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }
    val context = LocalContext.current

    /** Close any pushed screen, then show [tab]: a neighbour slides over, a far tab is shown at once. */
    val selectTab: (TopLevelDestination) -> Unit = { tab ->
        if (!onTabs) navController.popBackStack(DailyMindRoute.Tabs, inclusive = false)
        scope.launch {
            if (kotlin.math.abs(pagerState.currentPage - tab.ordinal) <= 1) {
                pagerState.animateScrollToPage(tab.ordinal)
            } else {
                pagerState.scrollToPage(tab.ordinal)
            }
        }
    }
    val openSettings = {
        navController.navigate(DailyMindRoute.Settings) { launchSingleTop = true }
    }
    val openProfile = {
        navController.navigate(DailyMindRoute.Profile) { launchSingleTop = true }
    }

    // Text shared from another app (or a "New tasks found" tap) lands on the Inbox tab.
    val openInboxRequested by sharedTextBus.openInbox.collectAsStateWithLifecycle()
    LaunchedEffect(openInboxRequested) {
        if (openInboxRequested) {
            sharedTextBus.consumeOpenInbox()
            selectTab(TopLevelDestination.INBOX)
        }
    }
    // Text shared from another app goes to the Assistant, which turns it into tasks and events.
    val openAssistantRequested by sharedTextBus.openAssistant.collectAsStateWithLifecycle()
    LaunchedEffect(openAssistantRequested) {
        if (openAssistantRequested) {
            sharedTextBus.consumeOpenAssistant()
            selectTab(TopLevelDestination.ASSISTANT)
        }
    }
    // A tap on the daily briefing notification lands on Today.
    val openTodayRequested by sharedTextBus.openToday.collectAsStateWithLifecycle()
    LaunchedEffect(openTodayRequested) {
        if (openTodayRequested) {
            sharedTextBus.consumeOpenToday()
            selectTab(TopLevelDestination.TODAY)
        }
    }

    // A day tapped on Profile → Months opens the Calendar tab; the Calendar shows that day.
    val openCalendarRequested by sharedTextBus.openCalendar.collectAsStateWithLifecycle()
    LaunchedEffect(openCalendarRequested) {
        if (openCalendarRequested) {
            sharedTextBus.consumeOpenCalendar()
            selectTab(TopLevelDestination.CALENDAR)
        }
    }

    // Back from any tab returns to Today before leaving the app.
    BackHandler(enabled = onTabs && pagerState.currentPage != TopLevelDestination.TODAY.ordinal) {
        selectTab(TopLevelDestination.TODAY)
    }

    // The floating bar steps aside for the keyboard and for pushed screens.
    val showTabBar = onTabs && !WindowInsets.isImeVisible
    val tabBarSpace = FloatingTabBarHeight + FloatingTabBarMargin * 2

    Box(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = DailyMindRoute.Tabs,
                enterTransition = { enterFor() },
                exitTransition = { exitFor() },
                popEnterTransition = { popEnterFor() },
                popExitTransition = { popExitFor() },
                modifier = Modifier.fillMaxSize()
            ) {
                composable<DailyMindRoute.Tabs> {
                    HorizontalPager(
                        state = pagerState,
                        // Keep every tab composed. With only the neighbours kept, each swipe built the
                        // next screen from scratch (month grid, task list) just as the page settled,
                        // which is the hitch people felt. Five tabs are cheap to hold; their
                        // ViewModels live for the whole Tabs entry anyway.
                        beyondViewportPageCount = tabs.size - 1,
                        key = { tabs[it].name },
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val tab = tabs[page]
                        val bottomSpace = if (showTabBar) tabBarSpace else 0.dp
                        when (tab) {
                            TopLevelDestination.TODAY -> {
                                val dashboardViewModel: DashboardViewModel = hiltViewModel()
                                val dashboardUiState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
                                TabPage(title = null, bottomSpace = bottomSpace) {
                                    DashboardScreen(
                                        uiState = dashboardUiState,
                                        onRefresh = dashboardViewModel::refreshDashboard,
                                        onToggleDemoMode = dashboardViewModel::toggleDemoMode,
                                        // Opens the Assistant and asks straight away (shared-text path).
                                        onPlanDayClick = { summary -> sharedTextBus.share(planDayPrompt(summary)) },
                                        onOpenWorkClick = { selectTab(TopLevelDestination.WORK) },
                                        onOpenInboxClick = { selectTab(TopLevelDestination.INBOX) },
                                        onOpenProfileClick = openProfile,
                                        onSelectDay = dashboardViewModel::selectDay,
                                        onShowToday = dashboardViewModel::showToday
                                    )
                                }
                            }
                            TopLevelDestination.CALENDAR -> {
                                val calendarViewModel: CalendarViewModel = hiltViewModel()
                                val calendarUiState by calendarViewModel.uiState.collectAsStateWithLifecycle()
                                TabPage(
                                    title = stringResource(tab.labelRes),
                                    bottomSpace = bottomSpace,
                                    avatar = { TabAvatar(workspaceUiState.userInitials, workspaceUiState.userPhotoPath, openProfile) }
                                ) {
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
                                        onSetEventStatus = calendarViewModel::setEventStatus,
                                        onAddEventReminder = calendarViewModel::addEventReminder,
                                        onDeleteReminder = calendarViewModel::deleteReminder,
                                        // The Google Calendar connection lives in Settings.
                                        onConnectCalendarClick = openSettings
                                    )
                                }
                            }
                            TopLevelDestination.WORK -> {
                                val workViewModel: WorkViewModel = hiltViewModel()
                                val workUiState by workViewModel.uiState.collectAsStateWithLifecycle()
                                TabPage(
                                    title = stringResource(tab.labelRes),
                                    bottomSpace = bottomSpace,
                                    avatar = { TabAvatar(workspaceUiState.userInitials, workspaceUiState.userPhotoPath, openProfile) }
                                ) {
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
                                        onSetTaskStatus = workViewModel::setTaskStatus,
                                        onDeleteTask = workViewModel::deleteTask,
                                        onAddSubtask = workViewModel::addSubtask,
                                        onToggleSubtask = workViewModel::toggleSubtask,
                                        onDeleteSubtask = workViewModel::deleteSubtask,
                                        onAddReminder = workViewModel::addTaskReminder,
                                        onDeleteReminder = workViewModel::deleteReminder,
                                        onOpenInboxClick = { selectTab(TopLevelDestination.INBOX) }
                                    )
                                }
                            }
                            TopLevelDestination.INBOX -> {
                                val inboxViewModel: InboxViewModel = hiltViewModel()
                                val inboxState by inboxViewModel.state.collectAsStateWithLifecycle()
                                val context = LocalContext.current
                                LaunchedEffect(inboxViewModel) {
                                    inboxViewModel.messages.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                                }
                                // The page stays alive off screen; reload when it's shown so email found meanwhile appears.
                                LaunchedEffect(pagerState.settledPage) {
                                    if (pagerState.settledPage == TopLevelDestination.INBOX.ordinal) inboxViewModel.refresh()
                                }
                                TabPage(
                                    title = stringResource(tab.labelRes),
                                    bottomSpace = bottomSpace,
                                    avatar = { TabAvatar(workspaceUiState.userInitials, workspaceUiState.userPhotoPath, openProfile) },
                                    floatOver = false
                                ) {
                                    InboxScreen(
                                        state = inboxState,
                                        onApprove = inboxViewModel::approve,
                                        onDismiss = inboxViewModel::dismiss,
                                        onRetry = inboxViewModel::retry,
                                        onDelete = inboxViewModel::delete,
                                        onFilterSelected = inboxViewModel::setFilter,
                                        onOpenSettings = openSettings,
                                        onOpenAssistant = { selectTab(TopLevelDestination.ASSISTANT) },
                                        onRefresh = inboxViewModel::pullRefresh
                                    )
                                }
                            }
                            TopLevelDestination.ASSISTANT -> {
                                val assistantViewModel: AssistantViewModel = hiltViewModel()
                                val assistantState by assistantViewModel.state.collectAsStateWithLifecycle()
                                TabPage(
                                    title = stringResource(tab.labelRes),
                                    bottomSpace = bottomSpace,
                                    avatar = { TabAvatar(workspaceUiState.userInitials, workspaceUiState.userPhotoPath, openProfile) },
                                    floatOver = false
                                ) {
                                    AssistantScreen(
                                        state = assistantState,
                                        // Voice questions and suggestions also take an attached photo along.
                                        onAsk = assistantViewModel::send,
                                        onApply = assistantViewModel::apply,
                                        onApplyAll = assistantViewModel::applyAll,
                                        onDismiss = assistantViewModel::dismiss,
                                        onEdit = assistantViewModel::edit,
                                        onRetry = assistantViewModel::retry,
                                        onClear = assistantViewModel::clearChat,
                                        onOpenSettings = openSettings,
                                        onDraftConsumed = assistantViewModel::consumeDraft,
                                        onSend = assistantViewModel::send,
                                        onAttachPhoto = assistantViewModel::attachPhoto,
                                        onRemovePhoto = assistantViewModel::removePhoto,
                                        onPhotoErrorShown = assistantViewModel::clearPhotoError,
                                        openPhotoPickerOnEntry = pendingAssistantPhoto,
                                        onPhotoPickerOpened = { pendingAssistantPhoto = false },
                                        isActive = onTabs && pagerState.currentPage == TopLevelDestination.ASSISTANT.ordinal
                                    )
                                }
                            }
                        }
                    }
                }
                composable<DailyMindRoute.Profile> {
                    val profileViewModel: ProfileViewModel = hiltViewModel()
                    val prefs by profileViewModel.preferences.collectAsStateWithLifecycle()
                    ProfileMessagesToasts(profileViewModel)
                    PushedPage("Profile", onBack = { navController.popBackStack() }) {
                        ProfileScreen(
                            preferences = prefs,
                            weekStats = profileViewModel.weekStats.collectAsStateWithLifecycle().value,
                            today = java.time.LocalDate.now(),
                            onStatsPeriodChange = profileViewModel::setStatsPeriod,
                            weeklyGoal = profileViewModel.weeklyGoal.collectAsStateWithLifecycle().value,
                            onSetWeeklyGoal = profileViewModel::setWeeklyGoal,
                            activity = profileViewModel.activity.collectAsStateWithLifecycle().value,
                            monthStats = profileViewModel.monthStats.collectAsStateWithLifecycle().value,
                            onMonthFilterChange = profileViewModel::setMonthFilter,
                            onOpenCalendarDay = profileViewModel::openCalendarDay,
                            onEditProfileClick = {
                                navController.navigate(DailyMindRoute.EditProfile) { launchSingleTop = true }
                            },
                            onOpenSettingsClick = openSettings
                        )
                    }
                }
                composable<DailyMindRoute.EditProfile> {
                    val profileViewModel: ProfileViewModel = hiltViewModel()
                    val prefs by profileViewModel.preferences.collectAsStateWithLifecycle()
                    val busy by profileViewModel.busy.collectAsStateWithLifecycle()
                    ProfileMessagesToasts(profileViewModel)
                    PushedPage("Edit profile", onBack = { navController.popBackStack() }) {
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
                }
                composable<DailyMindRoute.Settings> {
                    val context = LocalContext.current
                    val profileViewModel: ProfileViewModel = hiltViewModel()
                    val prefs by profileViewModel.preferences.collectAsStateWithLifecycle()
                    val busy by profileViewModel.busy.collectAsStateWithLifecycle()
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
                    val connectGmail = rememberGmailConnector { outcome ->
                        when (outcome) {
                            is GoogleCalendarAuthorizer.Outcome.Code ->
                                profileViewModel.connectGmail(outcome.serverAuthCode)
                            is GoogleCalendarAuthorizer.Outcome.Failed ->
                                profileViewModel.reportCalendarProblem(outcome.message)
                            GoogleCalendarAuthorizer.Outcome.Cancelled -> Unit
                        }
                    }
                    // "Change account": pick another Google account, then replace the old connection.
                    val switchCalendarAccount = rememberGoogleAccountSwitcher(GoogleCalendarAuthorizer.CALENDAR_SCOPE) { outcome ->
                        when (outcome) {
                            is GoogleCalendarAuthorizer.Outcome.Code ->
                                profileViewModel.switchGoogleCalendarAccount(outcome.serverAuthCode)
                            is GoogleCalendarAuthorizer.Outcome.Failed ->
                                profileViewModel.reportCalendarProblem(outcome.message)
                            GoogleCalendarAuthorizer.Outcome.Cancelled -> Unit
                        }
                    }
                    val switchGmailAccount = rememberGoogleAccountSwitcher(GoogleCalendarAuthorizer.GMAIL_SCOPE) { outcome ->
                        when (outcome) {
                            is GoogleCalendarAuthorizer.Outcome.Code ->
                                profileViewModel.switchGmailAccount(outcome.serverAuthCode)
                            is GoogleCalendarAuthorizer.Outcome.Failed ->
                                profileViewModel.reportCalendarProblem(outcome.message)
                            GoogleCalendarAuthorizer.Outcome.Cancelled -> Unit
                        }
                    }
                    val gmailCallbacks = remember(profileViewModel, connectGmail, switchGmailAccount) {
                        GmailCallbacks(
                            connect = connectGmail,
                            scan = profileViewModel::scanGmailNow,
                            openInbox = { selectTab(TopLevelDestination.INBOX) },
                            disconnect = profileViewModel::disconnectGmail,
                            changeAccount = switchGmailAccount
                        )
                    }
                    // Coming back from Notion's consent page (in the browser) re-reads the Notion status.
                    // Gmail's status is re-read too, so a scan that finished meanwhile shows up.
                    LifecycleResumeEffect(profileViewModel) {
                        profileViewModel.refreshNotionStatus()
                        profileViewModel.refreshGmailStatus()
                        onPauseOrDispose { }
                    }
                    val notionCallbacks = remember(profileViewModel) {
                        NotionCallbacks(
                            connect = profileViewModel::connectNotion,
                            loadDatabases = profileViewModel::loadNotionDatabases,
                            closeDatabases = profileViewModel::closeNotionDatabases,
                            selectDatabase = profileViewModel::selectNotionDatabase,
                            sync = profileViewModel::syncNotionNow,
                            disconnect = profileViewModel::disconnectNotion,
                            changeAccount = profileViewModel::switchNotionAccount
                        )
                    }
                    PushedPage("Settings", onBack = { navController.popBackStack() }) {
                        SettingsScreen(
                            preferences = prefs,
                            isExporting = busy == BusyAction.EXPORTING,
                            isDeleting = busy == BusyAction.DELETING,
                            onThemeModeSelected = profileViewModel::setThemeMode,
                            onColorThemeSelected = profileViewModel::setColorTheme,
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
                            onSendTestBriefing = { BriefingScheduler.sendTestNow(context) },
                            connectedApps = profileViewModel.connectedApps.collectAsStateWithLifecycle().value,
                            calendarBusy = profileViewModel.calendarBusy.collectAsStateWithLifecycle().value,
                            onConnectGoogleCalendar = connectGoogleCalendar,
                            onSyncGoogleCalendar = profileViewModel::syncGoogleCalendarNow,
                            onDisconnectGoogleCalendar = profileViewModel::disconnectGoogleCalendar,
                            onChangeGoogleCalendarAccount = switchCalendarAccount,
                            notionBusy = profileViewModel.notionBusy.collectAsStateWithLifecycle().value,
                            notionDatabases = profileViewModel.notionDatabases.collectAsStateWithLifecycle().value,
                            notion = notionCallbacks,
                            gmailBusy = profileViewModel.gmailBusy.collectAsStateWithLifecycle().value,
                            gmail = gmailCallbacks
                        )
                    }
                }
                composable<DailyMindRoute.DataAccess> {
                    PushedPage("What DailyMind reads", onBack = { navController.popBackStack() }) { DataAccessScreen() }
                }
                composable<DailyMindRoute.Help> {
                    PushedPage("Help", onBack = { navController.popBackStack() }) { HelpScreen() }
                }
            }
        }

        AnimatedVisibility(
            visible = showTabBar,
            enter = slideInVertically(tween(260, easing = SettleEasing)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = FloatingTabBarMargin)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FloatingTabBar(
                    tabs = tabs.map { FloatingTab(stringResource(it.labelRes), it.icon) },
                    // The bar reads the pager itself, in layout/draw only, so swipes never recompose the shell.
                    pagerState = pagerState,
                    onTabSelected = { selectTab(tabs[it]) },
                    modifier = Modifier.weight(1f, fill = false)
                )
                AddButton(onClick = { showAddSheet = true })
            }
        }

        if (showAddSheet) {
            AddSheet(
                choices = AddChoice.orderFor(onCalendar = pagerState.currentPage == TopLevelDestination.CALENDAR.ordinal),
                onDismiss = { showAddSheet = false },
                onChoose = { choice ->
                    showAddSheet = false
                    when (choice) {
                        AddChoice.TASK -> {
                            pendingOpenWorkCreate = true
                            selectTab(TopLevelDestination.WORK)
                        }
                        AddChoice.EVENT -> {
                            pendingOpenCalendarCreate = true
                            selectTab(TopLevelDestination.CALENDAR)
                        }
                        AddChoice.PASTE -> {
                            val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                            val text = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
                                ?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                            if (text.isNotEmpty()) sharedTextBus.share(text)
                            else {
                                Toast.makeText(context, "Copy a message first, then tap Paste a message", Toast.LENGTH_SHORT).show()
                                selectTab(TopLevelDestination.ASSISTANT)
                            }
                        }
                        AddChoice.PHOTO -> {
                            pendingAssistantPhoto = true
                            selectTab(TopLevelDestination.ASSISTANT)
                        }
                    }
                }
            )
        }
    }
}

/**
 * One tab's page: its own title bar (so headers move with the swipe), then the screen.
 * [title] null means the screen draws its own header (Today). [bottomSpace] keeps content clear
 * of the floating tab bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabPage(
    title: String?,
    bottomSpace: Dp,
    avatar: @Composable () -> Unit = {},
    floatOver: Boolean = true,
    content: @Composable () -> Unit
) {
    // Scrolling screens run under the floating bar and pad their own end by this much; screens
    // with a composer at the bottom (Inbox, Assistant) get a reserved strip instead.
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val body: @Composable () -> Unit = {
        if (floatOver) {
            CompositionLocalProvider(LocalBottomBarInset provides bottomSpace + navBar) { content() }
        } else {
            Box(Modifier.fillMaxSize().padding(bottom = bottomSpace + navBar)) { content() }
        }
    }
    if (title == null) {
        Box(modifier = Modifier.fillMaxSize()) {
            body()
            // The screen draws its own header; keep scrolled content out from under the status bar.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(MaterialTheme.colorScheme.background)
            )
        }
        return
    }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scroll.nestedScrollConnection)
    ) {
        TopAppBar(
            title = { Text(title, style = MaterialTheme.typography.headlineMedium) },
            actions = { avatar() },
            scrollBehavior = scroll,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.background
            )
        )
        if (scroll.state.overlappedFraction > 0.01f) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { body() }
    }
}

@Composable
private fun TabAvatar(initials: String, photoPath: String, onClick: () -> Unit) {
    // Settings lives inside Profile, so every tab only offers the avatar.
    ProfileAvatar(
        initials = initials,
        photoPath = photoPath,
        size = 36.dp,
        contentDescription = "Profile",
        onClick = onClick,
        modifier = Modifier.padding(end = 12.dp)
    )
}

/** A screen opened on top of the tabs: back arrow and title, no tab bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PushedPage(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") }
                    },
                    scrollBehavior = scroll,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.background
                    )
                )
                if (scroll.state.overlappedFraction > 0.01f) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) { content() }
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

/** What "Plan my day" on the daily briefing asks the Assistant. */
internal fun planDayPrompt(briefingSummary: String): String =
    "Plan my day from today's briefing: \"${briefingSummary.trim().take(600)}\" " +
        "Tell me what to do first and in what order, with times. Suggest reminders or tasks I should add."
