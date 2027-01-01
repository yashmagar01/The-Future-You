package com.yash.futureyou

import com.yash.futureyou.presentation.play.LevelScoring
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Focused regression tests for the honest Play scoring rules:
 *  - L3 read-aloud keeps mic-verified accuracy separate from manual self-check completions.
 *  - L17 curveball requires real spoken audio and never awards points for silence.
 *  - L4 spot-mistake deducts 8 per wrong tap down to a floor of 40.
 *  - L15 steady pace separates verified WPM from timer-guide self-assessment.
 *  - L9 posture hold is labelled as a guided self-check timer (no fake tracking claims).
 */
class LevelScoringTest {

    // ------------------------------------------------------------------
    // L3 — Read Out Loud: mic-verified vs manual self-check split.
    // ------------------------------------------------------------------

    @Test
    fun readAloud_mixedRun_scoresMicAccuracyOnlyAndCapsBelowThreeStars() {
        // 2 mic sentences: 20/25 words matched (80%). 1 manual sentence: must not add words.
        val result = LevelScoring.readAloud(
            micMatchedWords = 20,
            micTotalWords = 25,
            micVerifiedCount = 2,
            manualCount = 1,
            totalSentences = 3,
            unlockThreshold = 78
        )
        // 100 * (0.8 * 0.80 + 0.2 * 2/3) = 77.33 -> 77, below the manual cap of 84.
        assertEquals(77, result.score)
        assertTrue(result.score < 85)
        assertTrue(LevelScoring.starsFor(result.score, 78) <= 2)

        val details = result.metrics.joinToString(" | ") { it.detail }
        assertTrue(details.contains("Mic-verified: 2/3 (80% match) · Manual: 1/3"))
        assertTrue(details.contains("Self-Check for manual sentences"))
    }

    @Test
    fun readAloud_manualSentence_doesNotInflateMicAccuracy() {
        // Only 2/4 mic words matched (50%); two manual sentences are completed.
        val result = LevelScoring.readAloud(
            micMatchedWords = 2,
            micTotalWords = 4,
            micVerifiedCount = 1,
            manualCount = 2,
            totalSentences = 3,
            unlockThreshold = 78
        )
        // 100 * (0.8 * 0.50 + 0.2 * 1/3) = 46.67 -> 47, not 100.
        assertEquals(47, result.score)
        val speechCheck = result.metrics.first { it.label == "Speech check" }
        assertTrue(speechCheck.detail.contains("50% match"))
        assertTrue(speechCheck.detail.contains("Manual: 2/3"))
    }

    @Test
    fun readAloud_manualOnly_isLabelledSelfCheckAndHonestlyCapped() {
        val result = LevelScoring.readAloud(
            micMatchedWords = 0,
            micTotalWords = 0,
            micVerifiedCount = 0,
            manualCount = 3,
            totalSentences = 3,
            unlockThreshold = 78
        )
        // Guided self-check cap for unlock 78 is max(75, 78 + 5) = 83.
        assertEquals(83, result.score)
        assertTrue(result.score < 85)
        val details = result.metrics.joinToString(" | ") { it.detail }
        assertTrue(details.contains("Mic-verified: 0/3 (0% match) · Manual: 3/3"))
        val mode = result.metrics.first { it.label == "Mode" }
        assertEquals("Self-Check · mic not used · score capped", mode.detail)
    }

    @Test
    fun readAloud_fullyMicVerified_canReachThreeStars() {
        val result = LevelScoring.readAloud(
            micMatchedWords = 30,
            micTotalWords = 30,
            micVerifiedCount = 3,
            manualCount = 0,
            totalSentences = 3,
            unlockThreshold = 78
        )
        assertEquals(100, result.score)
        assertEquals(3, LevelScoring.starsFor(result.score, 78))
        val details = result.metrics.joinToString(" | ") { it.detail }
        assertTrue(details.contains("Mic-verified: 3/3 (100% match) · Manual: 0/3"))
        assertTrue(details.contains("Mic-verified"))
        assertFalse(details.contains("Self-Check"))
    }

