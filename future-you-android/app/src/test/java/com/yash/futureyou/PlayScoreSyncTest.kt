package com.yash.futureyou

import androidx.lifecycle.ViewModelStore
import androidx.work.BackoffPolicy
import androidx.work.NetworkType
import androidx.work.ListenableWorker
import com.yash.futureyou.data.local.dao.ProgressDao
import com.yash.futureyou.data.local.entity.DailyActivityEntity
import com.yash.futureyou.data.local.entity.LearnProgressEntity
import com.yash.futureyou.data.local.entity.PendingPlayScoreEntity
import com.yash.futureyou.data.local.entity.PlayLevelProgressEntity
import com.yash.futureyou.data.local.entity.PlayUserStateEntity
import com.yash.futureyou.data.play.PlayScoring
import com.yash.futureyou.data.remote.AuthExpiredException
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.remote.AuthSessionState
import com.yash.futureyou.data.remote.EndpointMode
import com.yash.futureyou.data.remote.FutureYouApiService
import com.yash.futureyou.data.remote.RemoteLearnProgressDto
import com.yash.futureyou.data.remote.RemotePlayLevelProgressDto
import com.yash.futureyou.data.remote.RemotePlayUserStateDto
import com.yash.futureyou.data.remote.SupabaseProgressApi
import com.yash.futureyou.data.repository.ProgressSyncRepository
import com.yash.futureyou.data.repository.ProgressSyncScheduler
import com.yash.futureyou.data.repository.ProgressSyncStatus
import com.yash.futureyou.data.repository.ProgressSyncWorker
import com.yash.futureyou.data.repository.ServerRewardSummaryStatus
import com.yash.futureyou.data.repository.WorkManagerProgressSyncScheduler
import com.yash.futureyou.presentation.viewmodel.PlayViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeout
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException

private class FakeProgressDao : ProgressDao {
    private val learn = MutableStateFlow<List<LearnProgressEntity>>(emptyList())
    private val play = MutableStateFlow<List<PlayLevelProgressEntity>>(emptyList())
    private val userStates = MutableStateFlow<Map<String, PlayUserStateEntity>>(emptyMap())
    private val pending = MutableStateFlow<Map<String, PendingPlayScoreEntity>>(emptyMap())
    private val daily = MutableStateFlow<Map<Pair<String, Long>, DailyActivityEntity>>(emptyMap())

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

