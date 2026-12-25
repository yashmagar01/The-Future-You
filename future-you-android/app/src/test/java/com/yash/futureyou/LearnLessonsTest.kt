package com.yash.futureyou

import com.yash.futureyou.data.learn.FlashLessonsData
import com.yash.futureyou.data.learn.LearnLessonProgress
import com.yash.futureyou.data.learn.LessonCard
import com.yash.futureyou.data.learn.LessonLevel
import com.yash.futureyou.data.learn.resolveLearnCoursePosition
import com.yash.futureyou.data.play.PlayLevelsData
import com.yash.futureyou.data.sharedcontent.SharedContentCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LearnLessonsTest {

    @Test
    fun catalogHasAll18LessonsWithUniqueIdsAndPlayMappings() {
        val lessons = FlashLessonsData.allLessons
        assertEquals(18, lessons.size)
        assertEquals(18, lessons.map { it.id }.toSet().size)
        assertEquals((1..18).toList(), FlashLessonsData.orderedByLadder.map { it.playLevelNumber })

        for (lesson in lessons) {
            val playLevel = PlayLevelsData.findById(lesson.playLevelId)
            assertNotNull("Missing Play level for ${lesson.id}", playLevel)
            assertEquals(lesson.playLevelNumber, playLevel!!.level)
            assertTrue("Lesson ${lesson.id} must have >= 7 cards", lesson.cards.size >= 7)
            assertTrue(lesson.cards.first() is LessonCard.Hook)
            assertTrue(lesson.cards.last() is LessonCard.Recap)

            lesson.cards.filterIsInstance<LessonCard.Quiz>().forEach { quiz ->
                assertTrue(quiz.options.size >= 2)
                assertTrue(quiz.answerIndex in quiz.options.indices)
            }
        }
    }

    @Test
    fun legacyLearnIdsResolveToCanonicalFlashLessonIds() {
        assertEquals("eye-contact-body-language", FlashLessonsData.canonicalId("posture-and-body-language"))
        assertEquals("voice-3p", FlashLessonsData.canonicalId("voice-energy-and-volume"))
        assertEquals("prep-structure", FlashLessonsData.canonicalId("structuring-your-thoughts"))
        assertEquals("five-habits-to-stop", FlashLessonsData.canonicalId("habits-to-stop"))
        assertEquals("storytelling-car", FlashLessonsData.canonicalId("storytelling-with-car"))
        assertEquals("using-humor", FlashLessonsData.canonicalId("tone-and-expression"))
        assertEquals("clean-speech", FlashLessonsData.canonicalId("cutting-filler-words"))
        assertEquals("steady-pace", FlashLessonsData.canonicalId("finding-your-pace"))
    }

    @Test
    fun courseAliasesResolveToExistingLessonsAndSavedProgressPositionRestoresSafely() {
        val aliases = mapOf(
            "seven-cs-of-communication" to "seven-cs",
            "eye-contact-and-body-language" to "eye-contact-body-language",
            "prep-structure-your-answer" to "prep-structure",
            "storytelling-with-car" to "storytelling-car"
        )
        aliases.forEach { (alias, canonicalId) ->
            assertEquals(canonicalId, FlashLessonsData.canonicalId(alias))
            assertNotNull(SharedContentCatalog.bundle.courseLessons.firstOrNull { it.id == canonicalId })
        }

        val saved = LearnLessonProgress(lessonId = "seven-cs", currentCardIndex = 3)
        assertEquals(3, resolveLearnCoursePosition(saved, pageCount = 6))
        assertEquals(5, resolveLearnCoursePosition(saved.copy(currentCardIndex = 12), pageCount = 6))
        assertEquals(0, resolveLearnCoursePosition(saved.copy(currentCardIndex = -1), pageCount = 6))
        assertEquals(0, resolveLearnCoursePosition(saved.copy(done = true), pageCount = 6))
        assertEquals(0, resolveLearnCoursePosition(saved, pageCount = 0))
    }

    @Test
    fun courseCatalogIncludesAllThreeLearnLevels() {
        val lessons = SharedContentCatalog.bundle.courseLessons

        assertEquals(18, lessons.size)
        assertEquals(5, lessons.count { it.level == LessonLevel.EASY })
        assertEquals(7, lessons.count { it.level == LessonLevel.MEDIUM })
        assertEquals(6, lessons.count { it.level == LessonLevel.HARD })
        assertEquals((1..18).toList(), lessons.map { it.order })
    }
}
