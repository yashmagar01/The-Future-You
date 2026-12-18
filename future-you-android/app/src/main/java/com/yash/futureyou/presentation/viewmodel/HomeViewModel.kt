package com.yash.futureyou.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yash.futureyou.data.preferences.AppPreferences
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.model.UserProfile
import com.yash.futureyou.domain.repository.RecordingRepository
import com.yash.futureyou.domain.repository.UserProfileRepository
import com.yash.futureyou.domain.util.StreakCalculator
import com.yash.futureyou.domain.util.StreakStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel private constructor(
    private val recordingRepository: RecordingRepository,
    private val userProfileRepository: UserProfileRepository,
    private val appPreferences: AppPreferences?,
    @Suppress("UNUSED_PARAMETER") marker: Boolean
) : ViewModel() {

    @Inject
    constructor(
        recordingRepository: RecordingRepository,
        userProfileRepository: UserProfileRepository,
        appPreferences: AppPreferences
    ) : this(recordingRepository, userProfileRepository, appPreferences, true)

    constructor(
        recordingRepository: RecordingRepository,
        userProfileRepository: UserProfileRepository
    ) : this(recordingRepository, userProfileRepository, null, true)

    private val _recordings = MutableStateFlow<List<Recording>>(emptyList())
    val recordings: StateFlow<List<Recording>> = _recordings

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
            recordingRepository.getAll().collect { all ->
                _totalRecordings.value = all.size
                _totalDuration.value = all.sumOf { it.durationSeconds.toLong() }
                _streakStats.value = StreakCalculator.compute(all)
                val scored = all.mapNotNull { rec ->
                    rec.overallScore?.takeIf { rec.syncStatus == SyncStatus.COMPLETED || it > 0 }
                }
                _averageScore.value = if (scored.isNotEmpty()) scored.average().toInt() else null
                _latestAnalyzed.value = all.firstOrNull {
                    it.syncStatus == SyncStatus.COMPLETED || (it.overallScore != null && it.overallScore > 0)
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
