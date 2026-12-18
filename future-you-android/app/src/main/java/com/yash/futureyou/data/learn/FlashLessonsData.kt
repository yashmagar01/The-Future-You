package com.yash.futureyou.data.learn

import com.yash.futureyou.data.sharedcontent.SharedContentCatalog

/**
 * Delegating Learn catalog backed by packaged canonical JSON assets
 * (assets/shared-content/learn/lessons.json synchronized from /shared-content).
 */
object FlashLessonsData {
    val allLessons: List<FlashLesson>
        get() = SharedContentCatalog.bundle.flashLessons

    val orderedByLadder: List<FlashLesson>
        get() = SharedContentCatalog.bundle.orderedLearnLessons

    fun findById(id: String): FlashLesson? {
        val canonical = canonicalId(id)
        return allLessons.firstOrNull { it.id == canonical || it.legacyLearnId == id }
    }

    fun canonicalId(rawId: String): String =
        SharedContentCatalog.bundle.legacyAliases[rawId] ?: rawId

    fun byLevel(level: LessonLevel): List<FlashLesson> =
        orderedByLadder.filter { it.level == level }
}
