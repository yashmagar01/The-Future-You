package com.yash.futureyou.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yash.futureyou.data.local.entity.PendingPlayScoreEntity
import com.yash.futureyou.data.play.LeaderboardEntry
import com.yash.futureyou.data.play.LevelProgress
import com.yash.futureyou.data.play.LevelResult
import com.yash.futureyou.data.play.PlayLevel
import com.yash.futureyou.data.play.PlayLevelsData
import com.yash.futureyou.data.play.PlayScoring
import com.yash.futureyou.data.play.PlayUserState
import com.yash.futureyou.data.play.ScoreBreakdown
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.remote.AuthSessionState
import com.yash.futureyou.data.repository.ProgressSyncRepository
import com.yash.futureyou.data.repository.ProgressSyncStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayViewModel @Inject constructor(
    private val progressSyncRepository: ProgressSyncRepository,
    private val authSessionProvider: AuthSessionProvider
) : ViewModel() {

    val levels: List<PlayLevel> = PlayLevelsData.allLevels

    val progressMap: StateFlow<Map<String, LevelProgress>> =
        progressSyncRepository.playLevelProgress.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap()
        )

    val userState: StateFlow<PlayUserState> =
        progressSyncRepository.playUserState.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PlayUserState()
        )

    val sessionState: StateFlow<AuthSessionState> =
        authSessionProvider.sessionState.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AuthSessionState()
        )

    val pendingScoreCount: StateFlow<Int> =
        progressSyncRepository.pendingScoreCount.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0
        )

    val conflictScores: StateFlow<List<PendingPlayScoreEntity>> =
        progressSyncRepository.conflictScores.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val conflictScoreCount: StateFlow<Int> =
        progressSyncRepository.conflictScoreCount.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0
        )

    val xpTrustBreakdown: StateFlow<PlayScoring.XpTrustBreakdown> =
        progressSyncRepository.xpTrustBreakdown.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PlayScoring.computeXpTrustBreakdown(
                userState = PlayUserState(),
                pendingSubmissions = emptyList(),
                serverDerivedXp = null,
                verifiedXp = 0,
                serverSummaryStatus = PlayScoring.ServerSummaryStatus.IDLE
            )
        )

    val syncStatus: StateFlow<ProgressSyncStatus> = progressSyncRepository.syncStatus
    val lastSyncMessage: StateFlow<String?> = progressSyncRepository.lastSyncMessage

    private val _lastResult = MutableStateFlow<LevelResult?>(null)
    val lastResult: StateFlow<LevelResult?> = _lastResult

    private val _leaderboard = MutableStateFlow<List<LeaderboardEntry>>(emptyList())
    val leaderboard: StateFlow<List<LeaderboardEntry>> = _leaderboard

    private val _leaderboardLevelId = MutableStateFlow<String?>(null)
    val leaderboardLevelId: StateFlow<String?> = _leaderboardLevelId

    private val _leaderboardLoading = MutableStateFlow(false)
    val leaderboardLoading: StateFlow<Boolean> = _leaderboardLoading

    private val _leaderboardError = MutableStateFlow<String?>(null)
    val leaderboardError: StateFlow<String?> = _leaderboardError

    fun submitLevelScore(
        levelId: String,
        score: Int,
        sessionId: String,
        breakdown: ScoreBreakdown?
    ) {
        viewModelScope.launch {
            val result = progressSyncRepository.recordPlayLevelResult(
                levelId = levelId,
                score = score,
                sessionId = sessionId,
                breakdown = breakdown
            )
            _lastResult.value = result
            if (result.cleared) {
                loadLeaderboard(levelId)
            }
        }
    }

    fun clearLastResult() {
        _lastResult.value = null
    }

    fun loadLeaderboard(levelId: String) {
        viewModelScope.launch {
            _leaderboardLevelId.value = levelId
            _leaderboardLoading.value = true
            _leaderboardError.value = null
            val res = progressSyncRepository.fetchLeaderboard(levelId)
            _leaderboardLoading.value = false
            res.onSuccess { entries ->
                _leaderboard.value = entries
            }.onFailure { err ->
                _leaderboard.value = emptyList()
                _leaderboardError.value = err.message ?: "Leaderboard unavailable."
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            progressSyncRepository.syncAllPending()
        }
    }

    fun statusFor(level: PlayLevel, progress: Map<String, LevelProgress>): LevelProgress =
        PlayScoring.getLevelStatus(level, progress)

    fun nextPlayableLevelOrNull(progress: Map<String, LevelProgress>): PlayLevel? =
        PlayScoring.getNextPlayableLevelOrNull(progress, levels)

    fun nextPlayableLevel(progress: Map<String, LevelProgress>): PlayLevel =
        PlayScoring.getNextPlayableLevel(progress, levels)
}
