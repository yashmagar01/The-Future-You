package com.yash.futureyou

import androidx.work.BackoffPolicy
import androidx.work.NetworkType
import com.yash.futureyou.data.local.dao.ProgressDao
import com.yash.futureyou.data.local.entity.LearnProgressEntity
import com.yash.futureyou.data.local.entity.PendingPlayScoreEntity
import com.yash.futureyou.data.local.entity.PlayLevelProgressEntity
import com.yash.futureyou.data.local.entity.PlayUserStateEntity
import com.yash.futureyou.data.remote.AuthExpiredException
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.remote.AuthSessionState
import com.yash.futureyou.data.remote.EndpointMode
import com.yash.futureyou.data.remote.FutureYouApiService
import com.yash.futureyou.data.remote.RemoteLearnProgressDto
import com.yash.futureyou.data.remote.RemotePlayLevelProgressDto
import com.yash.futureyou.data.remote.RemotePlayUserStateDto
import com.yash.futureyou.data.remote.SupabaseProgressApi
import com.yash.futureyou.data.play.PlayScoring
import com.yash.futureyou.data.repository.ProgressSyncRepository
import com.yash.futureyou.data.repository.ProgressSyncScheduler
import com.yash.futureyou.data.repository.ServerRewardSummaryStatus
import com.yash.futureyou.data.repository.WorkManagerProgressSyncScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException

private class FakeProgressDao : ProgressDao {
    private val learn = MutableStateFlow<List<LearnProgressEntity>>(emptyList())
    private val play = MutableStateFlow<List<PlayLevelProgressEntity>>(emptyList())
    private val userStates = MutableStateFlow<Map<String, PlayUserStateEntity>>(emptyMap())
    private val pending = MutableStateFlow<Map<String, PendingPlayScoreEntity>>(emptyMap())

    override fun observeLearnProgress(userScope: String): Flow<List<LearnProgressEntity>> =
        learn.map { list -> list.filter { it.userScope == userScope } }

    override suspend fun getLearnProgressOnce(userScope: String): List<LearnProgressEntity> =
        learn.value.filter { it.userScope == userScope }

    override suspend fun upsertLearnProgress(rows: List<LearnProgressEntity>) {
        val next = learn.value.associateBy { it.userScope to it.lessonId }.toMutableMap()
        rows.forEach { next[it.userScope to it.lessonId] = it }
        learn.value = next.values.toList()
    }

    override suspend fun upsertLearnProgressItem(row: LearnProgressEntity) {
        upsertLearnProgress(listOf(row))
    }

    override fun observePlayLevelProgress(userScope: String): Flow<List<PlayLevelProgressEntity>> =
        play.map { list -> list.filter { it.userScope == userScope } }

    override suspend fun getPlayLevelProgressOnce(userScope: String): List<PlayLevelProgressEntity> =
        play.value.filter { it.userScope == userScope }

    override suspend fun upsertPlayLevelProgress(rows: List<PlayLevelProgressEntity>) {
        val next = play.value.associateBy { it.userScope to it.levelId }.toMutableMap()
        rows.forEach { next[it.userScope to it.levelId] = it }
        play.value = next.values.toList()
    }

    override suspend fun upsertPlayLevelProgressItem(row: PlayLevelProgressEntity) {
        upsertPlayLevelProgress(listOf(row))
    }

    override fun observePlayUserState(userScope: String): Flow<PlayUserStateEntity?> =
        userStates.map { it[userScope] }

    override suspend fun getPlayUserStateOnce(userScope: String): PlayUserStateEntity? =
        userStates.value[userScope]

    override suspend fun upsertPlayUserState(state: PlayUserStateEntity) {
        userStates.value = userStates.value + (state.userScope to state)
    }

    override suspend fun getPendingScores(userScope: String): List<PendingPlayScoreEntity> =
        pending.value.values.filter { it.userScope == userScope && !it.synced }

    override fun observePendingScoreCount(userScope: String): Flow<Int> =
        pending.map { map -> map.values.count { it.userScope == userScope && !it.synced } }

