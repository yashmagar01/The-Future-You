package com.yash.futureyou.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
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
}
