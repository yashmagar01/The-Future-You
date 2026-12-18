package com.yash.futureyou.data.repository

import com.yash.futureyou.data.remote.AuthExpiredException
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.remote.FutureYouApiService
import com.yash.futureyou.data.remote.RemoteRecordingStatusResponse
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.repository.RecordingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import java.io.File
import java.io.IOException
import java.util.Date
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class RecordingSyncRepository private constructor(
    private val recordingRepository: RecordingRepository,
    private val apiService: FutureYouApiService,
    private val authSessionProvider: AuthSessionProvider,
    private val syncScheduler: RecordingSyncScheduler?,
    @Suppress("UNUSED_PARAMETER") internalMarker: Boolean
) {
    @Inject
    constructor(
        recordingRepository: RecordingRepository,
        apiService: FutureYouApiService,
        authSessionProvider: AuthSessionProvider,
        syncScheduler: RecordingSyncScheduler
    ) : this(
        recordingRepository = recordingRepository,
        apiService = apiService,
        authSessionProvider = authSessionProvider,
        syncScheduler = syncScheduler,
        internalMarker = true
    )

    constructor(
        recordingRepository: RecordingRepository,
        apiService: FutureYouApiService,
        authSessionProvider: AuthSessionProvider
    ) : this(
        recordingRepository = recordingRepository,
        apiService = apiService,
        authSessionProvider = authSessionProvider,
        syncScheduler = null,
        internalMarker = true
    )

    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recordingLocks = ConcurrentHashMap<String, Mutex>()

    fun enqueueUploadAndSync(recordingId: String) {
        if (syncScheduler != null) {
            syncScheduler.scheduleUpload(recordingId)
        } else {
            syncScope.launch {
                uploadAndSync(recordingId)
            }
        }
    }
    /**
     * Uploads a locally captured recording (or resumes polling if already uploaded)
     * and synchronizes the completed AI analysis back into Room.
     */
    suspend fun uploadAndSync(
        recordingId: String,
        maxUploadRetries: Int = 3,
        maxPollAttempts: Int = 90,
        pollIntervalMs: Long = 2_000L,
        retryBaseDelayMs: Long = 1_000L
    ): Recording? {
        val mutex = recordingLocks.computeIfAbsent(recordingId) { Mutex() }
        return mutex.withLock {
            uploadAndSyncLocked(
                recordingId = recordingId,
                maxUploadRetries = maxUploadRetries,
                maxPollAttempts = maxPollAttempts,
                pollIntervalMs = pollIntervalMs,
                retryBaseDelayMs = retryBaseDelayMs
            )
        }
    }

    private suspend fun uploadAndSyncLocked(
        recordingId: String,
        maxUploadRetries: Int,
        maxPollAttempts: Int,
        pollIntervalMs: Long,
        retryBaseDelayMs: Long
    ): Recording? {
        var current = recordingRepository.getByIdOnce(recordingId) ?: return null

        // If already completed remotely, nothing to do.
        if (current.syncStatus == SyncStatus.COMPLETED) {
            return current
        }

        // If we already have a remoteId from a prior upload, jump straight to status polling.
        var remoteId = current.remoteId
        if (remoteId.isNullOrBlank()) {
            val audioFile = File(current.audioPath)
            if (!audioFile.exists() || audioFile.length() <= 0L) {
                val failed = current.copy(
                    syncStatus = SyncStatus.UPLOAD_FAILED,
                    lastError = "Captured audio file is missing on device.",
                    updatedAt = Date()
                )
                recordingRepository.save(failed)
                return failed
            }

            current = current.copy(
                syncStatus = SyncStatus.UPLOADING,
                uploadAttempts = current.uploadAttempts + 1,
                lastError = null,
                updatedAt = Date()
            )
            recordingRepository.save(current)

            var lastFailure: String? = null
            var uploadedRemoteId: String? = null

            for (attempt in 1..maxUploadRetries) {
                try {
                    val response = executeWithAuthRefresh { bearer ->
                        val mediaType = "audio/mp4".toMediaTypeOrNull()
                        val fileBody = audioFile.asRequestBody(mediaType)
                        val filePart = MultipartBody.Part.createFormData("audio", audioFile.name, fileBody)
                        val textType = "text/plain".toMediaTypeOrNull()
                        apiService.uploadRecording(
                            bearerToken = bearer,
                            audio = filePart,
                            title = current.prompt.take(80).toRequestBody(textType),
                            prompt = current.prompt.toRequestBody(textType),
                            promptCategory = current.promptCategory.toRequestBody(textType),
                            durationSeconds = current.durationSeconds.toString().toRequestBody(textType),
                            clientRecordingId = current.id.toRequestBody(textType)
                        )
                    }

                    if (response.isSuccessful) {
                        val dto = response.body()?.recording
                        if (dto != null && dto.id.isNotBlank()) {
                            uploadedRemoteId = dto.id
                            break
                        } else {
                            lastFailure = "Empty upload response from server."
                        }
                    } else if (response.code() in 400..499 && response.code() != 408 && response.code() != 429) {
                        lastFailure = "Upload rejected (${response.code()}): ${response.errorBody()?.string().orEmpty().ifBlank { response.message() }}"
                        break
                    } else {
                        lastFailure = "Server error (${response.code()}): ${response.message()}"
                    }
                } catch (authEx: AuthExpiredException) {
                    val authFailed = current.copy(
                        syncStatus = SyncStatus.AUTH_REQUIRED,
                        lastError = authEx.message ?: "Sign in from Profile to upload and analyze recordings.",
                        updatedAt = Date()
                    )
                    recordingRepository.save(authFailed)
                    return authFailed
                } catch (ioEx: IOException) {
                    lastFailure = "Network interruption during upload: ${ioEx.message ?: "connection lost"}"
                } catch (ex: Exception) {
                    lastFailure = ex.message ?: "Unexpected upload error"
                }

                if (attempt < maxUploadRetries && retryBaseDelayMs > 0L) {
                    delay(retryBaseDelayMs * attempt)
                }
            }

            if (uploadedRemoteId.isNullOrBlank()) {
                val uploadFailed = current.copy(
                    syncStatus = SyncStatus.UPLOAD_FAILED,
                    lastError = lastFailure ?: "Upload failed",
                    updatedAt = Date()
                )
                recordingRepository.save(uploadFailed)
                return uploadFailed
            }

            remoteId = uploadedRemoteId
            current = current.copy(
                remoteId = remoteId,
                syncStatus = SyncStatus.UPLOADED,
                lastError = null,
                updatedAt = Date()
            )
            recordingRepository.save(current)
        }

        return pollUntilTerminal(
            recording = current,
            remoteId = remoteId,
            maxPollAttempts = maxPollAttempts,
            pollIntervalMs = pollIntervalMs
        )
    }

    suspend fun refreshStatusOnce(recordingId: String): Recording? {
        val current = recordingRepository.getByIdOnce(recordingId) ?: return null
        val remoteId = current.remoteId ?: return current
        return try {
            val response = executeWithAuthRefresh { bearer ->
                apiService.getRecordingStatus(bearer, remoteId)
            }
            if (response.isSuccessful && response.body() != null) {
                applyRemoteStatus(current, response.body()!!)
            } else {
                current
            }
        } catch (authEx: AuthExpiredException) {
            val authState = current.copy(
                syncStatus = SyncStatus.AUTH_REQUIRED,
                lastError = authEx.message,
                updatedAt = Date()
            )
            recordingRepository.save(authState)
            authState
        } catch (_: Exception) {
            current
        }
    }

    suspend fun retryPendingRecordings() {
        val pending = recordingRepository.getBySyncStatuses(
            listOf(
                SyncStatus.LOCAL_CAPTURED,
                SyncStatus.UPLOADING,
                SyncStatus.UPLOAD_FAILED,
                SyncStatus.UPLOADED,
                SyncStatus.PROCESSING
            )
        )
        for (item in pending) {
            if (syncScheduler != null) {
                syncScheduler.scheduleUpload(item.id)
            } else {
                uploadAndSync(item.id)
            }
        }
    }

    private suspend fun pollUntilTerminal(
        recording: Recording,
        remoteId: String,
        maxPollAttempts: Int,
        pollIntervalMs: Long
    ): Recording {
        var latest = recording
        for (attempt in 1..maxPollAttempts) {
            try {
                val response = executeWithAuthRefresh { bearer ->
                    apiService.getRecordingStatus(bearer, remoteId)
                }
                if (response.isSuccessful && response.body() != null) {
                    latest = applyRemoteStatus(latest, response.body()!!)
                    if (latest.syncStatus == SyncStatus.COMPLETED || latest.syncStatus == SyncStatus.FAILED) {
                        return latest
                    }
                } else if (response.code() == 404) {
                    val missing = latest.copy(
                        syncStatus = SyncStatus.FAILED,
                        lastError = "Recording job not found on server.",
                        updatedAt = Date()
                    )
                    recordingRepository.save(missing)
                    return missing
                }
            } catch (authEx: AuthExpiredException) {
                val authRequired = latest.copy(
                    syncStatus = SyncStatus.AUTH_REQUIRED,
                    lastError = authEx.message ?: "Authentication required to sync results.",
                    updatedAt = Date()
                )
                recordingRepository.save(authRequired)
                return authRequired
            } catch (ioEx: IOException) {
                latest = latest.copy(
                    lastError = "Waiting for network (${ioEx.message ?: "offline"})",
                    updatedAt = Date()
                )
                recordingRepository.save(latest)
            }

            if (attempt < maxPollAttempts && pollIntervalMs > 0L) {
                delay(pollIntervalMs)
            }
        }
        return latest
    }

    private suspend fun applyRemoteStatus(
        local: Recording,
        remote: RemoteRecordingStatusResponse
    ): Recording {
        val mappedStatus = when (remote.status.lowercase()) {
            "uploaded" -> SyncStatus.UPLOADED
            "processing" -> SyncStatus.PROCESSING
            "completed" -> SyncStatus.COMPLETED
            "failed" -> SyncStatus.FAILED
            else -> local.syncStatus
        }

        val analysis = remote.analysis
        val updated = if (mappedStatus == SyncStatus.COMPLETED && analysis != null) {
            val derivedUnavailable = analysis.unavailableMetrics.ifEmpty {
                buildList {
                    if (analysis.confidenceScore == null) add("confidence")
                    if (analysis.clarityScore == null) add("clarity")
                    if (analysis.paceScore == null) add("pace")
                    if (analysis.toneScore == null) add("tone")
                    if (analysis.energyScore == null) add("energy")
                    if (analysis.structureScore == null) add("structure")
                }
            }
            val summaryText = buildString {
                if (analysis.strengths.isNotEmpty()) {
                    append(analysis.strengths.joinToString(" • "))
                }
                if (analysis.improvements.isNotEmpty()) {
                    if (isNotEmpty()) append("\n")
                    append("Next focus: ").append(analysis.improvements.first())
                }
                if (isEmpty()) {
                    append("Analysis completed.")
                }
            }

            local.copy(
                syncStatus = SyncStatus.COMPLETED,
                lastError = null,
                transcript = analysis.transcript,
                overallScore = analysis.overallScore,
                clarityScore = analysis.clarityScore,
                pacingScore = analysis.paceScore,
                confidenceScore = analysis.confidenceScore,
                fillerWordsScore = null,
                energyScore = analysis.energyScore,
                toneScore = analysis.toneScore,
                structureScore = analysis.structureScore,
                fillerWordsCount = analysis.fillerWordsCount,
                wordsPerMinute = analysis.wordsPerMinute,
                feedback = summaryText,
                strengths = analysis.strengths,
                improvements = analysis.improvements,
                unavailableMetrics = derivedUnavailable,
                updatedAt = Date()
            )
        } else if (mappedStatus == SyncStatus.FAILED) {
            local.copy(
                syncStatus = SyncStatus.FAILED,
                lastError = remote.error ?: "AI processing failed on server.",
                feedback = remote.error ?: "AI processing failed on server.",
                updatedAt = Date()
            )
        } else {
            local.copy(
                syncStatus = mappedStatus,
                lastError = null,
                updatedAt = Date()
            )
        }

        recordingRepository.save(updated)
        return updated
    }

    private suspend fun <T> executeWithAuthRefresh(
        call: suspend (bearerToken: String) -> Response<T>
    ): Response<T> {
        val token = authSessionProvider.getValidAccessToken(forceRefresh = false)
        val firstResponse = call("Bearer $token")
        if (firstResponse.code() == 401) {
            val refreshedToken = authSessionProvider.getValidAccessToken(forceRefresh = true)
            return call("Bearer $refreshedToken")
        }
        return firstResponse
    }
}
