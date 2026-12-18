package com.yash.futureyou.data.play

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure Kotlin port of frontend/src/lib/playScoring.ts, frontend/src/data/playLevels.ts
 * scoring/progression helpers, and PlayContext.tsx reward/idempotency rules.
 */
object PlayScoring {
    const val VOICE_RMS_THRESHOLD = 0.02

    val FILLER_WORDS: Set<String> = setOf(
        "um", "uh", "like", "basically", "so", "you", "know", "actually", "literally", "right"
    )

    /**
     * Root-mean-square of unsigned 8-bit Web Audio time-domain bytes (silence centered at 128).
     */
    fun computeRms(timeDomainData: ByteArray): Double {
        if (timeDomainData.isEmpty()) return 0.0
        var sum = 0.0
        for (raw in timeDomainData) {
            val unsigned = raw.toInt() and 0xFF
            val value = (unsigned - 128) / 128.0
            sum += value * value
        }
        return sqrt(sum / timeDomainData.size)
    }

    /**
     * Root-mean-square of signed 16-bit PCM samples captured from Android AudioRecord (-32768..32767).
     */
    fun computeRmsPcm16(samples: ShortArray, count: Int = samples.size): Double {
        val len = count.coerceIn(0, samples.size)
        if (len == 0) return 0.0
        var sum = 0.0
        for (i in 0 until len) {
            val normalized = samples[i] / 32768.0
            sum += normalized * normalized
        }
        return sqrt(sum / len)
    }

    fun isVoiceActivity(rms: Double, threshold: Double = VOICE_RMS_THRESHOLD): Boolean =
        rms > threshold

    /**
     * Only actual detected voice time counts when a level requires the microphone.
     * If the meter never started or permission was denied, speaking points are 0.
     */
    fun resolveSpeakingSeconds(
        needsMic: Boolean,
        meterState: VoiceMeterState,
        detectedSeconds: Double,
        capturedSeconds: Double
    ): Double {
        val captured = max(0.0, capturedSeconds)
        if (!needsMic) return captured
        if (meterState != VoiceMeterState.ACTIVE) return 0.0
        return min(captured, max(0.0, detectedSeconds))
    }

    fun clampScore(value: Double): Int =
        if (!value.isFinite()) 0 else value.roundToInt().coerceIn(0, 100)

    fun computeStars(score: Int, level: PlayLevel): Int {
        if (score < level.unlockAfterScore) return 0
        if (score >= level.unlockAfterScore + 15) return 3
        if (score >= level.unlockAfterScore + 8) return 2
        return 1
    }

    fun buildScoreBreakdown(
        level: PlayLevel,
        warmup: Int,
        seconds: Double,
        covered: Int
    ): ScoreBreakdown {
        val warm = warmup.coerceIn(0, 100)
        val hasSpeak = level.game.needsMic && level.game.speakSeconds > 0

        if (!hasSpeak) {
            val total = warm
            if (level.game.kind == GameKind.POSTURE_HOLD) {
                val totalCues = if (level.game.challenges.isNotEmpty()) level.game.challenges.size else 4
                val held = ((total / 100.0) * totalCues).roundToInt()
                return ScoreBreakdown(
                    total = total,
                    parts = listOf(
                        ScorePart(
                            label = "Posture checkpoints",
                            points = total,
                            max = 100,
                            detail = "$held/$totalCues checkpoints held"
                        )
                    )
                )
            }
            return ScoreBreakdown(
                total = total,
                parts = listOf(
                    ScorePart(
                        label = "Accuracy",
                        points = total,
                        max = 100,
                        detail = "$total% correct"
                    )
                )
            )
        }

        val target = level.game.speakSeconds.coerceIn(8, 120)
        val duration = if (seconds.isFinite()) seconds.coerceIn(0.0, target.toDouble()) else 0.0
        val durationFactor = if (target > 0) duration / target else 0.0
        val totalChallenges = level.game.challenges.size
        val safeCovered = covered.coerceIn(0, totalChallenges)

        val warmPts = ((warm / 100.0) * 50.0).roundToInt()
        val speakPts = (durationFactor * 30.0).roundToInt()
        val coverPts = if (totalChallenges > 0) {
            ((safeCovered.toDouble() / totalChallenges) * 20.0).roundToInt()
        } else {
            0
        }
        val total = min(100, warmPts + speakPts + coverPts)

        return ScoreBreakdown(
            total = total,
            parts = listOf(
                ScorePart(
                    label = "Warm-up game",
                    points = warmPts,
                    max = 50,
                    detail = "$warm% correct"
                ),
                ScorePart(
                    label = "Speaking time",
                    points = speakPts,
                    max = 30,
                    detail = "${duration.roundToInt()}s of ${target}s${if (duration < target * 0.6) " — speak longer" else ""}"
                ),
                ScorePart(
                    label = "Challenges covered",
                    points = coverPts,
                    max = 20,
                    detail = if (totalChallenges > 0) "$safeCovered/$totalChallenges ticked" else "No checklist"
                )
            )
        )
    }

