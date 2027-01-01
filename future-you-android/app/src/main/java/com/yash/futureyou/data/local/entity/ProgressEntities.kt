package com.yash.futureyou.data.local.entity

import androidx.room.Entity

@Entity(
    tableName = "learn_progress",
    primaryKeys = ["userScope", "lessonId"]
)
data class LearnProgressEntity(
    val userScope: String,
    val lessonId: String,
    val done: Boolean = false,
    val stars: Int = 0,
    val xp: Int = 0,
    val currentCardIndex: Int = 0,
    val completedAt: String? = null,
    val updatedAtEpochMs: Long = 0L,
    val pendingSync: Boolean = false
)

@Entity(
    tableName = "play_level_progress",
    primaryKeys = ["userScope", "levelId"]
)
data class PlayLevelProgressEntity(
    val userScope: String,
    val levelId: String,
    val bestScore: Int = 0,
    val stars: Int = 0,
    val attempts: Int = 0,
    val status: String = "available",
    val completedAt: String? = null,
    val updatedAtEpochMs: Long = 0L,
    val pendingSync: Boolean = false
)

@Entity(
    tableName = "play_user_state",
    primaryKeys = ["userScope"]
)
data class PlayUserStateEntity(
    val userScope: String,
    val xp: Int = 0,
    val legacyBaseXp: Int = 0,
    val xpEventsJson: String = "{}",
    val badgesJson: String = "[]",
    val badgeDatesJson: String = "{}",
    val streak: Int = 0,
    val longestStreak: Int = 0,
    val lastActiveDate: String? = null,
    val claimedSessionsJson: String = "[]",
    val updatedAtEpochMs: Long = 0L,
    val pendingSync: Boolean = false
)

@Entity(
    tableName = "daily_activity",
    primaryKeys = ["userScope", "epochDay"]
)
data class DailyActivityEntity(
    val userScope: String,
    val epochDay: Long,
    val xpEarned: Int = 0,
    val levelsCompleted: Int = 0,
    val practiceMinutes: Int = 0,
    val practiceSessions: Int = 0,
    val updatedAtEpochMs: Long = 0L
)

@Entity(
    tableName = "pending_play_score_sync",
    primaryKeys = ["sessionId"]
)
data class PendingPlayScoreEntity(
    val sessionId: String,
    val userScope: String,
    val levelId: String,
    val levelNumber: Int,
    val score: Int,
    val stars: Int,
    val xp: Int,
    val displayName: String? = null,
    val attempts: Int = 0,
    val lastError: String? = null,
    val createdAtEpochMs: Long = 0L,
    val synced: Boolean = false,
    val syncState: String = SYNC_STATE_PENDING
) {
    companion object {
        const val SYNC_STATE_PENDING = "PENDING"
        const val SYNC_STATE_CONFLICT_FAILED = "CONFLICT_FAILED"
        const val SYNC_STATE_SYNCED = "SYNCED"
    }
}
