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
import com.yash.futureyou.domain.model.Recording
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
    fun scheduleUploadNow(recordingId: String) = scheduleUpload(recordingId)
    fun cancelSync(recordingId: String) {}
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

    override fun scheduleUploadNow(recordingId: String) {
        if (recordingId.isBlank()) return
        val request = buildUploadRequest(recordingId)
        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueWorkName(recordingId),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    override fun cancelSync(recordingId: String) {
        if (recordingId.isBlank()) return
        WorkManager.getInstance(context).cancelUniqueWork(uniqueWorkName(recordingId))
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
            return if (runAttemptCount < MAX_WORKER_RETRIES) Result.retry() else Result.failure()
        } ?: return Result.success()

        val mediaFile = File(result.localMediaPath)
        val fileExists = mediaFile.exists()
        val fileSize = if (fileExists) mediaFile.length() else 0L

        if (result.syncStatus == SyncStatus.UPLOAD_FAILED && (!fileExists || fileSize <= 0L)) {
            syncRepository.markPermanentFailure(
                recordingId = recordingId,
                errorCode = "LOCAL_FILE_MISSING",
                errorMessage = "Captured media file is missing on device."
            )
            return Result.success()
        }

        return classifyWorkerResult(
            recording = result,
            runAttemptCount = runAttemptCount,
            fileExists = fileExists,
            fileSizeBytes = fileSize
        )
    }

    companion object {
        const val KEY_RECORDING_ID = "recording_id"
        const val MAX_WORKER_RETRIES = 5
        const val MAX_POLL_WORKER_RETRIES = 24

        fun classifyWorkerResult(
            recording: Recording,
            runAttemptCount: Int,
            fileExists: Boolean,
            fileSizeBytes: Long
        ): Result {
            return when (recording.syncStatus) {
                SyncStatus.COMPLETED,
                SyncStatus.FAILED,
                SyncStatus.PERMANENT_FAILURE -> Result.success()

                SyncStatus.AUTH_REQUIRED -> Result.failure()

                SyncStatus.WAITING_FOR_NETWORK -> Result.retry()

                SyncStatus.UPLOADED,
                SyncStatus.PROCESSING -> {
                    if (runAttemptCount < MAX_POLL_WORKER_RETRIES) {
                        Result.retry()
                    } else {
                        Result.failure()
                    }
                }

                SyncStatus.UPLOAD_FAILED -> {
                    if (fileExists && fileSizeBytes > 0L && runAttemptCount < MAX_WORKER_RETRIES) {
                        Result.retry()
                    } else {
                        Result.failure()
                    }
                }

                else -> {
                    if (runAttemptCount < MAX_WORKER_RETRIES) {
                        Result.retry()
                    } else {
                        Result.failure()
                    }
                }
            }
        }
    }
}
