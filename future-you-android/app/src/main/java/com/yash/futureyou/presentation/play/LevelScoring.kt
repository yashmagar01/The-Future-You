package com.yash.futureyou.presentation.play

import com.yash.futureyou.data.play.ScorePart
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Rich finish channel for Play mini-games.
 *
 * Stages keep calling `onFinish(score)` exactly as before (the single-int overload), and
 * games that have real performance metrics can call `onFinish(score, metrics)` so the
 * completion card can show an honest 2-3 metric breakdown. The parent supplies one emit
 * lambda, so no stage signature other than the callback type changes.
 */
class MissionFinish(
    private val emit: (score: Int, metrics: List<ScorePart>) -> Unit
) {
    operator fun invoke(score: Int) = emit(score.coerceIn(0, 100), emptyList())
    operator fun invoke(score: Int, metrics: List<ScorePart>) =
        emit(score.coerceIn(0, 100), metrics)
}

/** A computed score plus the transparent metrics that explain it. */
data class LevelScoreResult(
    val score: Int,
    val metrics: List<ScorePart>
)

/**
 * Real, parameter-based scoring for every Play mini-game family.
 *
 * Every function is pure Kotlin (no Android dependencies) so the formulas are easy to audit
 * and unit test. Scores are always clamped to 0..100. Games without a recognizer/camera use
 * explicit "Guided / Timer Guide" completion scoring instead of a fake perfect 100.
 */
object LevelScoring {

    private fun metric(label: String, value: Int, detail: String, max: Int = 100): ScorePart =
        ScorePart(label = label, points = value.coerceIn(0, max), max = max, detail = detail)

    /**
     * Unified star mapping requested for the redesign:
     *  - 3 stars: score >= 85
     *  - 2 stars: score >= 65
     *  - 1 star:  score >= level unlock threshold (passed)
     *  - 0 stars: below the unlock threshold (friendly TRY AGAIN)
     */
    fun starsFor(score: Int, unlockThreshold: Int): Int {
        val s = score.coerceIn(0, 100)
        if (s < unlockThreshold) return 0
        return when {
            s >= 85 -> 3
            s >= 65 -> 2
            else -> 1
        }
    }

    // ------------------------------------------------------------------
    // L1 — Square Breathing: cycle completion + 4s phase timing accuracy.
    // ------------------------------------------------------------------
    fun breathing(
        cyclesDone: Int,
        totalCycles: Int,
        avgTimingErrorSec: Double = 0.0
    ): LevelScoreResult {
        val total = totalCycles.coerceAtLeast(1)
        val cycles = cyclesDone.coerceIn(0, total)
        val cycleRatio = cycles.toDouble() / total
        // Within +/-1.5s of the 4s target = full timing credit; proportional drop beyond.
        val timingAccuracy = when {
            avgTimingErrorSec <= 1.5 -> 1.0
            else -> (1.0 - (avgTimingErrorSec - 1.5) / 6.0).coerceIn(0.0, 1.0)
        }
        val score = (cycleRatio * timingAccuracy * 100.0).roundToInt().coerceIn(0, 100)
        return LevelScoreResult(
            score = score,
            metrics = listOf(
                metric("Cycles", (cycleRatio * 100).roundToInt(), "$cycles / $total cycles complete"),
                metric("Timing", (timingAccuracy * 100).roundToInt(), "4-4-4-4s rhythm · ±1.5s tolerance")
            )
        )
    }

    // ------------------------------------------------------------------
    // Speech drills without a live recognizer (Karaoke L2/L5/L14, Voice Styles L10).
    // Honest guided self-check: never a fake 100, but capped high enough to stay passable
    // for levels whose canonical unlock threshold exceeds the generic 75 cap.
    // ------------------------------------------------------------------
    fun guidedSelfCheck(
        stepsDone: Int,
        totalSteps: Int,
        unlockThreshold: Int,
        skillLabel: String
    ): LevelScoreResult {
        val total = totalSteps.coerceAtLeast(1)
        val done = stepsDone.coerceIn(0, total)
        val ratio = done.toDouble() / total
        val cap = maxOf(75, unlockThreshold + 5).coerceAtMost(92)
        val score = minOf(cap, (ratio * 100.0).roundToInt())
        return LevelScoreResult(
            score = score,
            metrics = listOf(
                metric(skillLabel, (ratio * 100).roundToInt(), "$done / $total rounds practiced"),
                metric("Mode", score, "Guided self-check · mic scoring off")
            )
        )
    }

