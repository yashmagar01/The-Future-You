package com.yash.futureyou.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Date

@Entity(tableName = "user_profiles")
data class UserProfile(
    @PrimaryKey
    val id: String = "current_user",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val role: String = "",
    val primaryGoal: String = "",
    val selectedTopics: List<String> = emptyList(),
    val speakingStyle: String = "",
    val comfortLevel: String = "",
    val preferredLengthMinutes: Int = 2,
    val languages: List<String> = emptyList(),
    val hasCompletedOnboarding: Boolean = false,
    val totalRecordings: Int = 0,
    val totalDurationSeconds: Long = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastRecordingDate: Date? = null,
    val createdAt: Date = Date(),
    val updatedAt: Date = Date()
)
