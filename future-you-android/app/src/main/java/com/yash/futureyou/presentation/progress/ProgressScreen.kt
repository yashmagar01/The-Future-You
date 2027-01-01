package com.yash.futureyou.presentation.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.domain.util.ActivityCalendar
import com.yash.futureyou.domain.util.ActivityIntensity
import com.yash.futureyou.domain.util.DailyActivity
import com.yash.futureyou.domain.util.DailyActivityCalculator
import com.yash.futureyou.domain.util.SevenDayActivitySummary
import com.yash.futureyou.domain.util.StreakCalculator
import com.yash.futureyou.presentation.components.AnimatedBackground
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.EmptyState
import com.yash.futureyou.presentation.components.MetricCard
import com.yash.futureyou.presentation.components.SectionHeader
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.BrandPalette
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.home.RecordingSessionCard
import com.yash.futureyou.presentation.viewmodel.ProgressFilter
import com.yash.futureyou.presentation.viewmodel.ProgressViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ProgressScreen(
    onRecordingClick: (String) -> Unit,
    onRecordClick: () -> Unit,
    viewModel: ProgressViewModel = hiltViewModel()
) {
    val palette = FutureYouThemeTokens.colors
    val allRecordings by viewModel.allRecordings.collectAsStateWithLifecycle()
    val dailyActivity by viewModel.dailyActivity.collectAsStateWithLifecycle()
    val streakStats by viewModel.streakStats.collectAsStateWithLifecycle()
    val averageScore by viewModel.averageScore.collectAsStateWithLifecycle()
    val activeFilter by viewModel.filter.collectAsStateWithLifecycle()

    val dateFormat = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
    val todayEpochDay = ActivityCalendar.todayEpochDay()
    val dailyStreak = remember(dailyActivity, todayEpochDay) {
        DailyActivityCalculator.streak(dailyActivity.values, todayEpochDay)
    }
    val weekSummary = remember(dailyActivity, todayEpochDay) {
        DailyActivityCalculator.buildSevenDayWindow(dailyActivity.values, todayEpochDay)
    }

    val filtered = remember(allRecordings, activeFilter) {
        allRecordings.filter { activeFilter.matches(it) }
    }

    val bottomNavClearance = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 98.dp

    AnimatedBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = AppSpacing.screenHorizontal,
                end = AppSpacing.screenHorizontal,
                top = AppSpacing.smPlus,
                bottom = bottomNavClearance
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Progress",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Real sessions saved on this device",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedText
                        )
                    }
                    Surface(
                        shape = AppShapes.Pill,
                        color = palette.warningContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = palette.warning,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${dailyStreak.currentStreak}d",
                                style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                                color = palette.onWarningContainer
                            )
                        }
                    }
                }
            }

            // Summary KPIs
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    MetricCard(
                        label = "This week",
                        value = StreakCalculator.formatDurationCompact(streakStats.weekDurationSeconds),
                        subtitle = "Recorded time · 7 days",
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = "Best streak",
                        value = "${dailyStreak.longestStreak}d",
                        subtitle = if (dailyStreak.activeToday) "Practiced today" else "Practice today to extend",
                        accentColor = palette.warning,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    MetricCard(
                        label = "Total sessions",
                        value = allRecordings.size.toString(),
                        subtitle = "Recorded locally",
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = "Avg score",
                        value = averageScore?.toString() ?: "—",
                        subtitle = if (averageScore == null) "Score a recording" else "Across analyzed takes",
                        accentColor = palette.info,
                        progress = averageScore?.div(100f),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 7-day real activity chart (XP / practice sessions)
            item {
                WeeklyActivityCard(summary = weekSummary)
            }

            // Browsable monthly heatmap calendar (real local dates)
            item {
                MonthlyActivityCard(
                    activities = dailyActivity,
                    todayEpochDay = todayEpochDay
                )
            }

            // Filter chips + History
            item {
                SectionHeader(title = "History")
            }

            item {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                ) {
                    items(ProgressFilter.entries) { filterOption ->
                        val selected = filterOption == activeFilter
                        Surface(
                            shape = AppShapes.Pill,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clip(AppShapes.Pill)
                                .clickable { viewModel.setFilter(filterOption) }
                        ) {
                            Text(
                                text = filterOption.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        title = if (allRecordings.isEmpty()) "No practice history yet" else "No matching recordings",
                        message = if (allRecordings.isEmpty()) {
                            "Your calendar and 7-day activity fill in automatically as you practice."
                        } else {
                            "Try another filter to view your other saved recordings."
                        },
                        mood = CompanionMood.IDLE,
                        actionLabel = if (allRecordings.isEmpty()) "Record now" else null,
                        onAction = if (allRecordings.isEmpty()) onRecordClick else null
                    )
                }
            } else {
                items(filtered, key = { it.id }) { recording ->
                    RecordingSessionCard(
                        recording = recording,
                        dateLabel = dateFormat.format(recording.createdAt),
                        onClick = { onRecordingClick(recording.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyActivityCard(summary: SevenDayActivitySummary) {
    val palette = FutureYouThemeTokens.colors
    val isDark = palette.isDark
    val emerald = MaterialTheme.colorScheme.primary
    val trackColor = if (isDark) BrandPalette.DarkSurfaceLow else BrandPalette.MutedSurface
    val readoutSurface = if (isDark) BrandPalette.DarkSurfaceLow else Color(0xFFF2F7F4)

    var selectedEpochDay by remember { mutableStateOf(summary.days.lastOrNull()?.epochDay) }
    val selectedDay = summary.days.firstOrNull { it.epochDay == selectedEpochDay }
        ?: summary.days.lastOrNull()

    AnimatedCard(shape = AppShapes.CardHero) {
        Column(
            modifier = Modifier.padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Last 7 days", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Real activity",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText
                )
            }

            if (!summary.hasAnyActivity) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Complete Level 1 to light up today!",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Your real XP and practice days will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedText,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val maxValue = summary.days.maxOfOrNull { dayChartValue(it.activity) }
                    ?.coerceAtLeast(1) ?: 1

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(116.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    summary.days.forEach { day ->
                        val value = dayChartValue(day.activity)
                        val active = day.activity.hasActivity
                        val ratio = if (active && maxValue > 0) {
                            (value.toFloat() / maxValue.toFloat()).coerceIn(0.14f, 1f)
                        } else {
                            0f
                        }
                        val isSelected = day.epochDay == selectedDay?.epochDay
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedEpochDay = day.epochDay },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(22.dp)
                                    .height(76.dp)
                                    .clip(AppShapes.Pill)
                                    .background(trackColor)
                                    .border(
                                        width = if (isSelected) 1.5.dp else 0.dp,
                                        color = if (isSelected) emerald else Color.Transparent,
                                        shape = AppShapes.Pill
                                    ),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                if (active) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight(ratio)
                                            .clip(AppShapes.Pill)
                                            .background(emerald)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = day.weekdayShort,
                                style = NumericTextStyles.Caption.copy(
                                    fontWeight = if (day.isToday || isSelected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (day.isToday) emerald else palette.mutedText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            val readoutDay = selectedDay
            val readoutText = if (readoutDay != null) {
                DailyActivityCalculator.formatSevenDayReadout(readoutDay)
            } else {
                "No activity yet"
            }
            Text(
                text = readoutText,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AppShapes.Card)
                    .background(readoutSurface)
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                ActivitySummaryStat(
                    label = "Total XP",
                    value = "${summary.totalXp} XP",
                    modifier = Modifier.weight(1f)
                )
                ActivitySummaryStat(
                    label = "Active days",
                    value = "${summary.activeDays} / 7 days",
                    modifier = Modifier.weight(1f)
                )
                ActivitySummaryStat(
                    label = "Current streak",
                    value = "${summary.currentStreak}d",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun dayChartValue(activity: DailyActivity): Int = when {
    activity.xpEarned > 0 -> activity.xpEarned
    activity.practiceSessions > 0 -> activity.practiceSessions
    activity.practiceMinutes > 0 -> activity.practiceMinutes
    else -> 0
}

@Composable
private fun ActivitySummaryStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = FutureYouThemeTokens.colors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.mutedText,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun MonthlyActivityCard(
    activities: Map<Long, DailyActivity>,
    todayEpochDay: Long
) {
    val palette = FutureYouThemeTokens.colors
    val isDark = palette.isDark
    val todayYear = ActivityCalendar.year(todayEpochDay)
    val todayMonth = ActivityCalendar.month(todayEpochDay)

    var displayYear by remember { mutableIntStateOf(todayYear) }
    var displayMonth by remember { mutableIntStateOf(todayMonth) }
    var selectedEpochDay by remember { mutableStateOf<Long?>(todayEpochDay) }

    val grid = remember(displayYear, displayMonth, activities, todayEpochDay) {
        DailyActivityCalculator.buildMonthGrid(
            year = displayYear,
            month = displayMonth,
            activities = activities.values,
            todayEpochDay = todayEpochDay
        )
    }
    val canGoNext = displayYear < todayYear ||
        (displayYear == todayYear && displayMonth < todayMonth)
    val detailSurface = if (isDark) BrandPalette.DarkSurfaceLow else Color(0xFFF2F7F4)

    AnimatedCard(shape = AppShapes.CardHero) {
        Column(
            modifier = Modifier.padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable {
                            val (year, month) = ActivityCalendar.previousMonth(displayYear, displayMonth)
                            displayYear = year
                            displayMonth = month
                            selectedEpochDay = null
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "Previous month",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = grid.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canGoNext) {
                            if (canGoNext) {
                                val (year, month) = ActivityCalendar.nextMonth(displayYear, displayMonth)
                                displayYear = year
                                displayMonth = month
                                selectedEpochDay = null
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Next month",
                        tint = if (canGoNext) MaterialTheme.colorScheme.onSurface else palette.disabledContent
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                grid.weekdayHeaders.forEach { header ->
                    Text(
                        text = header,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val leading = grid.leadingBlanks
            val totalCells = leading + grid.cells.size
            val rowCount = (totalCells + 6) / 7
            for (row in 0 until rowCount) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (column in 0 until 7) {
                        val cellIndex = row * 7 + column
                        val cell = grid.cells.getOrNull(cellIndex - leading)
                        if (cell == null) {
                            Spacer(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                            )
                        } else {
                            val isSelected = selectedEpochDay == cell.epochDay
                            val strongFill = cell.intensity == ActivityIntensity.MEDIUM ||
                                cell.intensity == ActivityIntensity.HIGH
                            val todayBorder = when {
                                strongFill -> Color.White
                                isDark -> BrandPalette.DarkPrimary
                                else -> BrandPalette.InkForeground
                            }
                            val borderColor = when {
                                cell.isToday -> todayBorder
                                isSelected -> if (strongFill) Color.White else MaterialTheme.colorScheme.primary
                                else -> Color.Transparent
                            }
                            val borderWidth = when {
                                cell.isToday -> 2.dp
                                isSelected -> 1.5.dp
                                else -> 0.dp
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(monthCellBackground(cell.intensity, isDark))
                                    .border(borderWidth, borderColor, CircleShape)
                                    .clickable { selectedEpochDay = cell.epochDay },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cell.dayOfMonth.toString(),
                                    style = NumericTextStyles.Caption.copy(
                                        fontWeight = if (cell.isToday || isSelected || cell.intensity != ActivityIntensity.NONE) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.Normal
                                        }
                                    ),
                                    color = monthCellForeground(cell.intensity, isDark)
                                )
                            }
                        }
                    }
                }
            }

            val detailEpochDay = selectedEpochDay
            val selectedActivity = detailEpochDay?.let { activities[it] }
            val detailText = if (detailEpochDay != null) {
                DailyActivityCalculator.formatMonthDayDetail(detailEpochDay, selectedActivity)
            } else {
                "Tap a day to see details"
            }
            Text(
                text = detailText,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = if (selectedActivity?.hasActivity == true) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    palette.mutedText
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AppShapes.Card)
                    .background(detailSurface)
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            )
        }
    }
}

private fun monthCellBackground(intensity: ActivityIntensity, isDark: Boolean): Color = when (intensity) {
    ActivityIntensity.NONE -> if (isDark) BrandPalette.DarkSurfaceLow else Color(0xFFF2F7F4)
    ActivityIntensity.LOW -> if (isDark) BrandPalette.DarkPrimaryContainer else BrandPalette.EmeraldLight
    ActivityIntensity.MEDIUM -> if (isDark) Color(0xFF1C8F77) else BrandPalette.EmeraldPrimary
    ActivityIntensity.HIGH -> if (isDark) Color(0xFFF4C752) else BrandPalette.EmeraldDark
}

private fun monthCellForeground(intensity: ActivityIntensity, isDark: Boolean): Color = when (intensity) {
    ActivityIntensity.NONE -> if (isDark) BrandPalette.DarkMutedForeground else BrandPalette.MutedForeground
    ActivityIntensity.LOW -> if (isDark) BrandPalette.DarkOnPrimaryContainer else BrandPalette.EmeraldOnSoft
    ActivityIntensity.MEDIUM -> if (isDark) Color(0xFF0B1915) else Color.White
    ActivityIntensity.HIGH -> if (isDark) Color(0xFF211A05) else Color.White
}
