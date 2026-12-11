package com.thefutureyou.app.data.local

import androidx.datastore.preferences.Preferences
import androidx.datastore.preferences.PreferencesDataStore
import androidx.datastore.preferences.core.preferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

// Preferences keys
object PreferencesKeys {
    val HAS_COMPLETED_ONBOARDING = preferencesKey<Boolean>("has_completed_onboarding")
    val USER_ID = preferencesKey<String>("user_id")
    val USER_NAME = preferencesKey<String>("user_name")
    val USER_EMAIL = preferencesKey<String>("user_email")
    val USER_AVATAR_URL = preferencesKey<String>("user_avatar_url")
    val ACCESS_TOKEN = preferencesKey<String>("access_token")
    val REFRESH_TOKEN = preferencesKey<String>("refresh_token")
    val SOUND_ENABLED = preferencesKey<Boolean>("sound_enabled")
    val SOUND_VOLUME = preferencesKey<Float>("sound_volume")
    val HAPTICS_ENABLED = preferencesKey<Boolean>("haptics_enabled")
    val THEME_MODE = preferencesKey<Int>("theme_mode") // 0=system, 1=light, 2=dark
    val STREAK_COUNT = preferencesKey<Int>("streak_count")
    val LONGEST_STREAK = preferencesKey<Int>("longest_streak")
    val TOTAL_XP = preferencesKey<Long>("total_xp")
    val CURRENT_LEVEL = preferencesKey<Int>("current_level")
    val UNLOCKED_LEVELS = preferencesKey<String>("unlocked_levels") // JSON array
    val EARNED_BADGES = preferencesKey<String>("earned_badges") // JSON array
    val LAST_ACTIVE_DATE = preferencesKey<String>("last_active_date")
    val PRACTICE_REMINDER_ENABLED = preferencesKey<Boolean>("practice_reminder_enabled")
    val PRACTICE_REMINDER_TIME = preferencesKey<String>("practice_reminder_time") // HH:mm format
    val CAMERA_PERMISSION_GRANTED = preferencesKey<Boolean>("camera_permission_granted")
    val MICROPHONE_PERMISSION_GRANTED = preferencesKey<Boolean>("microphone_permission_granted")
    val FIRST_LAUNCH_VERSION = preferencesKey<Int>("first_launch_version")
    val LAST_SYNC_TIMESTAMP = preferencesKey<Long>("last_sync_timestamp")
}

// Repository interface
interface PreferencesRepository {
    val hasCompletedOnboarding: Flow<Boolean>
    val soundEnabled: Flow<Boolean>
    val soundVolume: Flow<Float>
    val hapticsEnabled: Flow<Boolean>
    val themeMode: Flow<Int>
    val streakCount: Flow<Int>
    val totalXp: Flow<Long>
    val currentLevel: Flow<Int>
    val userName: Flow<String?>
    val userEmail: Flow<String?>
    val accessToken: Flow<String?>
    
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setUser(userId: String, name: String, email: String, avatarUrl: String?)
    suspend fun setTokens(accessToken: String, refreshToken: String)
    suspend fun clearUserData()
    suspend fun setSoundEnabled(enabled: Boolean)
    suspend fun setSoundVolume(volume: Float)
    suspend fun setHapticsEnabled(enabled: Boolean)
    suspend fun setThemeMode(mode: Int)
    suspend fun updateStreak(streak: Int, longestStreak: Int)
    suspend fun addXp(xp: Long)
    suspend fun setLevel(level: Int)
    suspend fun addBadge(badgeId: String)
    suspend fun setLastActiveDate(date: String)
    suspend fun setPracticeReminder(enabled: Boolean, time: String?)
}

