package com.yash.futureyou

import androidx.work.BackoffPolicy
import androidx.work.NetworkType
import com.yash.futureyou.data.notifications.ReflectionNotificationManager
import com.yash.futureyou.data.notifications.ReflectionNotifier
import com.yash.futureyou.data.remote.AuthExpiredException
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.remote.AuthSessionState
import com.yash.futureyou.data.remote.ChatRequest
import com.yash.futureyou.data.remote.EndpointMode
import com.yash.futureyou.data.remote.FutureYouApiService
import com.yash.futureyou.data.repository.RecordingSyncRepository
import com.yash.futureyou.data.repository.RecordingSyncScheduler
import com.yash.futureyou.data.repository.RecordingSyncWorker
import com.yash.futureyou.data.repository.WorkManagerRecordingSyncScheduler
import com.yash.futureyou.domain.model.ProcessingState
import com.yash.futureyou.domain.model.PublicExportState
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.repository.RecordingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.io.IOException
import java.util.Date

private class InMemoryRecordingRepository : RecordingRepository {
    private val items = MutableStateFlow<List<Recording>>(emptyList())

    override suspend fun save(recording: Recording) {
        items.value = listOf(recording) + items.value.filterNot { it.id == recording.id }
    }

    override fun getById(id: String): Flow<Recording?> =
        items.map { list -> list.find { it.id == id } }

    override suspend fun getByIdOnce(id: String): Recording? =
        items.value.find { it.id == id }

    override suspend fun getBySyncStatuses(statuses: List<String>): List<Recording> =
        items.value.filter { it.syncStatus in statuses }

    override fun getAll(): Flow<List<Recording>> = items

    override fun getRecent(limit: Int): Flow<List<Recording>> = items.map { it.take(limit) }

    override suspend fun getCount(): Int = items.value.size

    override suspend fun getTotalDuration(): Long = items.value.sumOf { it.durationSeconds.toLong() }

    override suspend fun delete(id: String) {
        items.value = items.value.filterNot { it.id == id }
    }

    override suspend fun deleteAll() {
        items.value = emptyList()
    }

    override suspend fun reassignLocalScopeToUser(userId: String): Int {
        var count = 0
        items.value = items.value.map { rec ->
            if (rec.userScope == Recording.LOCAL_SCOPE) {
                count += 1
                rec.copy(userScope = userId)
            } else rec
        }
        return count
    }

    override suspend fun resetAuthRequiredForUser(userId: String): Int {
        var count = 0
        items.value = items.value.map { rec ->
            if (rec.userScope == userId && rec.syncStatus == SyncStatus.AUTH_REQUIRED) {
                count += 1
                rec.copy(
                    syncStatus = SyncStatus.LOCAL_CAPTURED,
                    processingState = ProcessingState.AWAITING_UPLOAD.name,
                    lastError = null,
                    serverErrorCode = null
                )
            } else rec
        }
        return count
    }

    override suspend fun resetStaleInProgressStates(staleBeforeMs: Long, nowMs: Long): Int {
        var count = 0
        items.value = items.value.map { rec ->
            when {
                rec.syncStatus == SyncStatus.UPLOADING && rec.updatedAt.time < staleBeforeMs -> {
                    count += 1
                    rec.copy(
                        syncStatus = SyncStatus.UPLOAD_FAILED,
                        processingState = ProcessingState.RETRYABLE_FAILURE.name,
                        uploadProgressPercent = null,
                        updatedAt = Date(nowMs)
                    )
                }
                rec.publicExportState == PublicExportState.EXPORTING.name && rec.updatedAt.time < staleBeforeMs -> {
                    count += 1
                    rec.copy(
                        publicExportState = PublicExportState.FAILED.name,
                        updatedAt = Date(nowMs)
                    )
                }
                else -> rec
            }
        }
        return count
    }
}

private class FakeReflectionNotifier : ReflectionNotifier {
    val postedEvents = mutableListOf<Pair<String, String>>()

