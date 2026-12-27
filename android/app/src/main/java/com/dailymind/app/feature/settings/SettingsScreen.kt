package com.dailymind.app.feature.settings

import com.dailymind.app.designsystem.theme.themeColors
import com.dailymind.app.designsystem.theme.ColorTheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import com.dailymind.app.feature.profile.ConnectedAppState
import com.dailymind.app.feature.profile.ConnectedAppsGroup
import com.dailymind.app.feature.profile.GmailCallbacks
import com.dailymind.app.feature.profile.NotionCallbacks
import com.dailymind.app.feature.profile.NotionDatabasesState
import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.BellRing
import com.composables.icons.lucide.BriefcaseBusiness
import com.composables.icons.lucide.CircleHelp
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.EyeOff
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.FlaskConical
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.ListPlus
import com.composables.icons.lucide.LogOut
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MessageSquare
import com.composables.icons.lucide.Palette
import com.composables.icons.lucide.Pause
import com.composables.icons.lucide.ScanEye
import com.composables.icons.lucide.Shield
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.Sunrise
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.TriangleAlert
import com.dailymind.app.BuildConfig
import com.dailymind.app.core.datastore.AppSessionPreferences
import com.dailymind.app.core.notifications.ReminderNotifications
import com.dailymind.app.core.profile.NotificationPreferences
import com.dailymind.app.designsystem.component.RowTrailing
import com.dailymind.app.designsystem.component.SettingsDivider
import com.dailymind.app.designsystem.component.SettingsGroup
import com.dailymind.app.designsystem.component.SettingsRow
import com.dailymind.app.designsystem.component.SettingsSwitchRow
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.ThemeMode
import com.dailymind.app.feature.profile.ScreenColumn
import java.time.LocalDate

/** Links opened from Settings. Fill these in before release; blank ones show "Coming soon". */
object AppLinks {
    const val SUPPORT_EMAIL = ""
    const val PRIVACY_POLICY_URL = ""
    const val TERMS_URL = ""
}

