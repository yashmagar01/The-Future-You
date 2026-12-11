package com.yash.futureyou.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.yash.futureyou.domain.model.SyncStatus
import java.util.Date
import java.util.UUID

@Entity(tableName = "recordings")
data class Recording(
    @PrimaryKey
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
)
