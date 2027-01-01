package com.yash.futureyou.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.yash.futureyou.data.local.entity.DailyActivityEntity
import com.yash.futureyou.data.local.entity.LearnProgressEntity
import com.yash.futureyou.data.local.entity.PendingPlayScoreEntity
import com.yash.futureyou.data.local.entity.PlayLevelProgressEntity
import com.yash.futureyou.data.local.entity.PlayUserStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgressDao {

    // Learn progress
    @Query("SELECT * FROM learn_progress WHERE userScope = :userScope")
    fun observeLearnProgress(userScope: String): Flow<List<LearnProgressEntity>>

    @Query("SELECT * FROM learn_progress WHERE userScope = :userScope")
    suspend fun getLearnProgressOnce(userScope: String): List<LearnProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLearnProgress(rows: List<LearnProgressEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLearnProgressItem(row: LearnProgressEntity)

    @Query("DELETE FROM learn_progress WHERE userScope = :userScope")
    suspend fun deleteLearnProgressForScope(userScope: String)

    // Play level progress
    @Query("SELECT * FROM play_level_progress WHERE userScope = :userScope")
    fun observePlayLevelProgress(userScope: String): Flow<List<PlayLevelProgressEntity>>

    @Query("SELECT * FROM play_level_progress WHERE userScope = :userScope")
    suspend fun getPlayLevelProgressOnce(userScope: String): List<PlayLevelProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayLevelProgress(rows: List<PlayLevelProgressEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayLevelProgressItem(row: PlayLevelProgressEntity)

    @Query("DELETE FROM play_level_progress WHERE userScope = :userScope")
    suspend fun deletePlayLevelProgressForScope(userScope: String)

    // Play user state
    @Query("SELECT * FROM play_user_state WHERE userScope = :userScope LIMIT 1")
    fun observePlayUserState(userScope: String): Flow<PlayUserStateEntity?>

    @Query("SELECT * FROM play_user_state WHERE userScope = :userScope LIMIT 1")
    suspend fun getPlayUserStateOnce(userScope: String): PlayUserStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayUserState(state: PlayUserStateEntity)

    @Query("DELETE FROM play_user_state WHERE userScope = :userScope")
    suspend fun deletePlayUserStateForScope(userScope: String)

    // Pending Play score sync queue (idempotent via sessionId primary key)
    @Query("SELECT * FROM pending_play_score_sync WHERE userScope = :userScope AND synced = 0 AND syncState = 'PENDING' ORDER BY createdAtEpochMs ASC")
    suspend fun getPendingScores(userScope: String): List<PendingPlayScoreEntity>

    @Query("SELECT COUNT(*) FROM pending_play_score_sync WHERE userScope = :userScope AND synced = 0 AND syncState = 'PENDING'")
    fun observePendingScoreCount(userScope: String): Flow<Int>

    @Query("SELECT * FROM pending_play_score_sync WHERE userScope = :userScope AND synced = 0 AND syncState = 'CONFLICT_FAILED' ORDER BY createdAtEpochMs ASC")
    suspend fun getConflictScores(userScope: String): List<PendingPlayScoreEntity>

    @Query("SELECT * FROM pending_play_score_sync WHERE userScope = :userScope AND synced = 0 AND syncState = 'CONFLICT_FAILED' ORDER BY createdAtEpochMs ASC")
    fun observeConflictScores(userScope: String): Flow<List<PendingPlayScoreEntity>>

    @Query("SELECT COUNT(*) FROM pending_play_score_sync WHERE userScope = :userScope AND synced = 0 AND syncState = 'CONFLICT_FAILED'")
    fun observeConflictScoreCount(userScope: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPendingScore(item: PendingPlayScoreEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updatePendingScore(item: PendingPlayScoreEntity)

    @Query("UPDATE pending_play_score_sync SET synced = 1, syncState = 'SYNCED', lastError = NULL WHERE sessionId = :sessionId")
    suspend fun markScoreSynced(sessionId: String)

    @Query("DELETE FROM pending_play_score_sync WHERE synced = 1 AND createdAtEpochMs < :olderThanMs")
    suspend fun pruneSyncedScores(olderThanMs: Long)

    // Daily activity (real local-calendar day aggregates)
    @Query("SELECT * FROM daily_activity WHERE userScope = :userScope ORDER BY epochDay ASC")
    fun observeDailyActivity(userScope: String): Flow<List<DailyActivityEntity>>

    @Query("SELECT * FROM daily_activity WHERE userScope = :userScope ORDER BY epochDay ASC")
    suspend fun getDailyActivityOnce(userScope: String): List<DailyActivityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyActivity(rows: List<DailyActivityEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyActivityItem(row: DailyActivityEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDailyActivityIfAbsent(row: DailyActivityEntity): Long

    @Query(
        """
        UPDATE daily_activity
        SET xpEarned = xpEarned + :xpDelta,
            levelsCompleted = levelsCompleted + :levelsDelta,
            practiceMinutes = practiceMinutes + :minutesDelta,
            practiceSessions = practiceSessions + :sessionsDelta,
            updatedAtEpochMs = :updatedAtEpochMs
        WHERE userScope = :userScope AND epochDay = :epochDay
        """
    )
    suspend fun incrementDailyActivity(
        userScope: String,
        epochDay: Long,
        xpDelta: Int,
        levelsDelta: Int,
        minutesDelta: Int,
        sessionsDelta: Int,
        updatedAtEpochMs: Long
    ): Int

    @Query("DELETE FROM daily_activity WHERE userScope = :userScope")
    suspend fun deleteDailyActivityForScope(userScope: String)
}
