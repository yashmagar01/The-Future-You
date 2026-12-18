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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.util.StreakCalculator
import com.yash.futureyou.presentation.components.AnimatedBackground
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.EmptyState
import com.yash.futureyou.presentation.components.MetricCard
import com.yash.futureyou.presentation.components.SectionHeader
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.home.RecordingSessionCard
import com.yash.futureyou.presentation.viewmodel.ProgressFilter
import com.yash.futureyou.presentation.viewmodel.ProgressViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun ProgressScreen(
    onRecordingClick: (String) -> Unit,
    onRecordClick: () -> Unit,
    viewModel: ProgressViewModel = hiltViewModel()
) {
    val palette = FutureYouThemeTokens.colors
    val allRecordings by viewModel.allRecordings.collectAsStateWithLifecycle()
    val streakStats by viewModel.streakStats.collectAsStateWithLifecycle()
    val lastSevenDays by viewModel.lastSevenDays.collectAsStateWithLifecycle()
    val averageScore by viewModel.averageScore.collectAsStateWithLifecycle()
    val dailyGoalMinutes by viewModel.dailyGoalMinutes.collectAsStateWithLifecycle()
    val activeFilter by viewModel.filter.collectAsStateWithLifecycle()

    val dateFormat = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
    val dayShortFormat = remember { SimpleDateFormat("EEE", Locale.getDefault()) }
    val monthFormat = remember { SimpleDateFormat("MMMM yyyy", Locale.getDefault()) }

    val filtered = remember(allRecordings, activeFilter) {
        when (activeFilter) {
            ProgressFilter.ALL -> allRecordings
            ProgressFilter.ANALYZED -> allRecordings.filter {
                it.syncStatus == SyncStatus.COMPLETED || (it.overallScore != null && it.overallScore > 0)
            }
            ProgressFilter.PENDING -> allRecordings.filter {
                it.syncStatus != SyncStatus.COMPLETED && (it.overallScore == null || it.overallScore <= 0)
            }
        }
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
                                text = "${streakStats.currentStreak}d",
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
                        subtitle = "Last 7 days",
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = "Best streak",
                        value = "${streakStats.longestStreak}d",
                        subtitle = if (streakStats.practicedToday) "Practiced today" else "Practice today to extend",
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

            // Weekly Bar Chart Card
            item {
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
                            Text("Goal ${dailyGoalMinutes}m / day", style = MaterialTheme.typography.bodySmall, color = palette.mutedText)
                        }
                        val maxSec = maxOf(
                            lastSevenDays.maxOfOrNull { it.second } ?: 0L,
                            dailyGoalMinutes * 60L,
                            60L
                        ).toFloat()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            lastSevenDays.forEach { (dayKey, seconds) ->
                                val ratio = (seconds / maxSec).coerceIn(0f, 1f)
                                val label = dayShortFormat.format(Date(dayKey)).take(2)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(20.dp)
                                            .height((76f * ratio).dp.coerceAtLeast(if (seconds > 0) 8.dp else 4.dp))
                                            .clip(AppShapes.Pill)
                                            .background(
                                                if (seconds > 0) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surfaceContainerHighest
                                            )
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = label,
                                        style = NumericTextStyles.Caption,
                                        color = palette.mutedText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Month Activity Grid (inspired by Regain's clean calendar circle view)
            item {
                AnimatedCard(shape = AppShapes.CardHero) {
                    Column(
                        modifier = Modifier.padding(AppSpacing.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                    ) {
                        Text(
                            text = monthFormat.format(Date()),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        MonthCalendarGrid(activeDayKeys = streakStats.activeDayKeys)
                    }
                }
            }

            // Filter chips + History
            item {
                SectionHeader(title = "History")
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                ) {
                    ProgressFilter.entries.forEach { filterOption ->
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
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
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
                            "Your calendar and trend bars fill in automatically as you record reflections."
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
private fun MonthCalendarGrid(activeDayKeys: Set<Long>) {
    val palette = FutureYouThemeTokens.colors
    val todayCal = remember { Calendar.getInstance() }
    val todayKey = remember { StreakCalculator.dayStartKey(todayCal.time) }
    val monthStart = remember {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    val daysInMonth = remember { monthStart.getActualMaximum(Calendar.DAY_OF_MONTH) }
    val leadingBlanks = remember {
        val dow = monthStart.get(Calendar.DAY_OF_WEEK) // Sun=1..Sat=7
        (dow + 5) % 7 // Mon-first offset
    }
    val dayHeaders = listOf("M", "T", "W", "T", "F", "S", "S")

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            dayHeaders.forEach { d ->
                Text(
                    text = d,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        val totalCells = leadingBlanks + daysInMonth
        val rows = (totalCells + 6) / 7
        for (r in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (c in 0 until 7) {
                    val cellIdx = r * 7 + c
                    val dayNum = cellIdx - leadingBlanks + 1
                    if (dayNum in 1..daysInMonth) {
                        val cal = Calendar.getInstance().apply {
                            timeInMillis = monthStart.timeInMillis
                            set(Calendar.DAY_OF_MONTH, dayNum)
                        }
                        val key = StreakCalculator.dayStartKey(cal.time)
                        val isActive = key in activeDayKeys
                        val isToday = key == todayKey
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isActive -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                                    }
                                )
                                .border(
                                    width = if (isToday) 2.dp else 0.dp,
                                    color = if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dayNum.toString(),
                                style = NumericTextStyles.Caption.copy(
                                    fontWeight = if (isActive || isToday) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = when {
                                    isActive -> MaterialTheme.colorScheme.onPrimary
                                    isToday -> MaterialTheme.colorScheme.primary
                                    else -> palette.mutedText
                                }
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
