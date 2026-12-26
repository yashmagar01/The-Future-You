package com.yash.futureyou.domain.model

import java.util.Date
import java.util.UUID

object SyncStatus {
    const val LOCAL_CAPTURED = "LOCAL_CAPTURED"
    const val WAITING_FOR_NETWORK = "WAITING_FOR_NETWORK"
    const val UPLOADING = "UPLOADING"
    const val UPLOADED = "UPLOADED"
    const val PROCESSING = "PROCESSING"
    const val COMPLETED = "COMPLETED"
    const val FAILED = "FAILED"
    const val UPLOAD_FAILED = "UPLOAD_FAILED"
    const val PERMANENT_FAILURE = "PERMANENT_FAILURE"
    const val AUTH_REQUIRED = "AUTH_REQUIRED"
}

enum class MediaValidationState {
    CAPTURED,
    VALIDATED,
    SAVED_PRIVATE,
    INVALID
}

enum class PublicExportState {
    NOT_STARTED,
    EXPORTING,
    EXPORTED,
    FAILED,
    NOT_APPLICABLE
}

enum class ProcessingState {
    NOT_SUBMITTED,
    AWAITING_UPLOAD,
    QUEUED,
    PROCESSING,
    COMPLETED,
    RETRYABLE_FAILURE,
    PERMANENT_FAILURE
}

enum class ImportSource {
    CAPTURED,
    IMPORTED_PICKER
}

enum class AudioSignalStatus {
    UNKNOWN,
    USABLE_AUDIO,
    LOW_LEVEL,
    SILENT_OR_NOISE_FLOOR,
    NO_AUDIO_TRACK,
    CAPTURE_ERROR
}

enum class ReflectionDisplayState {
    SAVED_LOCAL,
    WAITING_FOR_INTERNET,
    UPLOADING,
    UPLOAD_COMPLETED,
    QUEUED,
    ANALYZING,
    RESULTS_READY,
    TEMPORARY_FAILURE,
    PERMANENT_FAILURE,
    AUTH_REQUIRED
}

