package com.yash.futureyou.domain.model

import java.util.*

data class UserProfile(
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
) {
    fun toEntity() = com.yash.futureyou.data.local.entity.UserProfile(
        id = id,
        email = email,
        displayName = displayName,
        photoUrl = photoUrl,
        role = role,
        primaryGoal = primaryGoal,
        selectedTopics = selectedTopics,
        speakingStyle = speakingStyle,
        comfortLevel = comfortLevel,
        preferredLengthMinutes = preferredLengthMinutes,
        languages = languages,
        hasCompletedOnboarding = hasCompletedOnboarding,
        totalRecordings = totalRecordings,
        totalDurationSeconds = totalDurationSeconds,
        currentStreak = currentStreak,
        longestStreak = longestStreak,
        lastRecordingDate = lastRecordingDate,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    companion object {
        fun fromEntity(entity: com.yash.futureyou.data.local.entity.UserProfile): UserProfile {
            return UserProfile(
                id = entity.id,
                email = entity.email,
                displayName = entity.displayName,
                photoUrl = entity.photoUrl,
                role = entity.role,
                primaryGoal = entity.primaryGoal,
                selectedTopics = entity.selectedTopics,
                speakingStyle = entity.speakingStyle,
                comfortLevel = entity.comfortLevel,
                preferredLengthMinutes = entity.preferredLengthMinutes,
                languages = entity.languages,
                hasCompletedOnboarding = entity.hasCompletedOnboarding,
                totalRecordings = entity.totalRecordings,
                totalDurationSeconds = entity.totalDurationSeconds,
                currentStreak = entity.currentStreak,
                longestStreak = entity.longestStreak,
                lastRecordingDate = entity.lastRecordingDate,
                createdAt = entity.createdAt,
                updatedAt = entity.updatedAt
            )
        }
    }
}