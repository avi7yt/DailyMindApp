package com.dailymind.app.core.datastore

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Handles a backend session that can no longer be renewed (refresh token expired or revoked).
 *
 * The user is sent back to the sign-in screen with an explanation. Local data is kept so
 * offline changes aren't lost; it is cleared only if a *different* account signs in next.
 */
@Singleton
class SessionManager @Inject constructor(
    private val tokenStore: AuthTokenStore,
    private val preferencesRepository: AppPreferencesRepository
) {
    private val _notice = MutableStateFlow<String?>(null)

    /** One-off message for the sign-in screen, e.g. "Your session expired". */
    val notice: StateFlow<String?> = _notice.asStateFlow()

    suspend fun onSessionExpired() {
        if (tokenStore.currentTokensSync().refreshToken == null) return // already handled
        Log.i("SessionManager", "Backend session expired; signing out")
        tokenStore.clearSession()
        preferencesRepository.markSignedOut()
        _notice.value = "Your session expired. Please sign in again."
    }

    fun consumeNotice() {
        _notice.value = null
    }
}