    override suspend fun notifyEvent(
        recording: Recording,
        eventType: String,
        title: String,
        body: String,
        markNotified: suspend (recordingId: String, eventType: String, notifiedAtMs: Long) -> Boolean
    ): Boolean {
        if (!ReflectionNotificationManager.isEventEligibleForRecording(recording, eventType)) {
            return false
        }
        val claimed = markNotified(recording.id, eventType, System.currentTimeMillis())
        if (!claimed) return false
        postedEvents += recording.id to eventType
        return true
    }
}

private class ScriptableAuthSessionProvider(
    private val initialToken: String = "initial-jwt",
    private val refreshedToken: String? = "refreshed-jwt"
) : AuthSessionProvider {
    var refreshCalls = 0
    override val sessionState = MutableStateFlow(AuthSessionState(accessToken = initialToken, refreshToken = "refresh-tok", expiresAtEpochMs = Long.MAX_VALUE))
    override val endpointMode = MutableStateFlow(EndpointMode.DEFAULT)

    override suspend fun getValidAccessToken(forceRefresh: Boolean): String {
        if (forceRefresh) {
            refreshCalls += 1
            return refreshedToken ?: throw AuthExpiredException("Session expired. Please sign in again.")
        }
        return initialToken
    }

    override suspend fun signIn(email: String, password: String) = Result.success(sessionState.value)
    override suspend fun signInWithGoogleIdToken(idToken: String, rawNonce: String) = Result.success(sessionState.value)
    override suspend fun signOut() {}
    override suspend fun setEndpointMode(mode: EndpointMode) {}
    override fun getActiveBaseUrl(): String = "https://api.example.test/"
}

@OptIn(ExperimentalCoroutinesApi::class)
class RecordingUploadAndSyncTest {

