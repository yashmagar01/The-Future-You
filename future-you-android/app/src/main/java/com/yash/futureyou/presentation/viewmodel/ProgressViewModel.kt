package com.yash.futureyou.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yash.futureyou.data.preferences.AppPreferences
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.repository.ProgressSyncRepository
import com.yash.futureyou.data.repository.RecordingSyncRepository
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.ReflectionDisplayState
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.model.toDisplayState
import com.yash.futureyou.domain.repository.RecordingRepository
import com.yash.futureyou.domain.util.DailyActivity
import com.yash.futureyou.domain.util.StreakCalculator
import com.yash.futureyou.domain.util.StreakStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ProgressFilter(val label: String) {
    ALL("All"),
    READY("Ready"),
    PENDING("Processing"),
    NEEDS_ACTION("Needs action");

    fun matches(recording: Recording): Boolean {
        val state = recording.toDisplayState()
        return when (this) {
            ALL -> true
            READY -> state == ReflectionDisplayState.RESULTS_READY
            PENDING -> state in setOf(
                ReflectionDisplayState.SAVED_LOCAL,
                ReflectionDisplayState.WAITING_FOR_INTERNET,
                ReflectionDisplayState.UPLOADING,
                ReflectionDisplayState.UPLOAD_COMPLETED,
                ReflectionDisplayState.QUEUED,
                ReflectionDisplayState.ANALYZING
            )
            NEEDS_ACTION -> state in setOf(
                ReflectionDisplayState.TEMPORARY_FAILURE,
                ReflectionDisplayState.PERMANENT_FAILURE,
                ReflectionDisplayState.AUTH_REQUIRED
            )
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProgressViewModel @Inject constructor(
    private val recordingRepository: RecordingRepository,
    private val progressSyncRepository: ProgressSyncRepository,
    private val appPreferences: AppPreferences,
    private val authSessionProvider: AuthSessionProvider,
    private val recordingSyncRepository: RecordingSyncRepository
) : ViewModel() {

    private val _allRecordings = MutableStateFlow<List<Recording>>(emptyList())
    val allRecordings: StateFlow<List<Recording>> = _allRecordings

    private val _dailyActivity = MutableStateFlow<Map<Long, DailyActivity>>(emptyMap())
    val dailyActivity: StateFlow<Map<Long, DailyActivity>> = _dailyActivity

    private val _streakStats = MutableStateFlow(StreakStats())
    val streakStats: StateFlow<StreakStats> = _streakStats

    private val _lastSevenDays = MutableStateFlow<List<Pair<Long, Long>>>(emptyList())
    val lastSevenDays: StateFlow<List<Pair<Long, Long>>> = _lastSevenDays

    private val _averageScore = MutableStateFlow<Int?>(null)
    val averageScore: StateFlow<Int?> = _averageScore

    private val _dailyGoalMinutes = MutableStateFlow(5)
    val dailyGoalMinutes: StateFlow<Int> = _dailyGoalMinutes

    private val _filter = MutableStateFlow(ProgressFilter.ALL)
    val filter: StateFlow<ProgressFilter> = _filter

    private val activeScopeFlow = authSessionProvider.sessionState
        .map { state -> state.userId?.takeIf { it.isNotBlank() } ?: Recording.LOCAL_SCOPE }
        .distinctUntilChanged()

    init {
        viewModelScope.launch {
            activeScopeFlow
                .flatMapLatest { scope -> recordingRepository.getAllForScope(scope) }
                .collect { list ->
                    _allRecordings.value = list
                    _streakStats.value = StreakCalculator.compute(list)
                    _lastSevenDays.value = StreakCalculator.lastSevenDaysSeconds(list)
                    val scored = list.mapNotNull { rec ->
                        rec.overallScore?.takeIf { rec.syncStatus == SyncStatus.COMPLETED || it > 0 }
                    }
                    _averageScore.value = if (scored.isNotEmpty()) scored.average().toInt() else null
                }
        }
        viewModelScope.launch {
            progressSyncRepository.dailyActivity.collect { activityByDay ->
                _dailyActivity.value = activityByDay
            }
        }
        viewModelScope.launch {
            appPreferences.dailyGoalMinutes.collect { mins ->
                _dailyGoalMinutes.value = mins
            }
        }
    }

    fun setFilter(filter: ProgressFilter) {
        _filter.value = filter
    }

    fun deleteRecording(id: String) {
        viewModelScope.launch {
            recordingRepository.deleteWithMedia(id) { recordingSyncRepository.cancelSync(it) }
        }
    }
}
