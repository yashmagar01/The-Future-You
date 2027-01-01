package com.yash.futureyou.data.repository

import android.content.Context
import com.yash.futureyou.data.local.dao.ProgressDao
import com.yash.futureyou.data.local.dao.RecordingDao
import com.yash.futureyou.data.local.entity.DailyActivityEntity
import com.yash.futureyou.data.storage.MediaExportManager
import com.yash.futureyou.domain.model.PublicExportState
import com.yash.futureyou.domain.model.Recording as DomainRecording
import com.yash.futureyou.domain.repository.RecordingRepository
import com.yash.futureyou.domain.util.ActivityCalendar
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecordingRepositoryImpl @Inject constructor(
    private val dao: RecordingDao,
    private val progressDao: ProgressDao,
    @ApplicationContext private val context: Context,
    private val mediaExportManager: MediaExportManager
) : RecordingRepository {

    override suspend fun save(recording: DomainRecording) {
        val existed = dao.getByIdOnce(recording.id) != null
        dao.insert(recording.toEntity())
        if (!existed) {
            val epochDay = ActivityCalendar.epochDayFromTimestamp(recording.createdAt.time)
            val minutes = ((recording.durationSeconds + 59) / 60).coerceAtLeast(0)
            val now = System.currentTimeMillis()
            val updated = progressDao.incrementDailyActivity(
                userScope = recording.userScope,
                epochDay = epochDay,
                xpDelta = 0,
                levelsDelta = 0,
                minutesDelta = minutes,
                sessionsDelta = 1,
                updatedAtEpochMs = now
            )
            if (updated == 0) {
                val inserted = progressDao.insertDailyActivityIfAbsent(
                    DailyActivityEntity(
                        userScope = recording.userScope,
                        epochDay = epochDay,
                        xpEarned = 0,
                        levelsCompleted = 0,
                        practiceMinutes = minutes,
                        practiceSessions = 1,
                        updatedAtEpochMs = now
                    )
                )
                if (inserted == -1L) {
                    progressDao.incrementDailyActivity(
                        userScope = recording.userScope,
                        epochDay = epochDay,
                        xpDelta = 0,
                        levelsDelta = 0,
                        minutesDelta = minutes,
                        sessionsDelta = 1,
                        updatedAtEpochMs = now
                    )
                }
            }
        }
    }

    override fun getById(id: String): Flow<DomainRecording?> {
        return dao.getById(id).map { it?.let { DomainRecording.fromEntity(it) } }
    }

    override suspend fun getByIdOnce(id: String): DomainRecording? {
        return dao.getByIdOnce(id)?.let { DomainRecording.fromEntity(it) }
    }

    override suspend fun getBySyncStatuses(statuses: List<String>): List<DomainRecording> {
        return dao.getBySyncStatuses(statuses).map { DomainRecording.fromEntity(it) }
    }

    override fun getAll(): Flow<List<DomainRecording>> {
        return dao.getAll().map { it.map { DomainRecording.fromEntity(it) } }
    }

    override fun getAllForScope(userScope: String): Flow<List<DomainRecording>> {
        return dao.getAllForScope(userScope).map { it.map { DomainRecording.fromEntity(it) } }
    }

    override fun getRecent(limit: Int): Flow<List<DomainRecording>> {
        return dao.getRecent(limit).map { it.map { DomainRecording.fromEntity(it) } }
    }

    override fun getRecentForScope(userScope: String, limit: Int): Flow<List<DomainRecording>> {
        return dao.getRecentForScope(userScope, limit).map { it.map { DomainRecording.fromEntity(it) } }
    }

    override suspend fun getCount(): Int {
        return dao.getCount()
    }

    override suspend fun getCountForScope(userScope: String): Int {
        return dao.getCountForScope(userScope)
    }

    override suspend fun getTotalDuration(): Long {
        return dao.getTotalDuration() ?: 0L
    }

    override suspend fun getTotalDurationForScope(userScope: String): Long {
        return dao.getTotalDurationForScope(userScope) ?: 0L
    }

    override suspend fun getBySyncStatusesForScope(
        userScope: String,
        statuses: List<String>
    ): List<DomainRecording> {
        return dao.getBySyncStatusesForScope(userScope, statuses).map { DomainRecording.fromEntity(it) }
    }

    override suspend fun getPendingExportsForScope(userScope: String): List<DomainRecording> {
        val states = listOf(
            PublicExportState.EXPORTING.name,
            PublicExportState.NOT_STARTED.name,
            PublicExportState.FAILED.name
        )
        return dao.getPendingExportsForScope(userScope, states).map { DomainRecording.fromEntity(it) }
    }

    override suspend fun updateIfExists(recording: DomainRecording): Boolean {
        return dao.updateIfExists(recording.toEntity()) > 0
    }

    override suspend fun updateSyncState(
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
    ): Boolean {
        return dao.updateSyncState(
            id = id,
            syncStatus = syncStatus,
            processingState = processingState,
            remoteId = remoteId,
            uploadAttempts = uploadAttempts,
            uploadProgressPercent = uploadProgressPercent,
            lastError = lastError,
            serverErrorCode = serverErrorCode,
            lastSyncAt = lastSyncAt,
            updatedAtMs = updatedAtMs
        ) > 0
    }

    override suspend fun updateUploadProgress(
        id: String,
        progressPercent: Int,
        updatedAtMs: Long
    ): Boolean {
        return dao.updateUploadProgress(
            id = id,
            progressPercent = progressPercent.coerceIn(0, 100),
            updatedAtMs = updatedAtMs
        ) > 0
    }

    override suspend fun updateExportState(
        id: String,
        publicExportState: String,
        publicMediaUri: String?,
        publicExportFileName: String?,
        updatedAtMs: Long
    ): Boolean {
        return dao.updateExportState(
            id = id,
            publicExportState = publicExportState,
            publicMediaUri = publicMediaUri,
            publicExportFileName = publicExportFileName,
            updatedAtMs = updatedAtMs
        ) > 0
    }

    override suspend fun markNotifiedIfChanged(
        id: String,
        eventType: String,
        notifiedAtMs: Long
    ): Boolean {
        return dao.markNotifiedIfChanged(
            id = id,
            eventType = eventType,
            notifiedAtMs = notifiedAtMs
        ) > 0
    }

    override suspend fun reassignLocalScopeToUser(userId: String): Int {
        if (userId.isBlank() || userId == DomainRecording.LOCAL_SCOPE) return 0
        return dao.reassignLocalScopeToUser(userId, System.currentTimeMillis())
    }

    override suspend fun resetAuthRequiredForUser(userId: String): Int {
        if (userId.isBlank() || userId == DomainRecording.LOCAL_SCOPE) return 0
        return dao.resetAuthRequiredForUser(userId, System.currentTimeMillis())
    }

    override suspend fun resetStaleInProgressStates(staleBeforeMs: Long, nowMs: Long): Int {
        val uploading = dao.resetStaleUploadingStates(staleBeforeMs, nowMs)
        val exporting = dao.resetStaleExportingStates(staleBeforeMs, nowMs)
        return uploading + exporting
    }

    override suspend fun delete(id: String) {
        dao.delete(id)
    }

    override suspend fun deleteWithMedia(id: String, onCancelWork: ((String) -> Unit)?): Boolean =
        withContext(Dispatchers.IO) {
            onCancelWork?.invoke(id)
            val entity = dao.getByIdOnce(id) ?: return@withContext false
            dao.delete(id)

            val privateFile = File(entity.audioPath)
            if (privateFile.exists() && mediaExportManager.isSafePrivateMediaFile(privateFile)) {
                runCatching { privateFile.delete() }
            }

            if (!entity.publicMediaUri.isNullOrBlank()) {
                mediaExportManager.deletePublicExport(
                    publicMediaUri = entity.publicMediaUri,
                    publicExportFileName = entity.publicExportFileName
                )
            }
            true
        }

    override suspend fun deleteAll() {
        dao.deleteAll()
    }
}
