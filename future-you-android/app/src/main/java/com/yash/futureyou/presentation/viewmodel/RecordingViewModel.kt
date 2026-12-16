package com.yash.futureyou.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yash.futureyou.data.remote.AudioRecorderController
import com.yash.futureyou.data.repository.RecordingSyncRepository
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.repository.RecordingRepository
import com.yash.futureyou.domain.repository.UserProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Date
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class RecordingViewModel @Inject constructor(
    private val recordingRepository: RecordingRepository,
    private val userProfileRepository: UserProfileRepository,
    private val audioRecorderManager: AudioRecorderController,
    private val recordingSyncRepository: RecordingSyncRepository
) : ViewModel() {

    private val recorderOwnerId = UUID.randomUUID().toString()

    private val _prompts = MutableStateFlow(getDefaultPrompts())
    val prompts: StateFlow<List<String>> = _prompts

    private val _currentPromptIndex = MutableStateFlow(0)
    val currentPromptIndex: StateFlow<Int> = _currentPromptIndex

    private val _audioPath = MutableStateFlow("")
    val audioPath: StateFlow<String> = _audioPath

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    fun getCurrentPrompt(): String {
        val list = _prompts.value
        return if (list.isNotEmpty()) list[_currentPromptIndex.value % list.size] else getDefaultPrompts().first()
    }

    fun nextPrompt() {
        _currentPromptIndex.value = (_currentPromptIndex.value + 1) % _prompts.value.size
    }

    fun startCapture(): Boolean {
        return try {
            _errorMessage.value = null
            _audioPath.value = audioRecorderManager.startRecording(recorderOwnerId)
            true
        } catch (e: Exception) {
            _errorMessage.value = e.message ?: "Unable to start microphone recording"
            false
        }
    }

    fun pauseCapture() {
        audioRecorderManager.pauseRecording(recorderOwnerId)
    }

    fun resumeCapture() {
        audioRecorderManager.resumeRecording(recorderOwnerId)
    }

    fun stopCapture() {
        val path = audioRecorderManager.stopRecording(recorderOwnerId)
        if (path.isNotBlank()) {
            _audioPath.value = path
        }
    }

    fun cancelCapture() {
        audioRecorderManager.cancelRecording(recorderOwnerId)
        _audioPath.value = ""
    }

    fun saveCapturedRecording(durationSeconds: Int, onSaved: (String) -> Unit) {
        val id = UUID.randomUUID().toString()
        val recording = Recording(
            id = id,
            syncStatus = SyncStatus.LOCAL_CAPTURED,
            prompt = getCurrentPrompt(),
            audioPath = _audioPath.value,
            durationSeconds = durationSeconds,
            feedback = "Captured audio locally (${durationSeconds}s). Preparing upload for AI analysis.",
            createdAt = Date(),
            updatedAt = Date()
        )
        viewModelScope.launch {
            saveRecording(recording)
            recordingSyncRepository.enqueueUploadAndSync(id)
            onSaved(id)
        }
    }

    suspend fun saveRecording(recording: Recording) {
        recordingRepository.save(recording)
        val profile = userProfileRepository.getCurrent().first()
        profile?.let { p ->
            val updated = p.copy(
                totalRecordings = p.totalRecordings + 1,
                totalDurationSeconds = p.totalDurationSeconds + recording.durationSeconds,
                lastRecordingDate = Date(),
                updatedAt = Date()
            )
            userProfileRepository.save(updated)
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioRecorderManager.stopRecording(recorderOwnerId)
    }

    private fun getDefaultPrompts(): List<String> {
        return listOf(
            "Describe a challenge you overcame recently",
            "Explain a project you're proud of",
            "What's your biggest professional goal?",
            "Tell me about a time you failed and what you learned",
            "How would you introduce yourself to a new team?",
            "What's a skill you're currently improving?",
            "Describe your ideal work environment",
            "What's the best feedback you've ever received?"
        )
    }
}