    // ------------------------------------------------------------------
    // L3 — Read Out Loud: normalized word-match accuracy + completion.
    // ------------------------------------------------------------------
    fun wordMatch(
        matchedWords: Int,
        totalWords: Int,
        completionRatio: Double,
        micActive: Boolean,
        unlockThreshold: Int
    ): LevelScoreResult {
        val total = totalWords.coerceAtLeast(1)
        val matched = matchedWords.coerceIn(0, total)
        val accuracy = matched.toDouble() / total
        val completion = completionRatio.coerceIn(0.0, 1.0)
        return if (micActive) {
            val score = (100.0 * (0.8 * accuracy + 0.2 * completion)).roundToInt().coerceIn(0, 100)
            LevelScoreResult(
                score = score,
                metrics = listOf(
                    metric("Word match", (accuracy * 100).roundToInt(), "$matched / $total words clear"),
                    metric("Completion", (completion * 100).roundToInt(), "Sentences read aloud")
                )
            )
        } else {
            // Permission denied / offline / manual "I read it": honest capped completion.
            guidedSelfCheck(
                stepsDone = (completion * total).roundToInt().coerceAtLeast(0),
                totalSteps = total,
                unlockThreshold = unlockThreshold,
                skillLabel = "Reading"
            ).let { capped ->
                capped.copy(
                    metrics = listOf(
                        metric("Word match", (accuracy * 100).roundToInt(), "$matched / $total words (self-reported)"),
                        metric("Mode", capped.score, "Guided self-check · mic scoring off")
                    )
                )
            }
        }
    }

    /**
     * Read Out Loud with microphone-verified sentences kept strictly separate from manual
     * self-check completions. Only SpeechRecognizer-verified words count toward accuracy.
     * Manual sentences never raise accuracy and cap the result below the 3-star band (85).
     */
    fun readAloud(
        micMatchedWords: Int,
        micTotalWords: Int,
        micVerifiedCount: Int,
        manualCount: Int,
        totalSentences: Int,
        unlockThreshold: Int
    ): LevelScoreResult {
        val sentences = totalSentences.coerceAtLeast(1)
        val micCount = micVerifiedCount.coerceIn(0, sentences)
        val manual = manualCount.coerceIn(0, sentences)
        val targetWords = micTotalWords.coerceAtLeast(0)
        val matchedWords = micMatchedWords.coerceIn(0, targetWords)
        val accuracy = if (targetWords > 0) matchedWords.toDouble() / targetWords else 0.0
        val accuracyPct = (accuracy * 100.0).roundToInt().coerceIn(0, 100)
        val breakdownDetail =
            "Mic-verified: $micCount/$sentences ($accuracyPct% match) · Manual: $manual/$sentences"

        if (micCount == 0) {
            val selfCheck = guidedSelfCheck(
                stepsDone = manual,
                totalSteps = sentences,
                unlockThreshold = unlockThreshold,
                skillLabel = "Reading"
            )
            return selfCheck.copy(
                metrics = listOf(
                    metric("Speech check", 0, breakdownDetail),
                    metric("Mode", selfCheck.score, "Self-Check · mic not used · score capped")
                )
            )
        }

        val micCompletion = micCount.toDouble() / sentences
        val rawScore = (100.0 * (0.8 * accuracy + 0.2 * micCompletion)).roundToInt().coerceIn(0, 100)
        // A mixed / manual-assisted run is not a fully mic-verified pass, so never award 3 stars.
        val score = if (manual > 0) minOf(rawScore, 84) else rawScore
        val mode = if (manual > 0) {
            "Self-Check for manual sentences · mic-verified accuracy only"
        } else {
            "Mic-verified"
        }
        return LevelScoreResult(
            score = score,
            metrics = listOf(
                metric("Speech check", score, breakdownDetail),
                metric("Mode", score, mode)
            )
        )
    }

    // ------------------------------------------------------------------
    // L4 — Spot the mistake.
    // ------------------------------------------------------------------
    fun spotMistake(found: Int, totalMistakes: Int, wrongTaps: Int): LevelScoreResult {
        val total = totalMistakes.coerceAtLeast(1)
        val f = found.coerceIn(0, total)
        val wrong = wrongTaps.coerceAtLeast(0)
        val score = if (f >= total) {
            maxOf(40, 100 - 8 * wrong)
        } else {
            (f.toDouble() / total * 100.0).roundToInt()
        }.coerceIn(0, 100)
        return LevelScoreResult(
            score = score,
            metrics = listOf(
                metric("Mistakes", (f.toDouble() / total * 100).roundToInt(), "Found $f/$total · $wrong wrong taps"),
                metric("Mis-taps", (100 - 8 * wrong).coerceIn(0, 100), "$wrong wrong taps")
            )
        )
    }

