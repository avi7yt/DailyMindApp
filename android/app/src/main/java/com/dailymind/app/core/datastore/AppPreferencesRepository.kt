package com.dailymind.app.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dailymind.app.core.profile.DashboardConfiguration
import com.dailymind.app.core.profile.DashboardSection
import com.dailymind.app.core.profile.InformationCategory
import com.dailymind.app.core.profile.NotificationPreferences
import com.dailymind.app.core.profile.RoleDashboardDefaults
import com.dailymind.app.core.profile.UserRole
import com.dailymind.app.designsystem.theme.ThemeMode
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dailyMindDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dailymind_prefs"
)

data class AppSessionPreferences(
    val isLoaded: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val onboardingCompleted: Boolean = false,
    val isSignedIn: Boolean = false,
    val profileCompleted: Boolean = false,
    val fullName: String = "",
    val email: String = "",
    val roleTag: String = "college_student",
    val institution: String = "",
    val timezone: String = "Asia/Kolkata",
    val dashboardSectionOrder: String = "",
    val preferredCategoriesRaw: String = "",
    val notificationPreferences: NotificationPreferences = NotificationPreferences()
) {
    val role: UserRole
        get() = UserRole.fromTag(roleTag)

    val dashboardConfiguration: DashboardConfiguration
        get() = RoleDashboardDefaults.fromStoredPreferences(
            role = role,
            rawSectionOrder = dashboardSectionOrder,
            rawCategoryOrder = preferredCategoriesRaw
        )
}

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {
    @Provides
    @Singleton
    fun providePreferencesDataStore(
        @ApplicationContext context: Context
    ): DataStore<Preferences> = context.dailyMindDataStore
}

@Singleton
class AppPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val IS_SIGNED_IN = booleanPreferencesKey("is_signed_in")
        val PROFILE_COMPLETED = booleanPreferencesKey("profile_completed")
        val FULL_NAME = stringPreferencesKey("full_name")
        val EMAIL = stringPreferencesKey("email")
        val ROLE_TAG = stringPreferencesKey("role_tag")
        val INSTITUTION = stringPreferencesKey("institution")
        val TIMEZONE = stringPreferencesKey("timezone")
        val DASHBOARD_SECTION_ORDER = stringPreferencesKey("dashboard_section_order")
        val PREFERRED_CATEGORIES = stringPreferencesKey("preferred_categories")
        val NOTIF_DAILY_BRIEFING = booleanPreferencesKey("notif_daily_briefing")
        val NOTIF_DEADLINE_ALERTS = booleanPreferencesKey("notif_deadline_alerts")
        val NOTIF_HIDE_LOCK_SCREEN = booleanPreferencesKey("notif_hide_lock_screen")
    }

    val preferencesFlow: Flow<AppSessionPreferences> = dataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val themeMode = runCatching { ThemeMode.valueOf(rawTheme) }
            .getOrDefault(ThemeMode.DARK)

        AppSessionPreferences(
            isLoaded = true,
            themeMode = themeMode,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            isSignedIn = prefs[Keys.IS_SIGNED_IN] ?: false,
            profileCompleted = prefs[Keys.PROFILE_COMPLETED] ?: false,
            fullName = prefs[Keys.FULL_NAME] ?: "",
            email = prefs[Keys.EMAIL] ?: "",
            roleTag = prefs[Keys.ROLE_TAG] ?: "college_student",
            institution = prefs[Keys.INSTITUTION] ?: "",
            timezone = prefs[Keys.TIMEZONE] ?: "Asia/Kolkata",
            dashboardSectionOrder = prefs[Keys.DASHBOARD_SECTION_ORDER] ?: "",
            preferredCategoriesRaw = prefs[Keys.PREFERRED_CATEGORIES] ?: "",
            notificationPreferences = NotificationPreferences(
                dailyBriefingEnabled = prefs[Keys.NOTIF_DAILY_BRIEFING] ?: true,
                deadlineAlertsEnabled = prefs[Keys.NOTIF_DEADLINE_ALERTS] ?: true,
                hideSensitiveLockScreen = prefs[Keys.NOTIF_HIDE_LOCK_SCREEN] ?: false
            )
        )
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun completeOnboarding() {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = true
        }
    }

    suspend fun saveGooglePreviewSignIn(email: String, suggestedName: String) {
        dataStore.edit { prefs ->
            prefs[Keys.IS_SIGNED_IN] = true
            prefs[Keys.EMAIL] = email.trim()
            if (prefs[Keys.FULL_NAME].isNullOrBlank()) {
                prefs[Keys.FULL_NAME] = suggestedName.trim()
            }
        }
    }

    suspend fun saveProfileSetup(
        fullName: String,
        roleTag: String,
        institution: String,
        timezone: String
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.PROFILE_COMPLETED] = true
            prefs[Keys.FULL_NAME] = fullName.trim()
            prefs[Keys.ROLE_TAG] = UserRole.fromTag(roleTag).tag
            prefs[Keys.INSTITUTION] = institution.trim()
            prefs[Keys.TIMEZONE] = timezone.trim().ifBlank { "Asia/Kolkata" }
        }
    }

    /** Changing a work context refreshes only the dashboard defaults, never work data. */
    suspend fun setRole(roleTag: String) {
        val role = UserRole.fromTag(roleTag)
        dataStore.edit { prefs ->
            prefs[Keys.ROLE_TAG] = role.tag
            prefs.remove(Keys.DASHBOARD_SECTION_ORDER)
            prefs.remove(Keys.PREFERRED_CATEGORIES)
        }
    }

    suspend fun saveDashboardSectionOrder(sections: List<DashboardSection>) {
        dataStore.edit { prefs ->
            prefs[Keys.DASHBOARD_SECTION_ORDER] = RoleDashboardDefaults.encodeOrder(sections)
        }
    }

    suspend fun savePreferredCategories(categories: List<InformationCategory>) {
        dataStore.edit { prefs ->
            prefs[Keys.PREFERRED_CATEGORIES] = RoleDashboardDefaults.encodeCategories(categories)
        }
    }

    suspend fun updateNotificationPreferences(updated: NotificationPreferences) {
        dataStore.edit { prefs ->
            prefs[Keys.NOTIF_DAILY_BRIEFING] = updated.dailyBriefingEnabled
            prefs[Keys.NOTIF_DEADLINE_ALERTS] = updated.deadlineAlertsEnabled
            prefs[Keys.NOTIF_HIDE_LOCK_SCREEN] = updated.hideSensitiveLockScreen
        }
    }

    suspend fun resetDashboardConfiguration() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.DASHBOARD_SECTION_ORDER)
            prefs.remove(Keys.PREFERRED_CATEGORIES)
        }
    }

    /** Return to the sign-in screen but keep the profile, e.g. when the session expired. */
    suspend fun markSignedOut() {
        dataStore.edit { prefs -> prefs[Keys.IS_SIGNED_IN] = false }
    }

    suspend fun signOut() {
        dataStore.edit { prefs ->
            prefs[Keys.IS_SIGNED_IN] = false
            prefs[Keys.PROFILE_COMPLETED] = false
            prefs.remove(Keys.FULL_NAME)
            prefs.remove(Keys.EMAIL)
            prefs.remove(Keys.INSTITUTION)
            prefs.remove(Keys.DASHBOARD_SECTION_ORDER)
            prefs.remove(Keys.PREFERRED_CATEGORIES)
        }
    }
}
