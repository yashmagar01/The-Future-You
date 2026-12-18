package com.yash.futureyou.data.repository

import com.yash.futureyou.data.learn.FlashLessonsData
import com.yash.futureyou.data.learn.LearnLessonProgress
import com.yash.futureyou.data.play.LevelProgress
import com.yash.futureyou.data.play.LevelStatus
import com.yash.futureyou.data.play.PlayScoring
import com.yash.futureyou.data.play.PlayUserState
import kotlin.math.max

/**
 * Deterministic, monotonic merge rules for Learn & Play cross-device progress.
 * Guarantees:
 * - Completed lessons never revert to incomplete.
 * - Better Play scores and stars are never downgraded.
 * - Attempts and XP are never double-counted during sync/retry/migration.
 */
object ProgressMerger {

    fun mergeLearnProgress(
        local: LearnLessonProgress,
        remote: LearnLessonProgress
    ): LearnLessonProgress {
        val canonicalLessonId = FlashLessonsData.canonicalId(local.lessonId)
        val done = local.done || remote.done
        val completedAt = pickEarliestNonBlank(local.completedAt, remote.completedAt)
        val cardIndex = when {
            done -> 0
            local.updatedAtEpochMs >= remote.updatedAtEpochMs -> local.currentCardIndex
            else -> remote.currentCardIndex
        }
        return LearnLessonProgress(
            lessonId = canonicalLessonId,
            done = done,
            stars = max(local.stars, remote.stars).coerceIn(0, 3),
            xp = max(local.xp, remote.xp).coerceAtLeast(0),
            currentCardIndex = cardIndex.coerceAtLeast(0),
            completedAt = completedAt,
            updatedAtEpochMs = max(local.updatedAtEpochMs, remote.updatedAtEpochMs),
            pendingSync = local.pendingSync
        )
    }

    fun mergeLearnMaps(
        local: Map<String, LearnLessonProgress>,
        remote: Map<String, LearnLessonProgress>
    ): Map<String, LearnLessonProgress> {
        val keys = (local.keys + remote.keys).map { FlashLessonsData.canonicalId(it) }.toSet()
        val result = linkedMapOf<String, LearnLessonProgress>()
        for (key in keys) {
            val l = local.entries.firstOrNull { FlashLessonsData.canonicalId(it.key) == key }?.value
            val r = remote.entries.firstOrNull { FlashLessonsData.canonicalId(it.key) == key }?.value
            result[key] = when {
                l != null && r != null -> mergeLearnProgress(l.copy(lessonId = key), r.copy(lessonId = key))
                l != null -> l.copy(lessonId = key)
                else -> r!!.copy(lessonId = key, pendingSync = false)
            }
        }
        return result
    }

    fun mergePlayLevelProgress(
        local: LevelProgress,
        remote: LevelProgress
    ): LevelProgress {
        val isCompleted = local.status == LevelStatus.COMPLETED || remote.status == LevelStatus.COMPLETED
        val status = when {
            isCompleted -> LevelStatus.COMPLETED
            local.status == LevelStatus.AVAILABLE || remote.status == LevelStatus.AVAILABLE -> LevelStatus.AVAILABLE
            else -> LevelStatus.LOCKED
        }
        return LevelProgress(
            bestScore = max(local.bestScore, remote.bestScore).coerceIn(0, 100),
            stars = max(local.stars, remote.stars).coerceIn(0, 3),
            attempts = max(local.attempts, remote.attempts).coerceAtLeast(0),
            status = status,
            completedAt = if (isCompleted) pickEarliestNonBlank(local.completedAt, remote.completedAt) else null
        )
    }

    fun mergePlayProgressMaps(
        local: Map<String, LevelProgress>,
        remote: Map<String, LevelProgress>
    ): Map<String, LevelProgress> {
        val allKeys = local.keys + remote.keys
        val merged = linkedMapOf<String, LevelProgress>()
        for (key in allKeys) {
            val l = local[key]
            val r = remote[key]
            merged[key] = when {
                l != null && r != null -> mergePlayLevelProgress(l, r)
                l != null -> l
                else -> r!!
            }
        }
        return merged
    }

    fun mergePlayUserState(
        local: PlayUserState,
        remote: PlayUserState
    ): PlayUserState {
        val mergedBadges = linkedSetOf<String>()
        (local.badges + remote.badges).forEach { raw ->
            val canonical = PlayScoring.findBadge(raw)?.id ?: raw
            mergedBadges.add(canonical)
        }

        val mergedBadgeDates = linkedMapOf<String, String>()
        for (rawKey in local.badgeDates.keys + remote.badgeDates.keys) {
            val canonical = PlayScoring.findBadge(rawKey)?.id ?: rawKey
            val lDate = local.badgeDates[rawKey]
            val rDate = remote.badgeDates[rawKey]
            val best = pickEarliestNonBlank(mergedBadgeDates[canonical], pickEarliestNonBlank(lDate, rDate))
            if (best != null) mergedBadgeDates[canonical] = best
        }

        val mergedClaimed = linkedSetOf<String>().apply {
            addAll(local.claimedSessions)
            addAll(remote.claimedSessions)
        }

        // Union XP events keyed by idempotent sessionId so concurrent offline XP merges cleanly
        // without double-counting duplicate sessions.
        val mergedEvents = linkedMapOf<String, Int>()
        for (sessionId in local.xpEvents.keys + remote.xpEvents.keys) {
            val lVal = local.xpEvents[sessionId] ?: 0
            val rVal = remote.xpEvents[sessionId] ?: 0
            val amount = max(lVal, rVal)
            if (amount > 0) mergedEvents[sessionId] = amount
        }

        val legacyBase = max(local.legacyBaseXp, remote.legacyBaseXp).coerceAtLeast(0)
        val mergedXp = max(
            max(local.xp, remote.xp),
            legacyBase + mergedEvents.values.sum()
        ).coerceAtLeast(0)

        // Resolve streak from the most recent active ISO date (YYYY-MM-DD sorts lexicographically).
        val localDate = local.lastActiveDate?.takeIf { it.isNotBlank() }
        val remoteDate = remote.lastActiveDate?.takeIf { it.isNotBlank() }
        val (resolvedDate, resolvedStreak) = when {
            localDate == null && remoteDate == null -> null to max(local.streak, remote.streak)
            localDate != null && remoteDate == null -> localDate to local.streak
            localDate == null && remoteDate != null -> remoteDate to remote.streak
            localDate!! > remoteDate!! -> localDate to local.streak
            remoteDate > localDate -> remoteDate to remote.streak
            else -> localDate to max(local.streak, remote.streak)
        }
        val longestStreak = maxOf(local.longestStreak, remote.longestStreak, resolvedStreak)

        return PlayUserState(
            xp = mergedXp,
            legacyBaseXp = legacyBase,
            xpEvents = mergedEvents,
            badges = mergedBadges.toList(),
            badgeDates = mergedBadgeDates,
            streak = resolvedStreak,
            longestStreak = longestStreak,
            lastActiveDate = resolvedDate,
            claimedSessions = mergedClaimed,
            updatedAtEpochMs = max(local.updatedAtEpochMs, remote.updatedAtEpochMs),
            pendingSync = local.pendingSync
        )
    }

    private fun pickEarliestNonBlank(a: String?, b: String?): String? {
        val cleanA = a?.trim()?.takeIf { it.isNotEmpty() }
        val cleanB = b?.trim()?.takeIf { it.isNotEmpty() }
        return when {
            cleanA == null -> cleanB
            cleanB == null -> cleanA
            cleanA <= cleanB -> cleanA
            else -> cleanB
        }
    }
}
