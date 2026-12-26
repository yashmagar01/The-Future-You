package com.yash.futureyou

import androidx.lifecycle.ViewModelStore
import com.yash.futureyou.data.remote.AudioRecorderController
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.remote.AuthSessionState
import com.yash.futureyou.data.remote.EndpointMode
import com.yash.futureyou.data.remote.FutureYouApiService
import com.yash.futureyou.data.repository.RecordingSyncRepository
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.model.UserProfile
import com.yash.futureyou.domain.repository.RecordingRepository
import com.yash.futureyou.domain.repository.UserProfileRepository
import com.yash.futureyou.presentation.viewmodel.AnalysisViewModel
import com.yash.futureyou.presentation.viewmodel.HomeViewModel
import com.yash.futureyou.presentation.viewmodel.OnboardingViewModel
import com.yash.futureyou.presentation.viewmodel.ProfileViewModel
import com.yash.futureyou.presentation.viewmodel.RecordingViewModel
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
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

private class FakeUserProfileRepository : UserProfileRepository {
    val profileFlow = MutableStateFlow<UserProfile?>(null)

    override suspend fun save(profile: UserProfile) {
        profileFlow.value = profile
    }

    override fun getCurrent(): Flow<UserProfile?> = profileFlow

    override suspend fun delete() {
        profileFlow.value = null
    }
}

private class FakeRecordingRepository : RecordingRepository {
    private val itemsFlow = MutableStateFlow<List<Recording>>(emptyList())

    override suspend fun save(recording: Recording) {
        itemsFlow.value = listOf(recording) + itemsFlow.value.filterNot { it.id == recording.id }
    }

    override fun getById(id: String): Flow<Recording?> =
        itemsFlow.map { list -> list.find { it.id == id } }

    override suspend fun getByIdOnce(id: String): Recording? =
        itemsFlow.value.find { it.id == id }

    override suspend fun getBySyncStatuses(statuses: List<String>): List<Recording> =
        itemsFlow.value.filter { it.syncStatus in statuses }

    override fun getAll(): Flow<List<Recording>> = itemsFlow

    override fun getRecent(limit: Int): Flow<List<Recording>> =
        itemsFlow.map { it.take(limit) }

    override suspend fun getCount(): Int = itemsFlow.value.size

    override suspend fun getTotalDuration(): Long =
        itemsFlow.value.sumOf { it.durationSeconds.toLong() }

    override suspend fun delete(id: String) {
        itemsFlow.value = itemsFlow.value.filterNot { it.id == id }
    }

    override suspend fun deleteAll() {
        itemsFlow.value = emptyList()
    }
}

private class FakeAuthSessionProvider : AuthSessionProvider {
    override val sessionState = MutableStateFlow(AuthSessionState(accessToken = "token-1", refreshToken = "refresh-1", expiresAtEpochMs = Long.MAX_VALUE))
    override val endpointMode = MutableStateFlow(EndpointMode.DEFAULT)
    override suspend fun getValidAccessToken(forceRefresh: Boolean): String = "token-1"
    override suspend fun signIn(email: String, password: String) = Result.success(sessionState.value)
    override suspend fun signInWithGoogleIdToken(idToken: String, rawNonce: String) = Result.success(sessionState.value)
    override suspend fun signOut() { sessionState.value = AuthSessionState() }
    override suspend fun setEndpointMode(mode: EndpointMode) { endpointMode.value = mode }
    override fun getActiveBaseUrl(): String = "http://10.0.2.2:3001/"
}

@OptIn(ExperimentalCoroutinesApi::class)
class FutureYouViewModelTest {

