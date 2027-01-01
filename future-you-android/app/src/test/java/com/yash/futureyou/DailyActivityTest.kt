package com.yash.futureyou

import com.yash.futureyou.domain.util.ActivityCalendar
import com.yash.futureyou.domain.util.ActivityIntensity
import com.yash.futureyou.domain.util.DailyActivity
import com.yash.futureyou.domain.util.DailyActivityCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

class DailyActivityTest {

    private val jan1_2027 = 20819L

    // ---------------------------------------------------------------------
    // Calendar math
    // ---------------------------------------------------------------------

    @Test
    fun calendarEpochDayAndWeekdayMatchKnownDates() {
        assertEquals(0L, ActivityCalendar.epochDayOf(1970, 1, 1))
        assertEquals(jan1_2027, ActivityCalendar.epochDayOf(2027, 1, 1))
        assertEquals(4, ActivityCalendar.dayOfWeekMondayFirst(jan1_2027)) // Friday
        assertEquals(2027, ActivityCalendar.year(jan1_2027))
        assertEquals(1, ActivityCalendar.month(jan1_2027))
        assertEquals(1, ActivityCalendar.dayOfMonth(jan1_2027))
        assertEquals(31, ActivityCalendar.daysInMonth(2027, 1))
    }

    @Test
    fun todayEpochDayUsesDeviceLocalCalendarDate() {
        val instant = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2027, Calendar.JANUARY, 1, 0, 30, 0)
        }.timeInMillis

        assertEquals(jan1_2027, ActivityCalendar.todayEpochDay(instant, TimeZone.getTimeZone("UTC")))
        // +05:30 is already Jan 1, 06:00 local time.
        assertEquals(jan1_2027, ActivityCalendar.todayEpochDay(instant, TimeZone.getTimeZone("Asia/Kolkata")))
        // -08:00 is still Dec 31, 16:30 local time.
        assertEquals(jan1_2027 - 1, ActivityCalendar.todayEpochDay(instant, TimeZone.getTimeZone("America/Los_Angeles")))
        assertEquals(
            jan1_2027 - 1,
            ActivityCalendar.epochDayFromTimestamp(instant, TimeZone.getTimeZone("America/Los_Angeles"))
        )
    }

    @Test
    fun monthNavigationWrapsYearBoundaries() {
        assertEquals(2026 to 12, ActivityCalendar.previousMonth(2027, 1))
        assertEquals(2027 to 1, ActivityCalendar.previousMonth(2027, 2))
        assertEquals(2027 to 2, ActivityCalendar.nextMonth(2027, 1))
        assertEquals(2028 to 1, ActivityCalendar.nextMonth(2027, 12))
    }

    // ---------------------------------------------------------------------
    // 7-day window
    // ---------------------------------------------------------------------

    @Test
    fun sevenDayWindowUsesRealLastSevenDaysEndingTodayAndRealTotals() {
        val activities = listOf(
            DailyActivity(epochDay = jan1_2027, xpEarned = 40, levelsCompleted = 1, practiceSessions = 1),
            DailyActivity(epochDay = jan1_2027 - 1, xpEarned = 55, levelsCompleted = 1, practiceSessions = 1),
            DailyActivity(epochDay = jan1_2027 - 3, xpEarned = 95, levelsCompleted = 2, practiceSessions = 1),
            // Outside the 7-day window (8 days ago): must not leak into totals or bars.
            DailyActivity(epochDay = jan1_2027 - 8, xpEarned = 500, levelsCompleted = 5, practiceSessions = 4)
        )

        val summary = DailyActivityCalculator.buildSevenDayWindow(
            activities = activities,
            todayEpochDay = jan1_2027,
            locale = Locale.US
        )

        assertEquals(7, summary.days.size)
        assertEquals(jan1_2027 - 6, summary.days.first().epochDay)
        assertEquals(jan1_2027, summary.days.last().epochDay)
        assertEquals(
            listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri"),
            summary.days.map { it.weekdayShort }
        )
        assertTrue(summary.days.last().isToday)
        assertTrue(summary.days.dropLast(1).none { it.isToday })

        // Real totals only (outside activity ignored).
        assertEquals(190, summary.totalXp)
        assertEquals(3, summary.activeDays)
        assertEquals(3, summary.totalSessions)
        assertEquals(2, summary.currentStreak)
        assertTrue(summary.hasAnyActivity)

        // Today, yesterday, 3 days ago are active; the gaps stay muted/empty.
        val byDay = summary.days.associateBy { it.epochDay }
        assertTrue(byDay.getValue(jan1_2027).activity.hasActivity)
        assertFalse(byDay.getValue(jan1_2027 - 2).activity.hasActivity)
        assertFalse(byDay.getValue(jan1_2027 - 4).activity.hasActivity)
        assertTrue(byDay.getValue(jan1_2027 - 3).activity.hasActivity)
        assertFalse(byDay.getValue(jan1_2027 - 5).activity.hasActivity)
        assertFalse(byDay.getValue(jan1_2027 - 6).activity.hasActivity)

        assertEquals(
            "Fri, Jan 1 · 1 level · +40 XP",
            DailyActivityCalculator.formatSevenDayReadout(byDay.getValue(jan1_2027))
        )
        assertEquals(
            "Tue, Dec 29 · 2 levels · +95 XP",
            DailyActivityCalculator.formatSevenDayReadout(byDay.getValue(jan1_2027 - 3))
        )
        assertEquals(
            "No activity yet",
            DailyActivityCalculator.formatSevenDayReadout(byDay.getValue(jan1_2027 - 2))
        )
    }

    @Test
    fun sevenDayWindowWithNoRecordsIsFullyEmpty() {
        val summary = DailyActivityCalculator.buildSevenDayWindow(
            activities = emptyList(),
            todayEpochDay = jan1_2027,
            locale = Locale.US
        )

        assertEquals(7, summary.days.size)
        assertFalse(summary.hasAnyActivity)
        assertEquals(0, summary.totalXp)
        assertEquals(0, summary.activeDays)
        assertEquals(0, summary.totalSessions)
        assertEquals(0, summary.totalMinutes)
        assertEquals(0, summary.currentStreak)
        assertTrue(summary.days.none { it.activity.hasActivity })
        assertTrue(
            summary.days.all {
                DailyActivityCalculator.formatSevenDayReadout(it) == "No activity yet"
            }
        )
    }

    // ---------------------------------------------------------------------
    // Monthly calendar grid
    // ---------------------------------------------------------------------

    @Test
    fun january2027GridAlignsMonFirstAndMapsIntensityRamp() {
        val activities = listOf(
            DailyActivity(epochDay = jan1_2027, xpEarned = 40, levelsCompleted = 1, practiceSessions = 1),
            DailyActivity(epochDay = jan1_2027 + 1, xpEarned = 80, levelsCompleted = 1, practiceSessions = 1),
            DailyActivity(epochDay = jan1_2027 + 2, xpEarned = 200, levelsCompleted = 3, practiceSessions = 2),
            DailyActivity(epochDay = jan1_2027 + 3, practiceMinutes = 3, practiceSessions = 1)
        )

        val grid = DailyActivityCalculator.buildMonthGrid(
            year = 2027,
            month = 1,
            activities = activities,
            todayEpochDay = jan1_2027,
            locale = Locale.US
        )

        assertEquals("January 2027", grid.title)
        assertEquals(2027, grid.year)
        assertEquals(1, grid.month)
        assertEquals(listOf("M", "T", "W", "T", "F", "S", "S"), grid.weekdayHeaders)
        // Jan 1, 2027 is a Friday: Mon-Thu are leading blanks.
        assertEquals(4, grid.leadingBlanks)
        assertEquals(31, grid.cells.size)

        // Friday Jan 1 lands in column index 4 (0-based Mon=0).
        assertEquals(jan1_2027, grid.cells.first().epochDay)
        assertEquals(1, grid.cells.first().dayOfMonth)
        assertTrue(grid.cells.first().isToday)
        assertEquals(4, ActivityCalendar.dayOfWeekMondayFirst(grid.cells.first().epochDay))
        assertEquals(31, grid.cells.last().dayOfMonth)
        assertEquals(jan1_2027 + 30, grid.cells.last().epochDay)
        assertEquals(1, grid.cells.count { it.isToday })

        // Real intensity shades from actual activity values.
        assertEquals(ActivityIntensity.LOW, grid.cells[0].intensity)    // 40 XP
        assertEquals(ActivityIntensity.MEDIUM, grid.cells[1].intensity) // 80 XP
        assertEquals(ActivityIntensity.HIGH, grid.cells[2].intensity)   // 200 XP
        assertEquals(ActivityIntensity.LOW, grid.cells[3].intensity)    // session-only day
        assertEquals(ActivityIntensity.NONE, grid.cells[4].intensity)   // no record

        assertEquals(
            "Jan 1, 2027 · 1 level · +40 XP",
            DailyActivityCalculator.formatMonthDayDetail(jan1_2027, activities[0], Locale.US)
        )
        assertEquals(
            "Jan 2, 2027 · 1 level · +80 XP",
            DailyActivityCalculator.formatMonthDayDetail(jan1_2027 + 1, activities[1], Locale.US)
        )
        assertEquals(
            "Jan 5, 2027 · Rest day",
            DailyActivityCalculator.formatMonthDayDetail(jan1_2027 + 4, null, Locale.US)
        )
        assertEquals(
            "Jan 4, 2027 · 1 session · +0 XP",
            DailyActivityCalculator.formatMonthDayDetail(jan1_2027 + 3, activities[3], Locale.US)
        )
    }

    @Test
    fun february2024LeapMonthHas29DaysAndCorrectAlignment() {
        val feb1 = ActivityCalendar.epochDayOf(2024, 2, 1)
        val grid = DailyActivityCalculator.buildMonthGrid(
            year = 2024,
            month = 2,
            activities = emptyList(),
            todayEpochDay = feb1,
            locale = Locale.US
        )

        assertEquals("February 2024", grid.title)
        assertEquals(3, grid.leadingBlanks) // Feb 1, 2024 was a Thursday
        assertEquals(29, grid.cells.size)
        assertEquals(29, grid.cells.last().dayOfMonth)
        assertEquals(29, ActivityCalendar.dayOfMonth(grid.cells.last().epochDay))
        assertEquals(ActivityCalendar.epochDayOf(2024, 2, 29), grid.cells.last().epochDay)
        assertEquals(29, ActivityCalendar.daysInMonth(2024, 2))
        assertTrue(grid.cells.all { it.intensity == ActivityIntensity.NONE })
    }

    @Test
    fun february2027IsNotLeap() {
        val grid = DailyActivityCalculator.buildMonthGrid(
            year = 2027,
            month = 2,
            activities = emptyList(),
            todayEpochDay = jan1_2027,
            locale = Locale.US
        )

        assertEquals("February 2027", grid.title)
        assertEquals(0, grid.leadingBlanks) // Feb 1, 2027 was a Monday
        assertEquals(28, grid.cells.size)
        assertEquals(28, grid.cells.last().dayOfMonth)
        assertEquals(28, ActivityCalendar.daysInMonth(2027, 2))
        assertEquals(ActivityCalendar.epochDayOf(2027, 2, 28), grid.cells.last().epochDay)
    }

    @Test
    fun intensityThresholdsFollowXpAndSessionOnlyRules() {
        assertEquals(ActivityIntensity.NONE, DailyActivityCalculator.intensity(null))
        assertEquals(ActivityIntensity.NONE, DailyActivityCalculator.intensity(DailyActivity(jan1_2027)))
        assertEquals(ActivityIntensity.NONE, DailyActivityCalculator.intensity(DailyActivity(jan1_2027, xpEarned = 0, levelsCompleted = 0, practiceMinutes = 0, practiceSessions = 0)))
        assertEquals(ActivityIntensity.LOW, DailyActivityCalculator.intensity(DailyActivity(jan1_2027, xpEarned = 40)))
        assertEquals(ActivityIntensity.LOW, DailyActivityCalculator.intensity(DailyActivity(jan1_2027, practiceMinutes = 5, practiceSessions = 1)))
        assertEquals(ActivityIntensity.MEDIUM, DailyActivityCalculator.intensity(DailyActivity(jan1_2027, xpEarned = 70)))
        assertEquals(ActivityIntensity.MEDIUM, DailyActivityCalculator.intensity(DailyActivity(jan1_2027, xpEarned = 149)))
        assertEquals(ActivityIntensity.HIGH, DailyActivityCalculator.intensity(DailyActivity(jan1_2027, xpEarned = 150)))
        assertEquals(ActivityIntensity.HIGH, DailyActivityCalculator.intensity(DailyActivity(jan1_2027, xpEarned = 400)))
    }

    // ---------------------------------------------------------------------
    // Streak calculation
    // ---------------------------------------------------------------------

    @Test
    fun streakCountsConsecutiveActiveDaysEndingToday() {
        val activities = listOf(
            DailyActivity(jan1_2027, xpEarned = 30),
            DailyActivity(jan1_2027 - 1, xpEarned = 40),
            DailyActivity(jan1_2027 - 2, practiceSessions = 1),
            DailyActivity(jan1_2027 - 3, xpEarned = 55, levelsCompleted = 1),
            // Gap on day -4, then an older 1-day run.
            DailyActivity(jan1_2027 - 5, xpEarned = 80)
        )

        val streak = DailyActivityCalculator.streak(activities, jan1_2027)

        assertEquals(4, streak.currentStreak)
        assertEquals(4, streak.longestStreak)
        assertTrue(streak.activeToday)
        assertTrue(streak.activeYesterday)
        assertEquals(5, streak.activeDayCount)
    }

    @Test
    fun streakStillCountsWhenMostRecentActiveDayIsYesterday() {
        val activities = listOf(
            // Today has no activity yet.
            DailyActivity(jan1_2027, xpEarned = 0),
            DailyActivity(jan1_2027 - 1, xpEarned = 40),
            DailyActivity(jan1_2027 - 2, xpEarned = 55),
            DailyActivity(jan1_2027 - 3, xpEarned = 60),
            DailyActivity(jan1_2027 - 4, xpEarned = 65)
        )

        val streak = DailyActivityCalculator.streak(activities, jan1_2027)

        assertEquals(4, streak.currentStreak)
        assertEquals(4, streak.longestStreak)
        assertFalse(streak.activeToday)
        assertTrue(streak.activeYesterday)
        assertEquals(4, streak.activeDayCount)
    }

    @Test
    fun streakResetsAfterMissingTodayAndYesterdayAndTracksLongestRun() {
        val activities = listOf(
            DailyActivity(jan1_2027, practiceMinutes = 2, practiceSessions = 1),
            // Missed -1 and -2.
            DailyActivity(jan1_2027 - 3, xpEarned = 40),
            DailyActivity(jan1_2027 - 4, xpEarned = 40),
            DailyActivity(jan1_2027 - 5, xpEarned = 40),
            DailyActivity(jan1_2027 - 6, xpEarned = 40),
            DailyActivity(jan1_2027 - 7, xpEarned = 40)
        )

        val streak = DailyActivityCalculator.streak(activities, jan1_2027)

        assertEquals(1, streak.currentStreak) // today itself is active
        assertEquals(5, streak.longestStreak)
        assertTrue(streak.activeToday)
        assertFalse(streak.activeYesterday)
        assertEquals(6, streak.activeDayCount)
    }

    @Test
    fun streakIsZeroWithNoActivityOrStaleActivity() {
        assertEquals(0, DailyActivityCalculator.streak(emptyList(), jan1_2027).currentStreak)

        val stale = listOf(DailyActivity(jan1_2027 - 3, xpEarned = 40))
        val streak = DailyActivityCalculator.streak(stale, jan1_2027)

        assertEquals(0, streak.currentStreak)
        assertEquals(1, streak.longestStreak)
        assertFalse(streak.activeToday)
        assertFalse(streak.activeYesterday)
        assertEquals(1, streak.activeDayCount)
    }
}
