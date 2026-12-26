package com.yash.futureyou

import androidx.lifecycle.ViewModelStore
import com.yash.futureyou.data.media.CameraCaptureErrorCodes
import com.yash.futureyou.data.media.CameraCaptureResult
import com.yash.futureyou.data.remote.AudioRecorderController
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.remote.AuthSessionState
import com.yash.futureyou.data.remote.EndpointMode
import com.yash.futureyou.data.remote.FutureYouApiService
import com.yash.futureyou.data.repository.RecordingSyncRepository
import com.yash.futureyou.data.storage.MediaExportManager
import com.yash.futureyou.data.storage.MediaValidationResult
import com.yash.futureyou.data.storage.MediaValidator
import com.yash.futureyou.domain.model.MediaValidationState
import com.yash.futureyou.domain.model.ProcessingState
import com.yash.futureyou.domain.model.PublicExportState
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.model.UserProfile
import com.yash.futureyou.domain.repository.RecordingRepository
import com.yash.futureyou.domain.repository.UserProfileRepository
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.viewmodel.CaptureMode
import com.yash.futureyou.presentation.viewmodel.RecordingUiState
import com.yash.futureyou.presentation.viewmodel.RecordingViewModel
import com.yash.futureyou.presentation.viewmodel.ReflectionCaptureDefaults
import com.yash.futureyou.presentation.viewmodel.ReflectionCaptureStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.Date
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private class RecordingVmTestRepository : RecordingRepository {
    val saved = MutableStateFlow<List<Recording>>(emptyList())
    var saveCallCount = 0

    override suspend fun save(recording: Recording) {
        saveCallCount += 1
        saved.value = listOf(recording) + saved.value.filterNot { it.id == recording.id }
    }

    override fun getById(id: String): Flow<Recording?> =
        saved.map { list -> list.find { it.id == id } }

    override suspend fun getByIdOnce(id: String): Recording? =
        saved.value.find { it.id == id }

    override suspend fun getBySyncStatuses(statuses: List<String>): List<Recording> =
        saved.value.filter { it.syncStatus in statuses }

    override fun getAll(): Flow<List<Recording>> = saved

    override fun getRecent(limit: Int): Flow<List<Recording>> =
        saved.map { it.take(limit) }

    override suspend fun getCount(): Int = saved.value.size

    override suspend fun getTotalDuration(): Long =
        saved.value.sumOf { it.durationSeconds.toLong() }

    override suspend fun delete(id: String) {
        saved.value = saved.value.filterNot { it.id == id }
    }

    override suspend fun deleteAll() {
        saved.value = emptyList()
    }
}

private class RecordingVmTestProfileRepository : UserProfileRepository {
    val profile = MutableStateFlow<UserProfile?>(UserProfile(hasCompletedOnboarding = true))

    override suspend fun save(profile: UserProfile) {
        this.profile.value = profile
    }

    override fun getCurrent(): Flow<UserProfile?> = profile

    override suspend fun delete() {
        profile.value = null
    }
}

private class RecordingVmTestAuthProvider(userId: String? = "user-42") : AuthSessionProvider {
    override val sessionState = MutableStateFlow(
        AuthSessionState(
            accessToken = if (userId != null) "tok" else null,
            userId = userId,
            expiresAtEpochMs = Long.MAX_VALUE
        )
    )
    override val endpointMode = MutableStateFlow(EndpointMode.DEFAULT)
    override suspend fun getValidAccessToken(forceRefresh: Boolean): String = "tok"
    override suspend fun signIn(email: String, password: String) = Result.success(sessionState.value)
    override suspend fun signInWithGoogleIdToken(idToken: String, rawNonce: String) = Result.success(sessionState.value)
    override suspend fun signOut() { sessionState.value = AuthSessionState() }
    override suspend fun setEndpointMode(mode: EndpointMode) { endpointMode.value = mode }
    override fun getActiveBaseUrl(): String = "https://api.example.test/"
}

private class RecordingVmTestAudioController : AudioRecorderController {
    var activePath: String = "/tmp/audio.m4a"
    override fun startRecording(ownerId: String): String = activePath
    override fun pauseRecording(ownerId: String) = Unit
    override fun resumeRecording(ownerId: String) = Unit
    override fun stopRecording(ownerId: String): String = activePath
    override fun cancelRecording(ownerId: String) = Unit
}

