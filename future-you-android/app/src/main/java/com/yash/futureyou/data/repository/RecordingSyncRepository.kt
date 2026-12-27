package com.yash.futureyou.data.repository

import com.google.gson.Gson
import com.yash.futureyou.data.notifications.ReflectionNotificationManager
import com.yash.futureyou.data.notifications.ReflectionNotifier
import com.yash.futureyou.data.remote.AuthExpiredException
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.remote.FutureYouApiService
import com.yash.futureyou.data.remote.ProgressRequestBody
import com.yash.futureyou.data.remote.RemoteRecordingStatusResponse
import com.yash.futureyou.data.remote.UploadRecordingResponse
import com.yash.futureyou.domain.model.AudioSignalStatus
import com.yash.futureyou.domain.model.ProcessingState
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.repository.RecordingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import java.io.File
import java.io.IOException
import java.util.Date
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecordingSyncRepository private constructor(
    private val recordingRepository: RecordingRepository,
    private val apiService: FutureYouApiService,
    private val authSessionProvider: AuthSessionProvider,
    private val syncScheduler: RecordingSyncScheduler?,
    private val reflectionNotifier: ReflectionNotifier?,
    @Suppress("UNUSED_PARAMETER") internalMarker: Boolean
) {
    @Inject
    constructor(
        recordingRepository: RecordingRepository,
        apiService: FutureYouApiService,
        authSessionProvider: AuthSessionProvider,
        syncScheduler: RecordingSyncScheduler,
        reflectionNotifier: ReflectionNotificationManager
    ) : this(
        recordingRepository = recordingRepository,
        apiService = apiService,
        authSessionProvider = authSessionProvider,
        syncScheduler = syncScheduler,
        reflectionNotifier = reflectionNotifier,
        internalMarker = true
    )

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
        reflectionNotifier = null,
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
        reflectionNotifier = null,
        internalMarker = true
    )

    constructor(
        recordingRepository: RecordingRepository,
        apiService: FutureYouApiService,
        authSessionProvider: AuthSessionProvider,
        syncScheduler: RecordingSyncScheduler?,
        reflectionNotifier: ReflectionNotifier?
    ) : this(
        recordingRepository = recordingRepository,
        apiService = apiService,
        authSessionProvider = authSessionProvider,
        syncScheduler = syncScheduler,
        reflectionNotifier = reflectionNotifier,
        internalMarker = true
    )

    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gson = Gson()
    private val lockMapGuard = Any()
    private val recordingLocks = mutableMapOf<String, RefCountedMutex>()

    private class RefCountedMutex(val mutex: Mutex = Mutex(), var refs: Int = 0)

    private suspend fun <T> withRecordingLock(recordingId: String, block: suspend () -> T): T {
        val entry = synchronized(lockMapGuard) {
            recordingLocks.getOrPut(recordingId) { RefCountedMutex() }.also { it.refs += 1 }
        }
        return try {
            entry.mutex.withLock { block() }
        } finally {
            synchronized(lockMapGuard) {
                entry.refs -= 1
                if (entry.refs <= 0) {
                    recordingLocks.remove(recordingId)
                }
            }
        }
    }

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
     * Explicit user-initiated retry: replaces any pending backoff job so the upload/sync
     * starts immediately instead of waiting out WorkManager exponential backoff.
     */
    fun enqueueUploadNow(recordingId: String) {
        if (syncScheduler != null) {
            syncScheduler.scheduleUploadNow(recordingId)
        } else {
            syncScope.launch {
                uploadAndSync(recordingId)
            }
        }
    }

    fun cancelSync(recordingId: String) {
        syncScheduler?.cancelSync(recordingId)
    }

    /**
     * Uploads a locally captured recording (or resumes polling if already uploaded)
     * and synchronizes the completed AI analysis back into Room without resurrecting
     * deleted rows.
     */
    suspend fun uploadAndSync(
        recordingId: String,
        maxUploadRetries: Int = 3,
        maxPollAttempts: Int = DEFAULT_MAX_POLL_ATTEMPTS,
        pollIntervalMs: Long = DEFAULT_POLL_INTERVAL_MS,
        retryBaseDelayMs: Long = 1_000L
    ): Recording? {
        return withRecordingLock(recordingId) {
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

        if (current.syncStatus == SyncStatus.COMPLETED || current.syncStatus == SyncStatus.PERMANENT_FAILURE) {
            return current
        }

        var remoteId = current.remoteId
        if (remoteId.isNullOrBlank()) {
            val mediaFile = File(current.localMediaPath)
            if (!mediaFile.exists() || !mediaFile.canRead() || mediaFile.length() <= 0L) {
                val failed = current.copy(
                    syncStatus = SyncStatus.PERMANENT_FAILURE,
                    processingState = ProcessingState.PERMANENT_FAILURE.name,
                    uploadProgressPercent = null,
                    lastError = "Captured media file is missing on device.",
                    serverErrorCode = "LOCAL_FILE_MISSING",
                    updatedAt = Date()
                )
                if (!recordingRepository.updateIfExists(failed)) return null
                emitNotification(
                    recording = failed,
                    eventType = ReflectionNotificationManager.EVENT_PERMANENT_FAILURE,
                    title = "Upload could not continue",
                    body = "The local media file for your reflection could not be found."
                )
                return failed
            }

            val resolvedMime = current.mimeType.ifBlank {
                if (current.isVideo) Recording.DEFAULT_VIDEO_MIME_TYPE else Recording.DEFAULT_AUDIO_MIME_TYPE
            }
            val fileSize = mediaFile.length()
            current = current.copy(
                syncStatus = SyncStatus.UPLOADING,
                processingState = ProcessingState.AWAITING_UPLOAD.name,
                uploadAttempts = current.uploadAttempts + 1,
                uploadProgressPercent = 0,
                mimeType = resolvedMime,
                fileSizeBytes = fileSize,
                lastError = null,
                serverErrorCode = null,
                updatedAt = Date()
            )
            if (!recordingRepository.updateIfExists(current)) return null

            var lastFailure: String? = null
            var lastErrorCode: String? = null
            var isPermanentHttpFailure = false
            var sawNetworkError = false
            var sawNonNetworkError = false
            var uploadedRemoteId: String? = null

            for (attempt in 1..maxUploadRetries) {
                val uploadActive = AtomicBoolean(true)
                val lastProgressJob = AtomicReference<Job?>(null)

                try {
                    val response = executeWithAuthRefresh { bearer ->
                        val mediaType = resolvedMime.toMediaTypeOrNull()
                        val fileBody = ProgressRequestBody(
                            file = mediaFile,
                            contentType = mediaType
                        ) { _, _, percent ->
                            if (uploadActive.get()) {
                                val prevJob = lastProgressJob.get()
                                val job = syncScope.launch {
                                    prevJob?.join()
                                    if (uploadActive.get()) {
                                        recordingRepository.updateUploadProgress(
                                            id = current.id,
                                            progressPercent = percent
                                        )
                                    }
                                }
                                lastProgressJob.set(job)
                            }
                        }
                        val textType = "text/plain".toMediaTypeOrNull()
                        val titlePart = current.prompt.take(80).toRequestBody(textType)
                        val promptPart = current.prompt.toRequestBody(textType)
                        val categoryPart = current.promptCategory.toRequestBody(textType)
                        val durationPart = current.durationSeconds.toString().toRequestBody(textType)
                        val clientIdPart = current.id.toRequestBody(textType)

                        if (current.isVideo) {
                            val filePart = MultipartBody.Part.createFormData("media", mediaFile.name, fileBody)
                            apiService.uploadMediaRecording(
                                bearerToken = bearer,
                                media = filePart,
                                title = titlePart,
                                prompt = promptPart,
                                promptCategory = categoryPart,
                                durationSeconds = durationPart,
                                clientRecordingId = clientIdPart,
                                mimeType = resolvedMime.toRequestBody(textType),
                                fileSizeBytes = fileSize.toString().toRequestBody(textType),
                                isVideo = "true".toRequestBody(textType),
                                videoWidth = current.videoWidth?.toString()?.toRequestBody(textType),
                                videoHeight = current.videoHeight?.toString()?.toRequestBody(textType),
                                hasAudioTrack = current.hasAudioTrack.toString().toRequestBody(textType),
                                hasVideoTrack = current.hasVideoTrack.toString().toRequestBody(textType)
                            )
                        } else {
                            val filePart = MultipartBody.Part.createFormData("audio", mediaFile.name, fileBody)
                            apiService.uploadRecording(
                                bearerToken = bearer,
                                audio = filePart,
                                title = titlePart,
                                prompt = promptPart,
                                promptCategory = categoryPart,
                                durationSeconds = durationPart,
                                clientRecordingId = clientIdPart
                            )
                        }
                    }

                    uploadActive.set(false)
                    lastProgressJob.get()?.join()

                    if (response.isSuccessful) {
                        val dto = response.body()?.recording
                        if (dto != null && dto.id.isNotBlank()) {
                            uploadedRemoteId = dto.id
                            break
                        } else {
                            sawNonNetworkError = true
                            lastFailure = "Empty upload response from server."
                        }
                    } else {
                        sawNonNetworkError = true
                        val parsedErr = parseUploadErrorBody(response.errorBody()?.string())
                        val code = response.code()
                        if (code == 401) {
                            throw AuthExpiredException(
                                parsedErr?.error?.takeIf { it.isNotBlank() }
                                    ?: "Authentication expired. Sign in from Profile to upload and analyze recordings."
                            )
                        } else if (code in 400..499 && code != 408 && code != 429) {
                            lastErrorCode = parsedErr?.errorCode ?: "HTTP_$code"
                            lastFailure = parsedErr?.error?.takeIf { it.isNotBlank() }
                                ?: "Upload rejected ($code): ${response.message().ifBlank { "Bad request" }}"
                            isPermanentHttpFailure = parsedErr?.retryable != true
                            break
                        } else {
                            lastErrorCode = parsedErr?.errorCode ?: "HTTP_$code"
                            lastFailure = parsedErr?.error?.takeIf { it.isNotBlank() }
                                ?: "Server error ($code): ${response.message()}"
                        }
                    }
                } catch (authEx: AuthExpiredException) {
                    uploadActive.set(false)
                    lastProgressJob.get()?.join()
                    val latest = recordingRepository.getByIdOnce(recordingId) ?: return null
                    val authFailed = latest.copy(
                        syncStatus = SyncStatus.AUTH_REQUIRED,
                        processingState = ProcessingState.AWAITING_UPLOAD.name,
                        uploadProgressPercent = null,
                        lastError = authEx.message ?: "Sign in from Profile to upload and analyze recordings.",
                        serverErrorCode = "AUTH_REQUIRED",
                        updatedAt = Date()
                    )
                    if (!recordingRepository.updateIfExists(authFailed)) return null
                    emitNotification(
                        recording = authFailed,
                        eventType = ReflectionNotificationManager.EVENT_AUTH_REQUIRED,
                        title = "Sign in to finish upload",
                        body = "Your reflection is saved safely on this device. Sign in to upload and analyze it."
                    )
                    return authFailed
                } catch (ioEx: IOException) {
                    uploadActive.set(false)
                    lastProgressJob.get()?.join()
                    sawNetworkError = true
                    lastFailure = "Waiting for internet connection (${ioEx.message ?: "offline"})"
                    lastErrorCode = "NETWORK_OFFLINE"
                } catch (ex: Exception) {
                    uploadActive.set(false)
                    lastProgressJob.get()?.join()
                    sawNonNetworkError = true
                    lastFailure = ex.message ?: "Unexpected upload error"
                } finally {
                    uploadActive.set(false)
                }

                if (attempt < maxUploadRetries && retryBaseDelayMs > 0L) {
                    delay(retryBaseDelayMs * attempt)
                }
            }

            if (uploadedRemoteId.isNullOrBlank()) {
                val latest = recordingRepository.getByIdOnce(recordingId) ?: return null
                val nextStatus: String
                val nextProcessing: String
                if (isPermanentHttpFailure) {
                    nextStatus = SyncStatus.PERMANENT_FAILURE
                    nextProcessing = ProcessingState.PERMANENT_FAILURE.name
                } else if (sawNetworkError && !sawNonNetworkError) {
                    nextStatus = SyncStatus.WAITING_FOR_NETWORK
                    nextProcessing = ProcessingState.AWAITING_UPLOAD.name
                } else {
                    nextStatus = SyncStatus.UPLOAD_FAILED
                    nextProcessing = ProcessingState.RETRYABLE_FAILURE.name
                }
                val failedState = latest.copy(
                    syncStatus = nextStatus,
                    processingState = nextProcessing,
                    uploadProgressPercent = null,
                    lastError = lastFailure ?: "Upload failed",
                    serverErrorCode = lastErrorCode,
                    updatedAt = Date()
                )
                if (!recordingRepository.updateIfExists(failedState)) return null
                if (isPermanentHttpFailure) {
                    emitNotification(
                        recording = failedState,
                        eventType = ReflectionNotificationManager.EVENT_PERMANENT_FAILURE,
                        title = "Upload rejected",
                        body = failedState.lastError ?: "This reflection could not be uploaded."
                    )
                }
                return failedState
            }

            val latestBeforeSave = recordingRepository.getByIdOnce(recordingId) ?: return null
            val nowMs = System.currentTimeMillis()
            remoteId = uploadedRemoteId
            current = latestBeforeSave.copy(
                remoteId = remoteId,
                syncStatus = SyncStatus.UPLOADED,
                processingState = ProcessingState.QUEUED.name,
                uploadProgressPercent = 100,
                lastError = null,
                serverErrorCode = null,
                lastSyncAt = nowMs,
                updatedAt = Date(nowMs)
            )
            if (!recordingRepository.updateIfExists(current)) return null

            emitNotification(
                recording = current,
                eventType = ReflectionNotificationManager.EVENT_UPLOAD_COMPLETED,
                title = "Upload complete",
                body = "Your reflection is queued for AI coaching analysis."
            )
        }

        return pollUntilTerminal(
            recording = current,
            remoteId = remoteId,
            maxPollAttempts = maxPollAttempts,
            pollIntervalMs = pollIntervalMs
        )
    }

    suspend fun refreshStatusOnce(recordingId: String): Recording? {
        return withRecordingLock(recordingId) {
            val current = recordingRepository.getByIdOnce(recordingId) ?: return@withRecordingLock null
            val remoteId = current.remoteId ?: return@withRecordingLock current
            try {
                val response = executeWithAuthRefresh { bearer ->
                    apiService.getRecordingStatus(bearer, remoteId)
                }
                if (response.isSuccessful && response.body() != null) {
                    applyRemoteStatus(current, response.body()!!)
                } else {
                    current
                }
            } catch (authEx: AuthExpiredException) {
                val latest = recordingRepository.getByIdOnce(recordingId) ?: return@withRecordingLock null
                val authState = latest.copy(
                    syncStatus = SyncStatus.AUTH_REQUIRED,
                    lastError = authEx.message,
                    serverErrorCode = "AUTH_REQUIRED",
                    updatedAt = Date()
                )
                if (!recordingRepository.updateIfExists(authState)) return@withRecordingLock null
                authState
            } catch (_: Exception) {
                current
            }
        }
    }

    suspend fun markPermanentFailure(
        recordingId: String,
        errorCode: String,
        errorMessage: String
    ): Recording? = withRecordingLock(recordingId) {
        val current = recordingRepository.getByIdOnce(recordingId) ?: return@withRecordingLock null
        val updated = current.copy(
            syncStatus = SyncStatus.PERMANENT_FAILURE,
            processingState = ProcessingState.PERMANENT_FAILURE.name,
            uploadProgressPercent = null,
            lastError = errorMessage,
            serverErrorCode = errorCode,
            updatedAt = Date()
        )
        if (!recordingRepository.updateIfExists(updated)) return@withRecordingLock null
        emitNotification(
            recording = updated,
            eventType = ReflectionNotificationManager.EVENT_PERMANENT_FAILURE,
            title = "Reflection needs attention",
            body = errorMessage
        )
        updated
    }

    suspend fun retryPendingRecordings(userScope: String? = null) {
        val statuses = listOf(
            SyncStatus.LOCAL_CAPTURED,
            SyncStatus.WAITING_FOR_NETWORK,
            SyncStatus.UPLOADING,
            SyncStatus.UPLOAD_FAILED,
            SyncStatus.UPLOADED,
            SyncStatus.PROCESSING
        )
        val pending = if (userScope.isNullOrBlank()) {
            recordingRepository.getBySyncStatuses(statuses)
        } else {
            recordingRepository.getBySyncStatusesForScope(userScope, statuses)
        }
        for (item in pending) {
            if (syncScheduler != null) {
                syncScheduler.scheduleUpload(item.id)
            } else {
                uploadAndSync(item.id)
            }
        }
    }

    suspend fun retryAfterSignIn(userId: String) {
        if (userId.isBlank() || userId == Recording.LOCAL_SCOPE) return
        recordingRepository.reassignLocalScopeToUser(userId)
        recordingRepository.resetAuthRequiredForUser(userId)
        retryPendingRecordings(userScope = userId)
    }

    suspend fun recoverStaleStates(staleThresholdMs: Long = DEFAULT_STALE_STATE_THRESHOLD_MS): Int {
        val nowMs = System.currentTimeMillis()
        return recordingRepository.resetStaleInProgressStates(
            staleBeforeMs = nowMs - staleThresholdMs,
            nowMs = nowMs
        )
    }

    private suspend fun pollUntilTerminal(
        recording: Recording,
        remoteId: String,
        maxPollAttempts: Int,
        pollIntervalMs: Long
    ): Recording? {
        var latest = recording
        for (attempt in 1..maxPollAttempts) {
            try {
                val response = executeWithAuthRefresh { bearer ->
                    apiService.getRecordingStatus(bearer, remoteId)
                }
                if (response.isSuccessful && response.body() != null) {
                    val applied = applyRemoteStatus(latest, response.body()!!) ?: return null
                    latest = applied
                    if (
                        latest.syncStatus == SyncStatus.COMPLETED ||
                        latest.syncStatus == SyncStatus.FAILED ||
                        latest.syncStatus == SyncStatus.PERMANENT_FAILURE
                    ) {
                        return latest
                    }
                } else if (response.code() == 401) {
                    throw AuthExpiredException("Authentication required to sync results.")
                } else if (response.code() == 404) {
                    val fresh = recordingRepository.getByIdOnce(latest.id) ?: return null
                    val missing = fresh.copy(
                        syncStatus = SyncStatus.PERMANENT_FAILURE,
                        processingState = ProcessingState.PERMANENT_FAILURE.name,
                        lastError = "Recording job not found on server.",
                        serverErrorCode = "NOT_FOUND",
                        lastSyncAt = System.currentTimeMillis(),
                        updatedAt = Date()
                    )
                    if (!recordingRepository.updateIfExists(missing)) return null
                    emitNotification(
                        recording = missing,
                        eventType = ReflectionNotificationManager.EVENT_PERMANENT_FAILURE,
                        title = "Analysis job unavailable",
                        body = "This reflection could not be found on the server."
                    )
                    return missing
                }
            } catch (authEx: AuthExpiredException) {
                val fresh = recordingRepository.getByIdOnce(latest.id) ?: return null
                val authRequired = fresh.copy(
                    syncStatus = SyncStatus.AUTH_REQUIRED,
                    lastError = authEx.message ?: "Authentication required to sync results.",
                    serverErrorCode = "AUTH_REQUIRED",
                    updatedAt = Date()
                )
                if (!recordingRepository.updateIfExists(authRequired)) return null
                emitNotification(
                    recording = authRequired,
                    eventType = ReflectionNotificationManager.EVENT_AUTH_REQUIRED,
                    title = "Sign in to sync results",
                    body = "Your session expired while waiting for analysis results."
                )
                return authRequired
            } catch (ioEx: IOException) {
                val fresh = recordingRepository.getByIdOnce(latest.id) ?: return null
                val waiting = fresh.copy(
                    lastError = "Waiting for network (${ioEx.message ?: "offline"})",
                    updatedAt = Date()
                )
                if (!recordingRepository.updateIfExists(waiting)) return null
                latest = waiting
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
    ): Recording? {
        val freshLocal = recordingRepository.getByIdOnce(local.id) ?: return null
        val nowMs = System.currentTimeMillis()
        val remoteStatusLower = remote.status.lowercase()
        val remoteProcLower = remote.processingState?.lowercase()

        val mappedStatus = when {
            remoteStatusLower == "completed" -> SyncStatus.COMPLETED
            remoteStatusLower == "processing" -> SyncStatus.PROCESSING
            remoteStatusLower == "queued" || remoteStatusLower == "uploaded" -> SyncStatus.UPLOADED
            remoteStatusLower == "failed" && remote.retryable == false -> SyncStatus.PERMANENT_FAILURE
            remoteStatusLower == "failed" -> SyncStatus.FAILED
            else -> freshLocal.syncStatus
        }

        val mappedProcessing = when {
            remoteStatusLower == "completed" -> ProcessingState.COMPLETED.name
            remoteStatusLower == "processing" || remoteProcLower == "processing" -> ProcessingState.PROCESSING.name
            remoteStatusLower == "queued" || remoteStatusLower == "uploaded" || remoteProcLower == "queued" ->
                ProcessingState.QUEUED.name
            remoteStatusLower == "failed" && remote.retryable == false -> ProcessingState.PERMANENT_FAILURE.name
            remoteStatusLower == "failed" -> ProcessingState.RETRYABLE_FAILURE.name
            else -> freshLocal.processingState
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
            val summaryText = analysis.feedback?.trim()?.takeIf { it.isNotEmpty() } ?: buildString {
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

            val serializedAnalysis = runCatching { gson.toJson(analysis) }.getOrNull()
            val mappedAudioSignalStatus = when (analysis.audioSignalQuality?.lowercase()) {
                "no_stream" -> AudioSignalStatus.NO_AUDIO_TRACK.name
                "silent", "noise_floor" -> AudioSignalStatus.SILENT_OR_NOISE_FLOOR.name
                "low_level" -> AudioSignalStatus.LOW_LEVEL.name
                "usable_speech", "clipping" -> AudioSignalStatus.USABLE_AUDIO.name
                else -> freshLocal.audioSignalStatus
            }
            val serverRmsDbfs = (analysis.audioSignalDiagnostics?.get("rms_dbfs") as? Number)?.toFloat()
            val serverPeakDbfs = (analysis.audioSignalDiagnostics?.get("peak_dbfs") as? Number)?.toFloat()

            freshLocal.copy(
                syncStatus = SyncStatus.COMPLETED,
                processingState = ProcessingState.COMPLETED.name,
                uploadProgressPercent = 100,
                lastError = null,
                serverErrorCode = null,
                transcript = analysis.transcript,
                overallScore = analysis.overallScore,
                clarityScore = analysis.clarityScore,
                pacingScore = analysis.paceScore,
                confidenceScore = analysis.confidenceScore,
                fillerWordsScore = null,
                energyScore = analysis.energyScore,
                toneScore = analysis.toneScore,
                structureScore = analysis.structureScore,
                fillerWordsCount = analysis.fillerWordsCount ?: 0,
                stutterCount = analysis.stutterCount ?: 0,
                wordsPerMinute = analysis.wordsPerMinute ?: 0f,
                analysisVersion = analysis.analysisVersion,
                analysisJson = serializedAnalysis,
                audioSignalStatus = mappedAudioSignalStatus,
                audioRmsDbfs = serverRmsDbfs ?: freshLocal.audioRmsDbfs,
                audioPeakDbfs = serverPeakDbfs ?: freshLocal.audioPeakDbfs,
                feedback = summaryText,
                strengths = analysis.strengths,
                improvements = analysis.improvements,
                unavailableMetrics = derivedUnavailable,
                mimeType = remote.mimeType ?: freshLocal.mimeType,
                fileSizeBytes = remote.fileSizeBytes ?: freshLocal.fileSizeBytes,
                lastSyncAt = nowMs,
                updatedAt = Date(nowMs)
            )
        } else if (mappedStatus == SyncStatus.COMPLETED) {
            val cleanedFeedback = if (freshLocal.feedback.startsWith("Captured audio locally", ignoreCase = true)) {
                "Analysis completed."
            } else {
                freshLocal.feedback.ifBlank { "Analysis completed." }
            }
            freshLocal.copy(
                syncStatus = SyncStatus.COMPLETED,
                processingState = ProcessingState.COMPLETED.name,
                uploadProgressPercent = 100,
                lastError = null,
                serverErrorCode = null,
                feedback = cleanedFeedback,
                lastSyncAt = nowMs,
                updatedAt = Date(nowMs)
            )
        } else if (mappedStatus == SyncStatus.FAILED || mappedStatus == SyncStatus.PERMANENT_FAILURE) {
            val errMsg = remote.error ?: "AI processing failed on server."
            freshLocal.copy(
                syncStatus = mappedStatus,
                processingState = mappedProcessing,
                lastError = errMsg,
                serverErrorCode = remote.errorCode,
                feedback = errMsg,
                lastSyncAt = nowMs,
                updatedAt = Date(nowMs)
            )
        } else {
            freshLocal.copy(
                syncStatus = mappedStatus,
                processingState = mappedProcessing,
                lastError = null,
                serverErrorCode = null,
                lastSyncAt = nowMs,
                updatedAt = Date(nowMs)
            )
        }

        if (!recordingRepository.updateIfExists(updated)) return null

        when (updated.syncStatus) {
            SyncStatus.COMPLETED -> emitNotification(
                recording = updated,
                eventType = ReflectionNotificationManager.EVENT_RESULTS_READY,
                title = "Your coaching results are ready",
                body = updated.overallScore?.let { "Overall score: $it/100. Tap to view feedback." }
                    ?: "Tap to review your transcript and coaching feedback."
            )
            SyncStatus.PERMANENT_FAILURE -> emitNotification(
                recording = updated,
                eventType = ReflectionNotificationManager.EVENT_PERMANENT_FAILURE,
                title = "Analysis could not finish",
                body = updated.lastError ?: "Please try recording again."
            )
            SyncStatus.FAILED -> emitNotification(
                recording = updated,
                eventType = ReflectionNotificationManager.EVENT_ANALYSIS_FAILED,
                title = "Analysis interrupted",
                body = updated.lastError ?: "Tap to retry analyzing your reflection."
            )
        }

        return updated
    }

    private suspend fun emitNotification(
        recording: Recording,
        eventType: String,
        title: String,
        body: String
    ) {
        val notifier = reflectionNotifier ?: return
        runCatching {
            notifier.notifyEvent(
                recording = recording,
                eventType = eventType,
                title = title,
                body = body,
                markNotified = { id, event, notifiedAtMs ->
                    recordingRepository.markNotifiedIfChanged(id, event, notifiedAtMs)
                }
            )
        }
    }

    private fun parseUploadErrorBody(rawBody: String?): UploadRecordingResponse? {
        if (rawBody.isNullOrBlank()) return null
        return runCatching { gson.fromJson(rawBody, UploadRecordingResponse::class.java) }.getOrNull()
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

    companion object {
        const val DEFAULT_MAX_POLL_ATTEMPTS = 60
        const val DEFAULT_POLL_INTERVAL_MS = 3_000L
        const val DEFAULT_STALE_STATE_THRESHOLD_MS = 15L * 60L * 1000L
    }
}
