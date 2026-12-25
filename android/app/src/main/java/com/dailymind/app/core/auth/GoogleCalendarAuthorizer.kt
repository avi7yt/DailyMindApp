package com.dailymind.app.core.auth

import android.accounts.Account
import android.accounts.AccountManager
import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
 * Asks the user to let DailyMind's server use one Google scope: Calendar events (read and write)
 * or Gmail (read only).
 *
 * Google returns a one-time "server auth code"; the backend swaps it for a refresh token,
 * so the phone never holds long-lived Google credentials.
 */
object GoogleCalendarAuthorizer {
    private const val TAG = "GoogleCalendarAuth"
    const val CALENDAR_SCOPE = "https://www.googleapis.com/auth/calendar.events"
    const val GMAIL_SCOPE = "https://www.googleapis.com/auth/gmail.readonly"

    sealed interface Outcome {
        data class Code(val serverAuthCode: String) : Outcome
        data object Cancelled : Outcome
        data class Failed(val message: String) : Outcome
    }

    private fun request(scope: String, account: Account?): AuthorizationRequest = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(scope)))
        // forceCodeForRefreshToken: always get a code the server can trade for a refresh token.
        .requestOfflineAccess(BuildConfig.GOOGLE_WEB_CLIENT_ID, true)
        .apply { if (account != null) setAccount(account) }
        .build()

    internal fun outcomeOf(result: AuthorizationResult): Outcome =
        result.serverAuthCode?.let { Outcome.Code(it) }
            ?: Outcome.Failed("Google didn't return access for DailyMind. Please try again.")

    internal suspend fun authorize(context: Context, scope: String, account: Account? = null): AuthorizationResult =
        Identity.getAuthorizationClient(context).authorize(request(scope, account)).await()

    internal fun resultFromIntent(context: Context, data: android.content.Intent?): Outcome =
        try {
            outcomeOf(Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data))
        } catch (e: ApiException) {
            Log.w(TAG, "Authorization failed: ${e.statusCode}", e)
            Outcome.Failed("Couldn't connect to Google (${e.statusCode}).")
        }
}

/**
 * Returns a function that connects Google Calendar: Android's Google account picker first, so the
 * user chooses the account every time (Google would otherwise reuse the one granted before), then
 * Google's permission screen when that account hasn't granted access yet.
 */
@Composable
fun rememberGoogleCalendarConnector(onOutcome: (GoogleCalendarAuthorizer.Outcome) -> Unit): () -> Unit {
    val pickThenConnect = rememberGoogleAccountSwitcher(GoogleCalendarAuthorizer.CALENDAR_SCOPE, onOutcome)
    return { pickThenConnect(null) }
}

/**
 * Android's Google account picker (it also offers "Add account"), then Google's consent flow for the
 * picked account. The returned function takes the email that's connected now, for "Change account":
 * picking that same account changes nothing. Pass null when connecting.
 */
@Composable
fun rememberGoogleAccountSwitcher(
    scopeUrl: String,
    onOutcome: (GoogleCalendarAuthorizer.Outcome) -> Unit
): (String?) -> Unit {
    val context = LocalContext.current
    val authorize = rememberGoogleScopeConnector(scopeUrl, onOutcome)
    var current by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val name = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        when {
            result.resultCode != Activity.RESULT_OK || name == null -> onOutcome(GoogleCalendarAuthorizer.Outcome.Cancelled)
            name.equals(current, ignoreCase = true) -> onOutcome(
                GoogleCalendarAuthorizer.Outcome.Failed("$name is already connected. Pick a different account.")
            )
            else -> authorize(Account(name, GOOGLE_ACCOUNT_TYPE))
        }
    }
    return { connectedEmail ->
        current = connectedEmail
        val intent = AccountManager.newChooseAccountIntent(
            null, null, arrayOf(GOOGLE_ACCOUNT_TYPE), null, null, null, null
        )
        runCatching { picker.launch(intent) }
            .onFailure { onOutcome(GoogleCalendarAuthorizer.Outcome.Failed("Couldn't open the account picker.")) }
    }
}

private const val GOOGLE_ACCOUNT_TYPE = "com.google"

/** The same flow for read-only Gmail access. */
@Composable
fun rememberGmailConnector(onOutcome: (GoogleCalendarAuthorizer.Outcome) -> Unit): () -> Unit {
    val pickThenConnect = rememberGoogleAccountSwitcher(GoogleCalendarAuthorizer.GMAIL_SCOPE, onOutcome)
    return { pickThenConnect(null) }
}

@Composable
private fun rememberGoogleScopeConnector(
    scopeUrl: String,
    onOutcome: (GoogleCalendarAuthorizer.Outcome) -> Unit
): (Account) -> Unit {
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

    return { account ->
        if (!GoogleSignInClient.isConfigured) {
            onOutcome(GoogleCalendarAuthorizer.Outcome.Failed("Google isn't configured in this build."))
        } else {
            scope.launch {
                runCatching { GoogleCalendarAuthorizer.authorize(context, scopeUrl, account) }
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