@OptIn(ExperimentalCoroutinesApi::class)
class RecordingViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createSyncRepo(recordingRepo: RecordingRepository): RecordingSyncRepository {
        val dummyApi = Retrofit.Builder()
            .baseUrl("https://api.example.test/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FutureYouApiService::class.java)
        return RecordingSyncRepository(recordingRepo, dummyApi, RecordingVmTestAuthProvider())
    }

    @Test
    fun captureLimitsAlignWithMediaValidatorUploadCap() {
        assertEquals(MediaValidator.MAX_REFLECTION_UPLOAD_BYTES, ReflectionCaptureDefaults.MAX_FILE_SIZE_BYTES)
        assertEquals(50L * 1024L * 1024L, ReflectionCaptureDefaults.MAX_FILE_SIZE_BYTES)
        assertEquals(300_000L, ReflectionCaptureDefaults.MAX_DURATION_MS)
        assertTrue(ReflectionCaptureDefaults.EFFECTIVE_CAMERA_MAX_BYTES < ReflectionCaptureDefaults.MAX_FILE_SIZE_BYTES)
        assertEquals(50L * 1024L * 1024L, RecordingUiState().maxFileSizeBytes)
        assertTrue(RecordingViewModel.isApproachingSizeLimit(41L * 1024L * 1024L, 50L * 1024L * 1024L))
        assertFalse(RecordingViewModel.isApproachingSizeLimit(20L * 1024L * 1024L, 50L * 1024L * 1024L))
    }

    @Test
    fun saarthiMoodMappingCoversEveryCaptureStage() {
        assertEquals(CompanionMood.WELCOMING, RecordingViewModel.moodForStage(ReflectionCaptureStage.READY))
        assertEquals(CompanionMood.LISTENING, RecordingViewModel.moodForStage(ReflectionCaptureStage.RECORDING))
        assertEquals(CompanionMood.PAUSED, RecordingViewModel.moodForStage(ReflectionCaptureStage.PAUSED))
        assertEquals(CompanionMood.THINKING, RecordingViewModel.moodForStage(ReflectionCaptureStage.FINALIZING))
        assertEquals(CompanionMood.THINKING, RecordingViewModel.moodForStage(ReflectionCaptureStage.VALIDATING))
        assertEquals(CompanionMood.ENCOURAGING, RecordingViewModel.moodForStage(ReflectionCaptureStage.PREVIEW))
        assertEquals(CompanionMood.THINKING, RecordingViewModel.moodForStage(ReflectionCaptureStage.SAVING))
        assertEquals(CompanionMood.ERROR, RecordingViewModel.moodForStage(ReflectionCaptureStage.ERROR))
    }

    @Test
    fun validationTransitionAcceptsValidVideoAndRejectsInvalidMedia() {
        val initial = RecordingUiState(
            stage = ReflectionCaptureStage.VALIDATING,
            captureMode = CaptureMode.VIDEO
        )
        val valid = MediaValidationResult(
            isValid = true,
            mimeType = "video/mp4",
            fileSizeBytes = 4_200_000L,
            durationSeconds = 18,
            width = 720,
            height = 1280,
            hasAudioTrack = true,
            hasVideoTrack = true
        )
        val previewState = RecordingViewModel.transitionOnValidationResult(
            initial,
            "/data/user/0/app/files/recordings/u/reflection_1.mp4",
            valid
        )
        assertEquals(ReflectionCaptureStage.PREVIEW, previewState.stage)
        assertEquals(CompanionMood.ENCOURAGING, previewState.saarthiMood)
        assertEquals("/data/user/0/app/files/recordings/u/reflection_1.mp4", previewState.previewFilePath)
        assertEquals(4_200_000L, previewState.recordedBytes)
        assertEquals(18_000L, previewState.durationMs)
        assertNull(previewState.errorMessage)

        val invalid = MediaValidationResult(
            isValid = false,
            mimeType = "video/mp4",
            fileSizeBytes = 0L,
            durationSeconds = 0,
            errorCode = MediaValidator.ERROR_MISSING_AUDIO_TRACK,
            errorMessage = "Video recording is missing an audio track."
        )
        val errorState = RecordingViewModel.transitionOnValidationResult(
            initial,
            "/data/user/0/app/files/recordings/u/bad.mp4",
            invalid
        )
        assertEquals(ReflectionCaptureStage.ERROR, errorState.stage)
        assertEquals(CompanionMood.ERROR, errorState.saarthiMood)
        assertNull(errorState.previewFilePath)
        assertEquals(MediaValidator.ERROR_MISSING_AUDIO_TRACK, errorState.errorCode)
        assertEquals("Video recording is missing an audio track.", errorState.errorMessage)
    }

