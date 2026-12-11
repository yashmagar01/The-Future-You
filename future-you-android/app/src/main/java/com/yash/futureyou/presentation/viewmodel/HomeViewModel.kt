package com.yash.futureyou.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yash.futureyou.domain.repository.RecordingRepository
import com.yash.futureyou.domain.repository.UserProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val recordingRepository: RecordingRepository,
    private val userProfileRepository: UserProfileRepository
) : ViewModel() {

    private val _recordings = MutableStateFlow<List<com.yash.futureyou.domain.model.Recording>>(emptyList())
    val recordings: StateFlow<List<com.yash.futureyou.domain.model.Recording>> = _recordings

    private val _profile = MutableStateFlow<com.yash.futureyou.domain.model.UserProfile?>(null)
    val profile: StateFlow<com.yash.futureyou.domain.model.UserProfile?> = _profile

    private val _totalRecordings = MutableStateFlow(0)
    val totalRecordings: StateFlow<Int> = _totalRecordings

    private val _totalDuration = MutableStateFlow(0L)
    val totalDuration: StateFlow<Long> = _totalDuration

    init {
        loadData()
    }

    fun loadData() {
        viewModelScope.launch {
            recordingRepository.getRecent(10).collect { recordings ->
                _recordings.value = recordings
            }
        }

        viewModelScope.launch {
            userProfileRepository.getCurrent().collect { profile ->
                _profile.value = profile
            }
        }

        viewModelScope.launch {
            recordingRepository.getCount().also { _totalRecordings.value = it }
        }

        viewModelScope.launch {
            recordingRepository.getTotalDuration().also { _totalDuration.value = it }
        }
    }

    fun formatDuration(seconds: Long): String {
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    }

    fun formatStreak(days: Int): String = "$days day${if (days != 1) "s" else ""}"
}