    companion object {
        @JvmStatic
        @BeforeClass
        fun setUpMainDispatcher() {
            Dispatchers.setMain(UnconfinedTestDispatcher())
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

    private fun jsonResponse(request: okhttp3.Request, code: Int, json: String): Response {
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "ERR")
            .body(json.toResponseBody("application/json".toMediaType()))
            .build()
    }

    private fun createTempAudioFile(suffix: String = ".m4a"): File {
        val file = File.createTempFile("fy_android_test_", suffix)
        file.writeBytes(byteArrayOf(0x00, 0x01, 0x02, 0x03, 0x04, 0x05))
        return file
    }

    @Test
    fun multipartUploadPollsToCompletionAndPreservesUnavailableMetricsAsNull() = runTest {
        val tempAudio = createTempAudioFile()
        try {
            val repo = InMemoryRecordingRepository()
            val auth = ScriptableAuthSessionProvider()
            val localRec = Recording(
                id = "local-1",
                prompt = "Explain a project you are proud of",
                promptCategory = "career",
                audioPath = tempAudio.absolutePath,
                durationSeconds = 24,
                feedback = "Captured audio locally. Tap Retry sync if needed."
            )
            repo.save(localRec)

            var capturedUploadAuthHeader: String? = null
            var capturedMultipartText = ""
            var pollCount = 0

            val api = buildTestApi { req ->
                val path = req.url.encodedPath
                when {
                    path == "/api/recordings/upload" && req.method == "POST" -> {
                        capturedUploadAuthHeader = req.header("Authorization")
                        val buffer = Buffer()
                        req.body?.writeTo(buffer)
                        capturedMultipartText = buffer.readUtf8()
                        jsonResponse(
                            req,
                            201,
                            """{"recording":{"id":"remote-99","status":"uploaded","durationSeconds":24}}"""
                        )
                    }
                    path == "/api/recordings/remote-99" && req.method == "GET" -> {
                        pollCount += 1
                        if (pollCount == 1) {
                            jsonResponse(req, 200, """{"id":"remote-99","status":"processing","durationSeconds":24}""")
                        } else {
                            jsonResponse(
                                req,
                                200,
                                """{
                                  "id":"remote-99",
                                  "status":"completed",
                                  "durationSeconds":24,
                                  "analysis":{
                                    "analysisVersion":"v2.1",
                                    "overallScore":82,
                                    "clarityScore":85,
                                    "paceScore":79,
                                    "toneScore":null,
                                    "confidenceScore":null,
                                    "energyScore":80,
                                    "structureScore":null,
                                    "fillerWordsCount":1,
                                    "stutterCount":2,
                                    "wordsPerMinute":142.0,
                                    "transcript":"I led the backend migration cleanly.",
                                    "strengths":["Clear vocal delivery"],
                                    "improvements":["Add one more supporting sentence"],
                                    "unavailableMetrics":["confidence","tone","structure"]
                                  }
                                }"""
                            )
                        }
                    }
                    else -> jsonResponse(req, 404, """{"error":"not found"}""")
                }
            }

            val notifier = FakeReflectionNotifier()
            val syncRepo = RecordingSyncRepository(repo, api, auth, null, notifier)
            val finalRec = syncRepo.uploadAndSync(
                recordingId = "local-1",
                maxUploadRetries = 2,
                maxPollAttempts = 5,
                pollIntervalMs = 0L,
                retryBaseDelayMs = 0L
            )

            assertNotNull(finalRec)
            assertEquals("Bearer initial-jwt", capturedUploadAuthHeader)
            assertTrue(capturedMultipartText.contains("name=\"audio\""))
            assertTrue(capturedMultipartText.contains("Explain a project you are proud of"))
            assertTrue(capturedMultipartText.contains("local-1"))

            assertEquals(SyncStatus.COMPLETED, finalRec!!.syncStatus)
            assertEquals(ProcessingState.COMPLETED.name, finalRec.processingState)
            assertEquals("remote-99", finalRec.remoteId)
            assertEquals(82, finalRec.overallScore)
            assertEquals(85, finalRec.clarityScore)
            assertNull(finalRec.fillerWordsScore)
            assertEquals(1, finalRec.fillerWordsCount)
            assertEquals(2, finalRec.stutterCount)
            assertEquals("v2.1", finalRec.analysisVersion)
            assertTrue(finalRec.analysisJson?.contains("\"analysisVersion\":\"v2.1\"") == true)
            assertTrue(!finalRec.feedback.startsWith("Captured audio locally"))
            assertEquals(79, finalRec.pacingScore)
            assertEquals(80, finalRec.energyScore)
            assertNull(finalRec.confidenceScore)
            assertNull(finalRec.toneScore)
            assertNull(finalRec.structureScore)
            assertEquals(listOf("confidence", "tone", "structure"), finalRec.unavailableMetrics)
            assertEquals("I led the backend migration cleanly.", finalRec.transcript)
            assertEquals(2, pollCount)

            // Refresh again -> notification must NOT duplicate
            syncRepo.refreshStatusOnce("local-1")
            assertEquals(1, notifier.postedEvents.count { it.second == ReflectionNotificationManager.EVENT_RESULTS_READY })
        } finally {
            tempAudio.delete()
        }
    }

    @Test
    fun videoUploadUsesMediaPartSendsMetadataAndHandlesPermanent4xxWithoutRetry() = runTest {
        val tempVideo = createTempAudioFile(".mp4")
        try {
            val repo = InMemoryRecordingRepository()
            repo.save(
                Recording(
                    id = "vid-ok",
                    prompt = "Video pitch",
                    audioPath = tempVideo.absolutePath,
                    durationSeconds = 18,
                    isVideo = true,
                    mimeType = Recording.DEFAULT_VIDEO_MIME_TYPE,
                    videoWidth = 1080,
                    videoHeight = 1920,
                    hasAudioTrack = true,
                    hasVideoTrack = true
                )
            )
            repo.save(
                Recording(
                    id = "vid-422",
                    prompt = "Rejected video",
                    audioPath = tempVideo.absolutePath,
                    durationSeconds = 18,
                    isVideo = true,
                    mimeType = Recording.DEFAULT_VIDEO_MIME_TYPE
                )
            )

            var capturedPart = ""
            var rejectedCalls = 0
            val api = buildTestApi { req ->
                val bodyBuf = Buffer()
                req.body?.writeTo(bodyBuf)
                val bodyText = bodyBuf.readUtf8()
                when {
                    req.url.encodedPath == "/api/recordings/upload" && bodyText.contains("vid-ok") -> {
                        capturedPart = bodyText
                        jsonResponse(req, 201, """{"recording":{"id":"remote-vid","status":"queued"}}""")
                    }
                    req.url.encodedPath == "/api/recordings/upload" && bodyText.contains("vid-422") -> {
                        rejectedCalls += 1
                        jsonResponse(req, 422, """{"error":"Corrupted MP4","errorCode":"INVALID_MEDIA"}""")
                    }
                    req.url.encodedPath == "/api/recordings/remote-vid" -> {
                        jsonResponse(req, 200, """{"id":"remote-vid","status":"queued","processingState":"queued"}""")
                    }
                    else -> jsonResponse(req, 404, """{}""")
                }
            }

            val notifier = FakeReflectionNotifier()
            val syncRepo = RecordingSyncRepository(repo, api, ScriptableAuthSessionProvider(), null, notifier)
            val okRes = syncRepo.uploadAndSync("vid-ok", maxPollAttempts = 1, pollIntervalMs = 0L, retryBaseDelayMs = 0L)
            assertTrue(capturedPart.contains("name=\"media\""))
            assertTrue(capturedPart.contains("video/mp4"))
            assertTrue(capturedPart.contains("1080"))
            assertEquals(SyncStatus.UPLOADED, okRes?.syncStatus)
            assertEquals(ProcessingState.QUEUED.name, okRes?.processingState)
            assertEquals(100, okRes?.uploadProgressPercent)

            val rejRes = syncRepo.uploadAndSync("vid-422", maxUploadRetries = 3, maxPollAttempts = 1, pollIntervalMs = 0L, retryBaseDelayMs = 0L)
            assertEquals(1, rejectedCalls)
            assertEquals(SyncStatus.PERMANENT_FAILURE, rejRes?.syncStatus)
            assertEquals(ProcessingState.PERMANENT_FAILURE.name, rejRes?.processingState)
            assertEquals("INVALID_MEDIA", rejRes?.serverErrorCode)
            assertEquals(
                androidx.work.ListenableWorker.Result.success(),
                RecordingSyncWorker.classifyWorkerResult(rejRes!!, 0, true, tempVideo.length())
            )
            assertTrue(notifier.postedEvents.any { it == ("vid-422" to ReflectionNotificationManager.EVENT_PERMANENT_FAILURE) })
        } finally {
            tempVideo.delete()
        }
    }

    @Test
    fun offlineIoErrorBecomesWaitingForNetworkAndDeletedRecordingIsNeverResurrected() = runTest {
        val tempAudio = createTempAudioFile()
        try {
            val repo = InMemoryRecordingRepository()
            repo.save(Recording(id = "offline-1", prompt = "Offline take", audioPath = tempAudio.absolutePath, durationSeconds = 10))
            repo.save(Recording(id = "deleted-mid", prompt = "Delete me", audioPath = tempAudio.absolutePath, durationSeconds = 10))

            val api = buildTestApi { req ->
                val buf = Buffer()
                req.body?.writeTo(buf)
                val bodyText = buf.readUtf8()
                if (bodyText.contains("deleted-mid")) {
                    // Simulate user deleting recording while upload request is in flight
                    kotlinx.coroutines.runBlocking { repo.delete("deleted-mid") }
                    jsonResponse(req, 201, """{"recording":{"id":"remote-ghost","status":"uploaded"}}""")
                } else {
                    throw IOException("Network unreachable")
                }
            }

            val syncRepo = RecordingSyncRepository(repo, api, ScriptableAuthSessionProvider())
            val offlineRes = syncRepo.uploadAndSync("offline-1", maxUploadRetries = 2, pollIntervalMs = 0L, retryBaseDelayMs = 0L)
            assertEquals(SyncStatus.WAITING_FOR_NETWORK, offlineRes?.syncStatus)
            assertEquals(
                androidx.work.ListenableWorker.Result.retry(),
                RecordingSyncWorker.classifyWorkerResult(offlineRes!!, 0, true, tempAudio.length())
            )

            val ghostRes = syncRepo.uploadAndSync("deleted-mid", maxUploadRetries = 1, pollIntervalMs = 0L, retryBaseDelayMs = 0L)
            assertNull(ghostRes)
            assertNull(repo.getByIdOnce("deleted-mid"))
        } finally {
            tempAudio.delete()
        }
    }

    @Test
    fun refreshesExpiredTokenOn401AndTransitionsToAuthRequiredWhenRefreshFails() = runTest {
        val tempAudio = createTempAudioFile()
        try {
            val repo = InMemoryRecordingRepository()
            repo.save(
                Recording(
                    id = "local-auth-ok",
                    prompt = "Prompt A",
                    audioPath = tempAudio.absolutePath,
                    durationSeconds = 12
                )
            )
            repo.save(
                Recording(
                    id = "local-auth-expired",
                    prompt = "Prompt B",
                    audioPath = tempAudio.absolutePath,
                    durationSeconds = 15
                )
            )

            val authRefreshOk = ScriptableAuthSessionProvider(initialToken = "stale-jwt", refreshedToken = "fresh-jwt")
            val apiOk = buildTestApi { req ->
                val header = req.header("Authorization")
                if (req.url.encodedPath == "/api/recordings/upload") {
                    if (header == "Bearer stale-jwt") {
                        jsonResponse(req, 401, """{"error":"Invalid or expired token"}""")
                    } else {
                        jsonResponse(req, 201, """{"recording":{"id":"remote-ok","status":"uploaded"}}""")
                    }
                } else {
                    jsonResponse(req, 200, """{"id":"remote-ok","status":"processing"}""")
                }
            }
            val syncOk = RecordingSyncRepository(repo, apiOk, authRefreshOk)
            val resOk = syncOk.uploadAndSync("local-auth-ok", maxPollAttempts = 1, pollIntervalMs = 0L, retryBaseDelayMs = 0L)
            assertEquals(1, authRefreshOk.refreshCalls)
            assertEquals("remote-ok", resOk?.remoteId)
            assertEquals(SyncStatus.PROCESSING, resOk?.syncStatus)

            val authExpired = ScriptableAuthSessionProvider(initialToken = "stale-jwt", refreshedToken = null)
            val syncExpired = RecordingSyncRepository(repo, apiOk, authExpired)
            val resExpired = syncExpired.uploadAndSync("local-auth-expired", maxPollAttempts = 1, pollIntervalMs = 0L, retryBaseDelayMs = 0L)
            assertEquals(SyncStatus.AUTH_REQUIRED, resExpired?.syncStatus)
            assertTrue(File(tempAudio.absolutePath).exists())
        } finally {
            tempAudio.delete()
        }
    }

    @Test
    fun retriesTransientUploadFailuresAndMapsServerFailureStatesCleanly() = runTest {
        val tempAudio = createTempAudioFile()
        try {
            val repo = InMemoryRecordingRepository()
            repo.save(
                Recording(
                    id = "local-retry",
                    prompt = "Retry test",
                    audioPath = tempAudio.absolutePath,
                    durationSeconds = 10
                )
            )
            repo.save(
                Recording(
                    id = "local-perm-fail",
                    prompt = "Non-retryable server failure",
                    audioPath = tempAudio.absolutePath,
                    durationSeconds = 10,
                    remoteId = "remote-perm",
                    syncStatus = SyncStatus.PROCESSING
                )
            )

            var uploadAttempts = 0
            val api = buildTestApi { req ->
                when (req.url.encodedPath) {
                    "/api/recordings/upload" -> {
                        uploadAttempts += 1
                        if (uploadAttempts == 1) {
                            throw IOException("Simulated network drop")
                        }
                        if (uploadAttempts == 2) {
                            jsonResponse(req, 503, """{"error":"temporarily unavailable"}""")
                        } else {
                            jsonResponse(req, 201, """{"recording":{"id":"remote-retry","status":"uploaded"}}""")
                        }
                    }
                    "/api/recordings/remote-retry" -> {
                        jsonResponse(req, 200, """{"id":"remote-retry","status":"failed","error":"Audio corrupted"}""")
                    }
                    "/api/recordings/remote-perm" -> {
                        jsonResponse(req, 200, """{"id":"remote-perm","status":"failed","retryable":false,"errorCode":"UNSUPPORTED_CODEC","error":"Unsupported codec"}""")
                    }
                    else -> jsonResponse(req, 404, """{}""")
                }
            }

            val syncRepo = RecordingSyncRepository(repo, api, ScriptableAuthSessionProvider())
            val res = syncRepo.uploadAndSync(
                recordingId = "local-retry",
                maxUploadRetries = 3,
                maxPollAttempts = 2,
                pollIntervalMs = 0L,
                retryBaseDelayMs = 0L
            )
            assertEquals(3, uploadAttempts)
            assertEquals(SyncStatus.FAILED, res?.syncStatus)
            assertEquals("Audio corrupted", res?.lastError)

            val permRes = syncRepo.refreshStatusOnce("local-perm-fail")
            assertEquals(SyncStatus.PERMANENT_FAILURE, permRes?.syncStatus)
            assertEquals("UNSUPPORTED_CODEC", permRes?.serverErrorCode)

            val entity = res!!.toEntity()
            val roundTripped = Recording.fromEntity(entity)
            assertEquals(res.remoteId, roundTripped.remoteId)
            assertEquals(res.syncStatus, roundTripped.syncStatus)
            assertEquals(res.lastError, roundTripped.lastError)
            assertNull(roundTripped.confidenceScore)
            assertTrue(tempAudio.exists())
        } finally {
            tempAudio.delete()
        }
    }

    @Test
    fun retryAfterSignInRecoverStaleStatesAndCancelSyncWorkCorrectly() = runTest {
        val repo = InMemoryRecordingRepository()
        val oldDate = Date(System.currentTimeMillis() - 30L * 60L * 1000L)
        repo.save(Recording(id = "local-auth", prompt = "Auth", audioPath = "/tmp/a.m4a", durationSeconds = 5, userScope = Recording.LOCAL_SCOPE, syncStatus = SyncStatus.AUTH_REQUIRED))
        repo.save(Recording(id = "stale-up", prompt = "Stale", audioPath = "/tmp/b.m4a", durationSeconds = 5, syncStatus = SyncStatus.UPLOADING, updatedAt = oldDate))
        repo.save(Recording(id = "stale-exp", prompt = "Exp", audioPath = "/tmp/c.mp4", durationSeconds = 5, isVideo = true, publicExportState = PublicExportState.EXPORTING.name, updatedAt = oldDate))

        val scheduledIds = mutableListOf<String>()
        val cancelledIds = mutableListOf<String>()
        val scheduler = object : RecordingSyncScheduler {
            override fun scheduleUpload(recordingId: String) { scheduledIds += recordingId }
            override fun cancelSync(recordingId: String) { cancelledIds += recordingId }
        }

        val api = buildTestApi { req -> jsonResponse(req, 404, """{}""") }
        val syncRepo = RecordingSyncRepository(repo, api, ScriptableAuthSessionProvider(), scheduler)

        val recovered = syncRepo.recoverStaleStates()
        assertEquals(2, recovered)
        assertEquals(SyncStatus.UPLOAD_FAILED, repo.getByIdOnce("stale-up")?.syncStatus)
        assertEquals(PublicExportState.FAILED.name, repo.getByIdOnce("stale-exp")?.publicExportState)

        syncRepo.retryAfterSignIn("user-42")
        assertEquals("user-42", repo.getByIdOnce("local-auth")?.userScope)
        assertEquals(SyncStatus.LOCAL_CAPTURED, repo.getByIdOnce("local-auth")?.syncStatus)
        assertTrue("local-auth" in scheduledIds)

        syncRepo.cancelSync("local-auth")
        assertEquals(listOf("local-auth"), cancelledIds)
    }

    @Test
    fun chatRequestDefaultsToNonStreamingJsonAndParsesResponse() = runTest {
        var capturedBody = ""
        val api = buildTestApi { req ->
            val buffer = Buffer()
            req.body?.writeTo(buffer)
            capturedBody = buffer.readUtf8()
            jsonResponse(req, 200, """{"response":"Nice steady pacing."}""")
        }

        val response = api.sendChatMessage("Bearer jwt-1", ChatRequest(message = "How did I do?"))
        assertTrue(response.isSuccessful)
        assertTrue(capturedBody.contains("\"stream\":false"))
        assertEquals("Nice steady pacing.", response.body()?.response)
    }

    @Test
    fun workManagerRequestUsesConnectedNetworkExponentialBackoffAndUniqueName() {
        val request = WorkManagerRecordingSyncScheduler.buildUploadRequest("rec-abc")
        assertEquals("recording_sync_rec-abc", WorkManagerRecordingSyncScheduler.uniqueWorkName("rec-abc"))
        assertEquals(NetworkType.CONNECTED, request.workSpec.constraints.requiredNetworkType)
        assertEquals(BackoffPolicy.EXPONENTIAL, request.workSpec.backoffPolicy)
        assertEquals(30_000L, request.workSpec.backoffDelayDuration)
        assertEquals("rec-abc", request.workSpec.input.getString(RecordingSyncWorker.KEY_RECORDING_ID))
    }

    @Test
    fun schedulerRecoversPendingIncludingUploadingAndSerializesConcurrentSyncs() = runTest {
        val tempAudio = createTempAudioFile()
        try {
            val repo = InMemoryRecordingRepository()
            val scheduledIds = mutableListOf<String>()
            val scheduler = object : RecordingSyncScheduler {
                override fun scheduleUpload(recordingId: String) {
                    scheduledIds += recordingId
                }
            }

            repo.save(Recording(id = "r-local", prompt = "p1", audioPath = tempAudio.absolutePath, durationSeconds = 5, syncStatus = SyncStatus.LOCAL_CAPTURED))
            repo.save(Recording(id = "r-uploading", prompt = "p2", audioPath = tempAudio.absolutePath, durationSeconds = 5, syncStatus = SyncStatus.UPLOADING))
            repo.save(Recording(id = "r-failed-up", prompt = "p3", audioPath = tempAudio.absolutePath, durationSeconds = 5, syncStatus = SyncStatus.UPLOAD_FAILED))
            repo.save(Recording(id = "r-waiting", prompt = "p6", audioPath = tempAudio.absolutePath, durationSeconds = 5, syncStatus = SyncStatus.WAITING_FOR_NETWORK))
            repo.save(Recording(id = "r-done", prompt = "p4", audioPath = tempAudio.absolutePath, durationSeconds = 5, syncStatus = SyncStatus.COMPLETED))
            repo.save(Recording(id = "r-auth", prompt = "p5", audioPath = tempAudio.absolutePath, durationSeconds = 5, syncStatus = SyncStatus.AUTH_REQUIRED))

            var uploadCalls = 0
            val api = buildTestApi { req ->
                when (req.url.encodedPath) {
                    "/api/recordings/upload" -> {
                        uploadCalls += 1
                        jsonResponse(req, 201, """{"recording":{"id":"remote-conc","status":"uploaded"}}""")
                    }
                    "/api/recordings/remote-conc" -> {
                        jsonResponse(
                            req,
                            200,
                            """{"id":"remote-conc","status":"completed","durationSeconds":5,"analysis":{"overallScore":80,"clarityScore":80}}"""
                        )
                    }
                    else -> jsonResponse(req, 404, """{}""")
                }
            }

            val syncRepo = RecordingSyncRepository(repo, api, ScriptableAuthSessionProvider(), scheduler)
            syncRepo.enqueueUploadAndSync("r-local")
            syncRepo.retryPendingRecordings()

            assertTrue(scheduledIds.containsAll(listOf("r-local", "r-uploading", "r-failed-up", "r-waiting")))
            assertTrue("r-done" !in scheduledIds)
            assertTrue("r-auth" !in scheduledIds)

            val (first, second) = listOf(
                async { syncRepo.uploadAndSync("r-local", pollIntervalMs = 0L, retryBaseDelayMs = 0L) },
                async { syncRepo.uploadAndSync("r-local", pollIntervalMs = 0L, retryBaseDelayMs = 0L) }
            ).awaitAll()

            assertEquals(1, uploadCalls)
            assertEquals(SyncStatus.COMPLETED, first?.syncStatus)
            assertEquals(SyncStatus.COMPLETED, second?.syncStatus)
            assertTrue(tempAudio.exists())
        } finally {
            tempAudio.delete()
        }
    }

    @Test
    fun upload401AfterRefreshTransitionsToAuthRequiredAndBackendCodeKeyDecodes() = runTest {
        val tempAudio = createTempAudioFile()
        try {
            val repo = InMemoryRecordingRepository()
            repo.save(
                Recording(
                    id = "r-401",
                    userScope = "user-a",
                    prompt = "Auth check",
                    audioPath = tempAudio.absolutePath,
                    durationSeconds = 5,
                    syncStatus = SyncStatus.LOCAL_CAPTURED
                )
            )
            repo.save(
                Recording(
                    id = "r-415",
                    userScope = "user-a",
                    prompt = "Mime check",
                    audioPath = tempAudio.absolutePath,
                    durationSeconds = 5,
                    syncStatus = SyncStatus.LOCAL_CAPTURED
                )
            )
            val api = buildTestApi { req ->
                when (req.url.encodedPath) {
                    "/api/recordings/upload" -> {
                        val bodyText = req.body?.toString() ?: ""
                        if (req.header("Authorization") == "Bearer refreshed-jwt") {
                            jsonResponse(req, 401, """{"error":"Token rejected","code":"AUTH_REQUIRED"}""")
                        } else if (bodyText.isNotEmpty() && req.header("Authorization") == "Bearer reject-415") {
                            jsonResponse(req, 415, """{"error":"Unsupported format","code":"INVALID_MEDIA_SIGNATURE"}""")
                        } else {
                            jsonResponse(req, 401, """{"error":"Expired"}""")
                        }
                    }
                    else -> jsonResponse(req, 404, """{}""")
                }
            }
            val syncRepo401 = RecordingSyncRepository(repo, api, ScriptableAuthSessionProvider(initialToken = "expired", refreshedToken = "refreshed-jwt"))
            val res401 = syncRepo401.uploadAndSync("r-401", pollIntervalMs = 0L, retryBaseDelayMs = 0L)
            assertEquals(SyncStatus.AUTH_REQUIRED, res401?.syncStatus)
            assertEquals("AUTH_REQUIRED", res401?.serverErrorCode)

            val syncRepo415 = RecordingSyncRepository(repo, api, ScriptableAuthSessionProvider(initialToken = "reject-415", refreshedToken = "reject-415"))
            val res415 = syncRepo415.uploadAndSync("r-415", pollIntervalMs = 0L, retryBaseDelayMs = 0L)
            assertEquals(SyncStatus.PERMANENT_FAILURE, res415?.syncStatus)
            assertEquals("INVALID_MEDIA_SIGNATURE", res415?.serverErrorCode)
        } finally {
            tempAudio.delete()
        }
    }
}
