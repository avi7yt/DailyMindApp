package com.dailymind.app.core.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.dailymind.app.BuildConfig
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import java.security.MessageDigest
import java.util.UUID

/** Google account details returned by Credential Manager. Only [idToken] is trusted by the backend. */
data class GoogleAccount(
    val idToken: String,
    val email: String,
    val displayName: String?,
    val photoUrl: String?
)

sealed interface GoogleSignInResult {
    data class Success(val account: GoogleAccount) : GoogleSignInResult
    data object Cancelled : GoogleSignInResult
    data class Failure(val message: String) : GoogleSignInResult
}

/**
 * Thin wrapper around Credential Manager's "Sign in with Google" flow.
 *
 * Needs an Activity context because it shows the system account picker.
 */
object GoogleSignInClient {

    private const val TAG = "GoogleSignIn"

    val isConfigured: Boolean get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    suspend fun signIn(activityContext: Context): GoogleSignInResult {
        if (!isConfigured) {
            return GoogleSignInResult.Failure(
                "Google sign-in isn't configured. Add dailymind.googleWebClientId to local.properties."
            )
        }

        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setNonce(newNonce())
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        return try {
            val credential = CredentialManager.create(activityContext)
                .getCredential(activityContext, request)
                .credential

            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val google = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleSignInResult.Success(
                    GoogleAccount(
                        idToken = google.idToken,
                        email = google.id,
                        displayName = google.displayName,
                        photoUrl = google.profilePictureUri?.toString()
                    )
                )
            } else {
                GoogleSignInResult.Failure("Unexpected credential type returned by Google.")
            }
        } catch (e: GetCredentialCancellationException) {
            GoogleSignInResult.Cancelled
        } catch (e: NoCredentialException) {
            GoogleSignInResult.Failure("No Google account is available on this device.")
        } catch (e: GoogleIdTokenParsingException) {
            Log.w(TAG, "Invalid Google ID token", e)
            GoogleSignInResult.Failure("Google returned an invalid sign-in token. Please try again.")
        } catch (e: GetCredentialException) {
            // Most common cause in development: the Android OAuth client (package name + SHA-1)
            // is missing in Google Cloud, or the Web client ID is wrong.
            Log.w(TAG, "Google sign-in failed: ${e.type}", e)
            GoogleSignInResult.Failure("Google sign-in failed. ${e.message ?: "Please try again."}")
        }
    }

    /** Forget the selected account so the picker is shown again after sign-out. */
    suspend fun clearCredentialState(context: Context) {
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }.onFailure { Log.w(TAG, "Could not clear credential state", it) }
    }

    private fun newNonce(): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(UUID.randomUUID().toString().toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
