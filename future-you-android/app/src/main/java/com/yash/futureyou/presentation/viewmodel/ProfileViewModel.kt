package com.yash.futureyou.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.remote.AuthSessionState
import com.yash.futureyou.data.remote.EndpointMode
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.model.UserProfile
import com.yash.futureyou.domain.repository.RecordingRepository
import com.yash.futureyou.domain.repository.UserProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val userProfileRepository: UserProfileRepository,
    private val recordingRepository: RecordingRepository,
    private val authSessionProvider: AuthSessionProvider
) : ViewModel() {

    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile

    private val _averageScore = MutableStateFlow<Int?>(null)
    val averageScore: StateFlow<Int?> = _averageScore

    private val _sessionState = MutableStateFlow(AuthSessionState())
    val sessionState: StateFlow<AuthSessionState> = _sessionState

    private val _endpointMode = MutableStateFlow(EndpointMode.DEFAULT)
    val endpointMode: StateFlow<EndpointMode> = _endpointMode

    private val _authMessage = MutableStateFlow<String?>(null)
    val authMessage: StateFlow<String?> = _authMessage

    private val _isSigningIn = MutableStateFlow(false)
    val isSigningIn: StateFlow<Boolean> = _isSigningIn

    init {
        loadProfile()
        observeAuth()
    }

    private fun observeAuth() {
        viewModelScope.launch {
            authSessionProvider.sessionState.collect { _sessionState.value = it }
        }
        viewModelScope.launch {
            authSessionProvider.endpointMode.collect { _endpointMode.value = it }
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
                val scored = list.mapNotNull { rec ->
                    rec.overallScore?.takeIf {
                        rec.syncStatus == SyncStatus.COMPLETED || it > 0
                    }
                }
                _averageScore.value = if (scored.isNotEmpty()) {
                    scored.average().toInt()
                } else {
                    null
                }
            }
        }
    }

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            _isSigningIn.value = true
            _authMessage.value = null
            val res = authSessionProvider.signIn(email, password)
            _isSigningIn.value = false
            res.onSuccess {
                _authMessage.value = "Signed in as ${it.email ?: email.trim()}"
            }.onFailure { err ->
                _authMessage.value = err.message ?: "Sign-in failed"
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authSessionProvider.signOut()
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