    @Test
    fun rotationBindRefusalDuringActiveCaptureIsIgnored() {
        val refusal = "Finish or stop the current recording before changing camera settings."
        assertTrue(RecordingViewModel.shouldIgnoreCameraBindErrorDuringCapture(ReflectionCaptureStage.RECORDING, refusal))
        assertTrue(RecordingViewModel.shouldIgnoreCameraBindErrorDuringCapture(ReflectionCaptureStage.PAUSED, refusal))
        assertTrue(RecordingViewModel.shouldIgnoreCameraBindErrorDuringCapture(ReflectionCaptureStage.FINALIZING, refusal))
        assertTrue(RecordingViewModel.shouldIgnoreCameraBindErrorDuringCapture(ReflectionCaptureStage.PREVIEW, refusal))
        assertFalse(RecordingViewModel.shouldIgnoreCameraBindErrorDuringCapture(ReflectionCaptureStage.READY, "Camera disconnected."))
    }

    @Test
    fun finalizeErrorAndCancellationTransitionCleanly() {
        val recordingState = RecordingUiState(stage = ReflectionCaptureStage.FINALIZING, durationMs = 9_000L)
        val cancelled = RecordingViewModel.transitionOnCaptureFinalize(
            recordingState,
            CameraCaptureResult(null, 0L, 0L, CameraCaptureErrorCodes.CANCELLED, null)
        )
        assertEquals(ReflectionCaptureStage.READY, cancelled.stage)
        assertEquals(0L, cancelled.durationMs)
        assertNull(cancelled.errorMessage)

        val failed = RecordingViewModel.transitionOnCaptureFinalize(
            recordingState,
            CameraCaptureResult(null, 9_000L, 0L, CameraCaptureErrorCodes.ENCODING_ERROR, "Encoding failed.")
        )
        assertEquals(ReflectionCaptureStage.ERROR, failed.stage)
        assertEquals(CompanionMood.ERROR, failed.saarthiMood)
        assertEquals(CameraCaptureErrorCodes.ENCODING_ERROR, failed.errorCode)
    }

