package com.yash.futureyou

import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.util.StreakCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date

class StreakCalculatorTest {

    private fun dateDaysAgo(base: Date, daysAgo: Int): Date {
        return Calendar.getInstance().apply {
            time = base
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }.time
    }

    private fun rec(id: String, createdAt: Date, durationSeconds: Int) = Recording(
        id = id,
        prompt = "Test prompt",
        audioPath = "/tmp/$id.m4a",
        durationSeconds = durationSeconds,
        createdAt = createdAt,
        updatedAt = createdAt
    )

    @Test
    fun emptyListProducesZeroStats() {
        val stats = StreakCalculator.compute(emptyList())
        assertEquals(0, stats.currentStreak)
        assertEquals(0, stats.longestStreak)
        assertFalse(stats.practicedToday)
        assertEquals(0L, stats.todayDurationSeconds)
        assertEquals(0L, stats.weekDurationSeconds)
    }

    @Test
    fun computesCurrentAndLongestStreaksAndDurations() {
        val now = dateDaysAgo(Date(), 0)
        val recordings = listOf(
            rec("r1", dateDaysAgo(now, 0), 90),
            rec("r2", dateDaysAgo(now, 1), 60),
            rec("r3", dateDaysAgo(now, 2), 30),
            // gap at day 3
            rec("r4", dateDaysAgo(now, 4), 120),
            rec("r5", dateDaysAgo(now, 5), 45),
            rec("r6", dateDaysAgo(now, 6), 45),
            rec("r7", dateDaysAgo(now, 7), 45)
        )

        val stats = StreakCalculator.compute(recordings, now)
        assertTrue(stats.practicedToday)
        assertEquals(3, stats.currentStreak)
        assertEquals(4, stats.longestStreak)
        assertEquals(90L, stats.todayDurationSeconds)
        assertEquals(390L, stats.weekDurationSeconds)

        val buckets = StreakCalculator.lastSevenDaysSeconds(recordings, now)
        assertEquals(7, buckets.size)
        assertEquals(90L, buckets.last().second)
    }

    @Test
    fun formatsCompactDurationsCleanly() {
        assertEquals("0s", StreakCalculator.formatDurationCompact(0))
        assertEquals("45s", StreakCalculator.formatDurationCompact(45))
        assertEquals("2m", StreakCalculator.formatDurationCompact(120))
        assertEquals("1m 6s", StreakCalculator.formatDurationCompact(66))
        assertEquals("1h 5m", StreakCalculator.formatDurationCompact(3900))
    }
}
