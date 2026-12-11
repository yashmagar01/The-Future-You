package com.yash.futureyou.domain.model

import java.util.*

data class Recording(
    val id: String = UUID.randomUUID().toString(),
    val prompt: String,
    val promptCategory: String = "general",
    val audioPath: String,
    val durationSeconds: Int,
    val transcript: String = "",
    val confidenceScore: Int = 0,
    val clarityScore: Int = 0,
    val pacingScore: Int = 0,
    val fillerWordsScore: Int = 0,
    val overallScore: Int = 0,
    val fillerWordsCount: Int = 0,
    val wordsPerMinute: Float = 0f,
    val feedback: String = "",
    val createdAt: Date = Date(),
    val updatedAt: Date = Date()
) {
    fun toEntity() = com.yash.futureyou.data.local.entity.Recording(
        id = id,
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
        fillerWordsCount = fillerWordsCount,
        wordsPerMinute = wordsPerMinute,
        feedback = feedback,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    companion object {
        fun fromEntity(entity: com.yash.futureyou.data.local.entity.Recording): Recording {
            return Recording(
                id = entity.id,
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
                fillerWordsCount = entity.fillerWordsCount,
                wordsPerMinute = entity.wordsPerMinute,
                feedback = entity.feedback,
                createdAt = entity.createdAt,
                updatedAt = entity.updatedAt
            )
        }
    }
}