    fun formatTaskDuration(seconds: Int): String {
        val mins = seconds / 60
        val secs = seconds % 60
        return when {
            mins <= 0 -> "$secs sec"
            secs == 0 -> "$mins min"
            else -> "$mins min $secs sec"
        }
    }

    fun getGameCameraLabel(game: PlayGame): String = when (game.camera) {
        CameraMode.LIVE -> "Live camera · not recorded"
        CameraMode.RECORD -> "Camera recording"
        CameraMode.NONE -> if (game.needsMic) "Mic only · no camera" else "No camera needed"
    }

    fun getStreakMultiplier(streakDays: Int): Double = when {
        streakDays >= 7 -> 1.2
        streakDays >= 3 -> 1.1
        else -> 1.0
    }

    fun getStreakMultiplierLabel(streakDays: Int): String = when {
        streakDays >= 7 -> "+20% XP bonus"
        streakDays >= 3 -> "+10% XP bonus"
        else -> "No streak bonus yet"
    }

    fun getPreviousLevel(
        level: PlayLevel,
        levels: List<PlayLevel> = PlayLevelsData.allLevels
    ): PlayLevel? {
        val index = levels.indexOfFirst { it.id == level.id }
        return if (index > 0) levels[index - 1] else null
    }

    fun getLevelStatus(
        level: PlayLevel,
        progress: Map<String, LevelProgress>,
        levels: List<PlayLevel> = PlayLevelsData.allLevels
    ): LevelProgress {
        val stored = progress[level.id]
        if (stored?.status == LevelStatus.COMPLETED) return stored

        val prev = getPreviousLevel(level, levels)
        if (prev != null && progress[prev.id]?.status != LevelStatus.COMPLETED) {
            return LevelProgress(bestScore = 0, stars = 0, attempts = 0, status = LevelStatus.LOCKED, completedAt = null)
        }
        return stored ?: LevelProgress(status = LevelStatus.AVAILABLE)
    }

    fun isLevelUnlocked(
        levelNumber: Int,
        progress: Map<String, LevelProgress>,
        levels: List<PlayLevel> = PlayLevelsData.allLevels
    ): Boolean {
        val level = levels.firstOrNull { it.level == levelNumber } ?: return false
        val prev = getPreviousLevel(level, levels) ?: return true
        return progress[prev.id]?.status == LevelStatus.COMPLETED
    }

    fun getNextPlayableLevel(
        progress: Map<String, LevelProgress>,
        levels: List<PlayLevel> = PlayLevelsData.allLevels
    ): PlayLevel =
        getNextPlayableLevelOrNull(progress, levels)
            ?: throw IllegalStateException("Play level catalog is empty.")

    fun getNextPlayableLevelOrNull(
        progress: Map<String, LevelProgress>,
        levels: List<PlayLevel> = PlayLevelsData.allLevels
    ): PlayLevel? {
        if (levels.isEmpty()) return null
        return levels.firstOrNull { getLevelStatus(it, progress, levels).status == LevelStatus.AVAILABLE }
            ?: levels.last()
    }

    fun calculatePlayerLevel(
        xp: Int,
        ranks: List<PlayerRank> = PlayLevelsData.playerRanks
    ): PlayerLevelInfo {
        val clampedXp = max(0, xp)
        if (ranks.isEmpty()) {
            val fallbackRank = PlayerRank(
                level = 1,
                title = "Novice Speaker",
                minXp = 0,
                maxXp = 100,
                perk = "Unlocks Core Video Analysis",
                description = "Starting the journey to overcome camera shyness and find your natural speaking voice."
            )
            return PlayerLevelInfo(
                currentRank = fallbackRank,
                nextRank = null,
                level = 1,
                totalXp = clampedXp,
                xpInCurrentLevel = clampedXp,
                xpNeededForNextLevel = 0,
                progressPercent = 100
            )
        }
        var currentRank = ranks.first()
        for (rank in ranks) {
            if (clampedXp >= rank.minXp) currentRank = rank
        }
        val currentIndex = ranks.indexOfFirst { it.level == currentRank.level }
        val nextRank = if (currentIndex in 0 until ranks.lastIndex) ranks[currentIndex + 1] else null
        if (nextRank == null) {
            return PlayerLevelInfo(
                currentRank = currentRank,
                nextRank = null,
                level = currentRank.level,
                totalXp = clampedXp,
                xpInCurrentLevel = clampedXp - currentRank.minXp,
                xpNeededForNextLevel = 0,
                progressPercent = 100
            )
        }
        val xpSpan = max(1, nextRank.minXp - currentRank.minXp)
        val xpProgress = clampedXp - currentRank.minXp
        val progressPercent = ((xpProgress.toDouble() / xpSpan) * 100.0).roundToInt().coerceIn(0, 100)
        return PlayerLevelInfo(
            currentRank = currentRank,
            nextRank = nextRank,
            level = currentRank.level,
            totalXp = clampedXp,
            xpInCurrentLevel = xpProgress,
            xpNeededForNextLevel = max(0, nextRank.minXp - clampedXp),
            progressPercent = progressPercent
        )
    }

