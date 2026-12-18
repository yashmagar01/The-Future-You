package com.yash.futureyou.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yash.futureyou.data.remote.AudioRecorderController
import com.yash.futureyou.data.repository.RecordingSyncRepository
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.repository.RecordingRepository
import com.yash.futureyou.domain.repository.UserProfileRepository
import com.yash.futureyou.domain.util.StreakCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Date
import java.util.UUID
import javax.inject.Inject
import kotlin.math.log10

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

    init {
        viewModelScope.launch {
            val profile = runCatching { userProfileRepository.getCurrent().first() }.getOrNull()
            if (profile != null) {
                val personalized = buildPersonalizedPrompts(profile.selectedTopics, profile.primaryGoal)
                if (personalized.isNotEmpty()) {
                    _prompts.value = personalized
                }
            }
        }
    }

    fun getCurrentPrompt(): String {
        val list = _prompts.value
        return if (list.isNotEmpty()) list[_currentPromptIndex.value % list.size] else getDefaultPrompts().first()
    }

    fun getCurrentCategory(): String {
        val p = getCurrentPrompt().lowercase()
        return when {
            "interview" in p || "team" in p || "role" in p -> "Interview"
            "project" in p || "explain" in p || "demo" in p -> "Clarity"
            "challenge" in p || "failed" in p || "story" in p -> "Storytelling"
            "goal" in p || "feedback" in p || "skill" in p -> "Growth"
            else -> "Reflection"
        }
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

    /**
     * Reads live microphone amplitude normalized gently to 0f..1f for calm reactive feedback.
     */
    fun getCurrentAmplitude(): Float {
        val raw = audioRecorderManager.getMaxAmplitude(recorderOwnerId)
        if (raw <= 0) return 0f
        val db = 20.0 * log10(raw.toDouble())
        return ((db - 40.0) / 50.0).toFloat().coerceIn(0f, 1f)
    }

    fun saveCapturedRecording(durationSeconds: Int, onSaved: (String) -> Unit) {
        val id = UUID.randomUUID().toString()
        val recording = Recording(
            id = id,
            syncStatus = SyncStatus.LOCAL_CAPTURED,
            prompt = getCurrentPrompt(),
            promptCategory = getCurrentCategory().lowercase(),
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
        val all = runCatching { recordingRepository.getAll().first() }.getOrDefault(listOf(recording))
        val streak = StreakCalculator.compute(all)
        profile?.let { p ->
            val updated = p.copy(
                totalRecordings = all.size,
                totalDurationSeconds = all.sumOf { it.durationSeconds.toLong() },
                currentStreak = streak.currentStreak,
                longestStreak = maxOf(p.longestStreak, streak.longestStreak),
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

    private fun buildPersonalizedPrompts(topics: List<String>, goal: String): List<String> {
        val extras = buildList {
            if (topics.any { it.contains("HR", ignoreCase = true) || it.contains("interview", ignoreCase = true) } ||
                goal.contains("interview", ignoreCase = true)
            ) {
                add("Walk me through a project decision you would handle differently today")
                add("Tell me about a time you turned ambiguous feedback into clear progress")
            }
            if (topics.any { it.contains("technical", ignoreCase = true) || it.contains("course", ignoreCase = true) }) {
                add("Explain one complex concept from your field in under 60 seconds")
            }
            if (topics.any { it.contains("elevator", ignoreCase = true) || it.contains("demo", ignoreCase = true) }) {
                add("Give a concise 45-second pitch introducing yourself and what you build")
            }
            if (topics.any { it.contains("daily", ignoreCase = true) || it.contains("story", ignoreCase = true) }) {
                add("Share one small moment from today that shifted your perspective")
            }
        }
        return (extras + getDefaultPrompts()).distinct()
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
