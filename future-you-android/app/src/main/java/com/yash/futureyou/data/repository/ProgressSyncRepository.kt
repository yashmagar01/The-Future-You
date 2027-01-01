package com.yash.futureyou.data.repository

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.yash.futureyou.BuildConfig
import com.yash.futureyou.data.learn.FlashLessonsData
import com.yash.futureyou.data.learn.LearnLessonProgress
import com.yash.futureyou.data.local.dao.ProgressDao
import com.yash.futureyou.data.local.entity.DailyActivityEntity
import com.yash.futureyou.data.local.entity.LearnProgressEntity
import com.yash.futureyou.data.local.entity.PendingPlayScoreEntity
import com.yash.futureyou.data.local.entity.PlayLevelProgressEntity
import com.yash.futureyou.data.local.entity.PlayUserStateEntity
import com.yash.futureyou.data.play.LeaderboardEntry
import com.yash.futureyou.data.play.LevelProgress
import com.yash.futureyou.data.play.LevelResult
import com.yash.futureyou.data.play.LevelStatus
import com.yash.futureyou.data.play.PlayLevelsData
import com.yash.futureyou.data.play.PlayScoring
import com.yash.futureyou.data.play.PlayUserState
import com.yash.futureyou.data.play.ScoreBreakdown
import com.yash.futureyou.data.remote.AuthExpiredException
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.remote.FutureYouApiService
import com.yash.futureyou.data.remote.PlayScoreRequest
import com.yash.futureyou.data.remote.ServerRewardSummaryDto
import com.yash.futureyou.data.remote.RemoteLearnProgressDto
import com.yash.futureyou.data.remote.RemotePlayLevelProgressDto
import com.yash.futureyou.data.remote.RemotePlayUserStateDto
import com.yash.futureyou.data.remote.SupabaseProgressApi
import com.yash.futureyou.domain.util.ActivityCalendar
import com.yash.futureyou.domain.util.DailyActivity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

enum class ProgressSyncStatus {
    LOCAL_ONLY,
    PENDING_SYNC,
    SYNCING,
    SYNCED,
    AUTH_REQUIRED,
    OFFLINE_RETRY,
    CONFLICT_FAILED
}

internal enum class ScoreUploadOutcome {
    SYNCED,
    TRANSIENT_RETRY,
    CONFLICT_PERMANENT
}

internal enum class HttpRetryClass {
    SUCCESS,
    AUTH_EXPIRED,
    TRANSIENT_RETRY,
    CONFLICT_PERMANENT
}

