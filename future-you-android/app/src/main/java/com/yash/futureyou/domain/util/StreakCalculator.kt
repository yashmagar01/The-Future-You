package com.yash.futureyou.domain.util

import com.yash.futureyou.domain.model.Recording
import java.util.Calendar
import java.util.Date

data class StreakStats(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val practicedToday: Boolean = false,
    val todayDurationSeconds: Long = 0L,
    val weekDurationSeconds: Long = 0L,
    val activeDayKeys: Set<Long> = emptySet()
)

object StreakCalculator {

    fun dayStartKey(date: Date): Long {
        val cal = Calendar.getInstance()
        cal.time = date
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun shiftDays(dayKey: Long, deltaDays: Int): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = dayKey
        cal.add(Calendar.DAY_OF_YEAR, deltaDays)
        return cal.timeInMillis
    }

    fun compute(recordings: List<Recording>, now: Date = Date()): StreakStats {
        if (recordings.isEmpty()) return StreakStats()

        val todayKey = dayStartKey(now)
        val weekAgoKey = shiftDays(todayKey, -6)

        val dayKeys = recordings.map { dayStartKey(it.createdAt) }.toSet()
        val practicedToday = todayKey in dayKeys

        var currentStreak = 0
        var cursor = if (practicedToday) todayKey else shiftDays(todayKey, -1)
        while (cursor in dayKeys) {
            currentStreak += 1
            cursor = shiftDays(cursor, -1)
        }

        val sortedDays = dayKeys.sorted()
        var longest = 0
        var run = 0
        var prev: Long? = null
        for (d in sortedDays) {
            if (prev != null && d == shiftDays(prev, 1)) {
                run += 1
            } else {
                run = 1
            }
            if (run > longest) longest = run
            prev = d
        }

        val todaySeconds = recordings
            .filter { dayStartKey(it.createdAt) == todayKey }
            .sumOf { it.durationSeconds.toLong() }

        val weekSeconds = recordings
            .filter {
                val key = dayStartKey(it.createdAt)
                key in weekAgoKey..todayKey
            }
            .sumOf { it.durationSeconds.toLong() }

        return StreakStats(
            currentStreak = currentStreak,
            longestStreak = longest,
            practicedToday = practicedToday,
            todayDurationSeconds = todaySeconds,
            weekDurationSeconds = weekSeconds,
            activeDayKeys = dayKeys
        )
    }

    fun lastSevenDaysSeconds(recordings: List<Recording>, now: Date = Date()): List<Pair<Long, Long>> {
        val todayKey = dayStartKey(now)
        val grouped = recordings.groupBy { dayStartKey(it.createdAt) }
            .mapValues { (_, list) -> list.sumOf { it.durationSeconds.toLong() } }
        return (6 downTo 0).map { offset ->
            val key = shiftDays(todayKey, -offset)
            key to (grouped[key] ?: 0L)
        }
    }

    fun formatDurationCompact(seconds: Long): String {
        val clamped = seconds.coerceAtLeast(0L)
        val hours = clamped / 3600
        val minutes = (clamped % 3600) / 60
        val secs = clamped % 60
        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 && secs > 0 -> "${minutes}m ${secs}s"
            minutes > 0 -> "${minutes}m"
            else -> "${secs}s"
        }
    }
}
