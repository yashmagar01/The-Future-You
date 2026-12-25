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

internal fun resolveLearnCoursePosition(progress: LearnLessonProgress?, pageCount: Int): Int {
    if (progress == null || progress.done || pageCount <= 0) return 0
    return progress.currentCardIndex.coerceIn(0, pageCount - 1)
}

data class LearnCourseLesson(
    val id: String,
    val title: String,
    val level: LessonLevel,
    val order: Int,
    val minutes: Int,
    val recap: String,
    val playLevelId: String,
    val video: LearnCourseVideo?,
    val visual: LearnCourseVisual?,
    val sections: List<LearnCourseSection>
)

data class LearnCourseVideo(
    val title: String,
    val url: String
)

data class LearnCourseVisual(
    val kind: String,
    val title: String,
    val description: String,
    val items: List<LearnCourseVisualItem>,
    val sequence: List<String>
)

data class LearnCourseVisualItem(
    val label: String,
    val detail: String
)

sealed class LearnCourseSection(open val heading: String?) {
    data class Paragraph(
        override val heading: String,
        val paragraphs: List<String>
    ) : LearnCourseSection(heading)

    data class Steps(
        override val heading: String,
        val introduction: String?,
        val steps: List<Item>
    ) : LearnCourseSection(heading)

    data class Example(
        override val heading: String,
        val context: String,
        val lines: List<DialogueLine>,
        val explanation: String
    ) : LearnCourseSection(heading)

    data class Practice(
        override val heading: String,
        val instructions: String,
        val steps: List<String>,
        val successSignal: String?
    ) : LearnCourseSection(heading)

    data class Check(
        val question: String,
        val options: List<String>,
        val answerIndex: Int,
        val explanation: String
    ) : LearnCourseSection(null)

    data class ItemsList(
        override val heading: String,
        val introduction: String?,
        val items: List<Item>
    ) : LearnCourseSection(heading)

    data class Unsupported(
        override val heading: String?,
        val type: String,
        val fallbackText: String
    ) : LearnCourseSection(heading)

    data class Item(
        val title: String,
        val detail: String
    )

    data class DialogueLine(
        val speaker: String,
        val text: String
    )
}
