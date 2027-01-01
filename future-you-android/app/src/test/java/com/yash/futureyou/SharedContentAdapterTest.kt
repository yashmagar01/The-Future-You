package com.yash.futureyou

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.yash.futureyou.data.learn.FlashLessonsData
import com.yash.futureyou.data.learn.LessonCard
import com.yash.futureyou.data.local.dao.ProgressDao
import com.yash.futureyou.data.local.entity.DailyActivityEntity
import com.yash.futureyou.data.local.entity.LearnProgressEntity
import com.yash.futureyou.data.local.entity.PendingPlayScoreEntity
import com.yash.futureyou.data.local.entity.PlayLevelProgressEntity
import com.yash.futureyou.data.local.entity.PlayUserStateEntity
import com.yash.futureyou.data.play.CameraMode
import com.yash.futureyou.data.play.GameKind
import com.yash.futureyou.data.play.PlayLevelsData
import com.yash.futureyou.data.play.PlayScoring
import com.yash.futureyou.data.play.PlayTaskType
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
import com.yash.futureyou.data.sharedcontent.CompatibilityIssueCode
import com.yash.futureyou.data.sharedcontent.ContentBundleStatus
import com.yash.futureyou.data.sharedcontent.SharedContentCatalog
import com.yash.futureyou.presentation.play.MiniGameStageRoute
import com.yash.futureyou.presentation.play.resolveMiniGameStageRoute
import com.yash.futureyou.presentation.viewmodel.LearnViewModel
import com.yash.futureyou.presentation.viewmodel.PlayViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class SharedContentAdapterTest {

    private val gson = Gson()

    private fun readBundledText(relPath: String): String {
        val loader = SharedContentCatalog::class.java.classLoader!!
        return loader.getResourceAsStream("shared-content/$relPath")!!
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
    }

    @Test
    fun catalogsLoadAllSixSharedFilesWithLoadedStatusAndZeroIssues() {
        val bundle = SharedContentCatalog.bundle

        assertEquals("Shared content rejection: ${bundle.rejectionReason}", ContentBundleStatus.LOADED, bundle.status)
        assertFalse(bundle.rejected)
        assertEquals("1.0.0", bundle.version.contentVersion)
        assertNotNull(bundle.scoringMetadata)
        assertEquals("1.0.0", bundle.scoringMetadata?.contentVersion)
        assertEquals(18, bundle.version.learnLessonCount)
        assertEquals(18, bundle.version.playLevelCount)
        assertEquals(35, bundle.version.badgeCount)
        assertEquals(10, bundle.version.rankCount)
        assertTrue("Unexpected compatibility issues: ${bundle.compatibilityIssues}", bundle.compatibilityIssues.isEmpty())

        assertEquals(18, FlashLessonsData.allLessons.size)
        assertEquals(18, FlashLessonsData.orderedByLadder.size)
        assertEquals(18, FlashLessonsData.allLessons.map { it.id }.toSet().size)
        assertEquals(18, bundle.courseLessons.size)
        assertEquals(18, bundle.courseLessons.map { it.id }.toSet().size)
        assertEquals(
            FlashLessonsData.orderedByLadder.map { it.id }.toSet(),
            bundle.courseLessons.map { it.id }.toSet()
        )
        assertTrue(bundle.courseLessons.all { it.sections.isNotEmpty() && it.visual != null && it.video != null })
        assertTrue(bundle.courseLessons.any { lesson ->
            lesson.sections.any { it is com.yash.futureyou.data.learn.LearnCourseSection.Check }
        })
        assertEquals(9, FlashLessonsData.findById("eye-contact-body-language")?.cards?.size)
        assertEquals(8, FlashLessonsData.findById("voice-3p")?.cards?.size)
        assertEquals(8, FlashLessonsData.findById("storytelling-car")?.cards?.size)
        assertEquals(8, FlashLessonsData.findById("thinking-fast-under-pressure")?.cards?.size)

        assertEquals(18, PlayLevelsData.allLevels.size)
        assertEquals(18, PlayLevelsData.allLevels.map { it.id }.toSet().size)
        assertEquals((1..18).toList(), PlayLevelsData.allLevels.map { it.level })
        assertEquals(35, PlayLevelsData.allBadges.size)
        assertEquals(35, PlayLevelsData.allBadges.map { it.id }.toSet().size)
        assertEquals(10, PlayLevelsData.playerRanks.size)
        assertEquals(12, PlayLevelsData.taskBadgeIds.size)
    }

    @Test
    fun packagedAndroidAssetsMatchCanonicalJsonIdsAndVersions() {
        val learnRaw = gson.fromJson(readBundledText("learn/lessons.json"), JsonObject::class.java)
        val courseRaw = gson.fromJson(readBundledText("learn/course-blocks.json"), JsonObject::class.java)
        val playRaw = gson.fromJson(readBundledText("play/levels.json"), JsonObject::class.java)

        val learnIds = learnRaw.getAsJsonArray("lessons").map { it.asJsonObject.get("id").asString }
        val courseIds = courseRaw.getAsJsonArray("courses").map { it.asJsonObject.get("lessonId").asString }
        val playIds = playRaw.getAsJsonArray("levels").map { it.asJsonObject.get("id").asString }

        assertEquals(learnIds, FlashLessonsData.orderedByLadder.map { it.id })
        assertEquals(courseIds, SharedContentCatalog.bundle.courseLessons.map { it.id })
        assertEquals(playIds, PlayLevelsData.allLevels.map { it.id })
        for (level in PlayLevelsData.allLevels) {
            assertTrue(level.game.isSupported)
            assertNotNull(PlayLevelsData.allBadges.firstOrNull { it.title == level.badge })
        }
    }

    @Test
    fun versionCompatibilityRejectsUnsupportedMajorSchemaAndMalformedVersions() {
        assertTrue(SharedContentCatalog.checkVersionCompatibility(1, "1.0.0").compatible)

        val unsupportedMajor = SharedContentCatalog.checkVersionCompatibility(1, "2.0.0")
        assertFalse(unsupportedMajor.compatible)
        assertEquals(CompatibilityIssueCode.UNSUPPORTED_CONTENT_VERSION, unsupportedMajor.issueCode)

        val unsupportedSchema = SharedContentCatalog.checkVersionCompatibility(99, "1.0.0")
        assertFalse(unsupportedSchema.compatible)
        assertEquals(CompatibilityIssueCode.UNSUPPORTED_SCHEMA_VERSION, unsupportedSchema.issueCode)

        val malformed = SharedContentCatalog.checkVersionCompatibility(1, "bad-ver")
        assertFalse(malformed.compatible)
        assertEquals(CompatibilityIssueCode.INVALID_CONTENT_FORMAT, malformed.issueCode)
    }

    @Test
    fun incompatibleAndMalformedBundlesAreRejectedAndRetainPreviousCompatibleFallback() {
        val compatible = SharedContentCatalog.bundle
        val versionJson = readBundledText("version.json")
        val learnJson = readBundledText("learn/lessons.json")
        val courseBlocksJson = readBundledText("learn/course-blocks.json")
        val playJson = readBundledText("play/levels.json")
        val progressionJson = readBundledText("scoring/progression.json")
        val scoringJson = readBundledText("scoring/play-scoring.json")

        val rejectedFutureMajor = SharedContentCatalog.parseFromJson(
            versionJson = versionJson.replace("\"contentVersion\": \"1.0.0\"", "\"contentVersion\": \"2.0.0\""),
            learnJson = learnJson,
            courseBlocksJson = courseBlocksJson,
            playJson = playJson,
            progressionJson = progressionJson,
            scoringJson = scoringJson
        )
        assertEquals(ContentBundleStatus.REJECTED_INCOMPATIBLE, rejectedFutureMajor.status)
        assertTrue(rejectedFutureMajor.rejected)
        assertTrue(rejectedFutureMajor.flashLessons.isEmpty())
        assertTrue(rejectedFutureMajor.playLevels.isEmpty())
        assertEquals(
            CompatibilityIssueCode.UNSUPPORTED_CONTENT_VERSION,
            rejectedFutureMajor.compatibilityIssues.first().code
        )

        val rejectedUnsupportedSchema = SharedContentCatalog.parseFromJson(
            versionJson = versionJson,
            learnJson = learnJson.replace("\"schemaVersion\": 1", "\"schemaVersion\": 99"),
            courseBlocksJson = courseBlocksJson,
            playJson = playJson,
            progressionJson = progressionJson,
            scoringJson = scoringJson
        )
        assertEquals(ContentBundleStatus.REJECTED_INCOMPATIBLE, rejectedUnsupportedSchema.status)
        assertTrue(rejectedUnsupportedSchema.rejected)
        assertTrue(rejectedUnsupportedSchema.flashLessons.isEmpty())
        assertEquals(
            CompatibilityIssueCode.UNSUPPORTED_SCHEMA_VERSION,
            rejectedUnsupportedSchema.compatibilityIssues.first().code
        )

        val rejectedMalformed = SharedContentCatalog.parseFromJson(
            versionJson = versionJson,
            learnJson = "{not valid json",
            courseBlocksJson = courseBlocksJson,
            playJson = playJson,
            progressionJson = progressionJson,
            scoringJson = scoringJson
        )
        assertEquals(ContentBundleStatus.REJECTED_INVALID, rejectedMalformed.status)
        assertTrue(rejectedMalformed.rejected)
        assertTrue(rejectedMalformed.playLevels.isEmpty())
        assertEquals(
            CompatibilityIssueCode.INVALID_CONTENT_FORMAT,
            rejectedMalformed.compatibilityIssues.first().code
        )

        val retained = SharedContentCatalog.parseFromJson(
            versionJson = versionJson.replace("\"contentVersion\": \"1.0.0\"", "\"contentVersion\": \"2.0.0\""),
            learnJson = learnJson,
            courseBlocksJson = courseBlocksJson,
            playJson = playJson,
            progressionJson = progressionJson,
            scoringJson = scoringJson,
            previousCompatible = compatible
        )
        assertEquals(ContentBundleStatus.RETAINED_FALLBACK, retained.status)
        assertTrue(retained.rejected)
        assertEquals(18, retained.orderedLearnLessons.size)
        assertEquals(18, retained.playLevels.size)

        // Scoring helpers must remain crash-safe if an empty catalog reaches them.
        assertNull(PlayScoring.getNextPlayableLevelOrNull(emptyMap(), emptyList()))
        assertEquals(1, PlayScoring.calculatePlayerLevel(150, emptyList()).level)
    }

    @Test
    fun unknownSupportedVersionMechanicRoutesToDedicatedGuidedFallbackWithoutMicOrCamera() {
        val versionJson = readBundledText("version.json").replace("\"contentVersion\": \"1.0.0\"", "\"contentVersion\": \"1.2.0\"")
        val learnJson = readBundledText("learn/lessons.json")
            .replace("\"contentVersion\": \"1.0.0\"", "\"contentVersion\": \"1.2.0\"")
            .replace("\"kind\": \"recap\"", "\"kind\": \"future_interactive_recap\"")
        val courseBlocksJson = readBundledText("learn/course-blocks.json")
        val playJson = readBundledText("play/levels.json")
            .replace("\"contentVersion\": \"1.0.0\"", "\"contentVersion\": \"1.2.0\"")
            .replace("\"kind\": \"breathing\"", "\"kind\": \"hologram_coach\"")
        val progressionJson = readBundledText("scoring/progression.json")
            .replace("\"contentVersion\": \"1.0.0\"", "\"contentVersion\": \"1.2.0\"")
        val scoringJson = readBundledText("scoring/play-scoring.json")
            .replace("\"contentVersion\": \"1.0.0\"", "\"contentVersion\": \"1.2.0\"")

        val bundle = SharedContentCatalog.parseFromJson(
            versionJson = versionJson,
            learnJson = learnJson,
            courseBlocksJson = courseBlocksJson,
            playJson = playJson,
            progressionJson = progressionJson,
            scoringJson = scoringJson
        )

        assertEquals(ContentBundleStatus.LOADED, bundle.status)
        assertFalse(bundle.rejected)

        val level1 = bundle.playLevels.first()
        assertEquals(GameKind.UNSUPPORTED, level1.game.kind)
        assertEquals("hologram_coach", level1.game.rawKind)
        assertFalse(level1.game.isSupported)
        assertFalse(level1.game.needsMic)
        assertEquals(CameraMode.NONE, level1.game.camera)
        assertEquals(0, level1.game.speakSeconds)

        val route = resolveMiniGameStageRoute(level1)
        assertTrue(route is MiniGameStageRoute.GuidedFallback)
        val fallbackSpec = (route as MiniGameStageRoute.GuidedFallback).spec
        assertEquals(level1.title, fallbackSpec.levelTitle)
        assertEquals("hologram_coach", fallbackSpec.rawGameKind)
        assertFalse(fallbackSpec.requiresMic)
        assertFalse(fallbackSpec.requiresCamera)
        assertTrue(fallbackSpec.prompt.isNotBlank())
        assertTrue(fallbackSpec.generalInstructions.contains("hologram_coach"))

        // Known levels continue routing natively.
        val knownRoute = resolveMiniGameStageRoute(bundle.playLevels[1])
        assertEquals(MiniGameStageRoute.NativeGame, knownRoute)

        val unsupportedCards = bundle.orderedLearnLessons.flatMap { it.cards }.filterIsInstance<LessonCard.Unsupported>()
        assertEquals(18, unsupportedCards.size)
        assertEquals("future_interactive_recap", unsupportedCards.first().rawKind)

        val issueCodes = bundle.compatibilityIssues.map { it.code }.toSet()
        assertFalse(issueCodes.contains(CompatibilityIssueCode.UNSUPPORTED_CONTENT_VERSION))
        assertTrue(issueCodes.contains(CompatibilityIssueCode.UNSUPPORTED_GAME_KIND))
        assertTrue(issueCodes.contains(CompatibilityIssueCode.UNSUPPORTED_CARD_KIND))
        assertEquals(12, PlayTaskType.entries.size)
    }

    @Test
    fun learnAndPlayViewModelsIntegrateOfflineSharedCatalogWithoutNetwork() {
        val offlineDao = object : ProgressDao {
            override fun observeLearnProgress(userScope: String): Flow<List<LearnProgressEntity>> = emptyFlow()
            override suspend fun getLearnProgressOnce(userScope: String) = emptyList<LearnProgressEntity>()
            override suspend fun upsertLearnProgress(rows: List<LearnProgressEntity>) {}
            override suspend fun upsertLearnProgressItem(row: LearnProgressEntity) {}
            override suspend fun deleteLearnProgressForScope(userScope: String) {}
            override fun observePlayLevelProgress(userScope: String): Flow<List<PlayLevelProgressEntity>> = emptyFlow()
            override suspend fun getPlayLevelProgressOnce(userScope: String) = emptyList<PlayLevelProgressEntity>()
            override suspend fun upsertPlayLevelProgress(rows: List<PlayLevelProgressEntity>) {}
            override suspend fun upsertPlayLevelProgressItem(row: PlayLevelProgressEntity) {}
            override suspend fun deletePlayLevelProgressForScope(userScope: String) {}
            override fun observePlayUserState(userScope: String): Flow<PlayUserStateEntity?> = emptyFlow()
            override suspend fun getPlayUserStateOnce(userScope: String): PlayUserStateEntity? = null
            override suspend fun upsertPlayUserState(state: PlayUserStateEntity) {}
            override suspend fun deletePlayUserStateForScope(userScope: String) {}
            override suspend fun getPendingScores(userScope: String) = emptyList<PendingPlayScoreEntity>()
            override fun observePendingScoreCount(userScope: String): Flow<Int> = emptyFlow()
            override suspend fun getConflictScores(userScope: String) = emptyList<PendingPlayScoreEntity>()
            override fun observeConflictScores(userScope: String): Flow<List<PendingPlayScoreEntity>> = emptyFlow()
            override fun observeConflictScoreCount(userScope: String): Flow<Int> = emptyFlow()
            override suspend fun insertPendingScore(item: PendingPlayScoreEntity) {}
            override suspend fun updatePendingScore(item: PendingPlayScoreEntity) {}
            override suspend fun markScoreSynced(sessionId: String) {}
            override suspend fun pruneSyncedScores(olderThanMs: Long) {}
            override fun observeDailyActivity(userScope: String): Flow<List<DailyActivityEntity>> = emptyFlow()
            override suspend fun getDailyActivityOnce(userScope: String) = emptyList<DailyActivityEntity>()
            override suspend fun upsertDailyActivity(rows: List<DailyActivityEntity>) {}
            override suspend fun upsertDailyActivityItem(row: DailyActivityEntity) {}
            override suspend fun insertDailyActivityIfAbsent(row: DailyActivityEntity): Long = 1L
            override suspend fun incrementDailyActivity(
                userScope: String,
                epochDay: Long,
                xpDelta: Int,
                levelsDelta: Int,
                minutesDelta: Int,
                sessionsDelta: Int,
                updatedAtEpochMs: Long
            ): Int = 0
            override suspend fun deleteDailyActivityForScope(userScope: String) {}
        }
        val offlineApi = Retrofit.Builder()
            .baseUrl("https://offline.invalid/")
            .client(OkHttpClient.Builder().build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FutureYouApiService::class.java)
        val offlineSupabase = object : SupabaseProgressApi {
            override suspend fun getLearnProgress(url: String, anonKey: String, bearerToken: String, userIdFilter: String, select: String) = Response.success(emptyList<RemoteLearnProgressDto>())
            override suspend fun upsertLearnProgress(url: String, anonKey: String, bearerToken: String, prefer: String, onConflict: String, rows: List<RemoteLearnProgressDto>) = Response.success(rows)
            override suspend fun getPlayLevelProgress(url: String, anonKey: String, bearerToken: String, userIdFilter: String, select: String) = Response.success(emptyList<RemotePlayLevelProgressDto>())
            override suspend fun upsertPlayLevelProgress(url: String, anonKey: String, bearerToken: String, prefer: String, onConflict: String, rows: List<RemotePlayLevelProgressDto>) = Response.success(rows)
            override suspend fun getPlayUserState(url: String, anonKey: String, bearerToken: String, userIdFilter: String, select: String) = Response.success(emptyList<RemotePlayUserStateDto>())
            override suspend fun upsertPlayUserState(url: String, anonKey: String, bearerToken: String, prefer: String, onConflict: String, row: RemotePlayUserStateDto) = Response.success(listOf(row))
        }
        val offlineAuth = object : AuthSessionProvider {
            override val sessionState = MutableStateFlow(AuthSessionState())
            override val endpointMode = MutableStateFlow(EndpointMode.DEFAULT)
            override suspend fun getValidAccessToken(forceRefresh: Boolean): String = throw IllegalStateException("Offline")
            override suspend fun signIn(email: String, password: String) = Result.failure<AuthSessionState>(IllegalStateException("Offline"))
            override suspend fun signInWithGoogleIdToken(idToken: String, rawNonce: String) = Result.failure<AuthSessionState>(IllegalStateException("Offline"))
            override suspend fun signOut() {}
            override suspend fun setEndpointMode(mode: EndpointMode) {}
            override fun getActiveBaseUrl() = "https://offline.invalid/"
        }
        val repo = ProgressSyncRepository(
            progressDao = offlineDao,
            apiService = offlineApi,
            supabaseProgressApi = offlineSupabase,
            authSessionProvider = offlineAuth,
            syncScheduler = object : ProgressSyncScheduler {
                override fun scheduleSync() {}
            },
            supabaseUrl = "",
            supabaseAnonKey = ""
        )

        val learnVm = LearnViewModel(repo)
        val playVm = PlayViewModel(repo, offlineAuth)

        assertEquals(18, learnVm.lessons.size)
        assertTrue(learnVm.lessons.all { lesson ->
            lesson.sections.isNotEmpty() && lesson.video?.url?.startsWith("https://") == true
        })
        assertEquals(18, playVm.levels.size)
        assertEquals(learnVm.lessons.map { it.playLevelId }, playVm.levels.map { it.id })
        assertEquals("level-calm-grounded", playVm.nextPlayableLevelOrNull(emptyMap())?.id)
    }
}
