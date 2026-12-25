package com.yash.futureyou.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yash.futureyou.data.learn.LearnCourseLesson
import com.yash.futureyou.data.learn.LearnLessonProgress
import com.yash.futureyou.data.learn.LessonLevel
import com.yash.futureyou.data.repository.ProgressSyncRepository
import com.yash.futureyou.data.repository.ProgressSyncStatus
import com.yash.futureyou.data.sharedcontent.SharedContentCatalog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LearnViewModel @Inject constructor(
    private val progressSyncRepository: ProgressSyncRepository
) : ViewModel() {

    val lessons: List<LearnCourseLesson> = SharedContentCatalog.bundle.courseLessons

    val progressMap: StateFlow<Map<String, LearnLessonProgress>> =
        progressSyncRepository.learnProgress.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap()
        )

    val syncStatus: StateFlow<ProgressSyncStatus> = progressSyncRepository.syncStatus

    val lastSyncMessage: StateFlow<String?> = progressSyncRepository.lastSyncMessage

    private val _selectedLevelFilter = MutableStateFlow<LessonLevel?>(null)
    val selectedLevelFilter: StateFlow<LessonLevel?> = _selectedLevelFilter

    fun setLevelFilter(level: LessonLevel?) {
        _selectedLevelFilter.value = level
    }

    fun saveCardPosition(lessonId: String, cardIndex: Int) {
        viewModelScope.launch {
            progressSyncRepository.saveLessonCardPosition(lessonId, cardIndex)
        }
    }

    fun completeLesson(lessonId: String) {
        viewModelScope.launch {
            progressSyncRepository.markLessonCompleted(lessonId, stars = 3, xp = 0)
        }
    }

    fun refreshFromCloud() {
        viewModelScope.launch {
            progressSyncRepository.syncAllPending()
        }
    }
}