data class Recording(
    val id: String = UUID.randomUUID().toString(),
    val remoteId: String? = null,
    val syncStatus: String = SyncStatus.LOCAL_CAPTURED,
    val uploadAttempts: Int = 0,
    val lastError: String? = null,
    val prompt: String,
    val promptCategory: String = "general",
    val audioPath: String,
    val durationSeconds: Int,
    val transcript: String = "",
    val confidenceScore: Int? = null,
    val clarityScore: Int? = null,
    val pacingScore: Int? = null,
    val fillerWordsScore: Int? = null,
    val overallScore: Int? = null,
    val energyScore: Int? = null,
    val toneScore: Int? = null,
    val structureScore: Int? = null,
    val fillerWordsCount: Int = 0,
    val wordsPerMinute: Float = 0f,
    val feedback: String = "",
    val strengths: List<String> = emptyList(),
    val improvements: List<String> = emptyList(),
    val unavailableMetrics: List<String> = emptyList(),
    val createdAt: Date = Date(),
    val updatedAt: Date = Date(),
    val userScope: String = LOCAL_SCOPE,
    val publicMediaUri: String? = null,
    val publicExportFileName: String? = null,
    val mimeType: String = DEFAULT_AUDIO_MIME_TYPE,
    val fileSizeBytes: Long = 0L,
    val mediaValidationState: String = MediaValidationState.SAVED_PRIVATE.name,
    val publicExportState: String = PublicExportState.NOT_APPLICABLE.name,
    val processingState: String = ProcessingState.NOT_SUBMITTED.name,
    val uploadProgressPercent: Int? = null,
    val stutterCount: Int = 0,
    val analysisVersion: String? = null,
    val analysisJson: String? = null,
    val serverErrorCode: String? = null,
    val notifiedAt: Long? = null,
    val lastNotifiedEvent: String? = null,
    val isVideo: Boolean = false,
    val videoWidth: Int? = null,
    val videoHeight: Int? = null,
    val hasAudioTrack: Boolean = true,
    val hasVideoTrack: Boolean = false,
    val lastSyncAt: Long? = null,
    val importSource: String = ImportSource.CAPTURED.name,
    val sourceUri: String? = null,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val frameRate: Float? = null,
    val audioSampleRateHz: Int? = null,
    val audioChannelCount: Int? = null,
    val audioPeakDbfs: Float? = null,
    val audioRmsDbfs: Float? = null,
    val audioSignalStatus: String = AudioSignalStatus.UNKNOWN.name,
    val mediaVerifiedAt: Long? = null
) {
    /** Alias for the private app-storage local media file path (audio or video). */
    val localMediaPath: String get() = audioPath

    fun toEntity() = com.yash.futureyou.data.local.entity.Recording(
        id = id,
        remoteId = remoteId,
        syncStatus = syncStatus,
        uploadAttempts = uploadAttempts,
        lastError = lastError,
        prompt = prompt,
        promptCategory = promptCategory,
        audioPath = audioPath,
        durationSeconds = durationSeconds,
        transcript = transcript,
        confidenceScore = confidenceScore,
        clarityScore = clarityScore,
        pacingScore = pacingScore,
        fillerWordsScore = fillerWordsScore,
        overallScore = overallScore,
        energyScore = energyScore,
        toneScore = toneScore,
        structureScore = structureScore,
        fillerWordsCount = fillerWordsCount,
        wordsPerMinute = wordsPerMinute,
        feedback = feedback,
        strengths = strengths,
        improvements = improvements,
        unavailableMetrics = unavailableMetrics,
        createdAt = createdAt,
        updatedAt = updatedAt,
        userScope = userScope,
        publicMediaUri = publicMediaUri,
        publicExportFileName = publicExportFileName,
        mimeType = mimeType,
        fileSizeBytes = fileSizeBytes,
        mediaValidationState = mediaValidationState,
        publicExportState = publicExportState,
        processingState = processingState,
        uploadProgressPercent = uploadProgressPercent,
        stutterCount = stutterCount,
        analysisVersion = analysisVersion,
        analysisJson = analysisJson,
        serverErrorCode = serverErrorCode,
        notifiedAt = notifiedAt,
        lastNotifiedEvent = lastNotifiedEvent,
        isVideo = isVideo,
        videoWidth = videoWidth,
        videoHeight = videoHeight,
        hasAudioTrack = hasAudioTrack,
        hasVideoTrack = hasVideoTrack,
        lastSyncAt = lastSyncAt,
        importSource = importSource,
        sourceUri = sourceUri,
        videoCodec = videoCodec,
        audioCodec = audioCodec,
        frameRate = frameRate,
        audioSampleRateHz = audioSampleRateHz,
        audioChannelCount = audioChannelCount,
        audioPeakDbfs = audioPeakDbfs,
        audioRmsDbfs = audioRmsDbfs,
        audioSignalStatus = audioSignalStatus,
        mediaVerifiedAt = mediaVerifiedAt
    )

    companion object {
        const val LOCAL_SCOPE = "local"
        const val DEFAULT_AUDIO_MIME_TYPE = "audio/mp4"
        const val DEFAULT_VIDEO_MIME_TYPE = "video/mp4"

        fun fromEntity(entity: com.yash.futureyou.data.local.entity.Recording): Recording {
            return Recording(
                id = entity.id,
                remoteId = entity.remoteId,
                syncStatus = entity.syncStatus,
                uploadAttempts = entity.uploadAttempts,
                lastError = entity.lastError,
                prompt = entity.prompt,
                promptCategory = entity.promptCategory,
                audioPath = entity.audioPath,
                durationSeconds = entity.durationSeconds,
                transcript = entity.transcript,
                confidenceScore = entity.confidenceScore,
                clarityScore = entity.clarityScore,
                pacingScore = entity.pacingScore,
                fillerWordsScore = entity.fillerWordsScore,
                overallScore = entity.overallScore,
                energyScore = entity.energyScore,
                toneScore = entity.toneScore,
                structureScore = entity.structureScore,
                fillerWordsCount = entity.fillerWordsCount,
                wordsPerMinute = entity.wordsPerMinute,
                feedback = entity.feedback,
                strengths = entity.strengths,
                improvements = entity.improvements,
                unavailableMetrics = entity.unavailableMetrics,
                createdAt = entity.createdAt,
                updatedAt = entity.updatedAt,
                userScope = entity.userScope,
                publicMediaUri = entity.publicMediaUri,
                publicExportFileName = entity.publicExportFileName,
                mimeType = entity.mimeType,
                fileSizeBytes = entity.fileSizeBytes,
                mediaValidationState = entity.mediaValidationState,
                publicExportState = entity.publicExportState,
                processingState = entity.processingState,
                uploadProgressPercent = entity.uploadProgressPercent,
                stutterCount = entity.stutterCount,
                analysisVersion = entity.analysisVersion,
                analysisJson = entity.analysisJson,
                serverErrorCode = entity.serverErrorCode,
                notifiedAt = entity.notifiedAt,
                lastNotifiedEvent = entity.lastNotifiedEvent,
                isVideo = entity.isVideo,
                videoWidth = entity.videoWidth,
                videoHeight = entity.videoHeight,
                hasAudioTrack = entity.hasAudioTrack,
                hasVideoTrack = entity.hasVideoTrack,
                lastSyncAt = entity.lastSyncAt,
                importSource = entity.importSource,
                sourceUri = entity.sourceUri,
                videoCodec = entity.videoCodec,
                audioCodec = entity.audioCodec,
                frameRate = entity.frameRate,
                audioSampleRateHz = entity.audioSampleRateHz,
                audioChannelCount = entity.audioChannelCount,
                audioPeakDbfs = entity.audioPeakDbfs,
                audioRmsDbfs = entity.audioRmsDbfs,
                audioSignalStatus = entity.audioSignalStatus,
                mediaVerifiedAt = entity.mediaVerifiedAt
            )
        }
    }
}