enum class ServerRewardSummaryStatus {
    IDLE,
    LOADED,
    UNAVAILABLE,
    ERROR
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class ProgressSyncRepository internal constructor(
    private val progressDao: ProgressDao,
    private val apiService: FutureYouApiService,
    private val supabaseProgressApi: SupabaseProgressApi,
    private val authSessionProvider: AuthSessionProvider,
    private val syncScheduler: ProgressSyncScheduler?,
    private val supabaseUrl: String = BuildConfig.SUPABASE_URL,
    private val supabaseAnonKey: String = BuildConfig.SUPABASE_ANON_KEY
) {
    @Inject
    constructor(
        progressDao: ProgressDao,
        apiService: FutureYouApiService,
        supabaseProgressApi: SupabaseProgressApi,
        authSessionProvider: AuthSessionProvider,
        syncScheduler: ProgressSyncScheduler
    ) : this(
        progressDao = progressDao,
        apiService = apiService,
        supabaseProgressApi = supabaseProgressApi,
        authSessionProvider = authSessionProvider,
        syncScheduler = syncScheduler,
        supabaseUrl = BuildConfig.SUPABASE_URL,
        supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY
    )

    private val gson = Gson()
    private val stringListType = object : TypeToken<List<String>>() {}.type
    private val stringMapType = object : TypeToken<Map<String, String>>() {}.type
    private val intMapType = object : TypeToken<Map<String, Int>>() {}.type
    private val syncMutex = Mutex()

    private val _syncStatus = MutableStateFlow(ProgressSyncStatus.LOCAL_ONLY)
    val syncStatus: StateFlow<ProgressSyncStatus> = _syncStatus

    private val _lastSyncMessage = MutableStateFlow<String?>(null)
    val lastSyncMessage: StateFlow<String?> = _lastSyncMessage

    private val _serverRewardSummary = MutableStateFlow<ServerRewardSummaryDto?>(null)
    val serverRewardSummary: StateFlow<ServerRewardSummaryDto?> = _serverRewardSummary

    private val _serverSummaryStatus = MutableStateFlow(ServerRewardSummaryStatus.IDLE)
    val serverSummaryStatus: StateFlow<ServerRewardSummaryStatus> = _serverSummaryStatus

    @Volatile
    private var serverSummaryOwnerScope: String? = null

    val activeScope: Flow<String> = authSessionProvider.sessionState
        .map { state -> if (state.isSignedIn && !state.userId.isNullOrBlank()) state.userId else LOCAL_SCOPE }
        .distinctUntilChanged()
        .onEach { nextScope ->
            if (serverSummaryOwnerScope != nextScope) {
                serverSummaryOwnerScope = nextScope
                _serverRewardSummary.value = null
                _serverSummaryStatus.value = ServerRewardSummaryStatus.IDLE
            }
        }

    val learnProgress: Flow<Map<String, LearnLessonProgress>> = activeScope.flatMapLatest { scope ->
        progressDao.observeLearnProgress(scope).map { entities ->
            entities.associate { it.lessonId to it.toDomain() }
        }
    }

    val playLevelProgress: Flow<Map<String, LevelProgress>> = activeScope.flatMapLatest { scope ->
        progressDao.observePlayLevelProgress(scope).map { entities ->
            entities.associate { it.levelId to it.toDomain() }
        }
    }

    val playUserState: Flow<PlayUserState> = activeScope.flatMapLatest { scope ->
        progressDao.observePlayUserState(scope).map { entity ->
            entity?.toDomain() ?: PlayUserState()
        }
    }

    val dailyActivity: Flow<Map<Long, DailyActivity>> = activeScope.flatMapLatest { scope ->
        progressDao.observeDailyActivity(scope).map { rows ->
            rows.associate { it.epochDay to it.toDomain() }
        }
    }

    val pendingScoreCount: Flow<Int> = activeScope.flatMapLatest { scope ->
        progressDao.observePendingScoreCount(scope)
    }

    val conflictScores: Flow<List<PendingPlayScoreEntity>> = activeScope.flatMapLatest { scope ->
        progressDao.observeConflictScores(scope)
    }

    val conflictScoreCount: Flow<Int> = activeScope.flatMapLatest { scope ->
        progressDao.observeConflictScoreCount(scope)
    }

    val xpTrustBreakdown: Flow<PlayScoring.XpTrustBreakdown> = combine(
        activeScope,
        playUserState,
        pendingScoreCount,
        serverRewardSummary,
        serverSummaryStatus
    ) { scope, userState, pendingCount, summary, status ->
        val pendingItems = progressDao.getPendingScores(scope).map { it.sessionId to it.xp }
        val scopedSummary = summary?.takeIf { it.userId == scope }
        val effectiveStatus = when {
            scope == LOCAL_SCOPE -> PlayScoring.ServerSummaryStatus.IDLE
            summary != null && summary.userId != scope -> PlayScoring.ServerSummaryStatus.IDLE
            status == ServerRewardSummaryStatus.LOADED -> PlayScoring.ServerSummaryStatus.LOADED
            status == ServerRewardSummaryStatus.UNAVAILABLE -> PlayScoring.ServerSummaryStatus.UNAVAILABLE
            status == ServerRewardSummaryStatus.ERROR -> PlayScoring.ServerSummaryStatus.ERROR
            else -> PlayScoring.ServerSummaryStatus.IDLE
        }
        PlayScoring.computeXpTrustBreakdown(
            userState = userState,
            pendingSubmissions = if (pendingItems.isNotEmpty()) pendingItems else List(pendingCount) { "pending-$it" to 0 },
            serverDerivedXp = scopedSummary?.serverDerivedXp,
            verifiedXp = scopedSummary?.verifiedXp ?: 0,
            serverSummaryStatus = effectiveStatus
        )
    }

    private suspend fun currentScope(): String {
        val session = authSessionProvider.sessionState.first()
        return if (session.isSignedIn && !session.userId.isNullOrBlank()) session.userId else LOCAL_SCOPE
    }

    suspend fun saveLessonCardPosition(rawLessonId: String, cardIndex: Int) {
        val lessonId = FlashLessonsData.canonicalId(rawLessonId)
        val scope = currentScope()
        val existing = progressDao.getLearnProgressOnce(scope).firstOrNull { it.lessonId == lessonId }
        if (existing?.done == true) return
        val now = System.currentTimeMillis()
        progressDao.upsertLearnProgressItem(
            LearnProgressEntity(
                userScope = scope,
                lessonId = lessonId,
                done = false,
                stars = existing?.stars ?: 0,
                xp = existing?.xp ?: 0,
                currentCardIndex = cardIndex.coerceAtLeast(0),
                completedAt = null,
                updatedAtEpochMs = now,
                pendingSync = scope != LOCAL_SCOPE
            )
        )
        if (scope != LOCAL_SCOPE) {
            _syncStatus.value = ProgressSyncStatus.PENDING_SYNC
            syncScheduler?.scheduleSync()
        } else {
            _syncStatus.value = ProgressSyncStatus.LOCAL_ONLY
        }
    }

    suspend fun markLessonCompleted(rawLessonId: String, stars: Int = 3, xp: Int = 0) {
        val lessonId = FlashLessonsData.canonicalId(rawLessonId)
        val scope = currentScope()
        val existing = progressDao.getLearnProgressOnce(scope).firstOrNull { it.lessonId == lessonId }
        val wasDone = existing?.done == true
        val now = System.currentTimeMillis()
        val completedAt = existing?.completedAt ?: PlayScoring.isoTimestamp(now)
        progressDao.upsertLearnProgressItem(
            LearnProgressEntity(
                userScope = scope,
                lessonId = lessonId,
                done = true,
                stars = maxOf(existing?.stars ?: 0, stars.coerceIn(0, 3)),
                xp = maxOf(existing?.xp ?: 0, xp.coerceAtLeast(0)),
                currentCardIndex = 0,
                completedAt = completedAt,
                updatedAtEpochMs = now,
                pendingSync = scope != LOCAL_SCOPE
            )
        )
        if (!wasDone) {
            addDailyActivity(
                scope = scope,
                epochDay = ActivityCalendar.todayEpochDay(now),
                xpEarned = xp.coerceAtLeast(0),
                practiceSessions = 1,
                nowMs = now
            )
        }
        if (scope != LOCAL_SCOPE) {
            _syncStatus.value = ProgressSyncStatus.PENDING_SYNC
            syncScheduler?.scheduleSync()
        } else {
            _syncStatus.value = ProgressSyncStatus.LOCAL_ONLY
        }
    }

    suspend fun recordPlayLevelResult(
        levelId: String,
        score: Int,
        sessionId: String,
        breakdown: ScoreBreakdown? = null,
        nowEpochMs: Long = System.currentTimeMillis()
    ): LevelResult {
        val session = authSessionProvider.sessionState.first()
        val isSignedIn = session.isSignedIn && !session.userId.isNullOrBlank()
        val scope = if (isSignedIn) session.userId!! else LOCAL_SCOPE

        val currentProgress = progressDao.getPlayLevelProgressOnce(scope)
            .associate { it.levelId to it.toDomain() }
        val currentUserState = progressDao.getPlayUserStateOnce(scope)?.toDomain() ?: PlayUserState()

        val transition = PlayScoring.applyLevelResult(
            currentProgress = currentProgress,
            currentUserState = currentUserState,
            levelId = levelId,
            rawScore = score,
            sessionId = sessionId,
            breakdown = breakdown,
            nowEpochMs = nowEpochMs
        )

        if (!transition.result.alreadyClaimed) {
            val updatedLevel = transition.nextProgress.getValue(levelId)
            progressDao.upsertPlayLevelProgressItem(
                updatedLevel.toEntity(
                    userScope = scope,
                    levelId = levelId,
                    updatedAtEpochMs = nowEpochMs,
                    pendingSync = isSignedIn
                )
            )
            progressDao.upsertPlayUserState(
                transition.nextUserState.toEntity(
                    userScope = scope,
                    pendingSync = isSignedIn
                )
            )

            addDailyActivity(
                scope = scope,
                epochDay = ActivityCalendar.todayEpochDay(nowEpochMs),
                xpEarned = transition.result.xpEarned,
                levelsCompleted = if (transition.result.cleared) 1 else 0,
                practiceSessions = 1,
                nowMs = nowEpochMs
            )

            // Queue score upload for the backend leaderboard (idempotent via sessionId PK).
            val safeDisplayName = session.displayName
                ?.trim()
                ?.takeIf { it.isNotEmpty() && !it.contains("@") }
            val pendingScore = PendingPlayScoreEntity(
                sessionId = sessionId,
                userScope = scope,
                levelId = levelId,
                levelNumber = transition.result.level.level,
                score = transition.result.score,
                stars = transition.result.stars,
                xp = transition.result.level.xpReward,
                displayName = safeDisplayName,
                attempts = 0,
                createdAtEpochMs = nowEpochMs,
                synced = false
            )
            progressDao.insertPendingScore(pendingScore)

            val signedInUserId = session.userId
            if (isSignedIn && !signedInUserId.isNullOrBlank()) {
                val uploadOutcome = try {
                    tryUploadSingleScore(pendingScore, signedInUserId)
                } catch (_: AuthExpiredException) {
                    _syncStatus.value = ProgressSyncStatus.AUTH_REQUIRED
                    _lastSyncMessage.value = "Sign in again to sync progress."
                    return transition.result
                }
                when (uploadOutcome) {
                    ScoreUploadOutcome.SYNCED -> {
                        syncScheduler?.scheduleSync()
                        return transition.result.copy(scoreSynced = true)
                    }
                    ScoreUploadOutcome.CONFLICT_PERMANENT -> {
                        val latestConflict = progressDao.getConflictScores(signedInUserId).lastOrNull()
                        _syncStatus.value = ProgressSyncStatus.CONFLICT_FAILED
                        _lastSyncMessage.value = latestConflict?.lastError ?: "Score submission conflict preserved locally."
                        syncScheduler?.scheduleSync()
                    }
                    ScoreUploadOutcome.TRANSIENT_RETRY -> {
                        _syncStatus.value = ProgressSyncStatus.PENDING_SYNC
                        syncScheduler?.scheduleSync()
                    }
                }
            } else {
                _syncStatus.value = ProgressSyncStatus.LOCAL_ONLY
            }
        }
        return transition.result
    }

    suspend fun fetchLeaderboard(levelId: String): Result<List<LeaderboardEntry>> {
        val session = authSessionProvider.sessionState.first()
        if (!session.isSignedIn) {
            return Result.failure(AuthExpiredException("Sign in to view the community leaderboard."))
        }
        return runCatching {
            val response = executeWithAuthRefresh { bearer ->
                apiService.getLeaderboard(bearer, levelId)
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("Leaderboard unavailable (${response.code()}).")
            }
            response.body()?.entries.orEmpty()
                .filter { it.demo != true && !it.user_id.startsWith("demo-") }
                .map { dto ->
                    LeaderboardEntry(
                        userId = dto.user_id,
                        name = dto.name?.takeIf { it.isNotBlank() && !it.contains("@") } ?: "Member",
                        score = dto.score,
                        stars = dto.stars,
                        xp = dto.xp,
                        recordedAt = dto.recorded_at
                    )
                }
        }
    }

    /**
     * Merges any progress earned while signed out ("local") into the signed-in Supabase UUID scope,
     * then pulls and merges remote Supabase progress so neither device loses progress.
     */
    suspend fun syncAfterSignInOrRefresh(): Boolean = syncMutex.withLock {
        val session = authSessionProvider.sessionState.first()
        val userId = session.userId?.takeIf { session.isSignedIn && it.isNotBlank() }
        if (userId == null) {
            _syncStatus.value = ProgressSyncStatus.LOCAL_ONLY
            return false
        }
        _syncStatus.value = ProgressSyncStatus.SYNCING
        mergeLocalScopeIntoUser(userId)
        val ok = performSyncLocked(userId)
        return ok
    }

    suspend fun syncAllPending(): Boolean = syncMutex.withLock {
        val session = authSessionProvider.sessionState.first()
        val userId = session.userId?.takeIf { session.isSignedIn && it.isNotBlank() }
        if (userId == null) {
            _syncStatus.value = ProgressSyncStatus.LOCAL_ONLY
            return true
        }
        _syncStatus.value = ProgressSyncStatus.SYNCING
        mergeLocalScopeIntoUser(userId)
        return performSyncLocked(userId)
    }

    private suspend fun mergeLocalScopeIntoUser(userId: String) {
        val now = System.currentTimeMillis()
        // Merge Learn progress
        val localLearn = progressDao.getLearnProgressOnce(LOCAL_SCOPE).associate { it.lessonId to it.toDomain() }
        if (localLearn.isNotEmpty()) {
            val userLearn = progressDao.getLearnProgressOnce(userId).associate { it.lessonId to it.toDomain() }
            val merged = ProgressMerger.mergeLearnMaps(userLearn, localLearn)
            progressDao.upsertLearnProgress(
                merged.values.map { it.copy(pendingSync = true).toEntity(userId, now) }
            )
            // Clear migrated LOCAL_SCOPE rows so a later account signing in cannot inherit them.
            progressDao.deleteLearnProgressForScope(LOCAL_SCOPE)
        }

        // Merge Play level progress
        val localPlay = progressDao.getPlayLevelProgressOnce(LOCAL_SCOPE).associate { it.levelId to it.toDomain() }
        if (localPlay.isNotEmpty()) {
            val userPlay = progressDao.getPlayLevelProgressOnce(userId).associate { it.levelId to it.toDomain() }
            val merged = ProgressMerger.mergePlayProgressMaps(userPlay, localPlay)
            progressDao.upsertPlayLevelProgress(
                merged.values.mapIndexed { _, lp -> lp }.let {
                    merged.entries.map { (id, lp) -> lp.toEntity(userId, id, now, pendingSync = true) }
                }
            )
            // Clear migrated LOCAL_SCOPE rows so a later account signing in cannot inherit them.
            progressDao.deletePlayLevelProgressForScope(LOCAL_SCOPE)
        }

        // Merge Play user state
        val localState = progressDao.getPlayUserStateOnce(LOCAL_SCOPE)?.toDomain()
        if (localState != null && (localState.xp > 0 || localState.badges.isNotEmpty() || localState.claimedSessions.isNotEmpty())) {
            val userState = progressDao.getPlayUserStateOnce(userId)?.toDomain() ?: PlayUserState()
            val mergedState = ProgressMerger.mergePlayUserState(userState, localState)
            progressDao.upsertPlayUserState(mergedState.toEntity(userId, pendingSync = true))
            // Clear migrated LOCAL_SCOPE state so a later account signing in cannot inherit XP/badges/sessions.
            progressDao.deletePlayUserStateForScope(LOCAL_SCOPE)
        }

        // Merge real daily activity rows recorded before sign-in, then clear LOCAL_SCOPE rows
        // so a later account signing in cannot inherit them.
        val localActivity = progressDao.getDailyActivityOnce(LOCAL_SCOPE)
        if (localActivity.isNotEmpty()) {
            val userByDay = progressDao.getDailyActivityOnce(userId)
                .associateBy { it.epochDay }
                .toMutableMap()
            localActivity.forEach { local ->
                val existing = userByDay[local.epochDay]
                userByDay[local.epochDay] = if (existing == null) {
                    local.copy(userScope = userId)
                } else {
                    existing.copy(
                        xpEarned = existing.xpEarned + local.xpEarned,
                        levelsCompleted = existing.levelsCompleted + local.levelsCompleted,
                        practiceMinutes = existing.practiceMinutes + local.practiceMinutes,
                        practiceSessions = existing.practiceSessions + local.practiceSessions,
                        updatedAtEpochMs = maxOf(existing.updatedAtEpochMs, local.updatedAtEpochMs, now)
                    )
                }
            }
            progressDao.upsertDailyActivity(userByDay.values.toList())
            progressDao.deleteDailyActivityForScope(LOCAL_SCOPE)
        }

        // Re-scope pending score submissions created while unsigned-in.
        val localPending = progressDao.getPendingScores(LOCAL_SCOPE)
        for (item in localPending) {
            progressDao.updatePendingScore(item.copy(userScope = userId))
        }
    }

    private suspend fun addDailyActivity(
        scope: String,
        epochDay: Long,
        xpEarned: Int = 0,
        levelsCompleted: Int = 0,
        practiceMinutes: Int = 0,
        practiceSessions: Int = 0,
        nowMs: Long
    ) {
        val xpDelta = xpEarned.coerceAtLeast(0)
        val levelsDelta = levelsCompleted.coerceAtLeast(0)
        val minutesDelta = practiceMinutes.coerceAtLeast(0)
        val sessionsDelta = practiceSessions.coerceAtLeast(0)
        if (xpDelta == 0 && levelsDelta == 0 && minutesDelta == 0 && sessionsDelta == 0) return

        val updated = progressDao.incrementDailyActivity(
            userScope = scope,
            epochDay = epochDay,
            xpDelta = xpDelta,
            levelsDelta = levelsDelta,
            minutesDelta = minutesDelta,
            sessionsDelta = sessionsDelta,
            updatedAtEpochMs = nowMs
        )
        if (updated == 0) {
            val inserted = progressDao.insertDailyActivityIfAbsent(
                DailyActivityEntity(
                    userScope = scope,
                    epochDay = epochDay,
                    xpEarned = xpDelta,
                    levelsCompleted = levelsDelta,
                    practiceMinutes = minutesDelta,
                    practiceSessions = sessionsDelta,
                    updatedAtEpochMs = nowMs
                )
            )
            if (inserted == -1L) {
                progressDao.incrementDailyActivity(
                    userScope = scope,
                    epochDay = epochDay,
                    xpDelta = xpDelta,
                    levelsDelta = levelsDelta,
                    minutesDelta = minutesDelta,
                    sessionsDelta = sessionsDelta,
                    updatedAtEpochMs = nowMs
                )
            }
        }
    }

    private suspend fun performSyncLocked(userId: String): Boolean {
        var hasTransientFailure = false
        var authExpired = false
        var lastError: String? = null

        // 1. Flush retryable pending Play score submissions to backend /api/play/score
        // Quarantined CONFLICT_FAILED rows are excluded by getPendingScores(userId) so permanent
        // conflicts (e.g. HTTP 409) never enter an infinite retry loop or silently disappear.
        val pendingScores = progressDao.getPendingScores(userId)
        for (item in pendingScores) {
            try {
                when (tryUploadSingleScore(item, userId)) {
                    ScoreUploadOutcome.SYNCED -> Unit
                    ScoreUploadOutcome.TRANSIENT_RETRY -> hasTransientFailure = true
                    ScoreUploadOutcome.CONFLICT_PERMANENT -> Unit
                }
            } catch (_: AuthExpiredException) {
                authExpired = true
                break
            }
        }
        progressDao.pruneSyncedScores(System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000)

        // 2. Sync Learn & Play progress with Supabase PostgREST if configured
        val configuredUrl = supabaseUrl.trimEnd('/')
        if (!authExpired && configuredUrl.isNotBlank() && supabaseAnonKey.isNotBlank()) {
            try {
                syncLearnProgressWithSupabase(configuredUrl, userId)
                syncPlayProgressWithSupabase(configuredUrl, userId)
                syncPlayUserStateWithSupabase(configuredUrl, userId)
            } catch (_: AuthExpiredException) {
                authExpired = true
            } catch (e: Exception) {
                hasTransientFailure = true
                lastError = e.message
            }
        }

        // 3. Refresh authoritative server-derived reward summary strictly for the signed-in userId.
        if (!authExpired) {
            if (serverSummaryOwnerScope != userId) {
                serverSummaryOwnerScope = userId
                _serverRewardSummary.value = null
            }
            try {
                val summaryResp = executeWithAuthRefresh { bearer ->
                    apiService.getPlayRewardsSummary(bearer)
                }
                val currentSession = authSessionProvider.sessionState.first()
                val stillSameUser = currentSession.isSignedIn && currentSession.userId == userId
                if (stillSameUser) {
                    val body = summaryResp.body()
                    val validBody = body != null &&
                        body.userId == userId &&
                        body.serverDerivedXp >= 0 &&
                        body.verifiedXp >= 0
                    when {
                        summaryResp.isSuccessful && validBody -> {
                            _serverRewardSummary.value = body
                            _serverSummaryStatus.value = ServerRewardSummaryStatus.LOADED
                        }
                        summaryResp.code() == 503 -> {
                            _serverRewardSummary.value = null
                            _serverSummaryStatus.value = ServerRewardSummaryStatus.UNAVAILABLE
                        }
                        else -> {
                            _serverRewardSummary.value = null
                            _serverSummaryStatus.value = ServerRewardSummaryStatus.ERROR
                        }
                    }
                }
            } catch (_: AuthExpiredException) {
                _serverRewardSummary.value = null
                _serverSummaryStatus.value = ServerRewardSummaryStatus.ERROR
                authExpired = true
            } catch (_: Exception) {
                val currentSession = authSessionProvider.sessionState.first()
                if (currentSession.isSignedIn && currentSession.userId == userId) {
                    _serverRewardSummary.value = null
                    _serverSummaryStatus.value = ServerRewardSummaryStatus.ERROR
                }
            }
        }

        val conflictsAfter = progressDao.getConflictScores(userId)
        val pendingAfter = progressDao.getPendingScores(userId)
        val conflictDiagnostic = conflictsAfter.lastOrNull()?.lastError

        _syncStatus.value = when {
            authExpired -> ProgressSyncStatus.AUTH_REQUIRED
            hasTransientFailure -> ProgressSyncStatus.OFFLINE_RETRY
            conflictsAfter.isNotEmpty() -> ProgressSyncStatus.CONFLICT_FAILED
            pendingAfter.isNotEmpty() -> ProgressSyncStatus.PENDING_SYNC
            else -> ProgressSyncStatus.SYNCED
        }
        _lastSyncMessage.value = when {
            authExpired -> "Sign in again to sync progress."
            !lastError.isNullOrBlank() -> lastError
            hasTransientFailure -> "Saved locally — waiting to retry sync."
            conflictsAfter.isNotEmpty() -> conflictDiagnostic ?: "Score submission conflict preserved locally without re-claiming XP."
            else -> null
        }
        return !authExpired && !hasTransientFailure && conflictsAfter.isEmpty()
    }

    private suspend fun tryUploadSingleScore(item: PendingPlayScoreEntity, userId: String): ScoreUploadOutcome {
        return try {
            val response = executeWithAuthRefresh { bearer ->
                apiService.savePlayScore(
                    bearerToken = bearer,
                    request = PlayScoreRequest(
                        userId = userId,
                        levelId = item.levelId,
                        levelNumber = item.levelNumber,
                        score = item.score,
                        stars = item.stars,
                        xp = item.xp,
                        sessionId = item.sessionId,
                        displayName = item.displayName
                    )
                )
            }
            when (classifyHttpCode(response.code())) {
                HttpRetryClass.SUCCESS -> {
                    progressDao.markScoreSynced(item.sessionId)
                    ScoreUploadOutcome.SYNCED
                }
                HttpRetryClass.AUTH_EXPIRED -> {
                    progressDao.updatePendingScore(
                        item.copy(
                            attempts = item.attempts + 1,
                            lastError = "Authentication expired (HTTP 401)",
                            syncState = PendingPlayScoreEntity.SYNC_STATE_PENDING
                        )
                    )
                    throw AuthExpiredException("Sign in again to sync your saved score.")
                }
                HttpRetryClass.CONFLICT_PERMANENT -> {
                    val detail = extractSafeResponseError(response)
                    val diagnostic = if (detail != null) {
                        "Conflict (${response.code()}): $detail"
                    } else {
                        "Conflict (${response.code()}): session conflict — preserved locally without auto-retry"
                    }
                    progressDao.updatePendingScore(
                        item.copy(
                            attempts = item.attempts + 1,
                            lastError = diagnostic,
                            synced = false,
                            syncState = PendingPlayScoreEntity.SYNC_STATE_CONFLICT_FAILED
                        )
                    )
                    ScoreUploadOutcome.CONFLICT_PERMANENT
                }
                HttpRetryClass.TRANSIENT_RETRY -> {
                    progressDao.updatePendingScore(
                        item.copy(
                            attempts = item.attempts + 1,
                            lastError = "Temporary sync error (HTTP ${response.code()})",
                            syncState = PendingPlayScoreEntity.SYNC_STATE_PENDING
                        )
                    )
                    ScoreUploadOutcome.TRANSIENT_RETRY
                }
            }
        } catch (authEx: AuthExpiredException) {
            progressDao.updatePendingScore(
                item.copy(
                    lastError = "Sign in required (auth expired)",
                    syncState = PendingPlayScoreEntity.SYNC_STATE_PENDING
                )
            )
            throw authEx
        } catch (e: Exception) {
            progressDao.updatePendingScore(
                item.copy(
                    attempts = item.attempts + 1,
                    lastError = e.message ?: "Network error",
                    syncState = PendingPlayScoreEntity.SYNC_STATE_PENDING
                )
            )
            ScoreUploadOutcome.TRANSIENT_RETRY
        }
    }

    private fun extractSafeResponseError(response: Response<*>): String? {
        val raw = runCatching { response.errorBody()?.string()?.trim() }.getOrNull().orEmpty()
        if (raw.isBlank()) return null
        val jsonMsg = runCatching {
            val map = gson.fromJson<Map<String, Any?>>(raw, object : TypeToken<Map<String, Any?>>() {}.type)
            map?.get("error")?.toString()?.trim()
        }.getOrNull()
        val chosen = (jsonMsg?.takeIf { it.isNotBlank() } ?: raw)
            .replace(Regex("[\\r\\n]+"), " ")
            .trim()
        return chosen.take(160).takeIf { it.isNotBlank() }
    }

    private suspend fun syncLearnProgressWithSupabase(baseUrl: String, userId: String) {
        val url = "$baseUrl/rest/v1/learn_progress"
        val getResp = executeWithAuthRefresh { bearer ->
            supabaseProgressApi.getLearnProgress(url, supabaseAnonKey, bearer, "eq.$userId")
        }
        if (!getResp.isSuccessful) {
            throw IllegalStateException(
                if (getResp.code() == 404) "Cloud Learn sync awaits Supabase migration (saved locally)."
                else "Learn sync fetch failed (${getResp.code()})."
            )
        }
        val remoteMap = getResp.body().orEmpty().associate { dto ->
            val id = FlashLessonsData.canonicalId(dto.lessonId)
            id to LearnLessonProgress(
                lessonId = id,
                done = dto.done,
                stars = dto.stars,
                xp = dto.xp,
                currentCardIndex = dto.currentCardIndex,
                completedAt = dto.completedAt,
                updatedAtEpochMs = ProgressMerger.parseTimestampToEpochMs(dto.updatedAt),
                pendingSync = false
            )
        }
        val localMap = progressDao.getLearnProgressOnce(userId).associate { it.lessonId to it.toDomain() }
        val merged = ProgressMerger.mergeLearnMaps(localMap, remoteMap)
        val now = System.currentTimeMillis()
        if (merged.isNotEmpty()) {
            val dtos = merged.values.map { p ->
                RemoteLearnProgressDto(
                    userId = userId,
                    lessonId = p.lessonId,
                    done = p.done,
                    stars = p.stars,
                    xp = p.xp,
                    currentCardIndex = p.currentCardIndex,
                    completedAt = p.completedAt
                )
            }
            val upsertResp = executeWithAuthRefresh { bearer ->
                supabaseProgressApi.upsertLearnProgress(url, supabaseAnonKey, bearer, rows = dtos)
            }
            if (!upsertResp.isSuccessful) {
                throw IllegalStateException("Learn sync save failed (${upsertResp.code()}).")
            }
            progressDao.upsertLearnProgress(
                merged.values.map { it.copy(pendingSync = false).toEntity(userId, now) }
            )
        }
    }

    private suspend fun syncPlayProgressWithSupabase(baseUrl: String, userId: String) {
        val url = "$baseUrl/rest/v1/play_level_progress"
        val getResp = executeWithAuthRefresh { bearer ->
            supabaseProgressApi.getPlayLevelProgress(url, supabaseAnonKey, bearer, "eq.$userId")
        }
        if (!getResp.isSuccessful) {
            throw IllegalStateException(
                if (getResp.code() == 404) "Cloud Play sync awaits Supabase migration (saved locally)."
                else "Play sync fetch failed (${getResp.code()})."
            )
        }
        val remoteMap = getResp.body().orEmpty().associate { dto ->
            dto.levelId to LevelProgress(
                bestScore = dto.bestScore,
                stars = dto.stars,
                attempts = dto.attempts,
                status = LevelStatus.fromStorageValue(dto.status),
                completedAt = dto.completedAt
            )
        }
        val localMap = progressDao.getPlayLevelProgressOnce(userId).associate { it.levelId to it.toDomain() }
        val merged = ProgressMerger.mergePlayProgressMaps(localMap, remoteMap)
        val now = System.currentTimeMillis()
        if (merged.isNotEmpty()) {
            val dtos = merged.entries.map { (levelId, p) ->
                RemotePlayLevelProgressDto(
                    userId = userId,
                    levelId = levelId,
                    bestScore = p.bestScore,
                    stars = p.stars,
                    attempts = p.attempts,
                    status = p.status.toStorageValue(),
                    completedAt = p.completedAt
                )
            }
            val upsertResp = executeWithAuthRefresh { bearer ->
                supabaseProgressApi.upsertPlayLevelProgress(url, supabaseAnonKey, bearer, rows = dtos)
            }
            if (!upsertResp.isSuccessful) {
                throw IllegalStateException("Play sync save failed (${upsertResp.code()}).")
            }
            progressDao.upsertPlayLevelProgress(
                merged.entries.map { (levelId, p) ->
                    p.toEntity(userId, levelId, now, pendingSync = false)
                }
            )
        }
    }

    private suspend fun syncPlayUserStateWithSupabase(baseUrl: String, userId: String) {
        val url = "$baseUrl/rest/v1/play_user_state"
        val getResp = executeWithAuthRefresh { bearer ->
            supabaseProgressApi.getPlayUserState(url, supabaseAnonKey, bearer, "eq.$userId")
        }
        if (!getResp.isSuccessful) {
            throw IllegalStateException(
                if (getResp.code() == 404) "Cloud XP sync awaits Supabase migration (saved locally)."
                else "Play state fetch failed (${getResp.code()})."
            )
        }
        val remoteDto = getResp.body()?.firstOrNull()
        val localState = progressDao.getPlayUserStateOnce(userId)?.toDomain() ?: PlayUserState()
        val merged = if (remoteDto != null) {
            val remoteState = PlayUserState(
                xp = remoteDto.xp,
                legacyBaseXp = remoteDto.legacyBaseXp,
                xpEvents = remoteDto.xpEvents,
                badges = remoteDto.badges,
                badgeDates = remoteDto.badgeDates,
                streak = remoteDto.streak,
                longestStreak = remoteDto.longestStreak,
                lastActiveDate = remoteDto.lastActiveDate,
                claimedSessions = remoteDto.claimedSessions.toSet(),
                updatedAtEpochMs = ProgressMerger.parseTimestampToEpochMs(remoteDto.updatedAt),
                pendingSync = false
            )
            ProgressMerger.mergePlayUserState(localState, remoteState)
        } else {
            localState
        }

        val dto = RemotePlayUserStateDto(
            userId = userId,
            xp = merged.xp,
            legacyBaseXp = merged.legacyBaseXp,
            xpEvents = merged.xpEvents,
            badges = merged.badges,
            badgeDates = merged.badgeDates,
            streak = merged.streak,
            longestStreak = merged.longestStreak,
            lastActiveDate = merged.lastActiveDate,
            claimedSessions = merged.claimedSessions.toList()
        )
        val upsertResp = executeWithAuthRefresh { bearer ->
            supabaseProgressApi.upsertPlayUserState(url, supabaseAnonKey, bearer, row = dto)
        }
        if (!upsertResp.isSuccessful) {
            throw IllegalStateException("Play state save failed (${upsertResp.code()}).")
        }
        progressDao.upsertPlayUserState(merged.toEntity(userId, pendingSync = false))
    }

    private suspend fun <T> executeWithAuthRefresh(call: suspend (String) -> Response<T>): Response<T> {
        val token = authSessionProvider.getValidAccessToken(forceRefresh = false)
        val first = call("Bearer $token")
        if (first.code() != 401) return first
        val refreshed = authSessionProvider.getValidAccessToken(forceRefresh = true)
        return call("Bearer $refreshed")
    }

    private fun LearnProgressEntity.toDomain() = LearnLessonProgress(
        lessonId = lessonId,
        done = done,
        stars = stars,
        xp = xp,
        currentCardIndex = currentCardIndex,
        completedAt = completedAt,
        updatedAtEpochMs = updatedAtEpochMs,
        pendingSync = pendingSync
    )

    private fun LearnLessonProgress.toEntity(userScope: String, nowEpochMs: Long) = LearnProgressEntity(
        userScope = userScope,
        lessonId = lessonId,
        done = done,
        stars = stars,
        xp = xp,
        currentCardIndex = currentCardIndex,
        completedAt = completedAt,
        updatedAtEpochMs = maxOf(updatedAtEpochMs, nowEpochMs),
        pendingSync = pendingSync
    )

    private fun PlayLevelProgressEntity.toDomain() = LevelProgress(
        bestScore = bestScore,
        stars = stars,
        attempts = attempts,
        status = LevelStatus.fromStorageValue(status),
        completedAt = completedAt
    )

    private fun LevelProgress.toEntity(
        userScope: String,
        levelId: String,
        updatedAtEpochMs: Long,
        pendingSync: Boolean
    ) = PlayLevelProgressEntity(
        userScope = userScope,
        levelId = levelId,
        bestScore = bestScore,
        stars = stars,
        attempts = attempts,
        status = status.toStorageValue(),
        completedAt = completedAt,
        updatedAtEpochMs = updatedAtEpochMs,
        pendingSync = pendingSync
    )

    private fun DailyActivityEntity.toDomain() = DailyActivity(
        epochDay = epochDay,
        xpEarned = xpEarned,
        levelsCompleted = levelsCompleted,
        practiceMinutes = practiceMinutes,
        practiceSessions = practiceSessions
    )

    private fun PlayUserStateEntity.toDomain(): PlayUserState {
        val events: Map<String, Int> = runCatching {
            gson.fromJson<Map<String, Int>>(xpEventsJson, intMapType) ?: emptyMap()
        }.getOrDefault(emptyMap())
        val badgesList: List<String> = runCatching {
            gson.fromJson<List<String>>(badgesJson, stringListType) ?: emptyList()
        }.getOrDefault(emptyList())
        val badgeDatesMap: Map<String, String> = runCatching {
            gson.fromJson<Map<String, String>>(badgeDatesJson, stringMapType) ?: emptyMap()
        }.getOrDefault(emptyMap())
        val claimedList: List<String> = runCatching {
            gson.fromJson<List<String>>(claimedSessionsJson, stringListType) ?: emptyList()
        }.getOrDefault(emptyList())
        return PlayUserState(
            xp = xp,
            legacyBaseXp = legacyBaseXp,
            xpEvents = events,
            badges = badgesList,
            badgeDates = badgeDatesMap,
            streak = streak,
            longestStreak = longestStreak,
            lastActiveDate = lastActiveDate,
            claimedSessions = claimedList.toSet(),
            updatedAtEpochMs = updatedAtEpochMs,
            pendingSync = pendingSync
        )
    }

    private fun PlayUserState.toEntity(userScope: String, pendingSync: Boolean) = PlayUserStateEntity(
        userScope = userScope,
        xp = xp,
        legacyBaseXp = legacyBaseXp,
        xpEventsJson = gson.toJson(xpEvents),
        badgesJson = gson.toJson(badges),
        badgeDatesJson = gson.toJson(badgeDates),
        streak = streak,
        longestStreak = longestStreak,
        lastActiveDate = lastActiveDate,
        claimedSessionsJson = gson.toJson(claimedSessions.toList()),
        updatedAtEpochMs = updatedAtEpochMs,
        pendingSync = pendingSync
    )

    companion object {
        const val LOCAL_SCOPE = "local"

        internal fun classifyHttpCode(code: Int): HttpRetryClass = when {
            code in 200..299 -> HttpRetryClass.SUCCESS
            code == 401 -> HttpRetryClass.AUTH_EXPIRED
            code == 408 || code == 429 || code >= 500 -> HttpRetryClass.TRANSIENT_RETRY
            else -> HttpRetryClass.CONFLICT_PERMANENT
        }
    }
}