    override suspend fun insertPendingScore(item: PendingPlayScoreEntity) {
        if (!pending.value.containsKey(item.sessionId)) {
            pending.value = pending.value + (item.sessionId to item)
        }
    }

    override suspend fun updatePendingScore(item: PendingPlayScoreEntity) {
        pending.value = pending.value + (item.sessionId to item)
    }

    override suspend fun markScoreSynced(sessionId: String) {
        pending.value[sessionId]?.let { existing ->
            pending.value = pending.value + (sessionId to existing.copy(synced = true, lastError = null))
        }
    }

    override suspend fun pruneSyncedScores(olderThanMs: Long) {
        pending.value = pending.value.filterValues { !(it.synced && it.createdAtEpochMs < olderThanMs) }
    }
}

private class EmptySupabaseProgressApi : SupabaseProgressApi {
    override suspend fun getLearnProgress(url: String, anonKey: String, bearerToken: String, userIdFilter: String, select: String) =
        retrofit2.Response.success(emptyList<RemoteLearnProgressDto>())
    override suspend fun upsertLearnProgress(url: String, anonKey: String, bearerToken: String, prefer: String, onConflict: String, rows: List<RemoteLearnProgressDto>) =
        retrofit2.Response.success(rows)
    override suspend fun getPlayLevelProgress(url: String, anonKey: String, bearerToken: String, userIdFilter: String, select: String) =
        retrofit2.Response.success(emptyList<RemotePlayLevelProgressDto>())
    override suspend fun upsertPlayLevelProgress(url: String, anonKey: String, bearerToken: String, prefer: String, onConflict: String, rows: List<RemotePlayLevelProgressDto>) =
        retrofit2.Response.success(rows)
    override suspend fun getPlayUserState(url: String, anonKey: String, bearerToken: String, userIdFilter: String, select: String) =
        retrofit2.Response.success(emptyList<RemotePlayUserStateDto>())
    override suspend fun upsertPlayUserState(url: String, anonKey: String, bearerToken: String, prefer: String, onConflict: String, row: RemotePlayUserStateDto) =
        retrofit2.Response.success(listOf(row))
}

class PlayScoreSyncTest {

