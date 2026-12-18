package com.yash.futureyou

import com.yash.futureyou.data.learn.FlashLessonsData
import com.yash.futureyou.data.learn.LessonCard
import com.yash.futureyou.data.play.PlayLevelsData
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
    }
}