@Composable
fun SettingsScreen(
    preferences: AppSessionPreferences,
    isExporting: Boolean,
    isDeleting: Boolean,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onColorThemeSelected: (ColorTheme) -> Unit,
    onWorkHoursChanged: (startMinutes: Int, endMinutes: Int) -> Unit,
    onBriefingTimeChanged: (Int) -> Unit,
    onNotificationsChanged: ((NotificationPreferences) -> NotificationPreferences) -> Unit,
    onAiPausedChanged: (Boolean) -> Unit,
    onExportData: (Uri) -> Unit,
    onDeleteAccount: () -> Unit,
    onOpenDataAccess: () -> Unit,
    onOpenHelp: () -> Unit,
    onSignOut: () -> Unit,
    isDemoModeEnabled: Boolean,
    onToggleDemoMode: () -> Unit,
    onSendTestBriefing: () -> Unit = {},
    connectedApps: List<ConnectedAppState> = emptyList(),
    calendarBusy: Boolean = false,
    onConnectGoogleCalendar: () -> Unit = {},
    onSyncGoogleCalendar: () -> Unit = {},
    onDisconnectGoogleCalendar: () -> Unit = {},
    onChangeGoogleCalendarAccount: (String?) -> Unit = {},
    notionBusy: Boolean = false,
    notionDatabases: NotionDatabasesState = NotionDatabasesState.Closed,
    notion: NotionCallbacks = NotionCallbacks(),
    gmailBusy: Boolean = false,
    gmail: GmailCallbacks = GmailCallbacks(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val is24h = DateFormat.is24HourFormat(context)
    val notifications = preferences.notificationPreferences

    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    // Work hours are picked in two steps; this holds the start time between them.
    var pendingWorkStart by rememberSaveable { mutableStateOf<Int?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(onExportData) }

    ScreenColumn(modifier) {
        SettingsGroup("Preferences") {
            SettingsRow(
                icon = Lucide.BriefcaseBusiness,
                title = "Work hours",
                value = "${formatTime(preferences.workStartMinutes, is24h)} – ${formatTime(preferences.workEndMinutes, is24h)}",
                onClick = { dialog = SettingsDialog.WorkStart }
            )
            SettingsDivider()
            SettingsRow(
                icon = Lucide.Sunrise,
                title = "Daily briefing",
                value = formatTime(preferences.briefingMinutes, is24h),
                onClick = { dialog = SettingsDialog.Briefing }
            )
            SettingsDivider()
            SettingsRow(
                icon = Lucide.Palette,
                title = "Theme",
                value = "${preferences.colorTheme.label} · ${preferences.themeMode.label}",
                onClick = { dialog = SettingsDialog.Theme }
            )
        }

        if (connectedApps.isNotEmpty()) {
            ConnectedAppsGroup(
                connectedApps = connectedApps,
                calendarBusy = calendarBusy,
                onConnectGoogleCalendar = onConnectGoogleCalendar,
                onSyncGoogleCalendar = onSyncGoogleCalendar,
                onDisconnectGoogleCalendar = onDisconnectGoogleCalendar,
                onChangeGoogleCalendarAccount = onChangeGoogleCalendarAccount,
                notionBusy = notionBusy,
                notionDatabases = notionDatabases,
                notion = notion,
                gmailBusy = gmailBusy,
                gmail = gmail
            )
        }

        EmailForwardingSection()

        SettingsGroup("Notifications") {
            ReminderAccessRows()
            SettingsSwitchRow(
                icon = Lucide.Bell,
                title = "Daily briefing",
                checked = notifications.dailyBriefingEnabled,
                onCheckedChange = { on -> onNotificationsChanged { it.copy(dailyBriefingEnabled = on) } }
            )
            SettingsDivider()
            SettingsSwitchRow(
                icon = Lucide.BellRing,
                title = "Deadline reminders",
                checked = notifications.deadlineAlertsEnabled,
                onCheckedChange = { on -> onNotificationsChanged { it.copy(deadlineAlertsEnabled = on) } }
            )
            SettingsDivider()
            SettingsSwitchRow(
                icon = Lucide.ListPlus,
                title = "New tasks found",
                checked = notifications.newTasksFoundEnabled,
                onCheckedChange = { on -> onNotificationsChanged { it.copy(newTasksFoundEnabled = on) } }
            )
            SettingsDivider()
            SettingsSwitchRow(
                icon = Lucide.EyeOff,
                title = "Hide on lock screen",
                checked = notifications.hideSensitiveLockScreen,
                onCheckedChange = { on -> onNotificationsChanged { it.copy(hideSensitiveLockScreen = on) } }
            )
        }

        SettingsGroup("AI and privacy") {
            SettingsRow(
                icon = Lucide.ScanEye,
                title = "What DailyMind reads",
                trailing = RowTrailing.CHEVRON,
                onClick = onOpenDataAccess
            )
            SettingsDivider()
            SettingsSwitchRow(
                icon = Lucide.Pause,
                title = "Pause AI",
                checked = preferences.aiPaused,
                onCheckedChange = onAiPausedChanged
            )
            SettingsDivider()
            SettingsRow(
                icon = Lucide.Download,
                title = "Export my data",
                enabled = !isExporting,
                onClick = { exportLauncher.launch("dailymind-export-${LocalDate.now()}.json") },
                trailingContent = if (isExporting) {
                    { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) }
                } else null
            )
            SettingsDivider()
            SettingsRow(
                icon = Lucide.Trash2,
                title = "Delete account",
                contentColor = MaterialTheme.colorScheme.error,
                iconTint = MaterialTheme.colorScheme.error,
                enabled = !isDeleting,
                onClick = { dialog = SettingsDialog.DeleteAccount },
                trailingContent = if (isDeleting) {
                    { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) }
                } else null
            )
        }

        SettingsGroup("Support") {
            SettingsRow(
                icon = Lucide.CircleHelp,
                title = "Help",
                trailing = RowTrailing.CHEVRON,
                onClick = onOpenHelp
            )
            SettingsDivider()
            SettingsRow(
                icon = Lucide.MessageSquare,
                title = "Send feedback",
                trailing = RowTrailing.EXTERNAL,
                onClick = { sendFeedback(context) }
            )
            SettingsDivider()
            SettingsRow(
                icon = Lucide.Star,
                title = "Rate the app",
                trailing = RowTrailing.EXTERNAL,
                onClick = { openStoreListing(context) }
            )
        }

        SettingsGroup("About") {
            SettingsRow(icon = Lucide.Info, title = "Version", value = BuildConfig.VERSION_NAME)
            SettingsDivider()
            SettingsRow(
                icon = Lucide.Shield,
                title = "Privacy policy",
                trailing = RowTrailing.EXTERNAL,
                onClick = { openUrl(context, AppLinks.PRIVACY_POLICY_URL) }
            )
            SettingsDivider()
            SettingsRow(
                icon = Lucide.FileText,
                title = "Terms",
                trailing = RowTrailing.EXTERNAL,
                onClick = { openUrl(context, AppLinks.TERMS_URL) }
            )
        }

        if (BuildConfig.DEBUG) {
            SettingsGroup("Developer") {
                SettingsSwitchRow(
                    icon = Lucide.FlaskConical,
                    title = "Sample data",
                    checked = isDemoModeEnabled,
                    onCheckedChange = { onToggleDemoMode() }
                )
                SettingsDivider()
                SettingsRow(
                    icon = Lucide.BellRing,
                    title = "Send briefing now",
                    onClick = onSendTestBriefing
                )
            }
        }

        SettingsGroup(title = null) {
            SettingsRow(
                icon = Lucide.LogOut,
                title = "Sign out",
                contentColor = MaterialTheme.colorScheme.error,
                iconTint = MaterialTheme.colorScheme.error,
                onClick = { dialog = SettingsDialog.SignOut }
            )
        }
    }

    when (dialog) {
        SettingsDialog.WorkStart -> TimePickerDialog(
            title = "Work starts",
            initialMinutes = preferences.workStartMinutes,
            is24h = is24h,
            confirmLabel = "Next",
            onDismiss = { dialog = null },
            onConfirm = { start ->
                pendingWorkStart = start
                dialog = SettingsDialog.WorkEnd
            }
        )
        SettingsDialog.WorkEnd -> TimePickerDialog(
            title = "Work ends",
            initialMinutes = preferences.workEndMinutes,
            is24h = is24h,
            confirmLabel = "Save",
            onDismiss = {
                pendingWorkStart = null
                dialog = null
            },
            onConfirm = { end ->
                onWorkHoursChanged(pendingWorkStart ?: preferences.workStartMinutes, end)
                pendingWorkStart = null
                dialog = null
            }
        )
        SettingsDialog.Briefing -> TimePickerDialog(
            title = "Daily briefing time",
            initialMinutes = preferences.briefingMinutes,
            is24h = is24h,
            confirmLabel = "Save",
            onDismiss = { dialog = null },
            onConfirm = {
                onBriefingTimeChanged(it)
                dialog = null
            }
        )
        // Stays open so each change shows on the app behind it straight away.
        SettingsDialog.Theme -> ThemeDialog(
            selected = preferences.themeMode,
            selectedColor = preferences.colorTheme,
            onSelect = onThemeModeSelected,
            onSelectColor = onColorThemeSelected,
            onDismiss = { dialog = null }
        )
        SettingsDialog.DeleteAccount -> AlertDialog(
            onDismissRequest = { dialog = null },
            icon = { Icon(Lucide.TriangleAlert, contentDescription = null) },
            title = { Text("Delete account?") },
            text = {
                Text(
                    "This permanently deletes your account, tasks, events and reminders. It can't be undone.",
                    textAlign = TextAlign.Center
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    dialog = null
                    onDeleteAccount()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } }
        )
        SettingsDialog.SignOut -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Sign out?") },
            text = { Text("Data on this phone will be removed. It stays in your account.") },
            confirmButton = {
                TextButton(onClick = {
                    dialog = null
                    onSignOut()
                }) { Text("Sign out", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } }
        )
        null -> Unit
    }
}

