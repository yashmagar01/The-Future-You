package com.yash.futureyou.domain.model

import java.util.Date
import java.util.UUID

object SyncStatus {
    const val LOCAL_CAPTURED = "LOCAL_CAPTURED"
    const val UPLOADING = "UPLOADING"
    const val UPLOADED = "UPLOADED"
    const val PROCESSING = "PROCESSING"
    const val COMPLETED = "COMPLETED"
    const val FAILED = "FAILED"
    const val UPLOAD_FAILED = "UPLOAD_FAILED"
    const val AUTH_REQUIRED = "AUTH_REQUIRED"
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
    val updatedAt: Date = Date()
) {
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
        updatedAt = updatedAt
    )

    companion object {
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
                updatedAt = entity.updatedAt
            )
        }
    }
}