    @Test
    fun saveAndSubmitPreventsDoubleTapAndDispatchesExportAndEnqueueIndependently() = runTest {
        val repo = RecordingVmTestRepository()
        val profileRepo = RecordingVmTestProfileRepository()
        val syncRepo = createSyncRepo(repo)
        val exportedIds = mutableListOf<String>()
        val exportLatch = CountDownLatch(1)
        val enqueuedIds = mutableListOf<String>()
        val deletedPaths = mutableListOf<String>()
        val fixedNow = Date(1_735_200_000_000L)
        val validVideo = MediaValidationResult(
            isValid = true,
            mimeType = "video/mp4",
            fileSizeBytes = 3_500_000L,
            durationSeconds = 12,
            width = 720,
            height = 1280,
            hasAudioTrack = true,
            hasVideoTrack = true
        )

        val vm = RecordingViewModel(
            recordingRepository = repo,
            userProfileRepository = profileRepo,
            recordingSyncRepository = syncRepo,
            audioRecorderManager = RecordingVmTestAudioController(),
            authSessionProvider = RecordingVmTestAuthProvider("user-99"),
            videoExportAction = { id ->
                synchronized(exportedIds) { exportedIds += id }
                exportLatch.countDown()
                error("Simulated export failure must not block upload enqueue")
            },
            enqueueSyncAction = { id ->
                enqueuedIds += id
            },
            validateMediaAction = { _, _ -> validVideo },
            deleteFileAction = { path ->
                deletedPaths += path
                true
            },
            nowProvider = { fixedNow },
            ioDispatcher = testDispatcher
        )

        val fakePath = "/data/user/0/app/files/recordings/user-99/reflection_ok.mp4"
        vm.validateAndTransition(fakePath, isVideo = true, capturedDurationMs = 12_000L, capturedBytes = 3_500_000L)
        advanceUntilIdle()
        assertEquals(ReflectionCaptureStage.PREVIEW, vm.uiState.value.stage)

        val savedIds = mutableListOf<String>()
        vm.saveAndSubmit { savedIds += it }
        vm.saveAndSubmit { savedIds += it } // Rapid double-tap must be ignored
        advanceUntilIdle()

        assertEquals(1, repo.saveCallCount)
        assertEquals(1, savedIds.size)
        val savedId = savedIds.single()
        val row = repo.getByIdOnce(savedId)
        assertNotNull(row)
        requireNotNull(row)

        assertEquals("user-99", row.userScope)
        assertEquals(SyncStatus.LOCAL_CAPTURED, row.syncStatus)
        assertEquals(ProcessingState.NOT_SUBMITTED.name, row.processingState)
        assertEquals(MediaValidationState.SAVED_PRIVATE.name, row.mediaValidationState)
        assertEquals(PublicExportState.NOT_STARTED.name, row.publicExportState)
        assertTrue(MediaExportManager.isOwnedExportFileName(row.publicExportFileName))
        assertEquals("video/mp4", row.mimeType)
        assertEquals(3_500_000L, row.fileSizeBytes)
        assertEquals(12, row.durationSeconds)
        assertTrue(row.isVideo)
        assertEquals(720, row.videoWidth)
        assertEquals(1280, row.videoHeight)
        assertTrue(row.hasAudioTrack)
        assertTrue(row.hasVideoTrack)
        assertEquals(fakePath, row.audioPath)
        assertEquals("", row.feedback)

        assertEquals(listOf(savedId), enqueuedIds)
        assertTrue("Independent gallery export should have fired", exportLatch.await(2, TimeUnit.SECONDS))
        assertEquals(listOf(savedId), synchronized(exportedIds) { exportedIds.toList() })

        // Clearing ViewModel after saving MUST NEVER delete the saved file
        ViewModelStore().apply { put("recVm", vm) }.clear()
        assertTrue("Saved file must never be deleted in onCleared()", deletedPaths.isEmpty())
    }

    @Test
    fun retakeAndDiscardConfirmationDeleteUncommittedFileAndResetState() = runTest {
        val repo = RecordingVmTestRepository()
        val deletedPaths = mutableListOf<String>()
        val validVideo = MediaValidationResult(
            isValid = true,
            mimeType = "video/mp4",
            fileSizeBytes = 2_000_000L,
            durationSeconds = 9,
            width = 720,
            height = 1280,
            hasAudioTrack = true,
            hasVideoTrack = true
        )

        val vm = RecordingViewModel(
            recordingRepository = repo,
            userProfileRepository = RecordingVmTestProfileRepository(),
            recordingSyncRepository = createSyncRepo(repo),
            audioRecorderManager = RecordingVmTestAudioController(),
            validateMediaAction = { _, _ -> validVideo },
            deleteFileAction = { path ->
                deletedPaths += path
                true
            },
            ioDispatcher = testDispatcher
        )

        val firstPath = "/data/user/0/app/files/recordings/local/first.mp4"
        vm.validateAndTransition(firstPath, isVideo = true, capturedDurationMs = 9_000L, capturedBytes = 2_000_000L)
        advanceUntilIdle()
        assertEquals(ReflectionCaptureStage.PREVIEW, vm.uiState.value.stage)

        // Retake removes uncommitted preview file and resets cleanly to READY
        vm.retake()
        assertEquals(ReflectionCaptureStage.READY, vm.uiState.value.stage)
        assertNull(vm.uiState.value.previewFilePath)
        assertEquals(listOf(firstPath), deletedPaths)

        // Second capture tests explicit discard dialog flow
        val secondPath = "/data/user/0/app/files/recordings/local/second.mp4"
        vm.validateAndTransition(secondPath, isVideo = true, capturedDurationMs = 9_000L, capturedBytes = 2_000_000L)
        advanceUntilIdle()

        vm.requestDiscard()
        assertTrue(vm.uiState.value.showDiscardConfirm)
        vm.dismissDiscard()
        assertFalse(vm.uiState.value.showDiscardConfirm)
        assertEquals(ReflectionCaptureStage.PREVIEW, vm.uiState.value.stage)

        var discardedCalled = false
        vm.requestDiscard()
        vm.confirmDiscard { discardedCalled = true }
        assertTrue(discardedCalled)
        assertFalse(vm.uiState.value.showDiscardConfirm)
        assertEquals(ReflectionCaptureStage.READY, vm.uiState.value.stage)
        assertEquals(listOf(firstPath, secondPath), deletedPaths)
    }