    fun findBadge(
        idOrTitle: String,
        badges: List<GamificationBadge> = PlayLevelsData.allBadges
    ): GamificationBadge? = badges.firstOrNull { it.id == idOrTitle || it.title == idOrTitle }

    fun hasBadge(
        earnedBadges: Collection<String>,
        badgeIdOrTitle: String,
        catalog: List<GamificationBadge> = PlayLevelsData.allBadges
    ): Boolean {
        val badge = findBadge(badgeIdOrTitle, catalog)
        return earnedBadges.contains(badgeIdOrTitle) ||
            (badge != null && (earnedBadges.contains(badge.id) || earnedBadges.contains(badge.title)))
    }

    fun computeQuizScore(finalCorrect: Int, total: Int, bestStreak: Int, finalPoints: Int): Int {
        if (total <= 0) return 0
        val base = (finalCorrect.toDouble() / total) * 100.0
        val bonus = min(10.0, bestStreak * 2.0)
        val ptsBonus = min(6.0, (finalPoints / 40).toDouble())
        return clampScore(base * 0.88 + bonus + ptsBonus)
    }

    fun computeFillerHuntScore(found: Int, totalFillers: Int, wrongTaps: Int): Int {
        val ratio = found.toDouble() / max(1, totalFillers)
        return clampScore(ratio * 100.0 - wrongTaps * 8.0)
    }

    fun computeBreathingScore(hits: Int, bestCombo: Int): Int =
        clampScore(30.0 + hits * 15.0 + min(5, bestCombo) * 2.0 + if (hits == 4) 10.0 else 0.0)

