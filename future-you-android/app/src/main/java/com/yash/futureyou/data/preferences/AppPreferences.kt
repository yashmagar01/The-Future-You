package com.yash.futureyou.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.yash.futureyou.data.permissions.AppPermissionId
import com.yash.futureyou.data.permissions.PermissionRegistry
import com.yash.futureyou.presentation.designsystem.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.appPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "future_you_app_prefs")

data class CompanionMessageRecord(
    val id: String,
    val role: String, // "user" or "assistant"
    val content: String,
    val timestampMs: Long,
    val isError: Boolean = false
)

@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val gson = Gson()
    private val messagesType = object : TypeToken<List<CompanionMessageRecord>>() {}.type

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val COMPANION_MESSAGES_JSON = stringPreferencesKey("companion_messages_json")
        val COACH_SESSION_ID = stringPreferencesKey("coach_session_id")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val NOTIFY_ANALYSIS_READY = booleanPreferencesKey("notify_analysis_ready")
        val NOTIFY_FAILURES = booleanPreferencesKey("notify_failures")
        val NOTIFY_UPLOAD_STATUS = booleanPreferencesKey("notify_upload_status")
        val PERMISSION_ONBOARDING_COMPLETED = booleanPreferencesKey("permission_onboarding_completed")
        val PERMISSION_ONBOARDING_VERSION = intPreferencesKey("permission_onboarding_version")
        val REQUESTED_PERMISSIONS_CSV = stringPreferencesKey("requested_permissions_csv")
    }

    val themeMode: Flow<ThemeMode> = context.appPrefsDataStore.data.map { prefs ->
        runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
    }

    val dailyGoalMinutes: Flow<Int> = context.appPrefsDataStore.data.map { prefs ->
        (prefs[Keys.DAILY_GOAL_MINUTES] ?: 5).coerceIn(1, 60)
    }

    val companionMessages: Flow<List<CompanionMessageRecord>> = context.appPrefsDataStore.data.map { prefs ->
        val raw = prefs[Keys.COMPANION_MESSAGES_JSON]
        if (raw.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching {
                gson.fromJson<List<CompanionMessageRecord>>(raw, messagesType) ?: emptyList()
            }.getOrDefault(emptyList())
        }
    }

    val coachSessionId: Flow<String> = context.appPrefsDataStore.data.map { prefs ->
        prefs[Keys.COACH_SESSION_ID] ?: "android-default"
    }

    val notificationsEnabled: Flow<Boolean> = context.appPrefsDataStore.data.map { prefs ->
        prefs[Keys.NOTIFICATIONS_ENABLED] ?: true
    }

    val notifyAnalysisReady: Flow<Boolean> = context.appPrefsDataStore.data.map { prefs ->
        prefs[Keys.NOTIFY_ANALYSIS_READY] ?: true
    }

    val notifyFailures: Flow<Boolean> = context.appPrefsDataStore.data.map { prefs ->
        prefs[Keys.NOTIFY_FAILURES] ?: true
    }

    val notifyUploadStatus: Flow<Boolean> = context.appPrefsDataStore.data.map { prefs ->
        prefs[Keys.NOTIFY_UPLOAD_STATUS] ?: false
    }

    val permissionOnboardingCompleted: Flow<Boolean> = context.appPrefsDataStore.data.map { prefs ->
        prefs[Keys.PERMISSION_ONBOARDING_COMPLETED] ?: false
    }

    val permissionOnboardingVersion: Flow<Int> = context.appPrefsDataStore.data.map { prefs ->
        prefs[Keys.PERMISSION_ONBOARDING_VERSION] ?: 0
    }

    val requestedPermissions: Flow<Set<AppPermissionId>> = context.appPrefsDataStore.data.map { prefs ->
        val raw = prefs[Keys.REQUESTED_PERMISSIONS_CSV].orEmpty()
        if (raw.isBlank()) {
            emptySet()
        } else {
            raw.split(",")
                .mapNotNull { token -> runCatching { AppPermissionId.valueOf(token.trim()) }.getOrNull() }
                .toSet()
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[Keys.DAILY_GOAL_MINUTES] = minutes.coerceIn(1, 60)
        }
    }

    suspend fun saveCompanionMessages(messages: List<CompanionMessageRecord>) {
        val trimmed = messages.takeLast(80)
        context.appPrefsDataStore.edit { prefs ->
            prefs[Keys.COMPANION_MESSAGES_JSON] = gson.toJson(trimmed)
        }
    }

    suspend fun clearCompanionMessages() {
        context.appPrefsDataStore.edit { prefs ->
            prefs.remove(Keys.COMPANION_MESSAGES_JSON)
            prefs[Keys.COACH_SESSION_ID] = "android-${System.currentTimeMillis()}"
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun setNotifyAnalysisReady(enabled: Boolean) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[Keys.NOTIFY_ANALYSIS_READY] = enabled
        }
    }

    suspend fun setNotifyFailures(enabled: Boolean) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[Keys.NOTIFY_FAILURES] = enabled
        }
    }

    suspend fun setNotifyUploadStatus(enabled: Boolean) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[Keys.NOTIFY_UPLOAD_STATUS] = enabled
        }
    }

    suspend fun markPermissionOnboardingCompleted(
        version: Int = PermissionRegistry.CURRENT_PERMISSION_ONBOARDING_VERSION
    ) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[Keys.PERMISSION_ONBOARDING_COMPLETED] = true
            prefs[Keys.PERMISSION_ONBOARDING_VERSION] = version
        }
    }

    suspend fun recordPermissionsRequested(ids: Set<AppPermissionId>) {
        if (ids.isEmpty()) return
        context.appPrefsDataStore.edit { prefs ->
            val existing = prefs[Keys.REQUESTED_PERMISSIONS_CSV]
                .orEmpty()
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableSet()
            ids.forEach { existing.add(it.name) }
            prefs[Keys.REQUESTED_PERMISSIONS_CSV] = existing.sorted().joinToString(",")
        }
    }

    suspend fun resetPermissionOnboarding() {
        context.appPrefsDataStore.edit { prefs ->
            prefs[Keys.PERMISSION_ONBOARDING_COMPLETED] = false
            prefs[Keys.PERMISSION_ONBOARDING_VERSION] = 0
        }
    }
}