private enum class SettingsDialog { WorkStart, WorkEnd, Briefing, Theme, DeleteAccount, SignOut }

private val ThemeMode.label: String
    get() = when (this) {
        ThemeMode.SYSTEM -> "System"
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
    }

internal fun formatTime(minutesOfDay: Int, is24h: Boolean): String {
    val h = minutesOfDay / 60
    val m = minutesOfDay % 60
    return if (is24h) {
        "%d:%02d".format(h, m)
    } else {
        val h12 = if (h % 12 == 0) 12 else h % 12
        "%d:%02d %s".format(h12, m, if (h < 12) "AM" else "PM")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimePickerDialog(
    title: String,
    initialMinutes: Int,
    is24h: Boolean,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initialMinutes / 60,
        initialMinute = initialMinutes % 60,
        is24Hour = is24h
    )
    BasicAlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(horizontal = DailyMindSpacing.md)
        ) {
            Column(
                modifier = Modifier.padding(DailyMindSpacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.fillMaxWidth().padding(bottom = DailyMindSpacing.md)
                )
                TimePicker(state = state)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) { Text(confirmLabel) }
                }
            }
        }
    }
}

@Composable
private fun ThemeDialog(
    selected: ThemeMode,
    selectedColor: ColorTheme,
    onSelect: (ThemeMode) -> Unit,
    onSelectColor: (ColorTheme) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Theme") },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)) {
            ColorThemePicker(selectedColor, onSelectColor)
            Column(Modifier.selectableGroup()) {
                listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM).forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = mode == selected, role = Role.RadioButton, onClick = { onSelect(mode) }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = mode == selected, onClick = null)
                        Spacer(Modifier.size(DailyMindSpacing.sm))
                        Text(mode.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
          }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

