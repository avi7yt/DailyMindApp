package com.dailymind.app.feature.auth

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailymind.app.BuildConfig
import com.dailymind.app.core.auth.GoogleAccount
import com.dailymind.app.core.auth.GoogleSignInClient
import com.dailymind.app.core.auth.GoogleSignInResult
import com.dailymind.app.core.datastore.AppPreferencesRepository
import com.dailymind.app.core.datastore.AppSessionPreferences
import com.dailymind.app.core.datastore.AuthTokenStore
import com.dailymind.app.core.datastore.SessionManager
import com.dailymind.app.core.network.DailyMindApiService
import com.dailymind.app.core.network.DevAuthRequest
import com.dailymind.app.core.network.GoogleAuthRequest
import com.dailymind.app.core.network.UpdateProfileRequest
import com.dailymind.app.core.profile.DashboardSection
import com.dailymind.app.core.profile.InformationCategory
import com.dailymind.app.core.profile.NotificationPreferences
import com.dailymind.app.core.profile.ProfilePhotoStore
import com.dailymind.app.data.repository.ProductivityRepository
import com.dailymind.app.designsystem.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import retrofit2.HttpException
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

data class AuthUiState(
    val isSigningIn: Boolean = false,
    val authError: String? = null,
    val showDebugSignInDialog: Boolean = false,
    val debugEmail: String = "preview@example.com",
    val debugName: String = "Preview User",
    val debugEmailError: String? = null
)

