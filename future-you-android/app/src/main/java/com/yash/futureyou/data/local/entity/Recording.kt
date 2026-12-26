package com.yash.futureyou.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.yash.futureyou.domain.model.AudioSignalStatus
import com.yash.futureyou.domain.model.ImportSource
import com.yash.futureyou.domain.model.MediaValidationState
import com.yash.futureyou.domain.model.ProcessingState
import com.yash.futureyou.domain.model.PublicExportState
import com.yash.futureyou.domain.model.Recording as DomainRecording
import com.yash.futureyou.domain.model.SyncStatus
import java.util.Date
import java.util.UUID

@Entity(
    tableName = "recordings",
    indices = [
        Index(value = ["userScope", "createdAt"]),
        Index(value = ["syncStatus", "createdAt"]),
        Index(value = ["publicExportState"])
    ]
)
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
    val updatedAt: Date = Date(),
    val userScope: String = DomainRecording.LOCAL_SCOPE,
    val publicMediaUri: String? = null,
    val publicExportFileName: String? = null,
    val mimeType: String = DomainRecording.DEFAULT_AUDIO_MIME_TYPE,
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
)
