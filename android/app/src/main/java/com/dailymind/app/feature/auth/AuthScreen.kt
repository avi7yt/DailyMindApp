package com.dailymind.app.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.dailymind.app.designsystem.component.DailyMindCard
import com.dailymind.app.designsystem.component.DailyMindPrimaryButton
import com.dailymind.app.designsystem.component.DailyMindStatusChip
import com.dailymind.app.designsystem.component.DailyMindTextField
import com.dailymind.app.designsystem.theme.DailyMindSpacing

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
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = DailyMindSpacing.md, vertical = DailyMindSpacing.md),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
            ) {
                DailyMindStatusChip(
                    label = "DailyMind Account",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )

                Text(
                    text = "Welcome to DailyMind",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Text(
                    text = "Sign in with Google to sync your calendar, tasks, reminders, and AI Inbox securely across devices.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                DailyMindCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Privacy Commitment",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "We never access WhatsApp or Gmail automatically.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(DailyMindSpacing.md))

                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp)
                        )
                        Text(
                            text = "Data is encrypted in transit (HTTPS) and isolated per account. Cloud AI only analyzes items you explicitly submit.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!uiState.authError.isNullOrBlank()) {
                    DailyMindCard {
                        Text(
                            text = uiState.authError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                DailyMindPrimaryButton(
                    text = "Continue with Google",
                    icon = Icons.Outlined.AccountCircle,
                    isLoading = uiState.isSigningIn,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onGoogleSignInClick(context) }
                )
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