    // ------------------------------------------------------------------
    // L6/L7/L12 — Swipe / listening quiz: real first-try percentage.
    // ------------------------------------------------------------------
    fun quiz(firstTryCorrect: Int, total: Int, wrongAttempts: Int, label: String = "Correct"): LevelScoreResult {
        val n = total.coerceAtLeast(1)
        val correct = firstTryCorrect.coerceIn(0, n)
        val score = (correct.toDouble() / n * 100.0).roundToInt().coerceIn(0, 100)
        return LevelScoreResult(
            score = score,
            metrics = listOf(
                metric(label, score, "$correct / $n first try"),
                metric("Retries", (100 - wrongAttempts * 6).coerceIn(0, 100), "$wrongAttempts wrong attempts")
            )
        )
    }

    // ------------------------------------------------------------------
    // L8 — Pitch / conversation builder: weighted choice quality.
    // The catalog only marks choices correct/incorrect, so repeated wrong tries on a
    // scenario are treated as weaker choices (best=100, retried=65, weak=30).
    // ------------------------------------------------------------------
    fun pitchBuilder(scenarios: Int, wrongTries: Int): LevelScoreResult {
        val n = scenarios.coerceAtLeast(1)
        // Every scenario is eventually solved; a scenario with no wrong try = best (100),
        // each cumulative wrong try lowers the average fairly.
        val score = (100 - wrongTries * 12).coerceIn(30, 100)
        return LevelScoreResult(
            score = score,
            metrics = listOf(
                metric("Scenarios", score, "$n conversation scenarios"),
                metric("Re-tries", (100 - wrongTries * 12).coerceIn(0, 100), "$wrongTries weaker picks")
            )
        )
    }

    // ------------------------------------------------------------------
    // L9 — Guided posture & gaze timer (self-check; no automated posture tracking).
    // ------------------------------------------------------------------
    fun postureHold(heldSeconds: Double, targetSeconds: Double = 20.0): LevelScoreResult {
        val target = targetSeconds.coerceAtLeast(1.0)
        val held = heldSeconds.coerceIn(0.0, target)
        val ratio = (held / target).coerceIn(0.0, 1.0)
        val score = (ratio * 100.0).roundToInt()
        val completionDetail = if (held >= target) {
            "Completed ${target.roundToInt()}s posture self-check"
        } else {
            "Held ${held.roundToInt()}s of ${target.roundToInt()}s self-check"
        }
        return LevelScoreResult(
            score = score,
            metrics = listOf(
                metric("Self-check", score, completionDetail),
                metric("Mode", score, "Guided Posture & Gaze Timer · Self-Check Mode")
            )
        )
    }

