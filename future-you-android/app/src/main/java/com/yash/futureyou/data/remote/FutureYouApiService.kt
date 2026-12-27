package com.yash.futureyou.data.remote

import com.google.gson.annotations.SerializedName
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path

data class ChatMessageDto(
    val role: String,
    val content: String
)

data class ChatRequest(
    val message: String,
    val sessionId: String = "android-default",
    val stream: Boolean = false,
    val conversationHistory: List<ChatMessageDto> = emptyList()
)

data class ChatResponse(
    val reply: String? = null,
    val response: String? = null,
    val error: String? = null
)

data class UploadedRecordingDto(
    val id: String,
    val status: String,
    val title: String? = null,
    val storagePath: String? = null,
    val durationSeconds: Int = 0,
    val createdAt: String? = null
)

data class UploadRecordingResponse(
    val recording: UploadedRecordingDto? = null,
    val error: String? = null,
    @SerializedName(value = "errorCode", alternate = ["code"])
    val errorCode: String? = null,
    val retryable: Boolean? = null
)

data class PrepareUploadRequest(
    val clientRecordingId: String,
    val fileName: String,
    val title: String,
    val prompt: String,
    val promptCategory: String = "general",
    val durationSeconds: Int,
    val mimeType: String = "video/mp4",
    val fileSizeBytes: Long,
    val isVideo: Boolean = true,
    val width: Int? = null,
    val height: Int? = null,
    val hasAudioTrack: Boolean = true,
    val hasVideoTrack: Boolean = true
)

data class PrepareUploadTargetDto(
    val signedUrl: String? = null,
    val token: String? = null,
    val path: String? = null,
    val method: String? = null,
    val contentType: String? = null
)

data class PrepareUploadResponse(
    val recording: UploadedRecordingDto? = null,
    val upload: PrepareUploadTargetDto? = null,
    val duplicate: Boolean? = null,
    val error: String? = null,
    @SerializedName(value = "errorCode", alternate = ["code"])
    val errorCode: String? = null
)

data class CompleteUploadRequest(
    val clientRecordingId: String,
    val storagePath: String? = null,
    val fileSizeBytes: Long,
    val durationSeconds: Int,
    val mimeType: String = "video/mp4",
    val checksumSha256: String? = null
)

data class CompleteUploadResponse(
    val id: String? = null,
    val status: String? = null,
    val processingState: String? = null,
    val error: String? = null,
    @SerializedName(value = "errorCode", alternate = ["code"])
    val errorCode: String? = null
)

data class RemoteAnalysisDto(
    val overallScore: Int? = null,
    val clarityScore: Int? = null,
    val paceScore: Int? = null,
    val toneScore: Int? = null,
    val confidenceScore: Int? = null,
    val energyScore: Int? = null,
    val structureScore: Int? = null,
    val fillerWordsCount: Int? = null,
    val stutterCount: Int? = null,
    val wordsPerMinute: Float? = null,
    val transcript: String = "",
    val feedback: String? = null,
    val strengths: List<String> = emptyList(),
    val improvements: List<String> = emptyList(),
    val unavailableMetrics: List<String> = emptyList(),
    val recordingId: String? = null,
    val analysisVersion: String? = null,
    val audioSignalQuality: String? = null,
    val audioSignalDiagnostics: Map<String, Any?>? = null,
    val evidenceCoverage: Map<String, Any?>? = null,
    val pillarContributions: Map<String, Any?>? = null,
    val extractionDiagnostics: Map<String, Any?>? = null,
    val mediaInfo: Map<String, Any?>? = null,
    val visualTimeline: List<Map<String, Any?>>? = null,
    val units: Map<String, String>? = null,
    val metrics: Map<String, Any?>? = null,
    val audio: Map<String, Any?>? = null,
    val speech: Map<String, Any?>? = null,
    val video: Map<String, Any?>? = null,
    val language: Map<String, Any?>? = null,
    val fusion: Map<String, Any?>? = null,
    val wordTimestamps: List<Map<String, Any?>>? = null,
    val timeline: List<Map<String, Any?>>? = null,
    val pauses: List<Map<String, Any?>>? = null,
    val unavailableReasons: Map<String, String>? = null,
    val sentimentLabel: String? = null
)

data class RemoteRecordingStatusResponse(
    val id: String,
    val title: String? = null,
    val status: String,
    val processingState: String? = null,
    val playbackUrl: String? = null,
    val clientRecordingId: String? = null,
    val mimeType: String? = null,
    val fileSizeBytes: Long? = null,
    val attempts: Int? = null,
    val retryable: Boolean? = null,
    val durationSeconds: Int = 0,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val analysis: RemoteAnalysisDto? = null,
    val error: String? = null,
    val errorCode: String? = null
)

data class RemoteRecordingListResponse(
    val recordings: List<RemoteRecordingStatusResponse> = emptyList(),
    val error: String? = null
)

data class InsightsResponse(
    val greeting: String? = null,
    val dailyNudge: String? = null,
    val reflectionPrompt: String? = null
)