    // ------------------------------------------------------------------
    // L17 — Curveball: silence scores zero and never awards speaking points.
    // ------------------------------------------------------------------

    @Test
    fun curveball_silentAnswer_scoresZeroWithExactPrompt() {
        val result = LevelScoring.curveball(
            breathCompleted = true,
            answeredWithinTime = true,
            answerSeconds = 20.0,
            recognizedWords = 0,
            activeSpeechSeconds = 0.0
        )
        assertEquals(0, result.score)
        val details = result.metrics.joinToString(" | ") { it.detail }
        assertTrue(
            details.contains("We didn't hear a spoken answer — try speaking into the mic!")
        )
        assertTrue(details.contains("tap TRY AGAIN"))
        assertFalse(LevelScoring.isSpokenAnswerVerified(0, 0.0))
        assertFalse(LevelScoring.isSpokenAnswerVerified(0, 1.4))
        assertFalse(LevelScoring.isSpokenAnswerVerified(3, 1.0))
        assertTrue(LevelScoring.isSpokenAnswerVerified(4, 0.0))
        assertTrue(LevelScoring.isSpokenAnswerVerified(0, 1.5))
    }

    @Test
    fun curveball_spokenAnswer_awardsBreathTimeAndClarityPoints() {
        // 3.0s active speech within the 6s target: breath 20 + time 30 + clarity 25 = 75.
        val result = LevelScoring.curveball(
            breathCompleted = true,
            answeredWithinTime = true,
            answerSeconds = 8.0,
            recognizedWords = 0,
            activeSpeechSeconds = 3.0
        )
        assertEquals(75, result.score)
        val details = result.metrics.joinToString(" | ") { it.detail }
        assertTrue(details.contains("3.0s verified speech"))
        assertTrue(details.contains("Breath step done"))
        assertFalse(details.contains("We didn't hear a spoken answer"))
    }

    @Test
    fun curveball_timeoutWithRealSpeech_keepsOnlyPartialTimingPoints() {
        // Timed out at 20s but spoke for 6s: breath 20 + timing 15 + clarity 50 = 85.
        val result = LevelScoring.curveball(
            breathCompleted = true,
            answeredWithinTime = false,
            answerSeconds = 20.0,
            recognizedWords = 0,
            activeSpeechSeconds = 6.0
        )
        assertEquals(85, result.score)
        val timing = result.metrics.first { it.label == "Timing" }
        assertEquals(15, timing.points)
        assertTrue(timing.detail.contains("At the limit"))
    }

    // ------------------------------------------------------------------
    // L4 — Spot the mistake: wrong taps deduct 8 points with a floor of 40.
    // ------------------------------------------------------------------

    @Test
    fun spotMistake_allFoundDeductsEightPerWrongTapDownToFloor40() {
        assertEquals(100, LevelScoring.spotMistake(3, 3, 0).score)
        assertEquals(84, LevelScoring.spotMistake(3, 3, 2).score)
        assertEquals(60, LevelScoring.spotMistake(3, 3, 5).score)
        // 100 - 8 * 8 = 36 -> clamped to the floor of 40.
        assertEquals(40, LevelScoring.spotMistake(3, 3, 8).score)
        assertEquals(40, LevelScoring.spotMistake(3, 3, 20).score)
    }

    @Test
    fun spotMistake_reportsWrongTapCountAndPartialProgress() {
        val result = LevelScoring.spotMistake(3, 3, 2)
        assertEquals("Found 3/3 · 2 wrong taps", result.metrics.first().detail)
        assertEquals(67, LevelScoring.spotMistake(2, 3, 0).score)
        assertEquals(67, LevelScoring.spotMistake(2, 3, 4).score)
    }

    // ------------------------------------------------------------------
    // L15 — Steady pace: verified WPM/coverage vs timer self-assessment.
    // ------------------------------------------------------------------

