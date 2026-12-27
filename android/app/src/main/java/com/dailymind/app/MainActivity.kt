package com.dailymind.app

import android.widget.Toast
import android.content.Intent
import com.dailymind.app.core.briefing.BriefingNotifications
import com.dailymind.app.core.inbox.InboxNotifications
import com.dailymind.app.core.inbox.SharedTextBus
import javax.inject.Inject
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailymind.app.designsystem.theme.DailyMindTheme
import com.dailymind.app.designsystem.theme.ColorTheme
import com.dailymind.app.designsystem.theme.ThemeMode
import com.dailymind.app.feature.auth.AuthScreen
import com.dailymind.app.feature.auth.AuthViewModel
import com.dailymind.app.feature.auth.ProfileSetupScreen
import com.dailymind.app.feature.onboarding.OnboardingScreen
import com.dailymind.app.navigation.DailyMindAppShell
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val authViewModel: AuthViewModel by viewModels()

    @Inject lateinit var sharedTextBus: SharedTextBus

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Only on a fresh launch: after rotation the intent would otherwise be processed twice.
        if (savedInstanceState == null) handleIncomingIntent(intent)

        splashScreen.setKeepOnScreenCondition {
            !authViewModel.sessionPreferences.value.isLoaded
        }

        setContent {
            val sessionPrefs by authViewModel.sessionPreferences.collectAsStateWithLifecycle()
            val authUiState by authViewModel.authState.collectAsStateWithLifecycle()
            val profileUiState by authViewModel.profileState.collectAsStateWithLifecycle()

            val systemDark = isSystemInDarkTheme()
            val isDark = when (sessionPrefs.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            LaunchedEffect(sessionPrefs.isLoaded, sessionPrefs.isSignedIn) {
                if (sessionPrefs.isLoaded && sessionPrefs.isSignedIn) {
                    authViewModel.seedProfileFromSession(sessionPrefs)
                }
            }

            // Sign-in always shows Ink; the chosen colour theme applies once signed in.
            DailyMindTheme(
                themeMode = sessionPrefs.themeMode,
                colorTheme = if (sessionPrefs.isSignedIn) sessionPrefs.colorTheme else ColorTheme.INK
            ) {
                if (!sessionPrefs.isLoaded) return@DailyMindTheme

                when {
                    !sessionPrefs.onboardingCompleted -> {
                        OnboardingScreen(
                            onFinished = authViewModel::completeOnboarding
                        )
                    }
                    !sessionPrefs.isSignedIn -> {
                        AuthScreen(
                            uiState = authUiState,
                            onGoogleSignInClick = authViewModel::onGoogleSignInClicked,
                            onDismissDebugDialog = authViewModel::dismissDebugSignInDialog,
                            onDebugEmailChanged = authViewModel::onDebugEmailChanged,
                            onDebugNameChanged = authViewModel::onDebugNameChanged,
                            onConfirmDebugSignIn = authViewModel::confirmDebugSignIn
                        )
                    }
                    !sessionPrefs.profileCompleted -> {
                        ProfileSetupScreen(
                            email = sessionPrefs.email,
                            uiState = profileUiState,
                            onFullNameChanged = authViewModel::onFullNameChanged,
                            onRoleChanged = authViewModel::onRoleChanged,
                            onInstitutionChanged = authViewModel::onInstitutionChanged,
                            onTimezoneChanged = authViewModel::onTimezoneChanged,
                            onSubmit = authViewModel::submitProfileSetup
                        )
                    }
                    else -> {
                        AskForNotificationPermissionOnce()
                        DailyMindAppShell(sharedTextBus = sharedTextBus, onSignOut = authViewModel::signOut)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    /** Text shared from another app goes to the Inbox for AI capture. */
    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            val text = listOfNotNull(
                intent.getStringExtra(Intent.EXTRA_SUBJECT),
                intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            ).joinToString("\n").trim()
            if (text.isNotEmpty()) sharedTextBus.share(text.take(20_000))
        } else if (intent.data?.scheme == "dailymind" && intent.data?.host == "integrations") {
            // Back from Notion's consent page. Settings re-reads the status when it resumes;
            // only failures need a word here.
            when (intent.data?.getQueryParameter("result")) {
                "cancelled" -> Toast.makeText(this, "Notion wasn't connected", Toast.LENGTH_SHORT).show()
                "error" -> Toast.makeText(this, "Couldn't connect Notion. Try again.", Toast.LENGTH_LONG).show()
            }
        } else if (intent.getBooleanExtra(InboxNotifications.EXTRA_OPEN_INBOX, false)) {
            sharedTextBus.requestOpenInbox()
        } else if (intent.getBooleanExtra(BriefingNotifications.EXTRA_OPEN_TODAY, false)) {
            sharedTextBus.requestOpenToday()
        }
    }
}

/**
 * Android 13+ needs runtime permission to post notifications. Ask once, the first time the
 * signed-in app opens; afterwards the user can turn alerts on from Settings → Notifications.
 */
@androidx.compose.runtime.Composable
private fun AskForNotificationPermissionOnce() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = androidx.compose.ui.platform.LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("permission_prompts", Context.MODE_PRIVATE)
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted && !prefs.getBoolean("asked_post_notifications", false)) {
            prefs.edit().putBoolean("asked_post_notifications", true).apply()
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
