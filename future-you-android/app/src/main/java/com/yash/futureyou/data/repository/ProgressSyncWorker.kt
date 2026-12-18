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
import com.yash.futureyou.FutureYouApplication
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

interface ProgressSyncScheduler {
    fun scheduleSync()
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ProgressSyncWorkerEntryPoint {
    fun progressSyncRepository(): ProgressSyncRepository
}

@Singleton
class WorkManagerProgressSyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) : ProgressSyncScheduler {

    override fun scheduleSync() {
        val request = buildSyncRequest()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    companion object {
        const val UNIQUE_WORK_NAME = "progress_cloud_sync"

        fun buildSyncRequest(): OneTimeWorkRequest {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            return OneTimeWorkRequestBuilder<ProgressSyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.SECONDS)
                .build()
        }
    }
}

class ProgressSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (runAttemptCount >= MAX_AUTO_RETRY_ATTEMPTS) {
            return Result.failure()
        }
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext as FutureYouApplication,
            ProgressSyncWorkerEntryPoint::class.java
        )
        val repo = entryPoint.progressSyncRepository()
        val ok = repo.syncAllPending()
        return classifyWorkerResult(ok, repo.syncStatus.value, runAttemptCount)
    }

    companion object {
        const val MAX_AUTO_RETRY_ATTEMPTS = 5

        internal fun classifyWorkerResult(
            syncSucceeded: Boolean,
            status: ProgressSyncStatus,
            attemptCount: Int
        ): Result = when {
            syncSucceeded -> Result.success()
            status == ProgressSyncStatus.AUTH_REQUIRED -> Result.failure()
            status == ProgressSyncStatus.CONFLICT_FAILED -> Result.success()
            attemptCount >= MAX_AUTO_RETRY_ATTEMPTS -> Result.failure()
            else -> Result.retry()
        }
    }
}
