package com.dailymind.app.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.School
import com.dailymind.app.designsystem.component.DailyMindFilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.dailymind.app.core.profile.UserRole
import com.dailymind.app.designsystem.component.DailyMindCard
import com.dailymind.app.designsystem.component.DailyMindPrimaryButton
import com.dailymind.app.designsystem.component.DailyMindSectionHeader
import com.dailymind.app.designsystem.component.DailyMindTextField
import com.dailymind.app.designsystem.theme.DailyMindSpacing

private val roleOptions = UserRole.entries.map { it.tag to it.displayName }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSetupScreen(
    email: String,
    uiState: ProfileSetupUiState,
    onFullNameChanged: (String) -> Unit,
    onRoleChanged: (String) -> Unit,
    onInstitutionChanged: (String) -> Unit,
    onTimezoneChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
            ) {
                DailyMindSectionHeader(
                    title = "Set up your workspace",
                    subtitle = if (email.isNotBlank()) "Signed in as $email" else "Personalize how DailyMind organizes your deadlines"
                )

                DailyMindCard {
                    Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)) {
                        DailyMindTextField(
                            value = uiState.fullName,
                            onValueChange = onFullNameChanged,
                            label = "Full Name",
                            placeholder = "Your name",
                            leadingIcon = Icons.Outlined.Person,
                            errorMessage = uiState.fullNameError,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
                            Text(
                                text = "How do you work?",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)
                            ) {
                                roleOptions.forEach { (key, label) ->
                                    DailyMindFilterChip(
                                        selected = uiState.roleTag == key,
                                        onClick = { onRoleChanged(key) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        val selectedRole = UserRole.fromTag(uiState.roleTag)
                        DailyMindTextField(
                            value = uiState.institution,
                            onValueChange = onInstitutionChanged,
                            label = "${selectedRole.organizationLabel} (Optional)",
                            placeholder = when (selectedRole) {
                                UserRole.STUDENT -> "e.g., NIT, B.Tech CSE"
                                UserRole.FREELANCER -> "e.g., Independent / Studio"
                                UserRole.STARTUP_FOUNDER -> "e.g., DailyMind Labs"
                                UserRole.PROFESSIONAL, UserRole.TEAM_MANAGER -> "e.g., Engineering Team"
                            },
                            leadingIcon = if (selectedRole == UserRole.STUDENT) {
                                Icons.Outlined.School
                            } else {
                                Icons.Outlined.Badge
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                        )

                        DailyMindTextField(
                            value = uiState.timezone,
                            onValueChange = onTimezoneChanged,
                            label = "Timezone",
                            placeholder = "Asia/Kolkata",
                            supportingText = "Used for deadline extraction and daily briefings",
                            leadingIcon = Icons.Outlined.Public,
                            errorMessage = uiState.timezoneError,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(DailyMindSpacing.xxs))

                DailyMindPrimaryButton(
                    text = "Save & Open DailyMind",
                    isLoading = uiState.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onSubmit
                )
            }
        }
    }
}
