package com.dailymind.app.core.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.dailymind.app.BuildConfig
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Asks the user to let DailyMind's server read and write their Google Calendar events.
 *
 * Google returns a one-time "server auth code"; the backend swaps it for a refresh token,
 * so the phone never holds long-lived Google credentials.
 */
object GoogleCalendarAuthorizer {
    private const val TAG = "GoogleCalendarAuth"
    const val CALENDAR_SCOPE = "https://www.googleapis.com/auth/calendar.events"

    sealed interface Outcome {
        data class Code(val serverAuthCode: String) : Outcome
        data object Cancelled : Outcome
        data class Failed(val message: String) : Outcome
    }

    private fun request(): AuthorizationRequest = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(CALENDAR_SCOPE)))
        // forceCodeForRefreshToken: always get a code the server can trade for a refresh token.
        .requestOfflineAccess(BuildConfig.GOOGLE_WEB_CLIENT_ID, true)
        .build()

    internal fun outcomeOf(result: AuthorizationResult): Outcome =
        result.serverAuthCode?.let { Outcome.Code(it) }
            ?: Outcome.Failed("Google didn't return access for DailyMind. Please try again.")

    internal suspend fun authorize(context: Context): AuthorizationResult =
        Identity.getAuthorizationClient(context).authorize(request()).await()

    internal fun resultFromIntent(context: Context, data: android.content.Intent?): Outcome =
        try {
            outcomeOf(Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data))
        } catch (e: ApiException) {
            Log.w(TAG, "Authorization failed: ${e.statusCode}", e)
            Outcome.Failed("Couldn't connect to Google (${e.statusCode}).")
        }
}

/**
 * Returns a function that runs Google's calendar consent flow and reports the outcome.
 * Google shows its own permission screen when the user hasn't granted access yet.
 */
@Composable
fun rememberGoogleCalendarConnector(onOutcome: (GoogleCalendarAuthorizer.Outcome) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        onOutcome(
            if (result.resultCode == Activity.RESULT_OK) {
                GoogleCalendarAuthorizer.resultFromIntent(context, result.data)
            } else {
                GoogleCalendarAuthorizer.Outcome.Cancelled
            }
        )
    }

    return {
        if (!GoogleSignInClient.isConfigured) {
            onOutcome(GoogleCalendarAuthorizer.Outcome.Failed("Google isn't configured in this build."))
        } else {
            scope.launch {
                runCatching { GoogleCalendarAuthorizer.authorize(context) }
                    .onSuccess { result ->
                        val pending = result.pendingIntent
                        if (result.hasResolution() && pending != null) {
                            launcher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                        } else {
                            onOutcome(GoogleCalendarAuthorizer.outcomeOf(result))
                        }
                    }
                    .onFailure {
                        Log.w("GoogleCalendarAuth", "authorize() failed", it)
                        onOutcome(GoogleCalendarAuthorizer.Outcome.Failed("Couldn't reach Google. Check your connection."))
                    }
            }
        }
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}