    companion object {
        @JvmStatic
        @BeforeClass
        fun setUp() {
            Dispatchers.setMain(StandardTestDispatcher())
        }

        @JvmStatic
        @AfterClass
        fun tearDown() {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun onboardingValidationAndCompletionPersistProfile() = runTest {
        val profileRepo = FakeUserProfileRepository()
        val vm = OnboardingViewModel(profileRepo)

        assertTrue(vm.isStepValid(0))
        assertFalse(vm.isStepValid(1))

        vm.role = "Job seeker"
        vm.primaryGoal = "Ace interviews"
        assertTrue(vm.isStepValid(1))

        vm.toggleTopic("Mock interview (HR)")
        assertFalse(vm.isStepValid(2))
        vm.toggleTopic("Elevator pitch / career summary")
        assertTrue(vm.isStepValid(2))

        vm.speakingStyle = "Clear & formal"
        vm.comfortLevel = "Very comfortable"
        assertTrue(vm.isStepValid(3))

        vm.toggleLanguage("English")
        assertTrue(vm.isStepValid(4))

        vm.markOnboardingComplete()
        advanceUntilIdle()

        assertEquals(true, vm.hasCompletedOnboarding.value)
        assertEquals("Job seeker", profileRepo.profileFlow.value?.role)
        assertEquals(2, profileRepo.profileFlow.value?.selectedTopics?.size)
    }

    @Test
    fun homeAndProfileViewModelsAggregateRecordingsAccurately() = runTest {
        val profileRepo = FakeUserProfileRepository()
        val recordingRepo = FakeRecordingRepository()
        recordingRepo.save(
            Recording(
                id = "rec-1",
                prompt = "Test prompt",
                audioPath = "/tmp/a.m4a",
                durationSeconds = 90,
                overallScore = 82
            )
        )
        recordingRepo.save(
            Recording(
                id = "rec-2",
                prompt = "Second prompt",
                audioPath = "/tmp/b.m4a",
                durationSeconds = 30,
                overallScore = 90
            )
        )

        val homeVm = HomeViewModel(recordingRepo, profileRepo)
        val profileVm = ProfileViewModel(profileRepo, recordingRepo, FakeAuthSessionProvider())
        advanceUntilIdle()

        assertEquals(2, homeVm.totalRecordings.value)
        assertEquals(120L, homeVm.totalDuration.value)
        assertEquals("2m", homeVm.formatDuration(120))
        assertEquals(86, profileVm.averageScore.value)

        // Saving a third recording reactively updates HomeViewModel totals
        recordingRepo.save(
            Recording(
                id = "rec-3",
                prompt = "Third prompt",
                audioPath = "/tmp/c.m4a",
                durationSeconds = 60,
                overallScore = 88
            )
        )
        advanceUntilIdle()
        assertEquals(3, homeVm.totalRecordings.value)
        assertEquals(180L, homeVm.totalDuration.value)
    }

    @Test
    fun onboardingStateStartsNullUntilProfileRepositoryEmits() = runTest {
        val completedRepo = FakeUserProfileRepository()
        completedRepo.save(UserProfile(hasCompletedOnboarding = true))
        val completedVm = OnboardingViewModel(completedRepo)

        assertNull(completedVm.hasCompletedOnboarding.value)
        advanceUntilIdle()
        assertEquals(true, completedVm.hasCompletedOnboarding.value)

        val emptyRepo = FakeUserProfileRepository()
        val emptyVm = OnboardingViewModel(emptyRepo)
        assertNull(emptyVm.hasCompletedOnboarding.value)
        advanceUntilIdle()
        assertEquals(false, emptyVm.hasCompletedOnboarding.value)
    }

    @Test
    fun recordingViewModelOnClearedOnlyStopsSessionItOwns() = runTest {
        val controller = object : AudioRecorderController {
            var activeOwnerId: String? = null
            var isRecording: Boolean = false
            var counter = 0
            var lastPath: String = ""

            override fun startRecording(ownerId: String): String {
                activeOwnerId = ownerId
                isRecording = true
                counter += 1
                lastPath = "/tmp/rec_$counter.m4a"
                return lastPath
            }

            override fun pauseRecording(ownerId: String) {
                if (activeOwnerId != ownerId) return
            }

            override fun resumeRecording(ownerId: String) {
                if (activeOwnerId != ownerId) return
            }

            override fun stopRecording(ownerId: String): String {
                if (activeOwnerId != ownerId) return ""
                isRecording = false
                activeOwnerId = null
                return lastPath
            }

            override fun cancelRecording(ownerId: String) {
                if (activeOwnerId != ownerId) return
                isRecording = false
                activeOwnerId = null
                lastPath = ""
            }
        }

        val recordingRepo = FakeRecordingRepository()
        val profileRepo = FakeUserProfileRepository()
        val dummyApi = Retrofit.Builder()
            .baseUrl("https://api.example.test/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FutureYouApiService::class.java)
        val syncRepo = RecordingSyncRepository(recordingRepo, dummyApi, FakeAuthSessionProvider())

        val vmA = RecordingViewModel(recordingRepo, profileRepo, controller, syncRepo)
        val vmB = RecordingViewModel(recordingRepo, profileRepo, controller, syncRepo)

        assertTrue(vmA.startCapture())
        assertTrue(controller.isRecording)

        assertTrue(vmB.startCapture())
        assertTrue(controller.isRecording)

        // Clearing vmA after vmB took ownership must NOT stop vmB's active capture
        ViewModelStore().apply { put("vmA", vmA) }.clear()
        assertTrue(controller.isRecording)

        // Explicit stop & cancel on vmB continue to work
        vmB.stopCapture()
        assertFalse(controller.isRecording)
        assertEquals("/tmp/rec_2.m4a", vmB.audioPath.value)

        assertTrue(vmB.startCapture())
        vmB.cancelCapture()
        assertFalse(controller.isRecording)
        assertEquals("", vmB.audioPath.value)

        // Clearing vmB while vmB owns the active capture DOES stop it
        assertTrue(vmB.startCapture())
        assertTrue(controller.isRecording)
        ViewModelStore().apply { put("vmB", vmB) }.clear()
        assertFalse(controller.isRecording)
    }

    @Test
    fun analysisViewModelCancelsPreviousCollectorWhenSwitchingRecordings() = runTest {
        val recordingRepo = FakeRecordingRepository()
        val recA = Recording(
            id = "rec-A",
            prompt = "Prompt A",
            audioPath = "/tmp/a.m4a",
            durationSeconds = 20,
            syncStatus = SyncStatus.UPLOADING
        )
        val recB = Recording(
            id = "rec-B",
            prompt = "Prompt B",
            audioPath = "/tmp/b.m4a",
            durationSeconds = 30,
            syncStatus = SyncStatus.PROCESSING
        )
        recordingRepo.save(recA)
        recordingRepo.save(recB)

        val dummyApi = Retrofit.Builder()
            .baseUrl("https://api.example.test/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FutureYouApiService::class.java)
        val syncRepo = RecordingSyncRepository(recordingRepo, dummyApi, FakeAuthSessionProvider())
        val vm = AnalysisViewModel(recordingRepo, syncRepo, FakeAuthSessionProvider())

        vm.loadRecording("rec-A")
        advanceUntilIdle()
        assertEquals("rec-A", vm.recording.value?.id)
        assertTrue(vm.isSyncing.value)

        vm.loadRecording("rec-B")
        advanceUntilIdle()
        assertEquals("rec-B", vm.recording.value?.id)
        assertTrue(vm.isSyncing.value)

        // Emit an update for rec-A; its cancelled collector must NOT overwrite rec-B
        recordingRepo.save(
            recA.copy(
                syncStatus = SyncStatus.COMPLETED,
                overallScore = 99
            )
        )
        advanceUntilIdle()

        assertEquals("rec-B", vm.recording.value?.id)
        assertNull(vm.recording.value?.overallScore)
        assertTrue(vm.isSyncing.value)

        ViewModelStore().apply { put("analysisVm", vm) }.clear()
    }
}
