package com.yash.futureyou.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.yash.futureyou.data.local.entity.Recording
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(recording: Recording)

    @Update
    suspend fun update(recording: Recording)

    /** Returns updated row count (0 if deleted concurrently, never resurrects). */
    @Update
    suspend fun updateIfExists(recording: Recording): Int

    @Query("SELECT * FROM recordings WHERE id = :id")
    fun getById(id: String): Flow<Recording?>

    @Query("SELECT * FROM recordings WHERE id = :id")
    suspend fun getByIdOnce(id: String): Recording?

    @Query("SELECT * FROM recordings ORDER BY createdAt DESC")
    fun getAll(): Flow<List<Recording>>

    @Query("SELECT * FROM recordings WHERE userScope = :userScope ORDER BY createdAt DESC")
    fun getAllForScope(userScope: String): Flow<List<Recording>>

    @Query("SELECT * FROM recordings WHERE syncStatus IN (:statuses) ORDER BY createdAt ASC")
    suspend fun getBySyncStatuses(statuses: List<String>): List<Recording>

    @Query("SELECT * FROM recordings WHERE userScope = :userScope AND syncStatus IN (:statuses) ORDER BY createdAt ASC")
    suspend fun getBySyncStatusesForScope(userScope: String, statuses: List<String>): List<Recording>

    @Query("SELECT * FROM recordings WHERE userScope = :userScope AND isVideo = 1 AND publicExportState IN (:states) ORDER BY createdAt ASC")
    suspend fun getPendingExportsForScope(userScope: String, states: List<String>): List<Recording>

    @Query("SELECT * FROM recordings ORDER BY createdAt DESC LIMIT :limit")
    fun getRecent(limit: Int): Flow<List<Recording>>

    @Query("SELECT * FROM recordings WHERE userScope = :userScope ORDER BY createdAt DESC LIMIT :limit")
    fun getRecentForScope(userScope: String, limit: Int): Flow<List<Recording>>

    @Query("SELECT COUNT(*) FROM recordings")
    suspend fun getCount(): Int

    @Query("SELECT COUNT(*) FROM recordings WHERE userScope = :userScope")
    suspend fun getCountForScope(userScope: String): Int

    @Query("SELECT SUM(durationSeconds) FROM recordings")
    suspend fun getTotalDuration(): Long?

    @Query("SELECT SUM(durationSeconds) FROM recordings WHERE userScope = :userScope")
    suspend fun getTotalDurationForScope(userScope: String): Long?

    @Query(
        """
        UPDATE recordings
        SET syncStatus = :syncStatus,
            processingState = :processingState,
            remoteId = COALESCE(:remoteId, remoteId),
            uploadAttempts = COALESCE(:uploadAttempts, uploadAttempts),
            uploadProgressPercent = :uploadProgressPercent,
            lastError = :lastError,
            serverErrorCode = :serverErrorCode,
            lastSyncAt = COALESCE(:lastSyncAt, lastSyncAt),
            updatedAt = :updatedAtMs
        WHERE id = :id
        """
    )
    suspend fun updateSyncState(
        id: String,
        syncStatus: String,
        processingState: String,
        remoteId: String?,
        uploadAttempts: Int?,
        uploadProgressPercent: Int?,
        lastError: String?,
        serverErrorCode: String?,
        lastSyncAt: Long?,
        updatedAtMs: Long
    ): Int

    @Query(
        """
        UPDATE recordings
        SET uploadProgressPercent = :progressPercent,
            updatedAt = :updatedAtMs
        WHERE id = :id AND syncStatus = 'UPLOADING'
        """
    )
    suspend fun updateUploadProgress(
        id: String,
        progressPercent: Int,
        updatedAtMs: Long
    ): Int

    @Query(
        """
        UPDATE recordings
        SET publicExportState = :publicExportState,
            publicMediaUri = COALESCE(:publicMediaUri, publicMediaUri),
            publicExportFileName = COALESCE(:publicExportFileName, publicExportFileName),
            updatedAt = :updatedAtMs
        WHERE id = :id
        """
    )
    suspend fun updateExportState(
        id: String,
        publicExportState: String,
        publicMediaUri: String?,
        publicExportFileName: String?,
        updatedAtMs: Long
    ): Int

    @Query(
        """
        UPDATE recordings
        SET lastNotifiedEvent = :eventType,
            notifiedAt = :notifiedAtMs,
            updatedAt = :notifiedAtMs
        WHERE id = :id
          AND (lastNotifiedEvent IS NULL OR lastNotifiedEvent != :eventType)
        """
    )
    suspend fun markNotifiedIfChanged(
        id: String,
        eventType: String,
        notifiedAtMs: Long
    ): Int

    @Query(
        """
        UPDATE recordings
        SET userScope = :userId,
            updatedAt = :updatedAtMs
        WHERE userScope = 'local'
        """
    )
    suspend fun reassignLocalScopeToUser(userId: String, updatedAtMs: Long): Int

    @Query(
        """
        UPDATE recordings
        SET syncStatus = 'LOCAL_CAPTURED',
            processingState = 'AWAITING_UPLOAD',
            lastError = NULL,
            serverErrorCode = NULL,
            updatedAt = :updatedAtMs
        WHERE userScope = :userId AND syncStatus = 'AUTH_REQUIRED'
        """
    )
    suspend fun resetAuthRequiredForUser(userId: String, updatedAtMs: Long): Int

    @Query(
        """
        UPDATE recordings
        SET syncStatus = 'UPLOAD_FAILED',
            processingState = 'RETRYABLE_FAILURE',
            uploadProgressPercent = NULL,
            lastError = 'Upload interrupted before completion. Ready to retry.',
            updatedAt = :nowMs
        WHERE syncStatus = 'UPLOADING' AND updatedAt < :staleBeforeMs
        """
    )
    suspend fun resetStaleUploadingStates(staleBeforeMs: Long, nowMs: Long): Int

    @Query(
        """
        UPDATE recordings
        SET publicExportState = 'FAILED',
            updatedAt = :nowMs
        WHERE publicExportState = 'EXPORTING' AND updatedAt < :staleBeforeMs
        """
    )
    suspend fun resetStaleExportingStates(staleBeforeMs: Long, nowMs: Long): Int

    @Query("DELETE FROM recordings WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM recordings")
    suspend fun deleteAll()
}