    @Test
    fun steadyPace_timerFallback_isLabelledSelfAssessmentAndCapped() {
        val result = LevelScoring.steadyPace(
            paragraphWords = 32,
            elapsedSeconds = 18.0,
            micVerified = false,
            unlockThreshold = 78
        )
        // Perfect 15-20s timer maps to 100 but self-assessment caps at max(75, 78 + 5) = 83.
        assertEquals(83, result.score)
        val details = result.metrics.joinToString(" | ") { it.detail }
        assertTrue(details.contains("Self-Assessment (Timer Guide)"))
        assertTrue(details.contains("capped at 83"))
        assertTrue(result.score < 85)
    }

    @Test
    fun steadyPace_verifiedSpeech_usesRecognizedWordsOverActiveTime() {
        // 30 recognized words in 15s active speech = 120 WPM (target zone) and 94% coverage.
        val result = LevelScoring.steadyPace(
            paragraphWords = 32,
            elapsedSeconds = 18.0,
            recognizedWords = 30,
            activeSpeechSeconds = 15.0,
            micVerified = true,
            unlockThreshold = 78
        )
        assertEquals(100, result.score)
        val pace = result.metrics.first { it.label == "Pace" }
        assertTrue(pace.detail.contains("120 WPM"))
        val coverage = result.metrics.first { it.label == "Coverage" }
        assertTrue(coverage.detail.contains("30 / 32 words recognized"))
        val mode = result.metrics.first { it.label == "Mode" }
        assertTrue(mode.detail.contains("Mic-verified"))
        assertFalse(mode.detail.contains("Self-Assessment"))
    }

    @Test
    fun steadyPace_verifiedSpeech_tooFastScoresLowWpmBand() {
        // 30 recognized words in 8s active speech = 225 WPM -> 100 - 70 * 1.3 = 9 -> floor 40.
        val result = LevelScoring.steadyPace(
            paragraphWords = 32,
            elapsedSeconds = 10.0,
            recognizedWords = 30,
            activeSpeechSeconds = 8.0,
            micVerified = true,
            unlockThreshold = 78
        )
        assertEquals(40, result.score)
        val pace = result.metrics.first { it.label == "Pace" }
        assertTrue(pace.detail.contains("225 WPM"))
    }

    @Test
    fun steadyPace_verifiedSpeech_lowCoverageIsCappedAt60() {
        // 15 recognized words in 6s active speech = 150 WPM, but only 47% of 32 words.
        val result = LevelScoring.steadyPace(
            paragraphWords = 32,
            elapsedSeconds = 12.0,
            recognizedWords = 15,
            activeSpeechSeconds = 6.0,
            micVerified = true,
            unlockThreshold = 78
        )
        assertEquals(60, result.score)
        val coverage = result.metrics.first { it.label == "Coverage" }
        assertTrue(coverage.detail.contains("15 / 32 words recognized"))
        assertTrue(coverage.detail.contains("min 70%"))
    }

    @Test
    fun steadyPace_verifiedModeWithSilenceScoresZero() {
        val result = LevelScoring.steadyPace(
            paragraphWords = 32,
            elapsedSeconds = 18.0,
            recognizedWords = 0,
            activeSpeechSeconds = 0.0,
            micVerified = true,
            unlockThreshold = 78
        )
        assertEquals(0, result.score)
        val details = result.metrics.joinToString(" | ") { it.detail }
        assertTrue(details.contains("No recognized speech"))
    }

    // ------------------------------------------------------------------
    // L9 — Posture hold: honest guided self-check timer copy.
    // ------------------------------------------------------------------

    @Test
    fun postureHold_usesHonestSelfCheckCopy() {
        val complete = LevelScoring.postureHold(20.0, 20.0)
        assertEquals(100, complete.score)
        val completeDetails = complete.metrics.joinToString(" | ") { it.detail }
        assertTrue(completeDetails.contains("Completed 20s posture self-check"))
        assertTrue(completeDetails.contains("Guided Posture & Gaze Timer · Self-Check Mode"))
        assertFalse(completeDetails.contains("track"))

        val partial = LevelScoring.postureHold(10.0, 20.0)
        assertEquals(50, partial.score)
        val partialDetails = partial.metrics.joinToString(" | ") { it.detail }
        assertTrue(partialDetails.contains("Held 10s of 20s self-check"))
    }
}
