package com.yash.futureyou.presentation.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yash.futureyou.domain.model.UserProfile
import com.yash.futureyou.domain.repository.UserProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.util.Date
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val userProfileRepository: UserProfileRepository
) : ViewModel() {

    // Compose-observable form state
    var role by mutableStateOf("")
    var primaryGoal by mutableStateOf("")
    var selectedTopics by mutableStateOf<Set<String>>(emptySet())
    var speakingStyle by mutableStateOf("")
    var comfortLevel by mutableStateOf("")
    var preferredLength by mutableIntStateOf(2)
    var languages by mutableStateOf<Set<String>>(emptySet())

    private val _hasCompletedOnboarding = MutableStateFlow<Boolean?>(null)
    val hasCompletedOnboarding: StateFlow<Boolean?> = _hasCompletedOnboarding

    init {
        checkOnboardingStatus()
    }

    private fun checkOnboardingStatus() {
        viewModelScope.launch {
            userProfileRepository.getCurrent().collect { profile ->
                _hasCompletedOnboarding.value = profile?.hasCompletedOnboarding == true
            }
        }
    }

    fun toggleTopic(topic: String) {
        selectedTopics = if (topic in selectedTopics) {
            selectedTopics - topic
        } else if (selectedTopics.size < 4) {
            selectedTopics + topic
        } else {
            selectedTopics
        }
    }

    fun toggleLanguage(language: String) {
        languages = if (language in languages) {
            languages - language
        } else {
            languages + language
        }
    }

    fun markOnboardingComplete() {
        viewModelScope.launch {
            val existing = userProfileRepository.getCurrent().firstOrNull()
            val now = Date()
            val profile = (existing ?: UserProfile(createdAt = now, updatedAt = now)).copy(
                role = role.ifBlank { existing?.role.orEmpty() },
                primaryGoal = primaryGoal.ifBlank { existing?.primaryGoal.orEmpty() },
                selectedTopics = if (selectedTopics.isNotEmpty()) selectedTopics.toList() else existing?.selectedTopics.orEmpty(),
                speakingStyle = speakingStyle.ifBlank { existing?.speakingStyle.orEmpty() },
                comfortLevel = comfortLevel.ifBlank { existing?.comfortLevel.orEmpty() },
                preferredLengthMinutes = preferredLength,
                languages = if (languages.isNotEmpty()) languages.toList() else existing?.languages.orEmpty(),
                hasCompletedOnboarding = true,
                updatedAt = now
            )
            userProfileRepository.save(profile)
            _hasCompletedOnboarding.value = true
        }
    }

    fun isStepValid(step: Int): Boolean {
        return when (step) {
            0 -> true // Welcome
            1 -> role.isNotBlank() && primaryGoal.isNotBlank()
            2 -> selectedTopics.size in 2..4
            3 -> speakingStyle.isNotBlank() && comfortLevel.isNotBlank()
            4 -> languages.isNotEmpty()
            else -> true
        }
    }
}