    // ------------------------------------------------------------------
    // L15 — Steady pace: WPM from verified speech, or honest timer self-assessment.
    // ------------------------------------------------------------------
    fun steadyPace(
        paragraphWords: Int,
        elapsedSeconds: Double,
        recognizedWords: Int? = null,
        activeSpeechSeconds: Double? = null,
        micVerified: Boolean = false,
        unlockThreshold: Int = 78
    ): LevelScoreResult {
        val safeElapsed = if (elapsedSeconds.isFinite()) elapsedSeconds.coerceAtLeast(0.0) else 0.0
        val targetWords = paragraphWords.coerceAtLeast(1)

        if (!micVerified || recognizedWords == null || activeSpeechSeconds == null) {
            val cap = maxOf(75, unlockThreshold + 5).coerceAtMost(92)
            val timerScore = timerGuideScore(safeElapsed)
            val score = minOf(timerScore, cap)
            return LevelScoreResult(
                score = score,
                metrics = listOf(
                    metric("Pace", score, "Self-Assessment (Timer Guide) · ${safeElapsed.roundToInt()}s read"),
                    metric("Timer", timerScore, "Target 15–20s · capped at $cap"),
                    metric("Mode", score, "Self-Assessment (Timer Guide) · no live speech check")
                )
            )
        }

        val recognized = recognizedWords.coerceAtLeast(0)
        val active = if (activeSpeechSeconds.isFinite()) {
            activeSpeechSeconds.coerceIn(0.0, safeElapsed)
        } else {
            0.0
        }
        val coverage = (recognized.toDouble() / targetWords).coerceIn(0.0, 1.0)
        val minWords = (targetWords * STEADY_PACE_MIN_COVERAGE).roundToInt().coerceAtLeast(1)
        val enoughCoverage = recognized >= minWords && active >= STEADY_PACE_MIN_ACTIVE_SECONDS
        val wpm = if (recognized > 0 && active >= 1.0) {
            (recognized * 60.0 / active).roundToInt().coerceAtLeast(0)
        } else {
            0
        }
        val rawScore = if (recognized == 0) 0 else paceScore(wpm)
        val score = if (enoughCoverage) rawScore else minOf(rawScore, 60)
        val modeDetail = if (recognized > 0) {
            "Mic-verified · ${"%.1f".format(java.util.Locale.US, active)}s active speech"
        } else {
            "Mic-verified · no speech recognized"
        }
        return LevelScoreResult(
            score = score,
            metrics = listOf(
                metric("Pace", score, if (wpm > 0) "$wpm WPM · target 120-155" else "No recognized speech"),
                metric(
                    "Coverage",
                    (coverage * 100.0).roundToInt(),
                    "$recognized / $targetWords words recognized · min ${(STEADY_PACE_MIN_COVERAGE * 100).roundToInt()}%"
                ),
                metric("Mode", score, modeDetail)
            )
        )
    }

    private const val STEADY_PACE_MIN_COVERAGE = 0.70
    private const val STEADY_PACE_MIN_ACTIVE_SECONDS = 3.0

    private fun paceScore(wpm: Int): Int = when {
        wpm in 120..155 -> 100
        wpm < 120 -> (100 - (120 - wpm) * 1.3).roundToInt().coerceIn(40, 100)
        else -> (100 - (wpm - 155) * 1.3).roundToInt().coerceIn(40, 100)
    }

    private fun timerGuideScore(elapsedSeconds: Double): Int = when {
        elapsedSeconds in 15.0..20.0 -> 100
        (elapsedSeconds >= 12.0 && elapsedSeconds < 15.0) ||
            (elapsedSeconds > 20.0 && elapsedSeconds <= 24.0) -> 90
        (elapsedSeconds >= 8.0 && elapsedSeconds < 12.0) ||
            (elapsedSeconds > 24.0 && elapsedSeconds <= 30.0) -> 82
        elapsedSeconds < 8.0 -> ((elapsedSeconds / 8.0) * 60.0).roundToInt().coerceIn(0, 60)
        else -> 60
    }

    // ------------------------------------------------------------------
    // L11/L16/L18 — Drag order / structure: first-check accuracy with retry penalty.
    // ------------------------------------------------------------------
    fun dragOrder(wrongChecks: Int, wrongPunchlines: Int): LevelScoreResult {
        val score = (100 - 10 * wrongChecks - 8 * wrongPunchlines).coerceIn(50, 100)
        return LevelScoreResult(
            score = score,
            metrics = listOf(
                metric("Order checks", (100 - 10 * wrongChecks).coerceIn(0, 100), "$wrongChecks failed checks"),
                metric("Word choice", (100 - 8 * wrongPunchlines).coerceIn(0, 100), "$wrongPunchlines retries")
            )
        )
    }

    // ------------------------------------------------------------------
    // L13 — Filler hunt: precision/recall with mis-tap penalty.
    // ------------------------------------------------------------------
    fun fillerHunt(foundFillers: Int, totalFillers: Int, wrongTaps: Int): LevelScoreResult {
        val total = totalFillers.coerceAtLeast(1)
        val found = foundFillers.coerceIn(0, total)
        val recall = found.toDouble() / total
        val score = (recall * 100.0 - wrongTaps * 8.0).roundToInt().coerceIn(0, 100)
        return LevelScoreResult(
            score = score,
            metrics = listOf(
                metric("Fillers", (recall * 100).roundToInt(), "$found / $total fillers caught"),
                metric("Mis-taps", (100 - wrongTaps * 8).coerceIn(0, 100), "$wrongTaps clean words tapped")
            )
        )
    }

