package com.yash.futureyou.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url

data class RemoteLearnProgressDto(
    @SerializedName("user_id")
    val userId: String,
    @SerializedName("lesson_id")
    val lessonId: String,
    val done: Boolean = false,
    val stars: Int = 0,
    val xp: Int = 0,
    @SerializedName("current_card_index")
    val currentCardIndex: Int = 0,
    @SerializedName("completed_at")
    val completedAt: String? = null,
    @SerializedName("updated_at")
    val updatedAt: String? = null
)

data class RemotePlayLevelProgressDto(
    @SerializedName("user_id")
    val userId: String,
    @SerializedName("level_id")
    val levelId: String,
    @SerializedName("best_score")
    val bestScore: Int = 0,
    val stars: Int = 0,
    val attempts: Int = 0,
    val status: String = "available",
    @SerializedName("completed_at")
    val completedAt: String? = null,
    @SerializedName("updated_at")
    val updatedAt: String? = null
)

data class RemotePlayUserStateDto(
    @SerializedName("user_id")
    val userId: String,
    val xp: Int = 0,
    @SerializedName("legacy_base_xp")
    val legacyBaseXp: Int = 0,
    @SerializedName("xp_events")
    val xpEvents: Map<String, Int> = emptyMap(),
    val badges: List<String> = emptyList(),
    @SerializedName("badge_dates")
    val badgeDates: Map<String, String> = emptyMap(),
    val streak: Int = 0,
    @SerializedName("longest_streak")
    val longestStreak: Int = 0,
    @SerializedName("last_active_date")
    val lastActiveDate: String? = null,
    @SerializedName("claimed_sessions")
    val claimedSessions: List<String> = emptyList(),
    @SerializedName("updated_at")
    val updatedAt: String? = null
)

/**
 * Direct PostgREST client for owner-scoped Learn and Play progress tables.
 * Every query passes the user's Supabase access token and relies on Postgres RLS.
 */
interface SupabaseProgressApi {
    @GET
    suspend fun getLearnProgress(
        @Url url: String,
        @Header("apikey") anonKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("user_id") userIdFilter: String,
        @Query("select") select: String = "*"
    ): Response<List<RemoteLearnProgressDto>>

    @POST
    suspend fun upsertLearnProgress(
        @Url url: String,
        @Header("apikey") anonKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "resolution=merge-duplicates,return=representation",
        @Query("on_conflict") onConflict: String = "user_id,lesson_id",
        @Body rows: List<RemoteLearnProgressDto>
    ): Response<List<RemoteLearnProgressDto>>

    @GET
    suspend fun getPlayLevelProgress(
        @Url url: String,
        @Header("apikey") anonKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("user_id") userIdFilter: String,
        @Query("select") select: String = "*"
    ): Response<List<RemotePlayLevelProgressDto>>

    @POST
    suspend fun upsertPlayLevelProgress(
        @Url url: String,
        @Header("apikey") anonKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "resolution=merge-duplicates,return=representation",
        @Query("on_conflict") onConflict: String = "user_id,level_id",
        @Body rows: List<RemotePlayLevelProgressDto>
    ): Response<List<RemotePlayLevelProgressDto>>

    @GET
    suspend fun getPlayUserState(
        @Url url: String,
        @Header("apikey") anonKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("user_id") userIdFilter: String,
        @Query("select") select: String = "*"
    ): Response<List<RemotePlayUserStateDto>>

    @POST
    suspend fun upsertPlayUserState(
        @Url url: String,
        @Header("apikey") anonKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "resolution=merge-duplicates,return=representation",
        @Query("on_conflict") onConflict: String = "user_id",
        @Body row: RemotePlayUserStateDto
    ): Response<List<RemotePlayUserStateDto>>
}
