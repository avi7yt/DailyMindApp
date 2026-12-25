package com.dailymind.app.feature.auth

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ClipboardPaste
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ShieldCheck
import com.dailymind.app.R
import com.dailymind.app.designsystem.component.DailyMindPrimaryButton
import com.dailymind.app.designsystem.component.DailyMindTextField
import com.dailymind.app.designsystem.component.Postmark
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.DailyMindTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Sign-in shows the promise working: a reminder DailyMind fired for a deadline someone pasted.
 * The reminder is an example, labelled as one. Google is the only way in.
 */
@Composable
fun AuthScreen(
    uiState: AuthUiState,
    onGoogleSignInClick: (android.content.Context) -> Unit,
    onDismissDebugDialog: () -> Unit,
    onDebugEmailChanged: (String) -> Unit,
    onDebugNameChanged: (String) -> Unit,
    onConfirmDebugSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // The blue sheet takes the spare height on tall screens; everything scrolls on short ones.
                ExampleSheet(Modifier.weight(1f))
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = DailyMindSpacing.lg)
                        .padding(top = DailyMindSpacing.lg, bottom = DailyMindSpacing.md)
                ) {
                    Text(
                        text = "Paste a message. DailyMind reminds you before it’s due.",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(DailyMindSpacing.xs))
                    Text(
                        text = "Sign in with Google to keep your calendar, tasks and reminders in sync across your devices.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(DailyMindSpacing.lg))
                    PrivacyLine(
                        icon = Lucide.ShieldCheck,
                        title = "Privacy commitment",
                        text = "We never access WhatsApp or Gmail automatically."
                    )
                    Spacer(Modifier.height(DailyMindSpacing.sm))
                    PrivacyLine(
                        icon = Lucide.Lock,
                        title = null,
                        text = "Data is encrypted in transit (HTTPS) and isolated per account. Cloud AI only analyzes items you explicitly submit."
                    )

                    Spacer(Modifier.height(DailyMindSpacing.lg))

                    if (!uiState.authError.isNullOrBlank()) {
                        Text(
                            text = uiState.authError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(bottom = DailyMindSpacing.sm)
                        )
                    }
                    DailyMindPrimaryButton(
                        text = "Continue with Google",
                        isLoading = uiState.isSigningIn,
                        leading = {
                            // Google's full-colour G sits on a white disc against the ink button.
                            Surface(shape = CircleShape, color = Color.White, modifier = Modifier.size(24.dp)) {
                                Image(
                                    painterResource(R.drawable.ic_google_g),
                                    contentDescription = null,
                                    modifier = Modifier.padding(4.dp)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onGoogleSignInClick(context) }
                    )
                }
            }
        }
    }

    if (uiState.showDebugSignInDialog) {
        AlertDialog(
            onDismissRequest = onDismissDebugDialog,
            title = { Text("Debug Preview Sign-In") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)) {
                    Text(
                        text = "Google sign-in isn't configured for this build (no Web client ID). Use a local dev account instead; it signs in to the backend via /auth/dev-session.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DailyMindTextField(
                        value = uiState.debugName,
                        onValueChange = onDebugNameChanged,
                        label = "Display Name",
                        placeholder = "Your name",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )
                    DailyMindTextField(
                        value = uiState.debugEmail,
                        onValueChange = onDebugEmailChanged,
                        label = "Google Email",
                        placeholder = "you@example.com",
                        errorMessage = uiState.debugEmailError,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Done
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onConfirmDebugSignIn) {
                    Text("Sign In")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDebugDialog) {
                    Text("Cancel")
                }
            }
        )
    }
}

/** The letter-blue top sheet: the wordmark and an example reminder from a pasted message. */
@Composable
private fun ExampleSheet(modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = modifier.fillMaxWidth()) {
        Column(
            horizontalAlignment = Alignment.Start,
            modifier = Modifier
                .fillMaxSize()
                .wrapContentWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .padding(horizontal = DailyMindSpacing.lg)
                .padding(top = DailyMindSpacing.md, bottom = DailyMindSpacing.lg)
        ) {
            Text(
                "DailyMind",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            // The example sits in the middle of the sheet, never closer than 32dp to the wordmark.
            Spacer(Modifier.weight(1f).heightIn(min = DailyMindSpacing.xl))
            Text(
                "Example",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
            )
            Spacer(Modifier.height(DailyMindSpacing.xs))
            PastedMessage()
            // The paste becomes a reminder: a short hairline joins the two slips.
            Box(
                Modifier
                    .padding(start = DailyMindSpacing.lg)
                    .width(1.dp)
                    .height(DailyMindSpacing.md)
                    .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.32f))
            )
            ExampleReminder()
        }
    }
}

/** The message as it arrived: what the person pasted, quoted, with where and when it came from. */
@Composable
private fun PastedMessage() {
    Surface(
        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.06f),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(DailyMindSpacing.md),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)
        ) {
            Icon(
                Lucide.ClipboardPaste,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                modifier = Modifier.padding(top = 2.dp).size(16.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Pasted from CSE-B group \u00b7 9:12 AM",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                )
                Text(
                    "\u201cDBMS assignment due today 5pm, submit on portal\u201d",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

/** A white slip shaped like DailyMind's reminder notification, stamped with today's 5 PM. */
@Composable
private fun ExampleReminder() {
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val dueMs = remember { LocalDate.now(zone).atTime(LocalTime.of(17, 0)).atZone(zone).toInstant().toEpochMilli() }
    // The one moment: the postmark stamps onto the slip. Skipped when animations are off.
    val animate = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val stamp = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (animate) stamp.animateTo(1f, tween(durationMillis = 380, delayMillis = 350, easing = StampEasing))
    }

    Surface(
        color = DailyMindTheme.colors.cardSurface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = "Example reminder: Submit DBMS assignment, due today at 5 PM, from the CSE-B group"
            }
    ) {
        Row(
            modifier = Modifier.padding(start = DailyMindSpacing.md, end = DailyMindSpacing.sm, top = DailyMindSpacing.sm, bottom = DailyMindSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        painterResource(R.drawable.ic_stat_dailymind),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        "DailyMind \u00b7 Due in 1 hour",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    "Submit DBMS assignment",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Today \u00b7 from CSE-B group",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Postmark(
                epochMs = dueMs,
                urgent = true,
                zone = zone,
                dateOnly = false,
                modifier = Modifier.graphicsLayer {
                    val scale = 1.35f - 0.35f * stamp.value
                    scaleX = scale
                    scaleY = scale
                    alpha = stamp.value
                }
            )
        }
    }
}

@Composable
private fun PrivacyLine(icon: ImageVector, title: String?, text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp).size(18.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            }
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A sharp ease-out, so the postmark lands like a stamp hitting paper. */
private val StampEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
