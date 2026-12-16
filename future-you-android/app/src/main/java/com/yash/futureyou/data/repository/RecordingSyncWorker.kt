package com.yash.futureyou.data.repository

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.yash.futureyou.domain.model.SyncStatus
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

interface RecordingSyncScheduler {
    fun scheduleUpload(recordingId: String)
}

@Singleton
class WorkManagerRecordingSyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) : RecordingSyncScheduler {

    override fun scheduleUpload(recordingId: String) {
        if (recordingId.isBlank()) return
        val request = buildUploadRequest(recordingId)
        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueWorkName(recordingId),
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    companion object {
        const val BACKOFF_DELAY_SECONDS = 30L

        fun uniqueWorkName(recordingId: String): String = "recording_sync_$recordingId"

        fun buildUploadRequest(recordingId: String): OneTimeWorkRequest {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            return OneTimeWorkRequestBuilder<RecordingSyncWorker>()
                .setInputData(workDataOf(RecordingSyncWorker.KEY_RECORDING_ID to recordingId))
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    BACKOFF_DELAY_SECONDS,
                    TimeUnit.SECONDS
                )
                .build()
        }
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RecordingSyncWorkerEntryPoint {
    fun recordingSyncRepository(): RecordingSyncRepository
}

class RecordingSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val recordingId = inputData.getString(KEY_RECORDING_ID)?.trim().orEmpty()
        if (recordingId.isBlank()) {
            return Result.failure()
        }

        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            RecordingSyncWorkerEntryPoint::class.java
        )
        val syncRepository = entryPoint.recordingSyncRepository()

        val result = runCatching {
            syncRepository.uploadAndSync(recordingId)
        }.getOrElse {
            return Result.retry()
        } ?: return Result.success()

        return when (result.syncStatus) {
            SyncStatus.COMPLETED, SyncStatus.FAILED -> Result.success()
            SyncStatus.AUTH_REQUIRED -> Result.failure()
            SyncStatus.UPLOAD_FAILED -> {
                val audioFile = File(result.audioPath)
                if (!audioFile.exists() || audioFile.length() <= 0L) {
                    Result.failure()
                } else {
                    Result.retry()
                }
            }
            else -> Result.retry()
        }
    }

    companion object {
        const val KEY_RECORDING_ID = "recording_id"
    }
}
