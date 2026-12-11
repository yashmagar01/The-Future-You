package com.yash.futureyou.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    private val recordingRepository: RecordingRepository
) : ViewModel() {

    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile

    private val _averageScore = MutableStateFlow<Int?>(null)
    val averageScore: StateFlow<Int?> = _averageScore

    init {
        loadProfile()
    }

    fun loadProfile() {
        viewModelScope.launch {
            userProfileRepository.getCurrent().collect { profile ->
                _profile.value = profile
            }
        }
        viewModelScope.launch {
            recordingRepository.getAll().collect { list ->
                val scored = list.filter { it.overallScore > 0 }
                _averageScore.value = if (scored.isNotEmpty()) {
                    scored.map { it.overallScore }.average().toInt()
                } else {
                    null
                }
            }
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
