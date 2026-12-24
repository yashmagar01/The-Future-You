package com.yash.futureyou.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yash.futureyou.data.preferences.AppPreferences
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.remote.AuthSessionState
import com.yash.futureyou.data.remote.EndpointMode
import com.yash.futureyou.data.remote.GoogleCredentialSignInManager
import com.yash.futureyou.data.repository.ProgressSyncRepository
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.model.UserProfile
import com.yash.futureyou.domain.repository.RecordingRepository
import com.yash.futureyou.domain.repository.UserProfileRepository
import com.yash.futureyou.domain.util.StreakCalculator
import com.yash.futureyou.domain.util.StreakStats
import com.yash.futureyou.presentation.designsystem.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel private constructor(
    private val userProfileRepository: UserProfileRepository,
    private val recordingRepository: RecordingRepository,
    private val authSessionProvider: AuthSessionProvider,
    private val appPreferences: AppPreferences?,
    private val progressSyncRepository: ProgressSyncRepository?,
    @Suppress("UNUSED_PARAMETER") marker: Boolean
) : ViewModel() {

    @Inject
    constructor(
        userProfileRepository: UserProfileRepository,
        recordingRepository: RecordingRepository,
        authSessionProvider: AuthSessionProvider,
        appPreferences: AppPreferences,
        progressSyncRepository: ProgressSyncRepository
    ) : this(userProfileRepository, recordingRepository, authSessionProvider, appPreferences, progressSyncRepository, true)

    constructor(
        userProfileRepository: UserProfileRepository,
        recordingRepository: RecordingRepository,
        authSessionProvider: AuthSessionProvider
    ) : this(userProfileRepository, recordingRepository, authSessionProvider, null, null, true)

    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile

    private val _averageScore = MutableStateFlow<Int?>(null)
    val averageScore: StateFlow<Int?> = _averageScore

    private val _totalRecordings = MutableStateFlow(0)
    val totalRecordings: StateFlow<Int> = _totalRecordings

    private val _totalDurationSeconds = MutableStateFlow(0L)
    val totalDurationSeconds: StateFlow<Long> = _totalDurationSeconds

    private val _streakStats = MutableStateFlow(StreakStats())
    val streakStats: StateFlow<StreakStats> = _streakStats

    private val _sessionState = MutableStateFlow(AuthSessionState())
    val sessionState: StateFlow<AuthSessionState> = _sessionState

    private val _endpointMode = MutableStateFlow(EndpointMode.DEFAULT)
    val endpointMode: StateFlow<EndpointMode> = _endpointMode

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode

    private val _dailyGoalMinutes = MutableStateFlow(5)
    val dailyGoalMinutes: StateFlow<Int> = _dailyGoalMinutes

    private val _authMessage = MutableStateFlow<String?>(null)
    val authMessage: StateFlow<String?> = _authMessage

    private val _isSigningIn = MutableStateFlow(false)
    val isSigningIn: StateFlow<Boolean> = _isSigningIn

    private val _isGoogleSigningIn = MutableStateFlow(false)
    val isGoogleSigningIn: StateFlow<Boolean> = _isGoogleSigningIn

    init {
        loadProfile()
        observeAuth()
        observePreferences()
    }

    private fun observeAuth() {
        viewModelScope.launch {
            authSessionProvider.sessionState.collect { _sessionState.value = it }
        }
        viewModelScope.launch {
            authSessionProvider.endpointMode.collect { _endpointMode.value = it }
        }
    }

    private fun observePreferences() {
        appPreferences?.let { prefs ->
            viewModelScope.launch {
                prefs.themeMode.collect { _themeMode.value = it }
            }
            viewModelScope.launch {
                prefs.dailyGoalMinutes.collect { _dailyGoalMinutes.value = it }
            }
        }
    }

    fun loadProfile() {
        viewModelScope.launch {
            userProfileRepository.getCurrent().collect { profile ->
                _profile.value = profile
            }
        }
        viewModelScope.launch {
            recordingRepository.getAll().collect { list ->
                _totalRecordings.value = list.size
                _totalDurationSeconds.value = list.sumOf { it.durationSeconds.toLong() }
                _streakStats.value = StreakCalculator.compute(list)
                val scored = list.mapNotNull { rec ->
                    rec.overallScore?.takeIf {
                        rec.syncStatus == SyncStatus.COMPLETED || it > 0
                    }
                }
                _averageScore.value = if (scored.isNotEmpty()) scored.average().toInt() else null
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            _themeMode.value = mode
            appPreferences?.setThemeMode(mode)
        }
    }

    fun setDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            val safe = minutes.coerceIn(1, 60)
            _dailyGoalMinutes.value = safe
            appPreferences?.setDailyGoalMinutes(safe)
        }
    }

    fun signIn(email: String, password: String, onSuccess: (() -> Unit)? = null) {
        viewModelScope.launch {
            _isSigningIn.value = true
            _authMessage.value = null
            val res = authSessionProvider.signIn(email, password)
            _isSigningIn.value = false
            res.onSuccess { session ->
                syncAuthenticatedProfile(session)
                progressSyncRepository?.syncAfterSignInOrRefresh()
                _authMessage.value = null
                onSuccess?.invoke()
            }.onFailure { err ->
                _authMessage.value = err.message ?: "Sign-in failed"
            }
        }
    }

    fun setGoogleSigningIn(loading: Boolean) {
        _isGoogleSigningIn.value = loading
        if (loading) _authMessage.value = null
    }

    fun reportGoogleOutcomeMessage(message: String) {
        _isGoogleSigningIn.value = false
        _authMessage.value = message
    }

    fun completeGoogleSignIn(
        idToken: String,
        rawNonce: String,
        fallbackDisplayName: String? = null,
        fallbackAvatarUrl: String? = null,
        onSuccess: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            _isGoogleSigningIn.value = true
            _authMessage.value = null
            val res = authSessionProvider.signInWithGoogleIdToken(idToken, rawNonce)
            _isGoogleSigningIn.value = false
            res.onSuccess { session ->
                syncAuthenticatedProfile(
                    session,
                    fallbackDisplayName = fallbackDisplayName,
                    fallbackAvatarUrl = fallbackAvatarUrl
                )
                progressSyncRepository?.syncAfterSignInOrRefresh()
                _authMessage.value = null
                onSuccess?.invoke()
            }.onFailure { err ->
                _authMessage.value = err.message ?: "Google sign-in failed"
            }
        }
    }

    private suspend fun syncAuthenticatedProfile(
        session: AuthSessionState,
        fallbackDisplayName: String? = null,
        fallbackAvatarUrl: String? = null
    ) {
        val current = _profile.value ?: UserProfile()
        val resolvedName = session.displayName
            ?: fallbackDisplayName?.takeIf { it.isNotBlank() }
            ?: current.displayName
        val resolvedPhoto = session.avatarUrl
            ?: fallbackAvatarUrl?.takeIf { it.isNotBlank() }
            ?: current.photoUrl
        val resolvedEmail = session.email?.takeIf { it.isNotBlank() } ?: current.email
        val updated = current.copy(
            email = resolvedEmail,
            displayName = resolvedName,
            photoUrl = resolvedPhoto
        )
        if (updated != current) {
            userProfileRepository.save(updated)
            _profile.value = updated
        }
    }

    fun signOut(context: Context? = null) {
        viewModelScope.launch {
            authSessionProvider.signOut()
            if (context != null) {
                GoogleCredentialSignInManager.clearCredentialState(context)
            }
            _authMessage.value = "Signed out."
        }
    }

    fun setEndpointMode(mode: EndpointMode) {
        viewModelScope.launch {
            authSessionProvider.setEndpointMode(mode)
        }
    }

    suspend fun updateProfile(block: (UserProfile) -> UserProfile) {
        _profile.value?.let { current ->
            val updated = block(current)
            userProfileRepository.save(updated)
            _profile.value = updated
        }
    }

    fun resetOnboarding() {
        viewModelScope.launch {
            _profile.value?.let { current ->
                userProfileRepository.save(current.copy(hasCompletedOnboarding = false))
            }
        }
    }
}
