package com.dailymind.app.feature.settings

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.Forward
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ShieldCheck
import com.dailymind.app.core.network.EmailForwardStatusDto
import com.dailymind.app.designsystem.component.BadgeTone
import com.dailymind.app.designsystem.component.DailyMindBadge
import com.dailymind.app.designsystem.component.DailyMindPrimaryButton
import com.dailymind.app.designsystem.component.DailyMindSecondaryButton
import com.dailymind.app.designsystem.component.RowTrailing
import com.dailymind.app.designsystem.component.SettingsGroup
import com.dailymind.app.designsystem.component.SettingsRow
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.DailyMindTheme
import java.time.Instant
import kotlinx.coroutines.delay

private const val GMAIL_FORWARDING_SETTINGS = "https://mail.google.com/mail/u/0/#settings/fwdandpop"
private const val GMAIL_FILTER_SETTINGS = "https://mail.google.com/mail/u/0/#settings/filters"
private const val CODE_POLL_MS = 4_000L

/** Settings section: one row that opens the forwarding setup sheet. Hidden until the server answers. */
@Composable
fun EmailForwardingSection(viewModel: EmailForwardingViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }
    val status = state.status ?: return

    SettingsGroup(title = "Email forwarding") {
        SettingsRow(
            icon = Lucide.Forward,
            title = "Forward email to DailyMind",
            value = when {
                !status.available -> "Not available"
                state.isOn && status.confirmed -> "On"
                state.isOn -> "Set up"
                else -> "Off"
            },
            trailing = RowTrailing.CHEVRON,
            onClick = { open = true; viewModel.refresh() }
        )
    }

    if (open) {
        EmailForwardingSheet(
            state = state,
            onDismiss = { open = false },
            onRefresh = viewModel::refresh,
            onTurnOn = viewModel::turnOn,
            onConfirmed = viewModel::markConfirmed,
            onNewAddress = viewModel::newAddress,
            onTurnOff = viewModel::turnOff,
            onClearError = viewModel::clearError
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmailForwardingSheet(
    state: EmailForwardingUiState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onTurnOn: () -> Unit,
    onConfirmed: () -> Unit,
    onNewAddress: () -> Unit,
    onTurnOff: () -> Unit,
    onClearError: () -> Unit
) {
    val status = state.status ?: return
    val context = LocalContext.current
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }

    // While the address is new, look for Gmail's confirmation every few seconds.
    val waitingForCode = state.isOn && !status.confirmed && status.confirmationCode == null &&
        status.confirmationUrl == null
    LaunchedEffect(waitingForCode) {
        while (waitingForCode) {
            delay(CODE_POLL_MS)
            onRefresh()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DailyMindSpacing.md)
                .padding(bottom = DailyMindSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
        ) {
            Text("Forward email to DailyMind", style = MaterialTheme.typography.titleLarge)

            when {
                !status.available -> Body(
                    "Email forwarding isn't switched on for this DailyMind server yet. You can still share " +
                        "any email to DailyMind from the Gmail app."
                )
                !state.isOn -> TurnOnContent(state.busy, onTurnOn)
                status.confirmed -> DoneContent(
                    status = status,
                    context = context,
                    onNewAddress = { confirm = "new" },
                    onTurnOff = { confirm = "off" },
                    busy = state.busy
                )
                else -> SetupContent(
                    status = status,
                    context = context,
                    onConfirmed = onConfirmed,
                    onNewAddress = { confirm = "new" },
                    onTurnOff = { confirm = "off" },
                    busy = state.busy
                )
            }

            state.error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                LaunchedEffect(it) { delay(5_000); onClearError() }
            }
        }
    }

    when (confirm) {
        "new" -> AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Make a new address?") },
            text = {
                Text(
                    "Your current address stops working at once. You'll need to add the new one in Gmail and " +
                        "update any forwarding filters."
                )
            },
            confirmButton = { TextButton(onClick = { confirm = null; onNewAddress() }) { Text("Make new address") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } }
        )
        "off" -> AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Turn off forwarding?") },
            text = {
                Text(
                    "DailyMind stops accepting mail at your address. Remove it in Gmail too (Settings, then " +
                        "Forwarding and POP/IMAP) so Gmail stops sending. Inbox cards you already have stay."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirm = null; onTurnOff() }) {
                    Text("Turn off", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun TurnOnContent(busy: Boolean, onTurnOn: () -> Unit) {
    Body(
        "Get a private DailyMind address and let Gmail forward your mail to it. DailyMind reads each " +
            "email, keeps the important ones as short summaries in Inbox and suggests reminders for " +
            "anything with a date. You set it up once; after that it runs by itself."
    )
    PrivacyNote()
    DailyMindPrimaryButton(
        text = "Turn on",
        onClick = onTurnOn,
        isLoading = busy,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun SetupContent(
    status: EmailForwardStatusDto,
    context: Context,
    onConfirmed: () -> Unit,
    onNewAddress: () -> Unit,
    onTurnOff: () -> Unit,
    busy: Boolean
) {
    val address = status.address ?: return
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    AddressField(address, context)

    Step(1, "Open Gmail's forwarding settings", "On this phone it opens in the browser; Gmail's app can't change this setting.") {
        DailyMindSecondaryButton(
            text = "Open Gmail settings",
            icon = Lucide.ExternalLink,
            onClick = { openInBrowser(context, GMAIL_FORWARDING_SETTINGS) }
        )
    }

    Step(2, "Add your address", "Tap \"Add a forwarding address\", paste your DailyMind address and tap Next, then Proceed.")

    Step(3, "Confirm in Gmail", null) {
        val link = status.confirmationUrl
        val code = status.confirmationCode
        when {
            link != null -> {
                DailyMindSecondaryButton(
                    text = "Confirm in Gmail",
                    icon = Lucide.ExternalLink,
                    onClick = { openInBrowser(context, link) }
                )
                Text(
                    "Gmail sent a confirmation link. It opens in the browser; tap Confirm there, then come back.",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
                ConfirmedButton(busy, onConfirmed)
            }
            code != null -> {
                CopyField(value = code, label = "code", context = context, monospace = true)
                Text(
                    "Paste it in Gmail and tap Verify.",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
                ConfirmedButton(busy, onConfirmed)
            }
            else -> Text(
                "Waiting for Gmail's confirmation… It shows here a few seconds after step 2.",
                style = MaterialTheme.typography.bodyMedium,
                color = muted
            )
        }
    }

    Step(
        4,
        "Choose what to forward",
        "Simplest: pick \"Forward a copy of incoming mail\" to your DailyMind address. DailyMind skips " +
            "newsletters and offers. Or forward only some mail with a Gmail filter, e.g. from your college, " +
            "manager or clients, or with words like deadline, due or meeting."
    ) {
        TextButton(onClick = { openInBrowser(context, GMAIL_FILTER_SETTINGS) }) { Text("Set up a filter instead") }
    }

    PrivacyNote()

    Row(horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
        TextButton(onClick = onNewAddress, enabled = !busy) { Text("New address") }
        TextButton(onClick = onTurnOff, enabled = !busy) {
            Text("Turn off", color = MaterialTheme.colorScheme.error)
        }
    }
}

/** Shown once Gmail forwarding is confirmed: what happens now, and how to change it. */
@Composable
private fun DoneContent(
    status: EmailForwardStatusDto,
    context: Context,
    onNewAddress: () -> Unit,
    onTurnOff: () -> Unit,
    busy: Boolean
) {
    val address = status.address ?: return
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val lastReceivedAt = status.lastReceivedAt

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
        DailyMindBadge(label = "Forwarding on", tone = BadgeTone.Success, dot = true)
        Text(
            if (lastReceivedAt != null) "Last email ${relative(lastReceivedAt)}" else "Waiting for the first email",
            style = MaterialTheme.typography.bodyMedium,
            color = muted
        )
    }
    Body(
        "Gmail now forwards your mail to DailyMind. Important emails show up in Inbox with a short summary " +
            "and reminders for any dates. Newsletters and offers are skipped."
    )

    AddressField(address, context)

    Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
        Text("Change what's forwarded", style = MaterialTheme.typography.titleSmall)
        Text(
            "Forward everything, or only some mail with a Gmail filter.",
            style = MaterialTheme.typography.bodySmall,
            color = muted
        )
        Row {
            TextButton(onClick = { openInBrowser(context, GMAIL_FORWARDING_SETTINGS) }) { Text("Gmail settings") }
            TextButton(onClick = { openInBrowser(context, GMAIL_FILTER_SETTINGS) }) { Text("Set up a filter") }
        }
    }

    PrivacyNote()

    Row(horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
        TextButton(onClick = onNewAddress, enabled = !busy) { Text("New address") }
        TextButton(onClick = onTurnOff, enabled = !busy) {
            Text("Turn off", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun AddressField(address: String, context: Context) {
    Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
        Text("Your DailyMind address", style = MaterialTheme.typography.titleSmall)
        CopyField(value = address, label = "address", context = context, monospace = true)
        Text(
            "Keep it private: only mail from your own account is accepted.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Gmail can't tell DailyMind when the user confirms, so the user says so here. */
@Composable
private fun ConfirmedButton(busy: Boolean, onConfirmed: () -> Unit) {
    DailyMindPrimaryButton(
        text = "I've confirmed it",
        onClick = onConfirmed,
        isLoading = busy,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun Step(number: Int, title: String, detail: String?, content: (@Composable () -> Unit)? = null) {
    Row(horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(24.dp)
        ) {
            Text(
                number.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(top = 3.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            detail?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content?.invoke()
        }
    }
}

@Composable
private fun CopyField(value: String, label: String, context: Context, monospace: Boolean) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = DailyMindTheme.cardBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = DailyMindSpacing.sm)
        ) {
            SelectionContainer(Modifier.weight(1f)) {
                Text(
                    value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontFamily = if (monospace) FontFamily.Monospace else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { copy(context, label, value) }) {
                Icon(Lucide.Copy, contentDescription = "Copy $label", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun PrivacyNote() {
    Row(horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
        Icon(
            Lucide.ShieldCheck,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp).padding(top = 2.dp)
        )
        Text(
            "DailyMind only sees mail you forward. It keeps a short summary of important email and any " +
                "dates, never the full email, and removes unused cards after 30 days.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun copy(context: Context, label: String, value: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(label, value))
    // Android 13+ shows its own copied confirmation.
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Opens a Gmail settings page in the browser. Plain links to mail.google.com open the Gmail
 * app, which can't change forwarding, so the intent is pointed at a browser.
 */
private fun openInBrowser(context: Context, url: String) {
    val browser = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        selector = Intent(Intent.ACTION_VIEW, "https://".toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(browser)
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No browser found", Toast.LENGTH_SHORT).show()
        }
    }
}

private fun relative(iso: String): String = runCatching {
    DateUtils.getRelativeTimeSpanString(
        Instant.parse(iso).toEpochMilli(),
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS
    ).toString()
}.getOrDefault("recently")
