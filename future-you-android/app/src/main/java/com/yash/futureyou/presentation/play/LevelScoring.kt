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

    // ------------------------------------------------------------------
    // L4 — Spot the mistake.
    // ------------------------------------------------------------------
    fun spotMistake(found: Int, totalMistakes: Int, wrongTaps: Int): LevelScoreResult {
        val total = totalMistakes.coerceAtLeast(1)
        val f = found.coerceIn(0, total)
        val score = if (f >= total) {
            maxOf(40, 100 - 8 * wrongTaps)
        } else {
            (f.toDouble() / total * 100.0).roundToInt()
        }.coerceIn(0, 100)
        return LevelScoreResult(
            score = score,
            metrics = listOf(
                metric("Mistakes", (f.toDouble() / total * 100).roundToInt(), "Found $f / $total"),
                metric("Mis-taps", (100 - 8 * wrongTaps).coerceIn(0, 100), "$wrongTaps wrong taps")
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
    // L9 — Posture hold: percentage of the 20s target actually held.
    // ------------------------------------------------------------------
    fun postureHold(heldSeconds: Double, targetSeconds: Double = 20.0): LevelScoreResult {
        val target = targetSeconds.coerceAtLeast(1.0)
        val ratio = (heldSeconds / target).coerceIn(0.0, 1.0)
        val score = (ratio * 100.0).roundToInt()
        return LevelScoreResult(
            score = score,
            metrics = listOf(
                metric("Hold time", score, "${heldSeconds.roundToInt()} / ${target.roundToInt()}s steady"),
                metric("Tracking", score, "Timer Guide Mode · camera mirror only")
            )
        )
    }

    // ------------------------------------------------------------------
    // L15 — Steady pace: real WPM against the 120-155 green band.
    // ------------------------------------------------------------------
    fun steadyPace(words: Int, elapsedSeconds: Double): LevelScoreResult {
        val minutes = (elapsedSeconds / 60.0).coerceAtLeast(0.05)
        val wpm = if (elapsedSeconds >= 3.0) (words / minutes).roundToInt() else 0
        val score = when {
            elapsedSeconds < 3.0 -> 60
            wpm in 120..155 -> 100
            wpm < 120 -> (100 - (120 - wpm) * 1.3).roundToInt().coerceIn(40, 100)
            else -> (100 - (wpm - 155) * 1.3).roundToInt().coerceIn(40, 100)
        }
        return LevelScoreResult(
            score = score,
            metrics = listOf(
                metric("Pace", score, if (wpm > 0) "$wpm WPM · target 120-155" else "Reading too short to measure"),
                metric("Duration", score, "${elapsedSeconds.roundToInt()}s read")
            )
        )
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
    // L17 — Curveball: breath step (20) + in-time answer (30) + meaningful answer (50).
    // ------------------------------------------------------------------
    fun curveball(
        breathCompleted: Boolean,
        answeredWithinTime: Boolean,
        answerSeconds: Double,
        minAnswerSeconds: Double = 6.0
    ): LevelScoreResult {
        val breathPts = if (breathCompleted) 20 else 0
        val timePts = when {
            answeredWithinTime -> 30
            answerSeconds >= minAnswerSeconds -> 15
            else -> 0
        }
        val clarity = (answerSeconds / minAnswerSeconds).coerceIn(0.0, 1.0)
        val clarityPts = (50 * clarity).roundToInt()
        val score = (breathPts + timePts + clarityPts).coerceIn(0, 100)
        return LevelScoreResult(
            score = score,
            metrics = listOf(
                metric("Calm breath", breathPts, if (breathCompleted) "Breath step done" else "Breath skipped"),
                metric("Answer", clarityPts, "${answerSeconds.roundToInt()}s spoken · min ${minAnswerSeconds.roundToInt()}s"),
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