    private fun buildTestApi(handler: (okhttp3.Request) -> Response): FutureYouApiService {
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain -> handler(chain.request()) })
            .build()
        return Retrofit.Builder()
            .baseUrl("https://api.example.test/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FutureYouApiService::class.java)
    }

    private fun jsonResponse(request: okhttp3.Request, code: Int, json: String): Response =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "ERR")
            .body(json.toResponseBody("application/json".toMediaType()))
            .build()

    @Test
    fun offlinePlayScoreIsQueuedAndSyncedWithoutDuplicateXpOnRetry() = runTest {
        val dao = FakeProgressDao()
        var scheduleCalls = 0
        val scheduler = object : ProgressSyncScheduler {
            override fun scheduleSync() { scheduleCalls += 1 }
        }
        val auth = object : AuthSessionProvider {
            override val sessionState = MutableStateFlow(
                AuthSessionState(
                    accessToken = "stale-jwt",
                    refreshToken = "refresh-jwt",
                    expiresAtEpochMs = Long.MAX_VALUE,
                    userId = "user-uuid-123",
                    displayName = "Yash"
                )
            )
            override val endpointMode = MutableStateFlow(EndpointMode.DEFAULT)
            override suspend fun getValidAccessToken(forceRefresh: Boolean): String =
                if (forceRefresh) "fresh-jwt" else "stale-jwt"
            override suspend fun signIn(email: String, password: String) = Result.success(sessionState.value)
            override suspend fun signInWithGoogleIdToken(idToken: String, rawNonce: String) = Result.success(sessionState.value)
            override suspend fun signOut() {}
            override suspend fun setEndpointMode(mode: EndpointMode) {}
            override fun getActiveBaseUrl() = "https://api.example.test/"
        }

        var networkOnline = false
        val seenAuthHeaders = mutableListOf<String?>()
        val seenPostBodies = mutableListOf<String>()
        val api = buildTestApi { req ->
            when {
                req.url.encodedPath == "/api/play/score" && req.method == "POST" -> {
                    if (!networkOnline) throw IOException("No network")
                    seenAuthHeaders.add(req.header("Authorization"))
                    val buf = okio.Buffer()
                    req.body?.writeTo(buf)
                    seenPostBodies.add(buf.readUtf8())
                    if (req.header("Authorization") == "Bearer stale-jwt") {
                        jsonResponse(req, 401, """{"error":"expired"}""")
                    } else {
                        jsonResponse(req, 200, """{"ok":true,"scoreVerified":false,"xpVerified":false,"rewardXp":40,"entry":{"userId":"user-uuid-123","score":80,"stars":3,"xp":40}}""")
                    }
                }
                req.url.encodedPath == "/api/play/rewards/summary" && req.method == "GET" -> {
                    jsonResponse(
                        req,
                        200,
                        """{"userId":"user-uuid-123","serverDerivedXp":40,"verifiedXp":0,"entriesCount":1,"clientStateAuthoritative":false,"trustModel":"server_ledger_canonical_unverified_scores"}"""
                    )
                }
                req.url.encodedPath == "/api/leaderboard/level-calm-grounded" && req.method == "GET" -> {
                    jsonResponse(
                        req,
                        200,
                        """{"levelId":"level-calm-grounded","entries":[
                          {"user_id":"demo-1","name":"Bot","score":99,"stars":3,"xp":99,"demo":true},
                          {"user_id":"user-uuid-123","name":"Yash","score":80,"stars":3,"xp":40}
                        ]}"""
                    )
                }
                else -> jsonResponse(req, 404, """{}""")
            }
        }

        val repo = ProgressSyncRepository(
            progressDao = dao,
            apiService = api,
            supabaseProgressApi = EmptySupabaseProgressApi(),
            authSessionProvider = auth,
            syncScheduler = scheduler,
            supabaseUrl = "https://test.supabase.co",
            supabaseAnonKey = "public-anon"
        )

        // First attempt offline: saves locally, marks pending, schedules retry
        val first = repo.recordPlayLevelResult(
            levelId = "level-calm-grounded",
            score = 80,
            sessionId = "play-offline-1",
            nowEpochMs = 1_735_689_600_000L
        )
        assertFalse(first.scoreSynced)
        assertEquals(40, first.xpEarned)
        assertEquals(1, dao.getPendingScores("user-uuid-123").size)
        assertTrue(scheduleCalls >= 1)

        // Network returns: retry refreshes 401 -> 200, clears queue, preserves single XP award
        networkOnline = true
        val ok = repo.syncAllPending()
        assertTrue(ok)
        assertEquals(0, dao.getPendingScores("user-uuid-123").size)
        assertEquals(listOf("Bearer stale-jwt", "Bearer fresh-jwt"), seenAuthHeaders)
        assertTrue(seenPostBodies.all { it.contains("\"sessionId\":\"play-offline-1\"") })
        assertEquals(40, dao.getPlayUserStateOnce("user-uuid-123")?.xp)
        assertEquals(ServerRewardSummaryStatus.LOADED, repo.serverSummaryStatus.value)
        assertEquals(40, repo.serverRewardSummary.value?.serverDerivedXp)
        assertEquals(0, repo.serverRewardSummary.value?.verifiedXp)
        val breakdown = PlayScoring.computeXpTrustBreakdown(
            userState = com.yash.futureyou.data.play.PlayUserState(
                xp = 40,
                legacyBaseXp = 0,
                xpEvents = mapOf("play-offline-1" to 40)
            ),
            pendingSubmissions = emptyList(),
            serverDerivedXp = repo.serverRewardSummary.value?.serverDerivedXp,
            verifiedXp = repo.serverRewardSummary.value?.verifiedXp ?: 0,
            serverSummaryStatus = PlayScoring.ServerSummaryStatus.LOADED
        )
        assertEquals(40, breakdown.serverDerivedXp)
        assertEquals(0, breakdown.verifiedXp)
        assertEquals(0, breakdown.pendingOfflineXp)
        assertEquals(0, breakdown.pendingSubmissionsCount)

        // Leaderboard filters out demo entries cleanly
        val board = repo.fetchLeaderboard("level-calm-grounded").getOrThrow()
        assertEquals(1, board.size)
        assertEquals("user-uuid-123", board.single().userId)
    }

    @Test
    fun clearsServerRewardSummaryOnAccountSwitchAndRejectsMismatchedUserOrFailure() = runTest {
        val dao = FakeProgressDao()
        val sessionFlow = MutableStateFlow(
            AuthSessionState(
                accessToken = "jwt",
                refreshToken = "refresh",
                expiresAtEpochMs = Long.MAX_VALUE,
                userId = "user-a",
                displayName = "Alice"
            )
        )
        val auth = object : AuthSessionProvider {
            override val sessionState = sessionFlow
            override val endpointMode = MutableStateFlow(EndpointMode.DEFAULT)
            override suspend fun getValidAccessToken(forceRefresh: Boolean) = "jwt"
            override suspend fun signIn(email: String, password: String) = Result.success(sessionFlow.value)
            override suspend fun signInWithGoogleIdToken(idToken: String, rawNonce: String) = Result.success(sessionFlow.value)
            override suspend fun signOut() { sessionFlow.value = AuthSessionState() }
            override suspend fun setEndpointMode(mode: EndpointMode) {}
            override fun getActiveBaseUrl() = "https://api.example.test/"
        }

        var summaryMode = "user-a-ok"
        val api = buildTestApi { req ->
            if (req.url.encodedPath == "/api/play/rewards/summary") {
                when (summaryMode) {
                    "user-a-ok" -> jsonResponse(req, 200, """{"userId":"user-a","serverDerivedXp":80,"verifiedXp":0,"entriesCount":2,"clientStateAuthoritative":false,"trustModel":"server_ledger_canonical_unverified_scores"}""")
                    "mismatched-owner" -> jsonResponse(req, 200, """{"userId":"user-a","serverDerivedXp":80,"verifiedXp":0,"entriesCount":2,"clientStateAuthoritative":false,"trustModel":"server_ledger_canonical_unverified_scores"}""")
                    "unavailable" -> jsonResponse(req, 503, """{"error":"unavailable"}""")
                    else -> jsonResponse(req, 500, """{"error":"server error"}""")
                }
            } else {
                jsonResponse(req, 200, """{}""")
            }
        }
        val repo = ProgressSyncRepository(
            progressDao = dao,
            apiService = api,
            supabaseProgressApi = EmptySupabaseProgressApi(),
            authSessionProvider = auth,
            syncScheduler = null,
            supabaseUrl = "",
            supabaseAnonKey = ""
        )

        assertTrue(repo.syncAllPending())
        assertEquals(80, repo.serverRewardSummary.value?.serverDerivedXp)
        assertEquals(ServerRewardSummaryStatus.LOADED, repo.serverSummaryStatus.value)

        // Switch to user-b while server erroneously returns user-a summary: must reject and clear stale summary.
        sessionFlow.value = AuthSessionState(
            accessToken = "jwt",
            refreshToken = "refresh",
            expiresAtEpochMs = Long.MAX_VALUE,
            userId = "user-b",
            displayName = "Bob"
        )
        summaryMode = "mismatched-owner"
        repo.syncAllPending()
        assertEquals(null, repo.serverRewardSummary.value)
        assertEquals(ServerRewardSummaryStatus.ERROR, repo.serverSummaryStatus.value)

        // 503 marks UNAVAILABLE with null summary (never misleading 0).
        summaryMode = "unavailable"
        repo.syncAllPending()
        assertEquals(null, repo.serverRewardSummary.value)
        assertEquals(ServerRewardSummaryStatus.UNAVAILABLE, repo.serverSummaryStatus.value)
    }

    @Test
    fun workManagerProgressSyncUsesConnectedNetworkAndExponentialBackoff() {
        val req = WorkManagerProgressSyncScheduler.buildSyncRequest()
        assertEquals(NetworkType.CONNECTED, req.workSpec.constraints.requiredNetworkType)
        assertEquals(BackoffPolicy.EXPONENTIAL, req.workSpec.backoffPolicy)
        assertEquals(30_000L, req.workSpec.backoffDelayDuration)
    }
}