    // ------------------------------------------------------------------
    // L17 — Curveball: breath step (20) + in-time answer (30) + spoken answer (50).
    // ------------------------------------------------------------------
    const val CURVEBALL_MIN_RECOGNIZED_WORDS = 4
    const val CURVEBALL_MIN_ACTIVE_SPEECH_SECONDS = 1.5

    /** True only when a real spoken answer was recognized or active speech crossed the noise floor. */
    fun isSpokenAnswerVerified(
        recognizedWords: Int,
        activeSpeechSeconds: Double
    ): Boolean = recognizedWords >= CURVEBALL_MIN_RECOGNIZED_WORDS ||
        (activeSpeechSeconds.isFinite() && activeSpeechSeconds >= CURVEBALL_MIN_ACTIVE_SPEECH_SECONDS)

    fun curveball(
        breathCompleted: Boolean,
        answeredWithinTime: Boolean,
        answerSeconds: Double,
        minAnswerSeconds: Double = 6.0,
        recognizedWords: Int = 0,
        activeSpeechSeconds: Double = 0.0
    ): LevelScoreResult {
        val safeAnswerSeconds = if (answerSeconds.isFinite()) answerSeconds.coerceAtLeast(0.0) else 0.0
        val safeActiveSeconds = if (activeSpeechSeconds.isFinite()) {
            activeSpeechSeconds.coerceAtLeast(0.0)
        } else {
            0.0
        }
        if (!isSpokenAnswerVerified(recognizedWords.coerceAtLeast(0), safeActiveSeconds)) {
            return LevelScoreResult(
                score = 0,
                metrics = listOf(
                    metric("Spoken answer", 0, "We didn't hear a spoken answer — try speaking into the mic!"),
                    metric("Timing", 0, "No verified speech · tap TRY AGAIN"),
                    metric("Calm breath", 0, if (breathCompleted) "Breath done · answer not counted" else "Breath skipped")
                )
            )
        }

        val breathPts = if (breathCompleted) 20 else 0
        val timePts = when {
            answeredWithinTime -> 30
            safeAnswerSeconds >= minAnswerSeconds -> 15
            else -> 0
        }
        // When active microphone time is available, score clarity from verified speech instead of
        // the raw countdown. A recognized transcript without active timing falls back to the timer.
        val effectiveSpokenSeconds = when {
            safeActiveSeconds > 0.0 -> minOf(safeAnswerSeconds, safeActiveSeconds)
            else -> safeAnswerSeconds
        }
        val clarity = (effectiveSpokenSeconds / minAnswerSeconds.coerceAtLeast(0.1)).coerceIn(0.0, 1.0)
        val clarityPts = (50 * clarity).roundToInt()
        val score = (breathPts + timePts + clarityPts).coerceIn(0, 100)
        val spokenDetail = if (safeActiveSeconds > 0.0) {
            "${"%.1f".format(java.util.Locale.US, safeActiveSeconds)}s verified speech · min ${minAnswerSeconds.roundToInt()}s"
        } else {
            "${recognizedWords.coerceAtLeast(0)} words recognized · min ${minAnswerSeconds.roundToInt()}s"
        }
        return LevelScoreResult(
            score = score,
            metrics = listOf(
                metric("Calm breath", breathPts, if (breathCompleted) "Breath step done" else "Breath skipped"),
                metric("Spoken answer", clarityPts, spokenDetail),
                metric("Timing", timePts, if (answeredWithinTime) "Within time limit" else "At the limit")
            )
        )
    }

    /** Fallback for empty/misconfigured practice content. */
    fun emptyPractice(): LevelScoreResult = LevelScoreResult(
        score = 80,
        metrics = listOf(metric("Practice", 80, "Activity completed"))
    )

    /** Generic completion ratio for guided stages that only track steps. */
    fun completion(stepsDone: Int, totalSteps: Int, label: String): LevelScoreResult {
        val total = totalSteps.coerceAtLeast(1)
        val ratio = stepsDone.toDouble() / total
        val score = (ratio * 100.0).roundToInt().coerceIn(0, 100)
        return LevelScoreResult(
            score = score,
            metrics = listOf(metric(label, score, "$stepsDone / $totalSteps completed"))
        )
    }

    /** Word tokenizer shared by pace/filler scoring (lowercase, punctuation stripped). */
    fun wordCount(text: String): Int =
        text.split(Regex("\\s+")).count { it.any { ch -> ch.isLetterOrDigit() } }

    @Suppress("unused")
    private fun distanceHint(a: Double, b: Double): Double = abs(a - b)
}
