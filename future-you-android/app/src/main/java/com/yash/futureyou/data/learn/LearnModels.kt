package com.yash.futureyou.data.learn

enum class LessonLevel(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard");

    companion object {
        fun fromKey(raw: String): LessonLevel = when (raw.lowercase()) {
            "easy" -> EASY
            "medium" -> MEDIUM
            "hard" -> HARD
            else -> EASY
        }
    }
}

sealed class LessonCard(val kindLabel: String) {
    data class Hook(val text: String) : LessonCard("The problem")
    data class Concept(val text: String) : LessonCard("The idea")
    data class Flip(val question: String, val answer: String) : LessonCard("Flip card")
    data class SayThis(val dont: String, val say: String) : LessonCard("Don't say / Say this")
    data class Quiz(
        val question: String,
        val options: List<String>,
        val answerIndex: Int
    ) : LessonCard("Quick quiz")
    data class TryIt(val task: String) : LessonCard("Try it now")
    data class Recap(val text: String) : LessonCard("Remember")
    data class Unsupported(val rawKind: String, val fallbackText: String) : LessonCard("Lesson note")
}

data class FlashLesson(
    val id: String,
    val title: String,
    val level: LessonLevel,
    val minutes: Int,
    val playLevelId: String,
    val playLevelNumber: Int,
    val cards: List<LessonCard>,
    val legacyLearnId: String? = null
)

data class LearnLessonProgress(
    val lessonId: String,
    val done: Boolean = false,
    val stars: Int = 0,
    val xp: Int = 0,
    val currentCardIndex: Int = 0,
    val completedAt: String? = null,
    val updatedAtEpochMs: Long = 0L,
    val pendingSync: Boolean = false
)
