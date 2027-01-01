package com.yash.futureyou.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yash.futureyou.data.preferences.AppPreferences
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.repository.ProgressSyncRepository
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.model.UserProfile
import com.yash.futureyou.domain.repository.RecordingRepository
import com.yash.futureyou.domain.repository.UserProfileRepository
import com.yash.futureyou.domain.util.DailyActivity
import com.yash.futureyou.domain.util.StreakCalculator
import com.yash.futureyou.domain.util.StreakStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel private constructor(
    private val recordingRepository: RecordingRepository,
    private val userProfileRepository: UserProfileRepository,
    private val appPreferences: AppPreferences?,
    private val authSessionProvider: AuthSessionProvider?,
    private val progressSyncRepository: ProgressSyncRepository?,
    @Suppress("UNUSED_PARAMETER") marker: Boolean
) : ViewModel() {

    @Inject
    constructor(
        recordingRepository: RecordingRepository,
        userProfileRepository: UserProfileRepository,
        appPreferences: AppPreferences,
        authSessionProvider: AuthSessionProvider,
        progressSyncRepository: ProgressSyncRepository
    ) : this(recordingRepository, userProfileRepository, appPreferences, authSessionProvider, progressSyncRepository, true)

    constructor(
        recordingRepository: RecordingRepository,
        userProfileRepository: UserProfileRepository
    ) : this(recordingRepository, userProfileRepository, null, null, null, true)

    private val _recordings = MutableStateFlow<List<Recording>>(emptyList())
    val recordings: StateFlow<List<Recording>> = _recordings

    private val _dailyActivity = MutableStateFlow<Map<Long, DailyActivity>>(emptyMap())
    val dailyActivity: StateFlow<Map<Long, DailyActivity>> = _dailyActivity

    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile

    private val _totalRecordings = MutableStateFlow(0)
    val totalRecordings: StateFlow<Int> = _totalRecordings

    private val _totalDuration = MutableStateFlow(0L)
    val totalDuration: StateFlow<Long> = _totalDuration

    private val _streakStats = MutableStateFlow(StreakStats())
    val streakStats: StateFlow<StreakStats> = _streakStats

    private val _averageScore = MutableStateFlow<Int?>(null)
    val averageScore: StateFlow<Int?> = _averageScore

    private val _latestAnalyzed = MutableStateFlow<Recording?>(null)
    val latestAnalyzed: StateFlow<Recording?> = _latestAnalyzed

    private val _dailyGoalMinutes = MutableStateFlow(5)
    val dailyGoalMinutes: StateFlow<Int> = _dailyGoalMinutes

    private val activeScopeFlow = (authSessionProvider?.sessionState?.map { state ->
        state.userId?.takeIf { it.isNotBlank() } ?: Recording.LOCAL_SCOPE
    } ?: flowOf(Recording.LOCAL_SCOPE)).distinctUntilChanged()

    init {
        loadData()
    }

    fun loadData() {
        viewModelScope.launch {
            activeScopeFlow
                .flatMapLatest { scope -> recordingRepository.getRecentForScope(scope, 10) }
                .collect { recordings ->
                    _recordings.value = recordings
                }
        }

        viewModelScope.launch {
            userProfileRepository.getCurrent().collect { profile ->
                _profile.value = profile
            }
        }

        viewModelScope.launch {
            activeScopeFlow
                .flatMapLatest { scope ->
                    recordingRepository.getAllForScope(scope).map { list -> scope to list }
                }
                .collect { (scope, all) ->
                    _totalRecordings.value = runCatching {
                        recordingRepository.getCountForScope(scope)
                    }.getOrDefault(all.size)
                    _totalDuration.value = runCatching {
                        recordingRepository.getTotalDurationForScope(scope)
                    }.getOrDefault(all.sumOf { it.durationSeconds.toLong() })
                    _streakStats.value = StreakCalculator.compute(all)
                    val scored = all.mapNotNull { rec ->
                        rec.overallScore?.takeIf { rec.syncStatus == SyncStatus.COMPLETED || it > 0 }
                    }
                    _averageScore.value = if (scored.isNotEmpty()) scored.average().toInt() else null
                    _latestAnalyzed.value = all.firstOrNull {
                        it.syncStatus == SyncStatus.COMPLETED && it.overallScore != null
                    } ?: all.firstOrNull {
                        it.syncStatus == SyncStatus.COMPLETED || (it.overallScore != null && it.overallScore > 0)
                    }
                }
        }

        progressSyncRepository?.let { progressRepo ->
            viewModelScope.launch {
                progressRepo.dailyActivity.collect { activityByDay ->
                    _dailyActivity.value = activityByDay
                }
            }
        }

        appPreferences?.let { prefs ->
            viewModelScope.launch {
                prefs.dailyGoalMinutes.collect { mins ->
                    _dailyGoalMinutes.value = mins
                }
            }
        }
    }

    fun formatDuration(seconds: Long): String {
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    }

    fun formatStreak(days: Int): String = "$days day${if (days != 1) "s" else ""}"
}