    @Test
    fun invalidMediaDeletesCorruptTempFileAndMovesToError() = runTest {
        val repo = RecordingVmTestRepository()
        val deletedPaths = mutableListOf<String>()
        val vm = RecordingViewModel(
            recordingRepository = repo,
            userProfileRepository = RecordingVmTestProfileRepository(),
            recordingSyncRepository = createSyncRepo(repo),
            audioRecorderManager = RecordingVmTestAudioController(),
            validateMediaAction = { _, _ ->
                MediaValidationResult(
                    isValid = false,
                    mimeType = "video/mp4",
                    fileSizeBytes = 100L,
                    durationSeconds = 0,
                    errorCode = MediaValidator.ERROR_INVALID_CONTAINER,
                    errorMessage = "Corrupt MP4"
                )
            },
            deleteFileAction = { path ->
                deletedPaths += path
                true
            },
            ioDispatcher = testDispatcher
        )

        val badPath = "/data/user/0/app/files/recordings/local/corrupt.mp4"
        vm.validateAndTransition(badPath, isVideo = true, capturedDurationMs = 1_000L, capturedBytes = 100L)
        advanceUntilIdle()

        assertEquals(ReflectionCaptureStage.ERROR, vm.uiState.value.stage)
        assertEquals(CompanionMood.ERROR, vm.uiState.value.saarthiMood)
        assertEquals(listOf(badPath), deletedPaths)
        assertNull(vm.uiState.value.previewFilePath)
    }

    @Test
    fun audioFallbackSaveSetsNotApplicableExportStateAndNullDimensions() = runTest {
        val repo = RecordingVmTestRepository()
        val exportedIds = mutableListOf<String>()
        val enqueuedIds = mutableListOf<String>()
        val validAudio = MediaValidationResult(
            isValid = true,
            mimeType = "audio/mp4",
            fileSizeBytes = 250_000L,
            durationSeconds = 15,
            hasAudioTrack = true,
            hasVideoTrack = false
        )

        val vm = RecordingViewModel(
            recordingRepository = repo,
            userProfileRepository = RecordingVmTestProfileRepository(),
            recordingSyncRepository = createSyncRepo(repo),
            audioRecorderManager = RecordingVmTestAudioController(),
            videoExportAction = { exportedIds += it },
            enqueueSyncAction = { enqueuedIds += it },
            validateMediaAction = { _, _ -> validAudio },
            ioDispatcher = testDispatcher
        )

        vm.setCaptureMode(CaptureMode.AUDIO_FALLBACK)
        vm.validateAndTransition("/tmp/rec_audio.m4a", isVideo = false, capturedDurationMs = 15_000L, capturedBytes = 250_000L)
        advanceUntilIdle()

        var savedId: String? = null
        vm.saveAndSubmit { savedId = it }
        advanceUntilIdle()

        val row = repo.getByIdOnce(requireNotNull(savedId))
        requireNotNull(row)
        assertFalse(row.isVideo)
        assertEquals(PublicExportState.NOT_APPLICABLE.name, row.publicExportState)
        assertNull(row.publicExportFileName)
        assertNull(row.videoWidth)
        assertNull(row.videoHeight)
        assertFalse(row.hasVideoTrack)
        assertTrue(row.hasAudioTrack)
        assertEquals("", row.feedback)
        assertEquals(listOf(savedId), enqueuedIds)
        assertTrue(exportedIds.isEmpty())
    }
}