data class PlayScoreRequest(
    val userId: String,
    val levelId: String,
    val levelNumber: Int,
    val score: Int,
    val stars: Int,
    val xp: Int,
    val sessionId: String? = null,
    val displayName: String? = null
)

data class PlayScoreEntryDto(
    val userId: String? = null,
    val name: String? = null,
    val score: Int = 0,
    val stars: Int = 0,
    val xp: Int = 0,
    val scoreVerified: Boolean? = null,
    val xpVerified: Boolean? = null,
    val recordedAt: String? = null
)

data class PlayScoreResponse(
    val ok: Boolean = false,
    val alreadyClaimed: Boolean? = null,
    val scoreVerified: Boolean? = null,
    val xpVerified: Boolean? = null,
    val xpSource: String? = null,
    val rewardXp: Int? = null,
    val entry: PlayScoreEntryDto? = null,
    val error: String? = null
)

data class LeaderboardEntryDto(
    val user_id: String = "",
    val name: String? = null,
    val score: Int = 0,
    val stars: Int = 0,
    val xp: Int = 0,
    val score_verified: Boolean? = null,
    val xp_verified: Boolean? = null,
    val xp_source: String? = null,
    val recorded_at: String? = null,
    val demo: Boolean? = null
)

data class LeaderboardResponse(
    val levelId: String = "",
    val entries: List<LeaderboardEntryDto> = emptyList(),
    val error: String? = null
)

data class ServerRewardSummaryDto(
    val userId: String = "",
    val serverDerivedXp: Int = 0,
    val verifiedXp: Int = 0,
    val entriesCount: Int = 0,
    val clientStateAuthoritative: Boolean = false,
    val trustModel: String = "unavailable"
)

interface FutureYouApiService {
    @GET("/")
    suspend fun healthCheck(): Response<String>

    @POST("/api/chat")
    suspend fun sendChatMessage(
        @Header("Authorization") bearerToken: String,
        @Body request: ChatRequest
    ): Response<ChatResponse>

    @GET("/api/insights")
    suspend fun getInsights(
        @Header("Authorization") bearerToken: String
    ): Response<InsightsResponse>

    @Multipart
    @POST("/api/recordings/upload")
    suspend fun uploadRecording(
        @Header("Authorization") bearerToken: String,
        @Part audio: MultipartBody.Part,
        @Part("title") title: RequestBody,
        @Part("prompt") prompt: RequestBody,
        @Part("promptCategory") promptCategory: RequestBody,
        @Part("durationSeconds") durationSeconds: RequestBody,
        @Part("clientRecordingId") clientRecordingId: RequestBody
    ): Response<UploadRecordingResponse>

    @Multipart
    @POST("/api/recordings/upload")
    suspend fun uploadMediaRecording(
        @Header("Authorization") bearerToken: String,
        @Part media: MultipartBody.Part,
        @Part("title") title: RequestBody,
        @Part("prompt") prompt: RequestBody,
        @Part("promptCategory") promptCategory: RequestBody,
        @Part("durationSeconds") durationSeconds: RequestBody,
        @Part("clientRecordingId") clientRecordingId: RequestBody,
        @Part("mimeType") mimeType: RequestBody? = null,
        @Part("fileSizeBytes") fileSizeBytes: RequestBody? = null,
        @Part("isVideo") isVideo: RequestBody? = null,
        @Part("videoWidth") videoWidth: RequestBody? = null,
        @Part("videoHeight") videoHeight: RequestBody? = null,
        @Part("hasAudioTrack") hasAudioTrack: RequestBody? = null,
        @Part("hasVideoTrack") hasVideoTrack: RequestBody? = null
    ): Response<UploadRecordingResponse>

    @POST("/api/recordings/upload/prepare")
    suspend fun prepareVideoUpload(
        @Header("Authorization") bearerToken: String,
        @Body request: PrepareUploadRequest
    ): Response<PrepareUploadResponse>

    @POST("/api/recordings/{id}/complete")
    suspend fun completeVideoUpload(
        @Header("Authorization") bearerToken: String,
        @Path("id") recordingId: String,
        @Body request: CompleteUploadRequest
    ): Response<CompleteUploadResponse>

    @GET("/api/recordings/{id}")
    suspend fun getRecordingStatus(
        @Header("Authorization") bearerToken: String,
        @Path("id") recordingId: String
    ): Response<RemoteRecordingStatusResponse>

    @GET("/api/recordings")
    suspend fun listRecordings(
        @Header("Authorization") bearerToken: String
    ): Response<RemoteRecordingListResponse>

    @POST("/api/play/score")
    suspend fun savePlayScore(
        @Header("Authorization") bearerToken: String,
        @Body request: PlayScoreRequest
    ): Response<PlayScoreResponse>

    @GET("/api/leaderboard/{levelId}")
    suspend fun getLeaderboard(
        @Header("Authorization") bearerToken: String,
        @Path("levelId") levelId: String
    ): Response<LeaderboardResponse>

    @GET("/api/play/rewards/summary")
    suspend fun getPlayRewardsSummary(
        @Header("Authorization") bearerToken: String
    ): Response<ServerRewardSummaryDto>
}
