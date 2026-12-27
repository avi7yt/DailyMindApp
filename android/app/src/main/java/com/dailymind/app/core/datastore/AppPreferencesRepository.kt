package com.dailymind.app.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dailymind.app.core.profile.DashboardConfiguration
import com.dailymind.app.core.profile.DashboardSection
import com.dailymind.app.core.profile.InformationCategory
import com.dailymind.app.core.profile.NotificationPreferences
import com.dailymind.app.core.profile.RoleDashboardDefaults
import com.dailymind.app.core.profile.UserRole
import com.dailymind.app.designsystem.theme.ColorTheme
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
    val colorTheme: ColorTheme = ColorTheme.INK,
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
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    /** Absolute path of the locally stored profile photo, or blank for initials. */
    val photoPath: String = "",
    /** Minutes after midnight. */
    val workStartMinutes: Int = DEFAULT_WORK_START,
    val workEndMinutes: Int = DEFAULT_WORK_END,
    val briefingMinutes: Int = DEFAULT_BRIEFING,
    val aiPaused: Boolean = false,
    /** Profile → Weekly goal: tasks to finish each week, or null when not set. */
    val weeklyGoal: Int? = null,
    /** Monday of the week the goal was first set. */
    val weeklyGoalSetWeekStart: java.time.LocalDate? = null
) {
    companion object {
        const val DEFAULT_WORK_START = 9 * 60
        const val DEFAULT_WORK_END = 18 * 60
        const val DEFAULT_BRIEFING = 8 * 60
    }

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
        val COLOR_THEME = stringPreferencesKey("color_theme")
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
        val NOTIF_NEW_TASKS = booleanPreferencesKey("notif_new_tasks")
        val PHOTO_PATH = stringPreferencesKey("photo_path")
        val WORK_START = intPreferencesKey("work_start_minutes")
        val WORK_END = intPreferencesKey("work_end_minutes")
        val BRIEFING_TIME = intPreferencesKey("briefing_minutes")
        val AI_PAUSED = booleanPreferencesKey("ai_paused")
        val WEEKLY_GOAL = intPreferencesKey("weekly_goal")
        val WEEKLY_GOAL_SET_WEEK = longPreferencesKey("weekly_goal_set_week")
    }

    val preferencesFlow: Flow<AppSessionPreferences> = dataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val themeMode = runCatching { ThemeMode.valueOf(rawTheme) }
            .getOrDefault(ThemeMode.DARK)

        AppSessionPreferences(
            isLoaded = true,
            themeMode = themeMode,
            colorTheme = ColorTheme.fromName(prefs[Keys.COLOR_THEME]),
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
                hideSensitiveLockScreen = prefs[Keys.NOTIF_HIDE_LOCK_SCREEN] ?: false,
                newTasksFoundEnabled = prefs[Keys.NOTIF_NEW_TASKS] ?: true
            ),
            photoPath = prefs[Keys.PHOTO_PATH] ?: "",
            workStartMinutes = prefs[Keys.WORK_START] ?: AppSessionPreferences.DEFAULT_WORK_START,
            workEndMinutes = prefs[Keys.WORK_END] ?: AppSessionPreferences.DEFAULT_WORK_END,
            briefingMinutes = prefs[Keys.BRIEFING_TIME] ?: AppSessionPreferences.DEFAULT_BRIEFING,
            aiPaused = prefs[Keys.AI_PAUSED] ?: false,
            weeklyGoal = prefs[Keys.WEEKLY_GOAL],
            weeklyGoalSetWeekStart = prefs[Keys.WEEKLY_GOAL_SET_WEEK]?.let(java.time.LocalDate::ofEpochDay)
        )
    }

    /**
     * Sets the weekly goal (kept between 1 and 100), or removes it when [target] is null. The
     * week it was first set is kept when only the number changes.
     */
    suspend fun setWeeklyGoal(target: Int?, weekStart: java.time.LocalDate) {
        dataStore.edit { prefs ->
            if (target == null) {
                prefs.remove(Keys.WEEKLY_GOAL)
                prefs.remove(Keys.WEEKLY_GOAL_SET_WEEK)
            } else {
                prefs[Keys.WEEKLY_GOAL] = target.coerceIn(1, 100)
                if (prefs[Keys.WEEKLY_GOAL_SET_WEEK] == null) prefs[Keys.WEEKLY_GOAL_SET_WEEK] = weekStart.toEpochDay()
            }
        }
    }

    suspend fun setColorTheme(colorTheme: ColorTheme) {
        dataStore.edit { prefs ->
            prefs[Keys.COLOR_THEME] = colorTheme.name
        }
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
            prefs[Keys.NOTIF_NEW_TASKS] = updated.newTasksFoundEnabled
        }
    }

    /** Name and photo only; role changes go through [setRole] so dashboard defaults refresh. */
    suspend fun saveProfileBasics(fullName: String, photoPath: String) {
        dataStore.edit { prefs ->
            prefs[Keys.FULL_NAME] = fullName.trim()
            if (photoPath.isBlank()) prefs.remove(Keys.PHOTO_PATH) else prefs[Keys.PHOTO_PATH] = photoPath
        }
    }

    suspend fun setWorkHours(startMinutes: Int, endMinutes: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.WORK_START] = startMinutes
            prefs[Keys.WORK_END] = endMinutes
        }
    }

    suspend fun setBriefingTime(minutes: Int) {
        dataStore.edit { prefs -> prefs[Keys.BRIEFING_TIME] = minutes }
    }

    suspend fun setAiPaused(paused: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.AI_PAUSED] = paused }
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
            prefs.remove(Keys.PHOTO_PATH)
            prefs.remove(Keys.WEEKLY_GOAL)
            prefs.remove(Keys.WEEKLY_GOAL_SET_WEEK)
        }
    }
}
