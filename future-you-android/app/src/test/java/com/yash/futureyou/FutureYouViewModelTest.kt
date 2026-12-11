package com.yash.futureyou

import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.remote.AuthSessionState
import com.yash.futureyou.data.remote.EndpointMode
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.UserProfile
import com.yash.futureyou.domain.repository.RecordingRepository
import com.yash.futureyou.domain.repository.UserProfileRepository
import com.yash.futureyou.presentation.viewmodel.HomeViewModel
import com.yash.futureyou.presentation.viewmodel.OnboardingViewModel
import com.yash.futureyou.presentation.viewmodel.ProfileViewModel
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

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
    override suspend fun signOut() { sessionState.value = AuthSessionState() }
    override suspend fun setEndpointMode(mode: EndpointMode) { endpointMode.value = mode }
    override fun getActiveBaseUrl(): String = "http://10.0.2.2:3001/"
}

@OptIn(ExperimentalCoroutinesApi::class)
class FutureYouViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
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

        assertTrue(vm.hasCompletedOnboarding.value)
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
    }
}