data class ProfileSetupUiState(
    val fullName: String = "",
    val roleTag: String = "college_student",
    val institution: String = "",
    val timezone: String = "Asia/Kolkata",
    val fullNameError: String? = null,
    val timezoneError: String? = null,
    val isSaving: Boolean = false
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val preferencesRepository: AppPreferencesRepository,
    private val authTokenStore: AuthTokenStore,
    private val apiService: DailyMindApiService,
    private val productivityRepository: ProductivityRepository,
    private val sessionManager: SessionManager,
    private val profilePhotoStore: ProfilePhotoStore
) : ViewModel() {

    val sessionPreferences: StateFlow<AppSessionPreferences> =
        preferencesRepository.preferencesFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppSessionPreferences(isLoaded = false)
        )

    private val _authState = MutableStateFlow(AuthUiState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _profileState = MutableStateFlow(ProfileSetupUiState())
    val profileState: StateFlow<ProfileSetupUiState> = _profileState.asStateFlow()

    private var hasSeededProfile = false

    init {
        // Show "Your session expired" on the sign-in screen after an automatic sign-out.
        viewModelScope.launch {
            sessionManager.notice.collect { notice ->
                if (notice != null) {
                    _authState.update { it.copy(authError = notice) }
                    sessionManager.consumeNotice()
                }
            }
        }
    }

    fun seedProfileFromSession(prefs: AppSessionPreferences) {
        if (hasSeededProfile) return
        _profileState.update {
            it.copy(
                fullName = prefs.fullName.ifBlank { it.fullName },
                roleTag = prefs.roleTag,
                institution = prefs.institution,
                timezone = prefs.timezone
            )
        }
        hasSeededProfile = true
    }

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(themeMode)
        }
    }

    fun completeOnboarding(roleTag: String) {
        viewModelScope.launch {
            preferencesRepository.setRole(roleTag)
            preferencesRepository.completeOnboarding()
        }
    }

    /**
     * Starts "Sign in with Google". [activityContext] must be an Activity: Credential Manager
     * shows the system account picker on top of it. The context is not stored.
     */
    fun onGoogleSignInClicked(activityContext: Context) {
        if (GoogleSignInClient.isConfigured) {
            if (_authState.value.isSigningIn) return
            viewModelScope.launch {
                _authState.update { it.copy(isSigningIn = true, authError = null) }
                when (val result = GoogleSignInClient.signIn(activityContext)) {
                    is GoogleSignInResult.Success -> completeGoogleSignIn(result.account)
                    GoogleSignInResult.Cancelled ->
                        _authState.update { it.copy(isSigningIn = false) }
                    is GoogleSignInResult.Failure ->
                        _authState.update { it.copy(isSigningIn = false, authError = result.message) }
                }
            }
        } else {
            onGoogleSignInClicked()
        }
    }

    /** Exchanges the Google ID token for a DailyMind session. The backend verifies the token. */
    private suspend fun completeGoogleSignIn(account: GoogleAccount) {
        runCatching {
            apiService.authenticateWithGoogle(
                GoogleAuthRequest(
                    idToken = account.idToken,
                    deviceName = "${Build.MANUFACTURER} ${Build.MODEL}"
                )
            )
        }.onSuccess { response ->
            val session = response.data
            if (session == null) {
                _authState.update {
                    it.copy(isSigningIn = false, authError = "Sign-in failed. Please try again.")
                }
                return
            }
            // After an expired session the previous user's data is kept on the device. If someone
            // else signs in now, wipe it so accounts never mix.
            val previousUserId = authTokenStore.currentTokensSync().userId
            if (previousUserId != null && session.user?.id != null && previousUserId != session.user.id) {
                productivityRepository.clearLocalUserData()
                // The weekly goal is the previous user's too.
                preferencesRepository.setWeeklyGoal(null, java.time.LocalDate.now())
            }
            authTokenStore.saveTokens(
                userId = session.user?.id,
                accessToken = session.accessToken,
                refreshToken = session.refreshToken
            )
            val name = session.user?.profile?.fullName
                ?: account.displayName
                ?: account.email.substringBefore("@")
            // The server keeps the profile. A role on it means "Set up your workspace" was done
            // before (on this phone or another), so restore it instead of asking again. Saved
            // before the signed-in flag so the setup screen never flashes.
            val serverProfile = session.user?.profile
            val serverRole = serverProfile?.roleTag
            if (serverProfile != null && !serverRole.isNullOrBlank()) {
                preferencesRepository.saveProfileSetup(
                    fullName = serverProfile.fullName,
                    roleTag = serverRole,
                    institution = serverProfile.institution.orEmpty(),
                    timezone = serverProfile.timezone
                )
                _profileState.update {
                    it.copy(
                        roleTag = serverRole,
                        institution = serverProfile.institution.orEmpty(),
                        timezone = serverProfile.timezone
                    )
                }
            }
            preferencesRepository.saveGooglePreviewSignIn(
                email = session.user?.email ?: account.email,
                suggestedName = name
            )
            _profileState.update { it.copy(fullName = name) }
            _authState.update { it.copy(isSigningIn = false, authError = null) }
            productivityRepository.syncWithBackend()
        }.onFailure { error ->
            _authState.update { it.copy(isSigningIn = false, authError = signInErrorMessage(error)) }
        }
    }

    private fun signInErrorMessage(error: Throwable): String = when (error) {
        is HttpException -> when (error.code()) {
            400 -> "The server isn't set up for Google sign-in yet (missing GOOGLE_CLIENT_ID)."
            401 -> "Google sign-in was rejected. Check that the app and server use the same Web client ID."
            403 -> "This account has been deactivated."
            else -> "Sign-in failed (server error ${error.code()}). Please try again."
        }
        is IOException -> "Can't reach the DailyMind server. Check your connection and try again."
        else -> "Sign-in failed. Please try again."
    }

    private fun onGoogleSignInClicked() {
        if (BuildConfig.DEBUG) {
            _authState.update {
                it.copy(authError = null, showDebugSignInDialog = true)
            }
        } else {
            _authState.update {
                it.copy(
                    authError = "Google Sign-In requires an active backend OAuth client ID configuration."
                )
            }
        }
    }

    fun dismissDebugSignInDialog() {
        _authState.update { it.copy(showDebugSignInDialog = false, debugEmailError = null) }
    }

    fun onDebugEmailChanged(value: String) {
        _authState.update { it.copy(debugEmail = value, debugEmailError = null) }
    }

    fun onDebugNameChanged(value: String) {
        _authState.update { it.copy(debugName = value) }
    }

    fun confirmDebugSignIn() {
        val current = _authState.value
        val email = current.debugEmail.trim()
        if (email.isBlank() || !email.contains("@") || !email.contains(".")) {
            _authState.update { it.copy(debugEmailError = "Enter a valid email address") }
            return
        }

        viewModelScope.launch {
            _authState.update { it.copy(isSigningIn = true, showDebugSignInDialog = false) }
            val suggestedName = current.debugName.ifBlank { email.substringBefore("@") }
            preferencesRepository.saveGooglePreviewSignIn(
                email = email,
                suggestedName = suggestedName
            )
            // Attempt backend dev-session sync when local backend is running; offline-first still works if unreachable
            runCatching {
                val sessionRes = apiService.createDevSession(
                    DevAuthRequest(
                        email = email,
                        fullName = suggestedName,
                        deviceName = "${Build.MANUFACTURER} ${Build.MODEL}"
                    )
                )
                sessionRes.data?.let { dto ->
                    authTokenStore.saveTokens(
                        userId = dto.user?.id,
                        accessToken = dto.accessToken,
                        refreshToken = dto.refreshToken
                    )
                    productivityRepository.syncWithBackend()
                }
            }
            _profileState.update {
                it.copy(fullName = suggestedName)
            }
            _authState.update { it.copy(isSigningIn = false) }
        }
    }

    fun onFullNameChanged(value: String) {
        _profileState.update { it.copy(fullName = value, fullNameError = null) }
    }

    fun onRoleChanged(roleTag: String) {
        _profileState.update { it.copy(roleTag = roleTag) }
    }

    fun updateRole(roleTag: String) {
        viewModelScope.launch {
            preferencesRepository.setRole(roleTag)
            runCatching {
                apiService.updateProfile(UpdateProfileRequest(roleTag = roleTag))
            }
        }
    }

    fun updateDashboardSections(sections: List<DashboardSection>) {
        viewModelScope.launch {
            preferencesRepository.saveDashboardSectionOrder(sections)
        }
    }

    fun updatePreferredCategories(categories: List<InformationCategory>) {
        viewModelScope.launch {
            preferencesRepository.savePreferredCategories(categories)
        }
    }

    fun updateNotificationPreferences(updated: NotificationPreferences) {
        viewModelScope.launch {
            preferencesRepository.updateNotificationPreferences(updated)
        }
    }

    fun resetDashboardConfiguration() {
        viewModelScope.launch {
            preferencesRepository.resetDashboardConfiguration()
        }
    }

    fun onInstitutionChanged(value: String) {
        _profileState.update { it.copy(institution = value) }
    }

    fun onTimezoneChanged(value: String) {
        _profileState.update { it.copy(timezone = value, timezoneError = null) }
    }

    fun submitProfileSetup() {
        val current = _profileState.value
        val cleanName = current.fullName.trim()
        val cleanTimezone = current.timezone.trim()

        var hasError = false
        var nameErr: String? = null
        var tzErr: String? = null

        if (cleanName.length < 2) {
            nameErr = "Please enter at least 2 characters for your name"
            hasError = true
        }
        if (cleanTimezone.isBlank() || !cleanTimezone.contains("/") ||
            runCatching { java.time.ZoneId.of(cleanTimezone) }.isFailure
        ) {
            tzErr = "Use an IANA timezone like Asia/Kolkata"
            hasError = true
        }

        if (hasError) {
            _profileState.update {
                it.copy(fullNameError = nameErr, timezoneError = tzErr)
            }
            return
        }

        viewModelScope.launch {
            _profileState.update { it.copy(isSaving = true) }
            preferencesRepository.saveProfileSetup(
                fullName = cleanName,
                roleTag = current.roleTag,
                institution = current.institution,
                timezone = cleanTimezone
            )
            runCatching {
                apiService.updateProfile(
                    UpdateProfileRequest(
                        fullName = cleanName,
                        roleTag = current.roleTag,
                        institution = current.institution.trim().ifBlank { null },
                        timezone = cleanTimezone
                    )
                )
            }
            _profileState.update { it.copy(isSaving = false) }
        }
    }

    fun signOut() {
        hasSeededProfile = false
        val accessToken = authTokenStore.currentTokensSync().accessToken
        // Tell the server in the background. Waiting for it made sign-out hang for up to a
        // minute when the API was asleep or the phone offline. Best effort: if it fails, the
        // server session simply expires on its own.
        if (!accessToken.isNullOrBlank()) {
            signOutScope.launch {
                withTimeoutOrNull(SERVER_LOGOUT_TIMEOUT_MS) {
                    runCatching { apiService.logout("Bearer $accessToken") }
                }
            }
        }
        viewModelScope.launch {
            // Flip the session first so the sign-in screen shows at once, then clean up.
            preferencesRepository.signOut()
            authTokenStore.clear()
            productivityRepository.clearLocalUserData()
            profilePhotoStore.deleteAll()
            GoogleSignInClient.clearCredentialState(appContext)
        }
    }

    private companion object {
        const val SERVER_LOGOUT_TIMEOUT_MS = 60_000L // room for a sleeping Render server to wake

        /** Outlives the screen, so the server logout still finishes after the shell is gone. */
        val signOutScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