fun Recording.toDisplayState(): ReflectionDisplayState {
    return when {
        syncStatus == SyncStatus.COMPLETED || processingState == ProcessingState.COMPLETED.name ->
            ReflectionDisplayState.RESULTS_READY
        syncStatus == SyncStatus.AUTH_REQUIRED ->
            ReflectionDisplayState.AUTH_REQUIRED
        syncStatus == SyncStatus.PERMANENT_FAILURE || processingState == ProcessingState.PERMANENT_FAILURE.name ->
            ReflectionDisplayState.PERMANENT_FAILURE
        syncStatus == SyncStatus.WAITING_FOR_NETWORK ->
            ReflectionDisplayState.WAITING_FOR_INTERNET
        syncStatus == SyncStatus.UPLOADING ->
            ReflectionDisplayState.UPLOADING
        syncStatus == SyncStatus.PROCESSING || processingState == ProcessingState.PROCESSING.name ->
            ReflectionDisplayState.ANALYZING
        syncStatus == SyncStatus.UPLOADED && processingState == ProcessingState.QUEUED.name ->
            ReflectionDisplayState.QUEUED
        syncStatus == SyncStatus.UPLOADED ->
            ReflectionDisplayState.UPLOAD_COMPLETED
        syncStatus == SyncStatus.FAILED ||
            syncStatus == SyncStatus.UPLOAD_FAILED ||
            processingState == ProcessingState.RETRYABLE_FAILURE.name ->
            ReflectionDisplayState.TEMPORARY_FAILURE
        else ->
            ReflectionDisplayState.SAVED_LOCAL
    }
}
