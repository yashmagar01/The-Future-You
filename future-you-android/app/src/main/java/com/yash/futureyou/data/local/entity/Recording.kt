package com.yash.futureyou.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Date
import java.util.UUID

@Entity(tableName = "recordings")
data class Recording(
    @PrimaryKey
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
)