// DataStore implementation
class DataStorePreferencesRepository(
    private val dataStore: PreferencesDataStore
) : PreferencesRepository {
    
    override val hasCompletedOnboarding: Flow<Boolean> = dataStore.data
        .map { it[PreferencesKeys.HAS_COMPLETED_ONBOARDING] ?: false }
    
    override val soundEnabled: Flow<Boolean> = dataStore.data
        .map { it[PreferencesKeys.SOUND_ENABLED] ?: true }
    
    override val soundVolume: Flow<Float> = dataStore.data
        .map { it[PreferencesKeys.SOUND_VOLUME] ?: 0.7f }
    
    override val hapticsEnabled: Flow<Boolean> = dataStore.data
        .map { it[PreferencesKeys.HAPTICS_ENABLED] ?: true }
    
    override val themeMode: Flow<Int> = dataStore.data
        .map { it[PreferencesKeys.THEME_MODE] ?: 0 }
    
    override val streakCount: Flow<Int> = dataStore.data
        .map { it[PreferencesKeys.STREAK_COUNT] ?: 0 }
    
    override val totalXp: Flow<Long> = dataStore.data
        .map { it[PreferencesKeys.TOTAL_XP] ?: 0L }
    
    override val currentLevel: Flow<Int> = dataStore.data
        .map { it[PreferencesKeys.CURRENT_LEVEL] ?: 1 }
    
    override val userName: Flow<String?> = dataStore.data
        .map { it[PreferencesKeys.USER_NAME] }
    
    override val userEmail: Flow<String?> = dataStore.data
        .map { it[PreferencesKeys.USER_EMAIL] }
    
    override val accessToken: Flow<String?> = dataStore.data
        .map { it[PreferencesKeys.ACCESS_TOKEN] }
    
    override suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[PreferencesKeys.HAS_COMPLETED_ONBOARDING] = completed }
    }
    
    override suspend fun setUser(userId: String, name: String, email: String, avatarUrl: String?) {
        dataStore.edit {
            it[PreferencesKeys.USER_ID] = userId
            it[PreferencesKeys.USER_NAME] = name
            it[PreferencesKeys.USER_EMAIL] = email
            avatarUrl?.let { it[PreferencesKeys.USER_AVATAR_URL] = it }
        }
    }
    
    override suspend fun setTokens(accessToken: String, refreshToken: String) {
        dataStore.edit {
            it[PreferencesKeys.ACCESS_TOKEN] = accessToken
            it[PreferencesKeys.REFRESH_TOKEN] = refreshToken
        }
    }
    
    override suspend fun clearUserData() {
        dataStore.edit {
            it[PreferencesKeys.USER_ID] = null
            it[PreferencesKeys.USER_NAME] = null
            it[PreferencesKeys.USER_EMAIL] = null
            it[PreferencesKeys.USER_AVATAR_URL] = null
            it[PreferencesKeys.ACCESS_TOKEN] = null
            it[PreferencesKeys.REFRESH_TOKEN] = null
        }
    }
    
    override suspend fun setSoundEnabled(enabled: Boolean) {
        dataStore.edit { it[PreferencesKeys.SOUND_ENABLED] = enabled }
    }
    
    override suspend fun setSoundVolume(volume: Float) {
        dataStore.edit { it[PreferencesKeys.SOUND_VOLUME] = volume.coerceIn(0f, 1f) }
    }
    
    override suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[PreferencesKeys.HAPTICS_ENABLED] = enabled }
    }
    
    override suspend fun setThemeMode(mode: Int) {
        dataStore.edit { it[PreferencesKeys.THEME_MODE] = mode.coerceIn(0, 2) }
    }
    
    override suspend fun updateStreak(streak: Int, longestStreak: Int) {
        dataStore.edit {
            it[PreferencesKeys.STREAK_COUNT] = streak
            it[PreferencesKeys.LONGEST_STREAK] = longestStreak
        }
    }
    
    override suspend fun addXp(xp: Long) {
        dataStore.updateData { prefs ->
            val current = prefs[PreferencesKeys.TOTAL_XP] ?: 0L
            prefs[PreferencesKeys.TOTAL_XP] = current + xp
        }
    }
    
    override suspend fun setLevel(level: Int) {
        dataStore.edit { it[PreferencesKeys.CURRENT_LEVEL] = level }
    }
    
    override suspend fun addBadge(badgeId: String) {
        dataStore.updateData { prefs ->
            val current = prefs[PreferencesKeys.EARNED_BADGES] ?: "[]"
            val badges = kotlinx.serialization.json.Json.decodeFromString<List<String>>(current)
            if (badgeId !in badges) {
                val updated = badges + badgeId
                prefs[PreferencesKeys.EARNED_BADGES] = kotlinx.serialization.json.Json.encodeToString(updated)
            }
        }
    }
    
    override suspend fun setLastActiveDate(date: String) {
        dataStore.edit { it[PreferencesKeys.LAST_ACTIVE_DATE] = date }
    }
    
    override suspend fun setPracticeReminder(enabled: Boolean, time: String?) {
        dataStore.edit {
            it[PreferencesKeys.PRACTICE_REMINDER_ENABLED] = enabled
            time?.let { it[PreferencesKeys.PRACTICE_REMINDER_TIME] = it }
        }
    }
}