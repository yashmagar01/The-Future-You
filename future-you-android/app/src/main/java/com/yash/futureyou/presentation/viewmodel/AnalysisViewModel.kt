package com.yash.futureyou.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.remote.AuthSessionState
import com.yash.futureyou.data.repository.RecordingSyncRepository
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.repository.RecordingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AnalysisViewModel @Inject constructor(
    private val recordingRepository: RecordingRepository,
    private val recordingSyncRepository: RecordingSyncRepository,
    private val authSessionProvider: AuthSessionProvider
) : ViewModel() {

    private val _recording = MutableStateFlow<Recording?>(null)
    val recording: StateFlow<Recording?> = _recording

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing

    private val _sessionState = MutableStateFlow(AuthSessionState())
    val sessionState: StateFlow<AuthSessionState> = _sessionState

    init {
        viewModelScope.launch {
            authSessionProvider.sessionState.collect { state ->
                _sessionState.value = state
            }
        }
    }

    fun loadRecording(recordingId: String) {
        viewModelScope.launch {
            recordingRepository.getById(recordingId).collect { rec ->
                _recording.value = rec
                _isSyncing.value = rec?.syncStatus in setOf(
                    SyncStatus.UPLOADING,
                    SyncStatus.UPLOADED,
                    SyncStatus.PROCESSING
                )
            }
        }
    }

    fun retrySync(recordingId: String) {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                recordingSyncRepository.uploadAndSync(recordingId)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun refreshStatus(recordingId: String) {
        viewModelScope.launch {
            recordingSyncRepository.refreshStatusOnce(recordingId)
        }
    }
}
