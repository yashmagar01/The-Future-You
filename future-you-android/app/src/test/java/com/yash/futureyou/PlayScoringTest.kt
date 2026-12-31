package com.yash.futureyou

import com.yash.futureyou.data.learn.LearnLessonProgress
import com.yash.futureyou.data.play.LevelProgress
import com.yash.futureyou.data.play.LevelStatus
import com.yash.futureyou.data.play.PlayLevelsData
import com.yash.futureyou.data.play.PlayScoring
import com.yash.futureyou.data.play.PlayUserState
import com.yash.futureyou.data.play.VoiceMeterState
import com.yash.futureyou.data.repository.ProgressMerger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayScoringTest {

    @Test
    fun rmsAndVoiceActivityRespectThresholdAndSilence() {
        val silenceBytes = ByteArray(16) { 128.toByte() }
        assertEquals(0.0, PlayScoring.computeRms(silenceBytes), 1e-6)
        assertFalse(PlayScoring.isVoiceActivity(0.0))

        val loudBytes = ByteArray(16) { i -> if (i % 2 == 0) 200.toByte() else 56.toByte() }
        assertTrue(PlayScoring.isVoiceActivity(PlayScoring.computeRms(loudBytes)))

        val silencePcm = ShortArray(16) { 0 }
        assertEquals(0.0, PlayScoring.computeRmsPcm16(silencePcm), 1e-6)

        val loudPcm = ShortArray(16) { 5000 }
        assertTrue(PlayScoring.isVoiceActivity(PlayScoring.computeRmsPcm16(loudPcm)))
    }

    @Test
    fun resolveSpeakingSecondsNeverCreditsSilentOrUnavailableMic() {
        assertEquals(
            0.0,
            PlayScoring.resolveSpeakingSeconds(true, VoiceMeterState.UNAVAILABLE, 30.0, 45.0),
            1e-6
        )
        assertEquals(
            0.0,
            PlayScoring.resolveSpeakingSeconds(true, VoiceMeterState.IDLE, 12.0, 20.0),
            1e-6
        )
        assertEquals(
            18.0,
            PlayScoring.resolveSpeakingSeconds(true, VoiceMeterState.ACTIVE, 18.0, 30.0),
            1e-6
        )
        assertEquals(
            20.0,
            PlayScoring.resolveSpeakingSeconds(true, VoiceMeterState.ACTIVE, 35.0, 20.0),
            1e-6
        )
        assertEquals(
            25.0,
            PlayScoring.resolveSpeakingSeconds(false, VoiceMeterState.UNAVAILABLE, 0.0, 25.0),
            1e-6
        )
    }

    @Test
    fun buildScoreBreakdownAndStarsMatchWebsiteFormulas() {
        // Synthetic speaking level verifies the shared warmup/speaking/coverage formula.
        val level1 = PlayLevelsData.findByNumber(1)!!
        val speaking = level1.copy(
            unlockAfterScore = 60,
            game = level1.game.copy(needsMic = true, speakSeconds = 45)
        )
        val bd = PlayScoring.buildScoreBreakdown(speaking, warmup = 80, seconds = 45.0, covered = 5)
        assertEquals(90, bd.total) // 40 + 30 + 20
        assertEquals(3, PlayScoring.computeStars(90, speaking))
        assertEquals(2, PlayScoring.computeStars(68, speaking))
        assertEquals(1, PlayScoring.computeStars(60, speaking))
        assertEquals(0, PlayScoring.computeStars(59, speaking))

        val silent = PlayScoring.buildScoreBreakdown(speaking, warmup = 80, seconds = 0.0, covered = 0)
        assertEquals(40, silent.total)

        val level9 = PlayLevelsData.findByNumber(9)!! // posture_hold, needsMic=false
        val postureBd = PlayScoring.buildScoreBreakdown(level9, warmup = 75, seconds = 0.0, covered = 0)
        assertEquals(75, postureBd.total)
        assertEquals("Posture checkpoints", postureBd.parts.single().label)

        val level6 = PlayLevelsData.findByNumber(6)!! // swipe_quiz, needsMic=false
        val quizBd = PlayScoring.buildScoreBreakdown(level6, warmup = 82, seconds = 0.0, covered = 0)
        assertEquals(82, quizBd.total)
        assertEquals("Accuracy", quizBd.parts.single().label)
    }

    @Test
    fun levelUnlockingUsesLadderOrderAndXpIsIdempotentAcrossReplays() {
        val level1 = PlayLevelsData.findByNumber(1)!!
        val level2 = PlayLevelsData.findByNumber(2)!!
        assertTrue(PlayScoring.isLevelUnlocked(1, emptyMap()))
        assertFalse(PlayScoring.isLevelUnlocked(2, emptyMap()))
        assertEquals(level1.id, PlayScoring.getNextPlayableLevel(emptyMap()).id)

        val day1Ms = 1_735_689_600_000L // 2025-01-01T00:00:00Z
        val firstClear = PlayScoring.applyLevelResult(
            currentProgress = emptyMap(),
            currentUserState = PlayUserState(),
            levelId = level1.id,
            rawScore = 47, // clears unlockAfterScore=45 with 1 star, unlocks Level 2 (48)
            sessionId = "sess-1",
            nowEpochMs = day1Ms
        )
        assertTrue(firstClear.result.cleared)
        assertEquals(1, firstClear.result.stars)
        assertEquals(level1.xpReward, firstClear.result.xpEarned)
        assertTrue(PlayScoring.isLevelUnlocked(2, firstClear.nextProgress))
        assertEquals(level2.id, PlayScoring.getNextPlayableLevel(firstClear.nextProgress).id)

        // Duplicate sessionId must NOT award XP or increment attempts again.
        val dup = PlayScoring.applyLevelResult(
            currentProgress = firstClear.nextProgress,
            currentUserState = firstClear.nextUserState,
            levelId = level1.id,
            rawScore = 95,
            sessionId = "sess-1",
            nowEpochMs = day1Ms
        )
        assertTrue(dup.result.alreadyClaimed)
        assertEquals(0, dup.result.xpEarned)
        assertEquals(1, dup.nextProgress[level1.id]?.attempts)
        assertEquals(level1.xpReward, dup.nextUserState.xp)

        // Genuine improvement (1 star -> 3 stars) awards star gain bonus only.
        val improved = PlayScoring.applyLevelResult(
            currentProgress = firstClear.nextProgress,
            currentUserState = firstClear.nextUserState,
            levelId = level1.id,
            rawScore = 96,
            sessionId = "sess-2",
            nowEpochMs = day1Ms
        )
        assertFalse(improved.result.alreadyClaimed)
        assertEquals(3, improved.result.stars)
        assertEquals(16, improved.result.xpEarned) // round(40 * 0.2 * 2) = 16
        assertTrue(PlayScoring.hasBadge(improved.nextUserState.badges, "badge-zero-fillers"))
    }

    @Test
    fun progressMergerPreservesCompletionsBestScoresAndUniqueXpEvents() {
        val mergedLearn = ProgressMerger.mergeLearnMaps(
            local = mapOf(
                "posture-and-body-language" to LearnLessonProgress("posture-and-body-language", done = true, stars = 3, completedAt = "2026-01-02T00:00:00Z")
            ),
            remote = mapOf(
                "eye-contact-body-language" to LearnLessonProgress("eye-contact-body-language", done = false, stars = 1, currentCardIndex = 4)
            )
        )
        assertEquals(true, mergedLearn["eye-contact-body-language"]?.done)
        assertEquals(3, mergedLearn["eye-contact-body-language"]?.stars)

        val mergedPlay = ProgressMerger.mergePlayLevelProgress(
            local = LevelProgress(bestScore = 72, stars = 2, attempts = 3, status = LevelStatus.COMPLETED, completedAt = "2026-01-02T00:00:00Z"),
            remote = LevelProgress(bestScore = 88, stars = 3, attempts = 2, status = LevelStatus.AVAILABLE, completedAt = null)
        )
        assertEquals(88, mergedPlay.bestScore)
        assertEquals(3, mergedPlay.stars)
        assertEquals(3, mergedPlay.attempts) // max, never double-counted
        assertEquals(LevelStatus.COMPLETED, mergedPlay.status)

        val mergedState = ProgressMerger.mergePlayUserState(
            local = PlayUserState(
                xp = 140,
                legacyBaseXp = 100,
                xpEvents = mapOf("s1" to 40),
                badges = listOf("Calm Starter"),
                claimedSessions = setOf("s1"),
                streak = 3,
                lastActiveDate = "2026-01-05"
            ),
            remote = PlayUserState(
                xp = 150,
                legacyBaseXp = 100,
                xpEvents = mapOf("s1" to 40, "s2" to 50),
                badges = listOf("badge-calm-starter", "badge-confidence-spark"),
                claimedSessions = setOf("s1", "s2"),
                streak = 2,
                lastActiveDate = "2026-01-04"
            )
        )
        assertEquals(190, mergedState.xp) // 100 base + s1(40) + s2(50), s1 never double-counted!
        assertEquals(setOf("badge-calm-starter", "badge-confidence-spark"), mergedState.badges.toSet())
        assertEquals(3, mergedState.streak)
        assertEquals("2026-01-05", mergedState.lastActiveDate)
    }

    @Test
    fun all18PlayLevelsAnd35BadgesExistWithValidThresholds() {
        assertEquals(18, PlayLevelsData.allLevels.size)
        assertEquals(10, PlayLevelsData.playerRanks.size)
        assertEquals(35, PlayLevelsData.allBadges.size)
        assertEquals((1..18).toList(), PlayLevelsData.allLevels.map { it.level })
        assertEquals(1475, PlayLevelsData.allLevels.sumOf { it.xpReward })
        assertEquals(45, PlayLevelsData.allLevels.first().unlockAfterScore)
        assertEquals(85, PlayLevelsData.allLevels.last().unlockAfterScore)
        for (i in 1 until PlayLevelsData.allLevels.size) {
            assertTrue(
                PlayLevelsData.allLevels[i].unlockAfterScore >= PlayLevelsData.allLevels[i - 1].unlockAfterScore
            )
        }
        for (lvl in PlayLevelsData.allLevels) {
            assertTrue(lvl.unlockAfterScore in 1..100)
            assertTrue(lvl.xpReward > 0)
            assertTrue(PlayScoring.findBadge(lvl.badge) != null)
            assertTrue(lvl.goal.isNotBlank())
        }
    }
}