    override suspend fun deleteLearnProgressForScope(userScope: String) {
        learn.value = learn.value.filterNot { it.userScope == userScope }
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

    override suspend fun deletePlayLevelProgressForScope(userScope: String) {
        play.value = play.value.filterNot { it.userScope == userScope }
    }

    override fun observePlayUserState(userScope: String): Flow<PlayUserStateEntity?> =
        userStates.map { it[userScope] }

    override suspend fun getPlayUserStateOnce(userScope: String): PlayUserStateEntity? =
        userStates.value[userScope]

    override suspend fun upsertPlayUserState(state: PlayUserStateEntity) {
        userStates.value = userStates.value + (state.userScope to state)
    }

    override suspend fun deletePlayUserStateForScope(userScope: String) {
        userStates.value = userStates.value - userScope
    }

    override suspend fun getPendingScores(userScope: String): List<PendingPlayScoreEntity> =
        pending.value.values.filter {
            it.userScope == userScope && !it.synced && it.syncState == PendingPlayScoreEntity.SYNC_STATE_PENDING
        }

    override fun observePendingScoreCount(userScope: String): Flow<Int> =
        pending.map { map ->
            map.values.count {
                it.userScope == userScope && !it.synced && it.syncState == PendingPlayScoreEntity.SYNC_STATE_PENDING
            }
        }

    override suspend fun getConflictScores(userScope: String): List<PendingPlayScoreEntity> =
        pending.value.values.filter {
            it.userScope == userScope && !it.synced && it.syncState == PendingPlayScoreEntity.SYNC_STATE_CONFLICT_FAILED
        }

    override fun observeConflictScores(userScope: String): Flow<List<PendingPlayScoreEntity>> =
        pending.map { map ->
            map.values.filter {
                it.userScope == userScope && !it.synced && it.syncState == PendingPlayScoreEntity.SYNC_STATE_CONFLICT_FAILED
            }
        }

    override fun observeConflictScoreCount(userScope: String): Flow<Int> =
        pending.map { map ->
            map.values.count {
                it.userScope == userScope && !it.synced && it.syncState == PendingPlayScoreEntity.SYNC_STATE_CONFLICT_FAILED
            }
        }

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
            pending.value = pending.value + (
                sessionId to existing.copy(
                    synced = true,
                    syncState = PendingPlayScoreEntity.SYNC_STATE_SYNCED,
                    lastError = null
                )
            )
        }
    }

    override suspend fun pruneSyncedScores(olderThanMs: Long) {
        pending.value = pending.value.filterValues { !(it.synced && it.createdAtEpochMs < olderThanMs) }
    }

    override fun observeDailyActivity(userScope: String): Flow<List<DailyActivityEntity>> =
        daily.map { map ->
            map.values.filter { it.userScope == userScope }.sortedBy { it.epochDay }
        }

    override suspend fun getDailyActivityOnce(userScope: String): List<DailyActivityEntity> =
        daily.value.values.filter { it.userScope == userScope }.sortedBy { it.epochDay }

    override suspend fun upsertDailyActivity(rows: List<DailyActivityEntity>) {
        val next = daily.value.toMutableMap()
        rows.forEach { next[it.userScope to it.epochDay] = it }
        daily.value = next
    }

    override suspend fun upsertDailyActivityItem(row: DailyActivityEntity) {
        upsertDailyActivity(listOf(row))
    }

    override suspend fun insertDailyActivityIfAbsent(row: DailyActivityEntity): Long {
        val key = row.userScope to row.epochDay
        if (daily.value.containsKey(key)) return -1L
        daily.value = daily.value + (key to row)
        return 1L
    }

    override suspend fun incrementDailyActivity(
        userScope: String,
        epochDay: Long,
        xpDelta: Int,
        levelsDelta: Int,
        minutesDelta: Int,
        sessionsDelta: Int,
        updatedAtEpochMs: Long
    ): Int {
        val key = userScope to epochDay
        val existing = daily.value[key] ?: return 0
        daily.value = daily.value + (
            key to existing.copy(
                xpEarned = existing.xpEarned + xpDelta,
                levelsCompleted = existing.levelsCompleted + levelsDelta,
                practiceMinutes = existing.practiceMinutes + minutesDelta,
                practiceSessions = existing.practiceSessions + sessionsDelta,
                updatedAtEpochMs = updatedAtEpochMs
            )
        )
        return 1
    }

    override suspend fun deleteDailyActivityForScope(userScope: String) {
        daily.value = daily.value.filterKeys { it.first != userScope }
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

@OptIn(ExperimentalCoroutinesApi::class)
class PlayScoreSyncTest {

    companion object {
        private lateinit var mainTestDispatcher: kotlinx.coroutines.test.TestDispatcher

        @JvmStatic
        @BeforeClass
        fun setUpMainDispatcher() {
            mainTestDispatcher = UnconfinedTestDispatcher()
            Dispatchers.setMain(mainTestDispatcher)
        }

        @JvmStatic
        @AfterClass
        fun tearDownMainDispatcher() {
            Dispatchers.resetMain()
        }
    }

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
        assertEquals(
            ListenableWorker.Result.retry(),
            ProgressSyncWorker.classifyWorkerResult(false, ProgressSyncStatus.OFFLINE_RETRY, 0)
        )
        assertEquals(
            ListenableWorker.Result.failure(),
            ProgressSyncWorker.classifyWorkerResult(false, ProgressSyncStatus.AUTH_REQUIRED, 0)
        )
        assertEquals(
            ListenableWorker.Result.success(),
            ProgressSyncWorker.classifyWorkerResult(false, ProgressSyncStatus.CONFLICT_FAILED, 0)
        )
        assertEquals(
            ListenableWorker.Result.failure(),
            ProgressSyncWorker.classifyWorkerResult(false, ProgressSyncStatus.OFFLINE_RETRY, ProgressSyncWorker.MAX_AUTO_RETRY_ATTEMPTS)
        )
    }

    @Test
    fun transientFailureRetriesAndRecoversWithoutDuplicateXp() = runTest {
        val dao = FakeProgressDao()
        val sessionFlow = MutableStateFlow(
            AuthSessionState(
                accessToken = "jwt",
                refreshToken = "refresh",
                expiresAtEpochMs = Long.MAX_VALUE,
                userId = "user-transient",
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

        var postCalls = 0
        val api = buildTestApi { req ->
            when {
                req.url.encodedPath == "/api/play/score" && req.method == "POST" -> {
                    postCalls += 1
                    if (postCalls <= 2) {
                        jsonResponse(req, 503, """{"error":"temporarily unavailable"}""")
                    } else {
                        jsonResponse(req, 200, """{"ok":true,"scoreVerified":false,"xpVerified":false,"rewardXp":40,"entry":{"userId":"user-transient","score":80,"stars":3,"xp":40}}""")
                    }
                }
                req.url.encodedPath == "/api/play/rewards/summary" ->
                    jsonResponse(req, 200, """{"userId":"user-transient","serverDerivedXp":40,"verifiedXp":0,"entriesCount":1}""")
                else -> jsonResponse(req, 200, """{}""")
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

        val first = repo.recordPlayLevelResult(
            levelId = "level-calm-grounded",
            score = 80,
            sessionId = "sess-transient-1",
            nowEpochMs = 1_735_689_600_000L
        )
        assertFalse(first.scoreSynced)
        assertEquals(40, first.xpEarned)
        assertEquals(1, dao.getPendingScores("user-transient").size)
        assertEquals(1, dao.getPendingScores("user-transient").single().attempts)

        // Still 503 on first retry -> stays PENDING in OFFLINE_RETRY
        assertFalse(repo.syncAllPending())
        assertEquals(ProgressSyncStatus.OFFLINE_RETRY, repo.syncStatus.value)
        assertEquals(1, dao.getPendingScores("user-transient").size)
        assertEquals(2, dao.getPendingScores("user-transient").single().attempts)

        // Recovers on next retry -> SYNCED, zero pending/conflicts, XP still 40 (no double award)
        assertTrue(repo.syncAllPending())
        assertEquals(ProgressSyncStatus.SYNCED, repo.syncStatus.value)
        assertEquals(0, dao.getPendingScores("user-transient").size)
        assertEquals(0, dao.getConflictScores("user-transient").size)
        assertEquals(40, dao.getPlayUserStateOnce("user-transient")?.xp)
    }

    @Test
    fun permanent409QuarantinesWithoutInfiniteRetryOrSessionRegeneration() = runTest {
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

        val postSessionIds = mutableListOf<String>()
        val api = buildTestApi { req ->
            when {
                req.url.encodedPath == "/api/play/score" && req.method == "POST" -> {
                    val buf = okio.Buffer()
                    req.body?.writeTo(buf)
                    postSessionIds.add(buf.readUtf8())
                    jsonResponse(req, 409, """{"error":"Session ID already belongs to a different level"}""")
                }
                req.url.encodedPath == "/api/play/rewards/summary" ->
                    jsonResponse(req, 200, """{"userId":"${sessionFlow.value.userId}","serverDerivedXp":0,"verifiedXp":0,"entriesCount":0}""")
                else -> jsonResponse(req, 200, """{}""")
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

        val result = repo.recordPlayLevelResult(
            levelId = "level-calm-grounded",
            score = 84,
            sessionId = "reused-session-id",
            nowEpochMs = 1_735_689_600_000L
        )
        assertFalse(result.scoreSynced)
        assertEquals(ProgressSyncStatus.CONFLICT_FAILED, repo.syncStatus.value)
        assertEquals(0, dao.getPendingScores("user-a").size)
        val quarantined = dao.getConflictScores("user-a")
        assertEquals(1, quarantined.size)
        assertEquals("reused-session-id", quarantined.single().sessionId)
        assertEquals(PendingPlayScoreEntity.SYNC_STATE_CONFLICT_FAILED, quarantined.single().syncState)
        assertFalse(quarantined.single().synced)
        assertTrue(quarantined.single().lastError?.contains("409") == true)
        assertTrue(quarantined.single().lastError?.contains("different level") == true)

        // Running syncAllPending again must NOT resubmit or regenerate sessionId
        val callsBefore = postSessionIds.size
        assertFalse(repo.syncAllPending())
        assertEquals(callsBefore, postSessionIds.size)
        assertEquals(ProgressSyncStatus.CONFLICT_FAILED, repo.syncStatus.value)
        assertEquals(ListenableWorker.Result.success(), ProgressSyncWorker.classifyWorkerResult(false, repo.syncStatus.value, 0))
        assertEquals(40, dao.getPlayUserStateOnce("user-a")?.xp)

        // Account switching & logout isolation: user-b and logged-out scope never see user-a conflicts
        sessionFlow.value = AuthSessionState(accessToken = "jwt-b", refreshToken = "r", expiresAtEpochMs = Long.MAX_VALUE, userId = "user-b")
        assertEquals(0, repo.conflictScoreCount.first())
        assertEquals(0, dao.getConflictScores("user-b").size)

        sessionFlow.value = AuthSessionState() // logged out -> LOCAL_SCOPE
        assertEquals(0, repo.conflictScoreCount.first())
        assertEquals(0, dao.getConflictScores(ProgressSyncRepository.LOCAL_SCOPE).size)

        // Signing back in as user-a restores user-a's conflict record
        sessionFlow.value = AuthSessionState(accessToken = "jwt-a", refreshToken = "r", expiresAtEpochMs = Long.MAX_VALUE, userId = "user-a")
        assertEquals(1, repo.conflictScoreCount.first())
    }

    @Test
    fun authExpiryStopsWorkerRetryAndViewModelDistinguishesPendingConflictSynced() = runTest(mainTestDispatcher) {
        val store = ViewModelStore()
        try {
            val dao = FakeProgressDao()
            val sessionFlow = MutableStateFlow(
                AuthSessionState(
                    accessToken = "jwt",
                    refreshToken = "refresh",
                    expiresAtEpochMs = Long.MAX_VALUE,
                    userId = "user-vm",
                    displayName = "Alice"
                )
            )
            var failAuth = true
            var serverMode = "auth_fail"
            val auth = object : AuthSessionProvider {
                override val sessionState = sessionFlow
                override val endpointMode = MutableStateFlow(EndpointMode.DEFAULT)
                override suspend fun getValidAccessToken(forceRefresh: Boolean): String {
                    if (failAuth && forceRefresh) throw AuthExpiredException("Expired")
                    return "jwt"
                }
                override suspend fun signIn(email: String, password: String) = Result.success(sessionFlow.value)
                override suspend fun signInWithGoogleIdToken(idToken: String, rawNonce: String) = Result.success(sessionFlow.value)
                override suspend fun signOut() { sessionFlow.value = AuthSessionState() }
                override suspend fun setEndpointMode(mode: EndpointMode) {}
                override fun getActiveBaseUrl() = "https://api.example.test/"
            }
            val api = buildTestApi { req ->
                when {
                    req.url.encodedPath == "/api/play/score" && req.method == "POST" -> when (serverMode) {
                        "auth_fail" -> jsonResponse(req, 401, """{"error":"unauthorized"}""")
                        "transient" -> jsonResponse(req, 503, """{"error":"busy"}""")
                        "conflict" -> jsonResponse(req, 409, """{"error":"Session ID already belongs to a different level"}""")
                        else -> jsonResponse(req, 200, """{"ok":true,"scoreVerified":false,"xpVerified":false,"rewardXp":40,"entry":{"userId":"user-vm","score":80,"stars":3,"xp":40}}""")
                    }
                    req.url.encodedPath == "/api/play/rewards/summary" ->
                        jsonResponse(req, 200, """{"userId":"user-vm","serverDerivedXp":40,"verifiedXp":0,"entriesCount":1}""")
                    else -> jsonResponse(req, 200, """{}""")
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
            val vm = PlayViewModel(repo, auth)
            store.put("vm", vm)
            backgroundScope.launch(mainTestDispatcher) { vm.pendingScoreCount.collect {} }
            backgroundScope.launch(mainTestDispatcher) { vm.conflictScoreCount.collect {} }

            // Expired 401 keeps pending item without infinite worker loop
            repo.recordPlayLevelResult("level-calm-grounded", 80, sessionId = "sess-auth-1")
            assertEquals(ProgressSyncStatus.AUTH_REQUIRED, vm.syncStatus.value)
            assertEquals(1, repo.pendingScoreCount.first())
            assertEquals(0, repo.conflictScoreCount.first())
            assertTrue(vm.lastSyncMessage.value?.contains("Sign in") == true)
            assertEquals(
                ListenableWorker.Result.failure(),
                ProgressSyncWorker.classifyWorkerResult(false, vm.syncStatus.value, 0)
            )

            // Re-authed + transient 503 moves to OFFLINE_RETRY while pending remains 1
            failAuth = false
            serverMode = "transient"
            assertFalse(repo.syncAllPending())
            assertEquals(ProgressSyncStatus.OFFLINE_RETRY, vm.syncStatus.value)
            assertEquals(1, repo.pendingScoreCount.first())
            assertEquals(0, repo.conflictScoreCount.first())

            // Success clears pending cleanly to SYNCED
            serverMode = "ok"
            assertTrue(repo.syncAllPending())
            assertEquals(ProgressSyncStatus.SYNCED, vm.syncStatus.value)
            assertEquals(0, repo.pendingScoreCount.first())
            assertEquals(0, repo.conflictScoreCount.first())

            // Subsequent permanent 409 surfaces CONFLICT_FAILED distinctly from PENDING_SYNC and SYNCED
            serverMode = "conflict"
            repo.recordPlayLevelResult("level-build-confidence", 82, sessionId = "sess-conflict-vm")
            assertEquals(ProgressSyncStatus.CONFLICT_FAILED, vm.syncStatus.value)
            assertEquals(0, repo.pendingScoreCount.first())
            assertEquals(1, repo.conflictScoreCount.first())
            assertTrue(vm.lastSyncMessage.value?.contains("409") == true)
        } finally {
            store.clear()
        }
    }

    @Test
    fun localScopeProgressMergesIntoFirstSignedInAccountAndDoesNotLeakToSecondAccount() = runTest {
        val dao = FakeProgressDao()
        val sessionFlow = MutableStateFlow(AuthSessionState())
        val auth = object : AuthSessionProvider {
            override val sessionState = sessionFlow
            override val endpointMode = MutableStateFlow(EndpointMode.DEFAULT)
            override suspend fun getValidAccessToken(forceRefresh: Boolean): String = "jwt"
            override suspend fun signIn(email: String, password: String) = Result.success(sessionFlow.value)
            override suspend fun signInWithGoogleIdToken(idToken: String, rawNonce: String) = Result.success(sessionFlow.value)
            override suspend fun signOut() { sessionFlow.value = AuthSessionState() }
            override suspend fun setEndpointMode(mode: EndpointMode) {}
            override fun getActiveBaseUrl() = "https://api.example.test/"
        }
        val api = buildTestApi { req ->
            jsonResponse(
                req,
                200,
                """{"alreadyClaimed":false,"rewardXp":40,"score":82,"stars":3,"xp":40,"scoreVerified":false,"xpVerified":false}"""
            )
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

        // 1. Practice offline while signed out (writes under LOCAL_SCOPE).
        repo.saveLessonCardPosition("eye-contact-body-language", 5)
        repo.recordPlayLevelResult("level-calm-grounded", 82, sessionId = "offline-user-a-1")
        assertEquals(1, dao.getLearnProgressOnce(ProgressSyncRepository.LOCAL_SCOPE).size)
        assertEquals(1, dao.getPlayLevelProgressOnce(ProgressSyncRepository.LOCAL_SCOPE).size)
        assertTrue((dao.getPlayUserStateOnce(ProgressSyncRepository.LOCAL_SCOPE)?.xp ?: 0) > 0)

        // 2. Sign in as user-a -> LOCAL_SCOPE merges into user-a and is cleared.
        sessionFlow.value = AuthSessionState(
            accessToken = "jwt-a",
            refreshToken = "r-a",
            expiresAtEpochMs = Long.MAX_VALUE,
            userId = "user-a",
            displayName = "Alice"
        )
        assertTrue(repo.syncAllPending())
        assertEquals(1, dao.getLearnProgressOnce("user-a").size)
        assertEquals(1, dao.getPlayLevelProgressOnce("user-a").size)
        assertTrue((dao.getPlayUserStateOnce("user-a")?.xp ?: 0) > 0)
        assertTrue(dao.getLearnProgressOnce(ProgressSyncRepository.LOCAL_SCOPE).isEmpty())
        assertTrue(dao.getPlayLevelProgressOnce(ProgressSyncRepository.LOCAL_SCOPE).isEmpty())
        assertEquals(null, dao.getPlayUserStateOnce(ProgressSyncRepository.LOCAL_SCOPE))

        // 3. Sign out and sign in as user-b -> user-b must NOT inherit user-a's offline progress.
        sessionFlow.value = AuthSessionState()
        sessionFlow.value = AuthSessionState(
            accessToken = "jwt-b",
            refreshToken = "r-b",
            expiresAtEpochMs = Long.MAX_VALUE,
            userId = "user-b",
            displayName = "Bob"
        )
        assertTrue(repo.syncAllPending())
        assertTrue(dao.getLearnProgressOnce("user-b").isEmpty())
        assertTrue(dao.getPlayLevelProgressOnce("user-b").isEmpty())
        assertEquals(null, dao.getPlayUserStateOnce("user-b"))
    }

    @Test
    fun learnProgressKeepsLegacyAliasAndCompletionOffline() = runTest {
        val dao = FakeProgressDao()
        val sessionFlow = MutableStateFlow(AuthSessionState())
        val auth = object : AuthSessionProvider {
            override val sessionState = sessionFlow
            override val endpointMode = MutableStateFlow(EndpointMode.DEFAULT)
            override suspend fun getValidAccessToken(forceRefresh: Boolean): String = error("No network expected")
            override suspend fun signIn(email: String, password: String) =
                Result.failure<AuthSessionState>(IllegalStateException("No network expected"))
            override suspend fun signInWithGoogleIdToken(idToken: String, rawNonce: String) =
                Result.failure<AuthSessionState>(IllegalStateException("No network expected"))
            override suspend fun signOut() {}
            override suspend fun setEndpointMode(mode: EndpointMode) {}
            override fun getActiveBaseUrl() = "https://offline.invalid/"
        }
        val repo = ProgressSyncRepository(
            progressDao = dao,
            apiService = buildTestApi { error("No network expected") },
            supabaseProgressApi = EmptySupabaseProgressApi(),
            authSessionProvider = auth,
            syncScheduler = null,
            supabaseUrl = "",
            supabaseAnonKey = ""
        )

        repo.saveLessonCardPosition("storytelling-with-car", 5)
        val inProgress = dao.getLearnProgressOnce(ProgressSyncRepository.LOCAL_SCOPE).single()
        assertEquals("storytelling-car", inProgress.lessonId)
        assertEquals(5, inProgress.currentCardIndex)
        assertFalse(inProgress.done)
        assertFalse(inProgress.pendingSync)

        repo.markLessonCompleted("storytelling-car")
        val completed = dao.getLearnProgressOnce(ProgressSyncRepository.LOCAL_SCOPE).single()
        assertTrue(completed.done)
        assertEquals(0, completed.currentCardIndex)
        assertTrue(completed.completedAt != null)

        repo.saveLessonCardPosition("storytelling-with-car", 2)
        val retainedCompletion = dao.getLearnProgressOnce(ProgressSyncRepository.LOCAL_SCOPE).single()
        assertTrue(retainedCompletion.done)
        assertEquals(0, retainedCompletion.currentCardIndex)
    }
}
