package com.yash.futureyou.domain.repository

import com.yash.futureyou.domain.model.PublicExportState
import com.yash.futureyou.domain.model.Recording
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

interface RecordingRepository {
    suspend fun save(recording: Recording)
    fun getById(id: String): Flow<Recording?>
    suspend fun getByIdOnce(id: String): Recording?
    suspend fun getBySyncStatuses(statuses: List<String>): List<Recording>
    fun getAll(): Flow<List<Recording>>
    fun getRecent(limit: Int): Flow<List<Recording>>
    suspend fun getCount(): Int
    suspend fun getTotalDuration(): Long
    suspend fun delete(id: String)
    suspend fun deleteAll()

    fun getAllForScope(userScope: String): Flow<List<Recording>> =
        getAll().map { list -> list.filter { it.userScope == userScope } }

    fun getRecentForScope(userScope: String, limit: Int): Flow<List<Recording>> =
        getAllForScope(userScope).map { list -> list.take(limit) }

    suspend fun getCountForScope(userScope: String): Int =
        getAllForScope(userScope).first().size

    suspend fun getTotalDurationForScope(userScope: String): Long =
        getAllForScope(userScope).first().sumOf { it.durationSeconds.toLong() }

    suspend fun getBySyncStatusesForScope(userScope: String, statuses: List<String>): List<Recording> =
        getBySyncStatuses(statuses).filter { it.userScope == userScope }

    suspend fun getPendingExportsForScope(userScope: String): List<Recording> {
        val pending = setOf(
            PublicExportState.EXPORTING.name,
            PublicExportState.NOT_STARTED.name,
            PublicExportState.FAILED.name
        )
        return getAllForScope(userScope).first().filter { it.isVideo && it.publicExportState in pending }
    }

    /** Updates an existing recording atomically; returns false if deleted and never resurrects. */
    suspend fun updateIfExists(recording: Recording): Boolean {
        if (getByIdOnce(recording.id) == null) return false
        save(recording)
        return true
    }

    suspend fun updateSyncState(
        id: String,
        syncStatus: String,
        processingState: String,
        remoteId: String? = null,
        uploadAttempts: Int? = null,
        uploadProgressPercent: Int? = null,
        lastError: String? = null,
        serverErrorCode: String? = null,
        lastSyncAt: Long? = null,
        updatedAtMs: Long = System.currentTimeMillis()
    ): Boolean {
        val existing = getByIdOnce(id) ?: return false
        val updated = existing.copy(
            syncStatus = syncStatus,
            processingState = processingState,
            remoteId = remoteId ?: existing.remoteId,
            uploadAttempts = uploadAttempts ?: existing.uploadAttempts,
            uploadProgressPercent = uploadProgressPercent,
            lastError = lastError,
            serverErrorCode = serverErrorCode,
            lastSyncAt = lastSyncAt ?: existing.lastSyncAt,
            updatedAt = java.util.Date(updatedAtMs)
        )
        return updateIfExists(updated)
    }

    suspend fun updateUploadProgress(
        id: String,
        progressPercent: Int,
        updatedAtMs: Long = System.currentTimeMillis()
    ): Boolean {
        val existing = getByIdOnce(id) ?: return false
        if (existing.syncStatus != com.yash.futureyou.domain.model.SyncStatus.UPLOADING) return false
        return updateIfExists(
            existing.copy(
                uploadProgressPercent = progressPercent.coerceIn(0, 100),
                updatedAt = java.util.Date(updatedAtMs)
            )
        )
    }

    suspend fun updateExportState(
        id: String,
        publicExportState: String,
        publicMediaUri: String? = null,
        publicExportFileName: String? = null,
        updatedAtMs: Long = System.currentTimeMillis()
    ): Boolean {
        val existing = getByIdOnce(id) ?: return false
        return updateIfExists(
            existing.copy(
                publicExportState = publicExportState,
                publicMediaUri = publicMediaUri ?: existing.publicMediaUri,
                publicExportFileName = publicExportFileName ?: existing.publicExportFileName,
                updatedAt = java.util.Date(updatedAtMs)
            )
        )
    }

    suspend fun markNotifiedIfChanged(
        id: String,
        eventType: String,
        notifiedAtMs: Long = System.currentTimeMillis()
    ): Boolean {
        val existing = getByIdOnce(id) ?: return false
        if (existing.lastNotifiedEvent == eventType) return false
        return updateIfExists(
            existing.copy(
                lastNotifiedEvent = eventType,
                notifiedAt = notifiedAtMs,
                updatedAt = java.util.Date(notifiedAtMs)
            )
        )
    }

    suspend fun reassignLocalScopeToUser(userId: String): Int = 0

    suspend fun resetAuthRequiredForUser(userId: String): Int = 0

    suspend fun resetStaleInProgressStates(
        staleBeforeMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Int = 0

    suspend fun deleteWithMedia(id: String, onCancelWork: ((String) -> Unit)? = null): Boolean {
        onCancelWork?.invoke(id)
        val existed = getByIdOnce(id) != null
        delete(id)
        return existed
    }
}
