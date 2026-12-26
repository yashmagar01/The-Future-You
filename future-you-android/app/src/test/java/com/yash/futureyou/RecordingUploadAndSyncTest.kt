package com.yash.futureyou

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
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.repository.RecordingRepository
import androidx.work.BackoffPolicy
import androidx.work.NetworkType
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

    private fun createTempAudioFile(): File {
        val file = File.createTempFile("fy_android_test_", ".m4a")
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
                durationSeconds = 24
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
                                    "overallScore":82,
                                    "clarityScore":85,
                                    "paceScore":79,
                                    "toneScore":null,
                                    "confidenceScore":null,
                                    "energyScore":80,
                                    "structureScore":null,
                                    "fillerWordsCount":1,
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

            val syncRepo = RecordingSyncRepository(repo, api, auth)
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
            assertEquals("remote-99", finalRec.remoteId)
            assertEquals(82, finalRec.overallScore)
            assertEquals(85, finalRec.clarityScore)
            assertNull(finalRec.fillerWordsScore)
            assertEquals(1, finalRec.fillerWordsCount)
            assertEquals(79, finalRec.pacingScore)
            assertEquals(80, finalRec.energyScore)
            assertNull(finalRec.confidenceScore)
            assertNull(finalRec.toneScore)
            assertNull(finalRec.structureScore)
            assertEquals(listOf("confidence", "tone", "structure"), finalRec.unavailableMetrics)
            assertEquals("I led the backend migration cleanly.", finalRec.transcript)
            assertEquals(2, pollCount)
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

            // Case 1: 401 triggers refresh and succeeds on retry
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

            // Case 2: 401 where refresh fails -> AUTH_REQUIRED and local recording preserved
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
                    id = "local-job-failed",
                    prompt = "Failed job test",
                    audioPath = tempAudio.absolutePath,
                    durationSeconds = 10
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

            // Verify entity <-> domain persistence round-trip preserves nullable & sync fields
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

            assertTrue(scheduledIds.containsAll(listOf("r-local", "r-uploading", "r-failed-up")))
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
}