    fun isoDateToday(nowEpochMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(nowEpochMs))
    }

    fun isoDateYesterday(todayIso: String): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            time = runCatching { fmt.parse(todayIso) }.getOrNull() ?: Date()
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return fmt.format(cal.time)
    }

    fun isoTimestamp(nowEpochMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(nowEpochMs))
    }

    data class LevelResultTransition(
        val nextProgress: Map<String, LevelProgress>,
        val nextUserState: PlayUserState,
        val result: LevelResult
    )

    /**
     * Pure deterministic transition matching PlayContext.recordLevelResult, including
     * idempotent sessionId protection, replay improvement XP, streak updates, and badges.
     */
    fun applyLevelResult(
        currentProgress: Map<String, LevelProgress>,
        currentUserState: PlayUserState,
        levelId: String,
        rawScore: Int,
        sessionId: String,
        breakdown: ScoreBreakdown? = null,
        nowEpochMs: Long = System.currentTimeMillis(),
        levels: List<PlayLevel> = PlayLevelsData.allLevels
    ): LevelResultTransition {
        val level = levels.firstOrNull { it.id == levelId }
            ?: throw IllegalArgumentException("Unknown play level: $levelId")

        val safeScore = rawScore.coerceIn(0, 100)
        val cleared = safeScore >= level.unlockAfterScore
        val stars = computeStars(safeScore, level)

        if (sessionId.isNotBlank() && currentUserState.claimedSessions.contains(sessionId)) {
            val stored = currentProgress[levelId]
            return LevelResultTransition(
                nextProgress = currentProgress,
                nextUserState = currentUserState,
                result = LevelResult(
                    levelId = levelId,
                    level = level,
                    score = stored?.bestScore ?: safeScore,
                    stars = stored?.stars ?: stars,
                    xpEarned = 0,
                    badgeEarned = false,
                    badgesEarned = emptyList(),
                    cleared = stored?.status == LevelStatus.COMPLETED,
                    alreadyClaimed = true,
                    breakdown = breakdown
                )
            )
        }

        val todayIso = isoDateToday(nowEpochMs)
        val yesterdayIso = isoDateYesterday(todayIso)
        val nextStreak = when (currentUserState.lastActiveDate) {
            null -> 1
            todayIso -> max(1, currentUserState.streak)
            yesterdayIso -> max(0, currentUserState.streak) + 1
            else -> 1
        }
        val nextLongestStreak = max(currentUserState.longestStreak, nextStreak)

        val earnedBadges = currentUserState.badges.toMutableList()
        val badgeDates = currentUserState.badgeDates.toMutableMap()
        val newlyEarned = mutableListOf<String>()
        val nowIso = isoTimestamp(nowEpochMs)

        fun awardBadge(idOrTitle: String): Boolean {
            val badge = findBadge(idOrTitle)
            val id = badge?.id ?: idOrTitle
            if (hasBadge(earnedBadges, id)) return false
            earnedBadges.add(id)
            badgeDates.putIfAbsent(id, nowIso)
            return true
        }

        if (nextStreak >= 3) awardBadge("badge-streak-3")
        if (nextStreak >= 7) awardBadge("badge-streak-7")
        if (nextStreak >= 30) awardBadge("badge-streak-30")

        val prev = currentProgress[levelId] ?: LevelProgress(status = LevelStatus.AVAILABLE)
        val firstClear = cleared && prev.status != LevelStatus.COMPLETED
        val nextStars = if (cleared) max(prev.stars, stars) else prev.stars

        val updatedLevelProgress = LevelProgress(
            bestScore = max(prev.bestScore, safeScore),
            stars = nextStars,
            attempts = prev.attempts + 1,
            status = if (cleared) LevelStatus.COMPLETED else prev.status,
            completedAt = if (cleared) prev.completedAt ?: nowIso else prev.completedAt
        )
        val nextProgress = currentProgress.toMutableMap().apply {
            put(levelId, updatedLevelProgress)
        }

        var xpEarned = 0
        if (cleared) {
            val baseXp = when {
                firstClear -> level.xpReward
                nextStars > prev.stars -> (level.xpReward * 0.2 * (nextStars - prev.stars)).roundToInt()
                safeScore > prev.bestScore -> (level.xpReward * 0.1).roundToInt()
                else -> 0
            }
            xpEarned = (baseXp * getStreakMultiplier(nextStreak)).roundToInt()

            if (awardBadge(level.badge)) {
                findBadge(level.badge)?.let { newlyEarned.add(it.id) }
            }
            if (safeScore >= 95 && awardBadge("badge-zero-fillers")) {
                newlyEarned.add("badge-zero-fillers")
            }
            val allCleared = levels.all { nextProgress[it.id]?.status == LevelStatus.COMPLETED }
            if (allCleared && awardBadge("badge-quest-complete")) {
                newlyEarned.add("badge-quest-complete")
            }
            PlayLevelsData.taskBadgeIds[level.task.type]?.let { taskBadgeId ->
                if (findBadge(taskBadgeId) != null && awardBadge(taskBadgeId)) {
                    newlyEarned.add(taskBadgeId)
                }
            }
        }

        val nextClaimed = if (sessionId.isNotBlank()) {
            currentUserState.claimedSessions + sessionId
        } else {
            currentUserState.claimedSessions
        }
        val nextXpEvents = if (sessionId.isNotBlank() && xpEarned > 0) {
            currentUserState.xpEvents + (sessionId to xpEarned)
        } else {
            currentUserState.xpEvents
        }
        val computedTotalXp = max(
            currentUserState.xp + xpEarned,
            currentUserState.legacyBaseXp + nextXpEvents.values.sum()
        )

        val nextUserState = currentUserState.copy(
            xp = computedTotalXp,
            xpEvents = nextXpEvents,
            badges = earnedBadges,
            badgeDates = badgeDates,
            streak = nextStreak,
            longestStreak = nextLongestStreak,
            lastActiveDate = todayIso,
            claimedSessions = nextClaimed,
            updatedAtEpochMs = nowEpochMs,
            pendingSync = true
        )

        return LevelResultTransition(
            nextProgress = nextProgress,
            nextUserState = nextUserState,
            result = LevelResult(
                levelId = levelId,
                level = level,
                score = safeScore,
                stars = nextStars,
                xpEarned = xpEarned,
                badgeEarned = newlyEarned.isNotEmpty(),
                badgesEarned = newlyEarned,
                cleared = cleared,
                alreadyClaimed = false,
                breakdown = breakdown
            )
        )
    }
}
