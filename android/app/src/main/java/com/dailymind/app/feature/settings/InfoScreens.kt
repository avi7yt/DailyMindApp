package com.dailymind.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.composables.icons.lucide.BellRing
import com.composables.icons.lucide.Briefcase
import com.composables.icons.lucide.EyeOff
import com.composables.icons.lucide.Inbox
import com.composables.icons.lucide.ListChecks
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pause
import com.composables.icons.lucide.Plug
import com.composables.icons.lucide.CloudOff
import com.dailymind.app.designsystem.component.LineIconSize
import com.dailymind.app.designsystem.component.SettingsDivider
import com.dailymind.app.designsystem.component.SettingsGroup
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.feature.profile.ScreenColumn

/** "What DailyMind reads": a plain list of what is and isn't used. */
@Composable
fun DataAccessScreen(modifier: Modifier = Modifier) {
    ScreenColumn(modifier) {
        SettingsGroup("DailyMind reads") {
            InfoRow(Lucide.ListChecks, "Tasks and events", "Only the ones you add.")
            SettingsDivider()
            InfoRow(Lucide.Inbox, "Inbox items", "Important email summaries, and text you pasted into the Inbox before.")
            SettingsDivider()
            InfoRow(Lucide.Plug, "Connected apps", "Your Google Calendar events, tasks from the one Notion database you choose, and your last 3 days of inbox email to find tasks, only after you connect them. You can disconnect anytime.")
        }
        SettingsGroup("DailyMind never reads") {
            InfoRow(Lucide.EyeOff, "Other apps", "No messages, photos or files you didn't share.")
        }
        SettingsGroup("You're in control") {
            InfoRow(Lucide.Pause, "Pause AI", "Stops all AI processing until you turn it back on.")
        }
    }
}

@Composable
fun HelpScreen(modifier: Modifier = Modifier) {
    ScreenColumn(modifier) {
        SettingsGroup("Common questions") {
            InfoRow(
                Lucide.BellRing,
                "Reminders arrive late",
                "Allow notifications and \"Alarms & reminders\". On some phones, also let DailyMind run in the background in battery settings."
            )
            SettingsDivider()
            InfoRow(
                Lucide.CloudOff,
                "Changes aren't syncing",
                "Check your connection. DailyMind syncs when you open it and every few hours. Pull down on Today, Calendar or Work to sync now."
            )
            SettingsDivider()
            InfoRow(
                Lucide.Briefcase,
                "Changing your work role",
                "Profile → Edit profile. Your Today layout changes; your tasks stay the same."
            )
        }
    }
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, body: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = DailyMindSpacing.md, vertical = DailyMindSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(LineIconSize)
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
