package com.yash.futureyou.domain.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/**
 * One real local-calendar day of user activity stored in Room (`daily_activity`).
 * [epochDay] is the local calendar date expressed as days since 1970-01-01
 * (same numbering as `java.time.LocalDate.toEpochDay()`, computed with [Calendar]
 * because core library desugaring is not available on minSdk 24).
 */
data class DailyActivity(
    val epochDay: Long,
    val xpEarned: Int = 0,
    val levelsCompleted: Int = 0,
    val practiceMinutes: Int = 0,
    val practiceSessions: Int = 0
) {
    val hasActivity: Boolean
        get() = xpEarned > 0 || levelsCompleted > 0 || practiceMinutes > 0 || practiceSessions > 0
}

enum class ActivityIntensity {
    NONE,
    LOW,
    MEDIUM,
    HIGH
}

data class DailyActivityDay(
    val epochDay: Long,
    val weekdayShort: String,
    val dayShort: String,
    val activity: DailyActivity,
    val isToday: Boolean
)

data class SevenDayActivitySummary(
    val days: List<DailyActivityDay>,
    val totalXp: Int,
    val activeDays: Int,
    val totalSessions: Int,
    val totalMinutes: Int,
    val hasAnyActivity: Boolean,
    val currentStreak: Int
)

data class MonthActivityCell(
    val epochDay: Long,
    val dayOfMonth: Int,
    val intensity: ActivityIntensity,
    val isToday: Boolean,
    val activity: DailyActivity
)

data class MonthActivityGrid(
    val year: Int,
    val month: Int,
    val title: String,
    val leadingBlanks: Int,
    val cells: List<MonthActivityCell>,
    val weekdayHeaders: List<String>
)

data class DailyStreakStats(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val activeToday: Boolean = false,
    val activeYesterday: Boolean = false,
    val activeDayCount: Int = 0
)

/**
 * Local-calendar date arithmetic backed by [GregorianCalendar] (minSdk 24 safe).
 * Epoch-day values are pure calendar dates, so adding/subtracting days is DST-safe.
 */
object ActivityCalendar {
    const val MILLIS_PER_DAY: Long = 86_400_000L
    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")

    fun epochDayOf(year: Int, month: Int, dayOfMonth: Int): Long {
        val cal = GregorianCalendar(UTC).apply {
            clear()
            set(year, month - 1, dayOfMonth)
        }
        return Math.floorDiv(cal.timeInMillis, MILLIS_PER_DAY)
    }