/** Four swatches, each drawn in its own theme for the current light or dark mode. */
@Composable
private fun ColorThemePicker(selected: ColorTheme, onSelect: (ColorTheme) -> Unit) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        ColorTheme.entries.forEach { theme ->
            val colors = themeColors(theme, dark)
            val isSelected = theme == selected
            Column(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(theme) })
                    .padding(vertical = DailyMindSpacing.xxs, horizontal = DailyMindSpacing.xxs),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)
            ) {
                // The theme's page, with its main colour and its "done" colour on it.
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                            shape = MaterialTheme.shapes.medium
                        )
                        .padding(4.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(colors.scheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(16.dp).clip(CircleShape).background(colors.scheme.primary))
                        Box(Modifier.size(16.dp).clip(CircleShape).background(colors.extended.success))
                    }
                }
                Text(
                    theme.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun sendFeedback(context: Context) {
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        .putExtra(Intent.EXTRA_SUBJECT, "DailyMind feedback (v${BuildConfig.VERSION_NAME})")
    if (AppLinks.SUPPORT_EMAIL.isNotBlank()) {
        intent.putExtra(Intent.EXTRA_EMAIL, arrayOf(AppLinks.SUPPORT_EMAIL))
    }
    startOrToast(context, intent, "No email app found")
}

private fun openStoreListing(context: Context) {
    val pkg = context.packageName.removeSuffix(".debug")
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
    } catch (_: ActivityNotFoundException) {
        openUrl(context, "https://play.google.com/store/apps/details?id=$pkg")
    }
}

private fun openUrl(context: Context, url: String) {
    if (url.isBlank()) {
        Toast.makeText(context, "Coming soon", Toast.LENGTH_SHORT).show()
        return
    }
    startOrToast(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)), "No browser found")
}

private fun startOrToast(context: Context, intent: Intent, failure: String) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, failure, Toast.LENGTH_SHORT).show()
    }
}

/**
 * Shows whether reminders can actually alert the user, with a shortcut to fix each problem.
 * Re-checked every time the screen resumes (e.g. after returning from system settings).
 */
@Composable
private fun ReminderAccessRows() {
    val context = LocalContext.current
    var notificationsAllowed by remember { mutableStateOf(true) }
    var exactAllowed by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        notificationsAllowed = ReminderNotifications.canPost(context)
        exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        onPauseOrDispose { }
    }

    if (!notificationsAllowed) {
        AccessWarningRow(title = "Notifications are off", action = "Turn on") {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
        }
    }
    if (!exactAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        AccessWarningRow(title = "Reminders may be late", action = "Allow") {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .setData(Uri.parse("package:${context.packageName}"))
            )
        }
    }
}

@Composable
private fun AccessWarningRow(title: String, action: String, onAction: () -> Unit) {
    Box(Modifier.padding(horizontal = DailyMindSpacing.xs, vertical = DailyMindSpacing.xxs)) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
        ) {
            SettingsRow(
                icon = Lucide.TriangleAlert,
                title = title,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                iconTint = MaterialTheme.colorScheme.onErrorContainer,
                onClick = onAction,
                trailingContent = {
                    Text(
                        action,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            )
        }
    }
}
