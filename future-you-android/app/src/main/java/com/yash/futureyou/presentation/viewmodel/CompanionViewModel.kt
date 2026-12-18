package com.yash.futureyou.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yash.futureyou.data.preferences.AppPreferences
import com.yash.futureyou.data.preferences.CompanionMessageRecord
import com.yash.futureyou.data.remote.AuthExpiredException
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.remote.AuthSessionState
import com.yash.futureyou.data.remote.ChatMessageDto
import com.yash.futureyou.data.remote.ChatRequest
import com.yash.futureyou.data.remote.FutureYouApiService
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.model.UserProfile
import com.yash.futureyou.domain.repository.RecordingRepository
import com.yash.futureyou.domain.repository.UserProfileRepository
import com.yash.futureyou.presentation.components.CompanionMood
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class CompanionViewModel @Inject constructor(
    private val apiService: FutureYouApiService,
    private val authSessionProvider: AuthSessionProvider,
    private val appPreferences: AppPreferences,
    private val recordingRepository: RecordingRepository,
    private val userProfileRepository: UserProfileRepository
) : ViewModel() {

    private val _messages = MutableStateFlow<List<CompanionMessageRecord>>(emptyList())
    val messages: StateFlow<List<CompanionMessageRecord>> = _messages

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending

    private val _mood = MutableStateFlow(CompanionMood.WELCOMING)
    val mood: StateFlow<CompanionMood> = _mood

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner

    private val _sessionState = MutableStateFlow(AuthSessionState())
    val sessionState: StateFlow<AuthSessionState> = _sessionState

    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile

    private val _latestRecording = MutableStateFlow<Recording?>(null)
    val latestRecording: StateFlow<Recording?> = _latestRecording

    private var currentSessionId: String = "android-default"

    init {
        viewModelScope.launch {
            appPreferences.companionMessages.collect { saved ->
                _messages.value = saved
            }
        }
        viewModelScope.launch {
            appPreferences.coachSessionId.collect { id ->
                currentSessionId = id
            }
        }
        viewModelScope.launch {
            authSessionProvider.sessionState.collect { state ->
                _sessionState.value = state
            }
        }
        viewModelScope.launch {
            userProfileRepository.getCurrent().collect { p ->
                _profile.value = p
            }
        }
        viewModelScope.launch {
            recordingRepository.getRecent(5).collect { list ->
                _latestRecording.value = list.firstOrNull {
                    it.syncStatus == SyncStatus.COMPLETED || (it.overallScore != null && it.overallScore > 0)
                } ?: list.firstOrNull()
            }
        }
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _isSending.value) return

        val userMsg = CompanionMessageRecord(
            id = UUID.randomUUID().toString(),
            role = "user",
            content = text,
            timestampMs = System.currentTimeMillis()
        )
        val historyForApi = _messages.value
            .filter { !it.isError }
            .takeLast(12)
            .map { ChatMessageDto(role = it.role, content = it.content) }

        val updatedWithUser = _messages.value + userMsg
        _messages.value = updatedWithUser
        _isSending.value = true
        _statusBanner.value = null
        _mood.value = CompanionMood.THINKING

        viewModelScope.launch {
            appPreferences.saveCompanionMessages(updatedWithUser)

            val result = runCatching {
                val token = authSessionProvider.getValidAccessToken(forceRefresh = false)
                val first = apiService.sendChatMessage(
                    bearerToken = "Bearer $token",
                    request = ChatRequest(
                        message = text,
                        sessionId = currentSessionId,
                        stream = false,
                        conversationHistory = historyForApi
                    )
                )
                if (first.code() == 401) {
                    val refreshed = authSessionProvider.getValidAccessToken(forceRefresh = true)
                    apiService.sendChatMessage(
                        bearerToken = "Bearer $refreshed",
                        request = ChatRequest(
                            message = text,
                            sessionId = currentSessionId,
                            stream = false,
                            conversationHistory = historyForApi
                        )
                    )
                } else {
                    first
                }
            }

            result.fold(
                onSuccess = { response ->
                    val body = response.body()
                    val replyText = body?.response?.takeIf { it.isNotBlank() }
                        ?: body?.reply?.takeIf { it.isNotBlank() }

                    if (response.isSuccessful && replyText != null) {
                        val assistantMsg = CompanionMessageRecord(
                            id = UUID.randomUUID().toString(),
                            role = "assistant",
                            content = replyText,
                            timestampMs = System.currentTimeMillis()
                        )
                        val nextList = _messages.value + assistantMsg
                        _messages.value = nextList
                        appPreferences.saveCompanionMessages(nextList)
                        _isSending.value = false
                        _mood.value = CompanionMood.SPEAKING
                        delay(1800L)
                        if (!_isSending.value) {
                            _mood.value = CompanionMood.ENCOURAGING
                        }
                    } else {
                        val serverErr = body?.error
                            ?: "Coach backend returned HTTP ${response.code()}."
                        appendError(serverErr)
                    }
                },
                onFailure = { err ->
                    val honestMessage = when (err) {
                        is AuthExpiredException ->
                            "Sign in from Profile to talk with your AI Coach."
                        is IOException ->
                            "Could not reach the coaching backend. Check your connection or backend server target in Profile."
                        else ->
                            err.message ?: "Unable to get a response from the AI Coach right now."
                    }
                    appendError(honestMessage)
                }
            )
        }
    }

    private suspend fun appendError(message: String) {
        val errorMsg = CompanionMessageRecord(
            id = UUID.randomUUID().toString(),
            role = "assistant",
            content = message,
            timestampMs = System.currentTimeMillis(),
            isError = true
        )
        val nextList = _messages.value + errorMsg
        _messages.value = nextList
        appPreferences.saveCompanionMessages(nextList)
        _statusBanner.value = message
        _isSending.value = false
        _mood.value = CompanionMood.ERROR
    }

    fun clearHistory() {
        viewModelScope.launch {
            appPreferences.clearCompanionMessages()
            _messages.value = emptyList()
            _statusBanner.value = null
            _mood.value = CompanionMood.WELCOMING
        }
    }

    fun refreshContextGreeting() {
        viewModelScope.launch {
            val latest = recordingRepository.getRecent(1).first().firstOrNull()
            _latestRecording.value = latest
            if (!_isSending.value && _mood.value != CompanionMood.ERROR) {
                _mood.value = if (latest?.syncStatus == SyncStatus.COMPLETED) {
                    CompanionMood.ENCOURAGING
                } else {
                    CompanionMood.WELCOMING
                }
            }
        }
    }
}