    fun todayEpochDay(
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val cal = GregorianCalendar(timeZone).apply { timeInMillis = nowMs }
        return epochDayOf(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun epochDayFromTimestamp(
        timestampMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long = todayEpochDay(timestampMs, timeZone)

    private fun utcCalendar(epochDay: Long): GregorianCalendar =
        GregorianCalendar(UTC).apply {
            clear()
            timeInMillis = epochDay * MILLIS_PER_DAY
        }

    fun year(epochDay: Long): Int = utcCalendar(epochDay).get(Calendar.YEAR)

    fun month(epochDay: Long): Int = utcCalendar(epochDay).get(Calendar.MONTH) + 1

    fun dayOfMonth(epochDay: Long): Int = utcCalendar(epochDay).get(Calendar.DAY_OF_MONTH)

    /** Monday = 0, Tuesday = 1, ... Sunday = 6. */
    fun dayOfWeekMondayFirst(epochDay: Long): Int {
        val calendarDow = utcCalendar(epochDay).get(Calendar.DAY_OF_WEEK) // Sun=1..Sat=7
        return (calendarDow + 5) % 7
    }

    fun daysInMonth(year: Int, month: Int): Int {
        val cal = GregorianCalendar(UTC).apply {
            clear()
            set(year, month - 1, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun addDays(epochDay: Long, deltaDays: Int): Long = epochDay + deltaDays

    fun previousMonth(year: Int, month: Int): Pair<Int, Int> =
        if (month <= 1) (year - 1) to 12 else year to (month - 1)

    fun nextMonth(year: Int, month: Int): Pair<Int, Int> =
        if (month >= 12) (year + 1) to 1 else year to (month + 1)

    fun formatMonthTitle(
        year: Int,
        month: Int,
        locale: Locale = Locale.getDefault()
    ): String = format(epochDayOf(year, month, 1), "MMMM yyyy", locale)

    fun formatWeekdayShort(epochDay: Long, locale: Locale = Locale.getDefault()): String =
        format(epochDay, "EEE", locale)

    fun formatWeekdayNarrow(epochDay: Long, locale: Locale = Locale.getDefault()): String =
        format(epochDay, "EEEEE", locale)

    fun formatDayShort(epochDay: Long, locale: Locale = Locale.getDefault()): String =
        format(epochDay, "MMM d", locale)

    fun formatFullDate(epochDay: Long, locale: Locale = Locale.getDefault()): String =
        format(epochDay, "MMM d, yyyy", locale)

    private fun format(epochDay: Long, pattern: String, locale: Locale): String {
        val formatter = SimpleDateFormat(pattern, locale).apply { timeZone = UTC }
        return formatter.format(Date(epochDay * MILLIS_PER_DAY))
    }
}

object DailyActivityCalculator {
    const val SEVEN_DAY_WINDOW = 7
    val MONDAY_FIRST_HEADERS: List<String> = listOf("M", "T", "W", "T", "F", "S", "S")

    fun streak(
        activities: Collection<DailyActivity>,
        todayEpochDay: Long
    ): DailyStreakStats {
        val activeDays = activities.asSequence()
            .filter { it.hasActivity }
            .map { it.epochDay }
            .toSet()
        if (activeDays.isEmpty()) return DailyStreakStats()

        val activeToday = todayEpochDay in activeDays
        val yesterday = todayEpochDay - 1
        val activeYesterday = yesterday in activeDays

        var current = 0
        var cursor: Long? = when {
            activeToday -> todayEpochDay
            activeYesterday -> yesterday
            else -> null
        }
        while (cursor != null && cursor in activeDays) {
            current += 1
            cursor -= 1
        }

        var longest = 0
        var run = 0
        var previous: Long? = null
        for (day in activeDays.sorted()) {
            run = if (previous != null && day == previous + 1) run + 1 else 1
            if (run > longest) longest = run
            previous = day
        }

        return DailyStreakStats(
            currentStreak = current,
            longestStreak = longest,
            activeToday = activeToday,
            activeYesterday = activeYesterday,
            activeDayCount = activeDays.size
        )
    }

    fun buildSevenDayWindow(
        activities: Collection<DailyActivity>,
        todayEpochDay: Long,
        locale: Locale = Locale.getDefault()
    ): SevenDayActivitySummary {
        val byDay = activities.associateBy { it.epochDay }
        val days = (SEVEN_DAY_WINDOW - 1 downTo 0).map { offset ->
            val epochDay = todayEpochDay - offset
            val activity = byDay[epochDay] ?: DailyActivity(epochDay = epochDay)
            DailyActivityDay(
                epochDay = epochDay,
                weekdayShort = ActivityCalendar.formatWeekdayShort(epochDay, locale),
                dayShort = ActivityCalendar.formatDayShort(epochDay, locale),
                activity = activity,
                isToday = epochDay == todayEpochDay
            )
        }
        val activeDays = days.count { it.activity.hasActivity }
        return SevenDayActivitySummary(
            days = days,
            totalXp = days.sumOf { it.activity.xpEarned.coerceAtLeast(0) },
            activeDays = activeDays,
            totalSessions = days.sumOf { it.activity.practiceSessions.coerceAtLeast(0) },
            totalMinutes = days.sumOf { it.activity.practiceMinutes.coerceAtLeast(0) },
            hasAnyActivity = activeDays > 0,
            currentStreak = streak(activities, todayEpochDay).currentStreak
        )
    }

    fun buildMonthGrid(
        year: Int,
        month: Int,
        activities: Collection<DailyActivity>,
        todayEpochDay: Long,
        locale: Locale = Locale.getDefault()
    ): MonthActivityGrid {
        val byDay = activities.associateBy { it.epochDay }
        val firstEpochDay = ActivityCalendar.epochDayOf(year, month, 1)
        val leadingBlanks = ActivityCalendar.dayOfWeekMondayFirst(firstEpochDay)
        val daysInMonth = ActivityCalendar.daysInMonth(year, month)
        val cells = (1..daysInMonth).map { dayOfMonth ->
            val epochDay = firstEpochDay + (dayOfMonth - 1)
            val activity = byDay[epochDay] ?: DailyActivity(epochDay = epochDay)
            MonthActivityCell(
                epochDay = epochDay,
                dayOfMonth = dayOfMonth,
                intensity = intensity(activity),
                isToday = epochDay == todayEpochDay,
                activity = activity
            )
        }
        return MonthActivityGrid(
            year = year,
            month = month,
            title = ActivityCalendar.formatMonthTitle(year, month, locale),
            leadingBlanks = leadingBlanks,
            cells = cells,
            weekdayHeaders = MONDAY_FIRST_HEADERS
        )
    }

    fun intensity(activity: DailyActivity?): ActivityIntensity {
        if (activity == null || !activity.hasActivity) return ActivityIntensity.NONE
        val xp = activity.xpEarned.coerceAtLeast(0)
        return when {
            xp >= 150 -> ActivityIntensity.HIGH
            xp >= 70 -> ActivityIntensity.MEDIUM
            else -> ActivityIntensity.LOW
        }
    }

    fun formatSevenDayReadout(day: DailyActivityDay): String {
        if (!day.activity.hasActivity) return "No activity yet"
        return "${day.weekdayShort}, ${day.dayShort} · ${activityDetail(day.activity)} · +${day.activity.xpEarned.coerceAtLeast(0)} XP"
    }

    fun formatMonthDayDetail(
        epochDay: Long,
        activity: DailyActivity?,
        locale: Locale = Locale.getDefault()
    ): String {
        val dateLabel = ActivityCalendar.formatFullDate(epochDay, locale)
        if (activity == null || !activity.hasActivity) return "$dateLabel · Rest day"
        return "$dateLabel · ${activityDetail(activity)} · +${activity.xpEarned.coerceAtLeast(0)} XP"
    }

    private fun activityDetail(activity: DailyActivity): String = when {
        activity.levelsCompleted > 0 -> {
            val count = activity.levelsCompleted
            "$count level${if (count == 1) "" else "s"}"
        }
        activity.practiceSessions > 0 -> {
            val count = activity.practiceSessions
            "$count session${if (count == 1) "" else "s"}"
        }
        activity.practiceMinutes > 0 -> {
            val count = activity.practiceMinutes
            "$count min"
        }
        else -> "Practice"
    }
}
