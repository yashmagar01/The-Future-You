package com.yash.futureyou.presentation.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.domain.model.PublicExportState
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.ReflectionDisplayState
import com.yash.futureyou.domain.model.toDisplayState
import com.yash.futureyou.data.play.GamificationBadge
import com.yash.futureyou.data.play.LevelStatus
import com.yash.futureyou.data.play.PlayLevel
import com.yash.futureyou.data.play.PlayLevelsData
import com.yash.futureyou.data.play.PlayScoring
import com.yash.futureyou.data.play.PlayerRank
import com.yash.futureyou.domain.util.ActivityCalendar
import com.yash.futureyou.domain.util.DailyActivityCalculator
import com.yash.futureyou.domain.util.StreakCalculator
import com.yash.futureyou.presentation.components.AnimatedBackground
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.CircularProgressRing
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.EmptyState
import com.yash.futureyou.presentation.components.FutureYouCapsuleCta
import com.yash.futureyou.presentation.components.FutureYouWordmark
import com.yash.futureyou.presentation.components.ScoreRingBadge
import com.yash.futureyou.presentation.components.SectionHeader
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.viewmodel.HomeViewModel
import com.yash.futureyou.presentation.viewmodel.PlayViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    onRecordClick: () -> Unit,
    onRecordingClick: (String) -> Unit,
    onProfileClick: () -> Unit,
    onProgressClick: () -> Unit = {},
    onLearnClick: () -> Unit = {},
    onPlayClick: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
    playViewModel: PlayViewModel = hiltViewModel()
) {
    val palette = FutureYouThemeTokens.colors
    val recordings by viewModel.recordings.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val totalRecordings by viewModel.totalRecordings.collectAsStateWithLifecycle()
    val totalDuration by viewModel.totalDuration.collectAsStateWithLifecycle()
    val streakStats by viewModel.streakStats.collectAsStateWithLifecycle()
    val dailyActivity by viewModel.dailyActivity.collectAsStateWithLifecycle()
    val averageScore by viewModel.averageScore.collectAsStateWithLifecycle()
    val latestAnalyzed by viewModel.latestAnalyzed.collectAsStateWithLifecycle()
    val dailyGoalMinutes by viewModel.dailyGoalMinutes.collectAsStateWithLifecycle()
    val playProgressMap by playViewModel.progressMap.collectAsStateWithLifecycle()
    val playUserState by playViewModel.userState.collectAsStateWithLifecycle()

    val dateFormat = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
    val greeting = remember { timeBasedGreeting() }
    val userName = profile?.displayName?.takeIf { it.isNotBlank() }
    val displayName = userName ?: "Future You member"
    val goalSubtitle = profile?.primaryGoal?.takeIf { it.isNotBlank() }
        ?: "Practice calmly, measure clearly, grow daily"

    val dailyGoalSeconds = (dailyGoalMinutes * 60L).coerceAtLeast(60L)
    val todayProgress = (streakStats.todayDurationSeconds.toFloat() / dailyGoalSeconds.toFloat()).coerceIn(0f, 1f)

    // Real streak and 7-day dots from persisted daily activity (recordings, Play, Learn).
    val todayEpochDay = ActivityCalendar.todayEpochDay()
    val dailyStreak = remember(dailyActivity, todayEpochDay) {
        DailyActivityCalculator.streak(dailyActivity.values, todayEpochDay)
    }
    val practicedToday = dailyStreak.activeToday
    val currentStreak = dailyStreak.currentStreak
    val longestStreak = dailyStreak.longestStreak

    val weekDayDots = remember(dailyActivity, todayEpochDay) {
        DailyActivityCalculator.buildSevenDayWindow(dailyActivity.values, todayEpochDay)
            .days
            .map { day ->
                WeekDayDot(
                    label = ActivityCalendar.formatWeekdayNarrow(day.epochDay),
                    active = day.activity.hasActivity,
                    isToday = day.isToday
                )
            }
    }

    // Real Play / gamification data for ranks, badges, logs and certificate.
    val playLevels = remember { PlayLevelsData.allLevels.sortedBy { it.level } }
    val completedPlayCount = remember(playProgressMap, playLevels) {
        playLevels.count { playViewModel.statusFor(it, playProgressMap).status == LevelStatus.COMPLETED }
    }
    val nextPlayLevel = remember(playProgressMap, playLevels) {
        playViewModel.nextPlayableLevelOrNull(playProgressMap)
    }
    val playerLevelInfo = remember(playUserState.xp) { PlayScoring.calculatePlayerLevel(playUserState.xp) }
    val earnedBadges = remember(playUserState.badges, playUserState.badgeDates) {
        val seen = linkedSetOf<String>()
        val result = mutableListOf<Pair<GamificationBadge, String?>>()
        playUserState.badges.forEach { idOrTitle ->
            val badge = PlayLevelsData.allBadges.firstOrNull { it.id == idOrTitle || it.title == idOrTitle }
            if (badge != null && seen.add(badge.id)) {
                result += badge to playUserState.badgeDates[badge.id]
            }
        }
        result
    }
    val activityLogs = remember(playProgressMap, playUserState, recordings, playLevels) {
        val entries = mutableListOf<ActivityLogItem>()
        playLevels.forEach { level ->
            val progress = playProgressMap[level.id]
            if (progress?.status == LevelStatus.COMPLETED) {
                entries += ActivityLogItem(
                    type = ActivityLogType.LEVEL,
                    title = "Cleared Level ${level.level} · ${level.title}",
                    dateLabel = formatLogDate(progress.completedAt),
                    sortKey = parseLogDateKey(progress.completedAt)
                )
            }
        }
        playUserState.badges.forEach { idOrTitle ->
            val badge = PlayLevelsData.allBadges.firstOrNull { it.id == idOrTitle || it.title == idOrTitle }
            val rawDate = playUserState.badgeDates[idOrTitle]
                ?: badge?.let { playUserState.badgeDates[it.id] }
            entries += ActivityLogItem(
                type = ActivityLogType.BADGE,
                title = "Earned badge · ${badge?.title ?: idOrTitle}",
                dateLabel = formatLogDate(rawDate),
                sortKey = parseLogDateKey(rawDate)
            )
        }
        recordings.forEach { recording ->
            val prompt = recording.prompt.trim()
            entries += ActivityLogItem(
                type = ActivityLogType.RECORDING,
                title = "Recorded reflection · ${prompt.take(36)}${if (prompt.length > 36) "…" else ""}",
                dateLabel = dateFormat.format(recording.createdAt),
                sortKey = recording.createdAt.time
            )
        }
        entries.sortedByDescending { it.sortKey }.take(5)
    }
    val playerRanks = remember { PlayLevelsData.playerRanks.sortedBy { it.level } }
    val rankTierInfo = remember(playerRanks, playerLevelInfo, playUserState.xp) {
        buildRankTierInfo(playerRanks, playerLevelInfo.currentRank, playUserState.xp)
    }

    val certificateBadgeTarget = 10
    val certificateStreakTarget = 7
    val totalPlayLevels = playLevels.size.coerceAtLeast(1)
    val certificateLevelFraction = (completedPlayCount.toFloat() / totalPlayLevels.toFloat()).coerceIn(0f, 1f)
    val certificateBadgeFraction = (earnedBadges.size.toFloat() / certificateBadgeTarget.toFloat()).coerceIn(0f, 1f)
    val certificateStreakFraction = (currentStreak.toFloat() / certificateStreakTarget.toFloat()).coerceIn(0f, 1f)
    val certificateProgress = ((certificateLevelFraction + certificateBadgeFraction + certificateStreakFraction) / 3f)
        .coerceIn(0f, 1f)
    val certificateUnlocked = completedPlayCount >= totalPlayLevels &&
        earnedBadges.size >= certificateBadgeTarget &&
        currentStreak >= certificateStreakTarget

    val accents = remember(palette.isDark) {
        if (palette.isDark) DarkDashboardAccents() else LightDashboardAccents()
    }

    val hasProcessing = recordings.any {
        it.toDisplayState() in setOf(
            ReflectionDisplayState.UPLOADING,
            ReflectionDisplayState.UPLOAD_COMPLETED,
            ReflectionDisplayState.QUEUED,
            ReflectionDisplayState.ANALYZING
        )
    }
    val hasNeedsAttention = recordings.any {
        it.toDisplayState() in setOf(
            ReflectionDisplayState.TEMPORARY_FAILURE,
            ReflectionDisplayState.PERMANENT_FAILURE,
            ReflectionDisplayState.AUTH_REQUIRED
        )
    }

    val companionMood = when {
        hasProcessing -> CompanionMood.THINKING
        hasNeedsAttention -> CompanionMood.ERROR
        practicedToday -> CompanionMood.ENCOURAGING
        recordings.isEmpty() -> CompanionMood.WELCOMING
        else -> CompanionMood.IDLE
    }

    val companionMessage = remember(recordings, latestAnalyzed, practicedToday, streakStats, hasProcessing, hasNeedsAttention, profile) {
        when {
            hasProcessing -> "Kivo is working on your latest reflection. You can leave the app anytime."
            hasNeedsAttention -> {
                val item = recordings.firstOrNull {
                    it.toDisplayState() in setOf(
                        ReflectionDisplayState.TEMPORARY_FAILURE,
                        ReflectionDisplayState.PERMANENT_FAILURE,
                        ReflectionDisplayState.AUTH_REQUIRED
                    )
                }
                when (item?.toDisplayState()) {
                    ReflectionDisplayState.AUTH_REQUIRED ->
                        "Your reflection is saved safely. Sign in from Profile to run AI analysis."
                    ReflectionDisplayState.PERMANENT_FAILURE ->
                        "One reflection could not be analyzed. Open it for details or record a fresh take."
                    else ->
                        "One reflection needs a retry to finish uploading. Your local copy is safe."
                }
            }
            latestAnalyzed?.improvements?.isNotEmpty() == true ->
                "Next focus from your last score: ${latestAnalyzed!!.improvements.first()}"
            latestAnalyzed?.wordsPerMinute?.let { it > 0f } == true ->
                "Last session pace was ${latestAnalyzed!!.wordsPerMinute.toInt()} WPM (target 120–160 WPM)."
            practicedToday ->
                "You practiced today (${StreakCalculator.formatDurationCompact(streakStats.todayDurationSeconds)}). Keep that momentum steady."
            recordings.isNotEmpty() ->
                "Ready for a quick drill? Tap Kivo to jump into Play practice."
            profile?.primaryGoal?.isNotBlank() == true ->
                "Working toward \"${profile!!.primaryGoal}\". Start with one calm 60-second reflection."
            else ->
                "Hi, I'm Kivo, your speaking coach. Record a short reflection to unlock real feedback."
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
            verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
        ) {
            // Top bar: Wordmark + Streak Pill + Avatar
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = AppSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    FutureYouWordmark(fontSize = 20.sp)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                    ) {
                        Surface(
                            shape = AppShapes.Pill,
                            color = if (currentStreak > 0) palette.warningContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (currentStreak > 0) palette.warning.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = if (currentStreak > 0) palette.warning else palette.mutedText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "$currentStreak",
                                    style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                                    color = if (currentStreak > 0) palette.onWarningContainer else palette.mutedText
                                )
                                if (practicedToday) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(palette.warning)
                                    )
                                }
                            }
                        }

                        val initials = (profile?.displayName?.takeIf { it.isNotBlank() }?.take(2) ?: "FY").uppercase()
                        Surface(
                            shape = CircleShape,
                            color = palette.brandPrimarySoft,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onProfileClick)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Greeting
            item(key = "greeting") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (userName != null) "$greeting, $userName" else greeting,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = goalSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Prominent Streaks card (current streak, active indicator, 7-day dots, today's goal + stats)
            item(key = "streaks_card") {
                StreaksCard(
                    currentStreak = currentStreak,
                    longestStreak = longestStreak,
                    practicedToday = practicedToday,
                    weekDots = weekDayDots,
                    todayProgress = todayProgress,
                    todayDurationSeconds = streakStats.todayDurationSeconds,
                    dailyGoalMinutes = dailyGoalMinutes,
                    totalRecordings = totalRecordings,
                    totalDurationLabel = viewModel.formatDuration(totalDuration),
                    averageScore = averageScore,
                    accent = accents.streak,
                    onClick = onProgressClick
                )
            }

            // Primary Capsule Action
            item(key = "primary_cta") {
                FutureYouCapsuleCta(
                    title = "Record new reflection",
                    subtitle = "Video & voice capture with coaching",
                    onClick = onRecordClick,
                    icon = Icons.Rounded.Videocam
                )
            }

            // Learn & Play quick practice card (AI Companion chat deferred to future phase)
            item(key = "learn_play_card") {
                AnimatedCard(
                    onClick = onPlayClick,
                    containerColor = palette.selectedCardFill,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                    shape = AppShapes.CardHero
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppSpacing.md, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                        ) {
                            CompanionCharacter(
                                mood = companionMood,
                                size = 56.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Kivo · Guided practice",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = companionMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                        ) {
                            Surface(
                                shape = AppShapes.Pill,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(AppShapes.Pill)
                                    .clickable(onClick = onLearnClick)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Learn", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Surface(
                                shape = AppShapes.Pill,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(AppShapes.Pill)
                                    .clickable(onClick = onPlayClick)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Play", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // 5-tier Rank strip: Bronze -> Silver -> Gold -> Platinum -> Diamond
            item(key = "rank_strip") {
                RankStripCard(
                    rankInfo = rankTierInfo,
                    currentRank = playerLevelInfo.currentRank,
                    playerLevel = playerLevelInfo.level,
                    totalXp = playUserState.xp,
                    tierAccents = accents.tiers,
                    accent = accents.xp,
                    onClick = onPlayClick
                )
            }

            // Badges, Levels & Activity Logs
            item(key = "progress_logs") {
                ProgressLogsCard(
                    earnedBadges = earnedBadges,
                    totalBadges = PlayLevelsData.allBadges.size,
                    completedLevels = completedPlayCount,
                    totalLevels = playLevels.size,
                    nextLevel = nextPlayLevel,
                    playXp = playUserState.xp,
                    activityLogs = activityLogs,
                    badgeAccent = accents.badge,
                    xpAccent = accents.xp,
                    onPlayClick = onPlayClick,
                    onProgressClick = onProgressClick
                )
            }

            // Certificate preview / unlock card with real progress
            item(key = "certificate") {
                CertificateCard(
                    recipientName = displayName,
                    totalXp = playUserState.xp,
                    completedLevels = completedPlayCount,
                    totalLevels = playLevels.size,
                    earnedBadges = earnedBadges.size,
                    badgeTarget = certificateBadgeTarget,
                    currentStreak = currentStreak,
                    streakTarget = certificateStreakTarget,
                    progress = certificateProgress,
                    unlocked = certificateUnlocked,
                    accent = accents.certificate,
                    onClick = onProgressClick
                )
            }

            // Recent Sessions Header
            item(key = "recent_header") {
                SectionHeader(
                    title = "Recent sessions",
                    actionLabel = if (recordings.isNotEmpty()) "See all" else null,
                    onActionClick = if (recordings.isNotEmpty()) onProgressClick else null
                )
            }

            if (recordings.isEmpty()) {
                item(key = "empty_recent") {
                    EmptyState(
                        title = "Your practice log starts here",
                        message = "Record a short audio reflection to see your speaking duration, transcript, and AI coaching metrics.",
                        mood = CompanionMood.WELCOMING,
                        actionLabel = "Start first reflection",
                        onAction = onRecordClick
                    )
                }
            } else {
                items(recordings, key = { it.id }) { recording ->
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

private data class AccentTriple(
    val accent: Color,
    val container: Color,
    val onContainer: Color,
    val onAccent: Color = Color.White
)

private data class TierAccent(
    val name: String,
    val accent: Color,
    val container: Color,
    val onContainer: Color,
    val onAccent: Color
)

private data class DashboardAccents(
    val streak: AccentTriple,
    val xp: AccentTriple,
    val badge: AccentTriple,
    val certificate: AccentTriple,
    val tiers: List<TierAccent>
)

private fun LightDashboardAccents() = DashboardAccents(
    streak = AccentTriple(
        accent = Color(0xFFB8670A),
        container = Color(0xFFFFF4E2),
        onContainer = Color(0xFF5E3200),
        onAccent = Color.White
    ),
    xp = AccentTriple(
        accent = Color(0xFF1D6CA5),
        container = Color(0xFFE7F2FB),
        onContainer = Color(0xFF0C3C61),
        onAccent = Color.White
    ),
    badge = AccentTriple(
        accent = Color(0xFF7A3E9D),
        container = Color(0xFFF4EAFB),
        onContainer = Color(0xFF3E1B57),
        onAccent = Color.White
    ),
    certificate = AccentTriple(
        accent = Color(0xFF8A6400),
        container = Color(0xFFFFF8E4),
        onContainer = Color(0xFF4A3500),
        onAccent = Color.White
    ),
    tiers = listOf(
        TierAccent("Bronze", Color(0xFF9A5B2E), Color(0xFFF7E6D8), Color(0xFF4E2A10), Color.White),
        TierAccent("Silver", Color(0xFF5E6B76), Color(0xFFE9EFF3), Color(0xFF26323B), Color.White),
        TierAccent("Gold", Color(0xFF8A6400), Color(0xFFFBEFC7), Color(0xFF4A3500), Color.White),
        TierAccent("Platinum", Color(0xFF2E6F78), Color(0xFFDDF1F3), Color(0xFF123B41), Color.White),
        TierAccent("Diamond", Color(0xFF3F55B5), Color(0xFFE4E9FB), Color(0xFF1E2B6B), Color.White)
    )
)

private fun DarkDashboardAccents() = DashboardAccents(
    streak = AccentTriple(
        accent = Color(0xFFF6A823),
        container = Color(0xFF332610),
        onContainer = Color(0xFFFAD388),
        onAccent = Color(0xFF221703)
    ),
    xp = AccentTriple(
        accent = Color(0xFF4FA8E6),
        container = Color(0xFF152E42),
        onContainer = Color(0xFFB3DCFA),
        onAccent = Color(0xFF081E2D)
    ),
    badge = AccentTriple(
        accent = Color(0xFFC792F0),
        container = Color(0xFF2E1E3D),
        onContainer = Color(0xFFEBD9FA),
        onAccent = Color(0xFF1D0F2B)
    ),
    certificate = AccentTriple(
        accent = Color(0xFFF4C752),
        container = Color(0xFF2F2712),
        onContainer = Color(0xFFFFE6A3),
        onAccent = Color(0xFF211A05)
    ),
    tiers = listOf(
        TierAccent("Bronze", Color(0xFFE0A879), Color(0xFF3B2A1E), Color(0xFFF7DCC4), Color(0xFF2A1608)),
        TierAccent("Silver", Color(0xFFC4D0DA), Color(0xFF2A343C), Color(0xFFE8F1F7), Color(0xFF182027)),
        TierAccent("Gold", Color(0xFFF4C752), Color(0xFF3A2F12), Color(0xFFFFE6A3), Color(0xFF211A05)),
        TierAccent("Platinum", Color(0xFF7FD8E2), Color(0xFF17353A), Color(0xFFC9F4F8), Color(0xFF08262B)),
        TierAccent("Diamond", Color(0xFF9DB2FF), Color(0xFF202A57), Color(0xFFDDE5FF), Color(0xFF0E173C))
    )
)

private data class WeekDayDot(
    val label: String,
    val active: Boolean,
    val isToday: Boolean
)

private enum class ActivityLogType { LEVEL, BADGE, RECORDING }

private data class ActivityLogItem(
    val type: ActivityLogType,
    val title: String,
    val dateLabel: String,
    val sortKey: Long
)

private data class RankTierInfo(
    val tierIndex: Int,
    val tierProgress: Float,
    val xpToNextTier: Int,
    val nextTierName: String?,
    val tierNames: List<String>
)

private fun buildRankTierInfo(
    ranks: List<PlayerRank>,
    currentRank: PlayerRank,
    xp: Int
): RankTierInfo {
    val tierNames = listOf("Bronze", "Silver", "Gold", "Platinum", "Diamond")
    val sorted = ranks.sortedBy { it.level }
    if (sorted.isEmpty()) {
        return RankTierInfo(
            tierIndex = 0,
            tierProgress = 0f,
            xpToNextTier = 0,
            nextTierName = null,
            tierNames = tierNames
        )
    }
    val chunkSize = ceil(sorted.size / tierNames.size.toFloat()).toInt().coerceAtLeast(1)
    val chunks = sorted.chunked(chunkSize).take(tierNames.size)
    val tierIndex = chunks.indexOfFirst { chunk -> chunk.any { it.level == currentRank.level } }
        .takeIf { it >= 0 }
        ?: (tierNames.lastIndex)
    val currentChunk = chunks.getOrNull(tierIndex)
    val nextChunk = chunks.getOrNull(tierIndex + 1)
    val currentTierMinXp = currentChunk?.firstOrNull()?.minXp ?: currentRank.minXp
    val nextTierMinXp = nextChunk?.firstOrNull()?.minXp
    val tierProgress: Float
    val xpToNextTier: Int
    val nextTierName: String?
    if (nextTierMinXp != null && nextTierMinXp > currentTierMinXp) {
        tierProgress = ((xp - currentTierMinXp).toFloat() / (nextTierMinXp - currentTierMinXp).toFloat())
            .coerceIn(0f, 1f)
        xpToNextTier = (nextTierMinXp - xp).coerceAtLeast(0)
        nextTierName = tierNames.getOrNull(tierIndex + 1)
    } else {
        tierProgress = 1f
        xpToNextTier = 0
        nextTierName = null
    }
    return RankTierInfo(
        tierIndex = tierIndex,
        tierProgress = tierProgress,
        xpToNextTier = xpToNextTier,
        nextTierName = nextTierName,
        tierNames = tierNames
    )
}

private fun parseLogDateKey(raw: String?): Long {
    if (raw.isNullOrBlank()) return 0L
    val trimmed = raw.trim()
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd"
    )
    for (pattern in patterns) {
        try {
            val sdf = SimpleDateFormat(pattern, Locale.US)
            if (trimmed.endsWith("Z")) sdf.timeZone = TimeZone.getTimeZone("UTC")
            val parsed = sdf.parse(trimmed)
            if (parsed != null) return parsed.time
        } catch (_: Exception) {
            // Try the next pattern.
        }
    }
    return 0L
}

private fun formatLogDate(raw: String?): String {
    val key = parseLogDateKey(raw)
    if (key > 0L) {
        return SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(key))
    }
    val fallback = raw?.trim().orEmpty()
    return if (fallback.isNotEmpty()) fallback.take(12) else "Recently"
}

@Composable
private fun StreaksCard(
    currentStreak: Int,
    longestStreak: Int,
    practicedToday: Boolean,
    weekDots: List<WeekDayDot>,
    todayProgress: Float,
    todayDurationSeconds: Long,
    dailyGoalMinutes: Int,
    totalRecordings: Int,
    totalDurationLabel: String,
    averageScore: Int?,
    accent: AccentTriple,
    onClick: () -> Unit
) {
    AnimatedCard(
        onClick = onClick,
        shape = AppShapes.CardHero,
        containerColor = accent.container,
        borderColor = accent.accent.copy(alpha = 0.38f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.md, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = accent.onAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = "CURRENT STREAK",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = accent.accent
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "$currentStreak",
                            style = NumericTextStyles.StatLarge,
                            color = accent.onContainer
                        )
                        Text(
                            text = if (currentStreak == 1) "day" else "days",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = accent.onContainer.copy(alpha = 0.85f),
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    Surface(
                        shape = AppShapes.Pill,
                        color = accent.accent.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(accent.accent)
                            )
                            Text(
                                text = if (practicedToday) "Active today" else "Not active yet today",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = accent.onContainer,
                                maxLines = 1
                            )
                        }
                    }
                }
                CircularProgressRing(
                    progress = todayProgress,
                    size = 86.dp,
                    strokeWidth = 8.dp,
                    trackColor = accent.accent.copy(alpha = 0.18f),
                    progressColor = accent.accent
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = StreakCalculator.formatDurationCompact(todayDurationSeconds),
                            style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                            color = accent.onContainer,
                            maxLines = 1
                        )
                        Text(
                            text = "of ${dailyGoalMinutes}m",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = accent.onContainer.copy(alpha = 0.75f),
                            maxLines = 1
                        )
                    }
                }
            }

            // 7-day activity dots derived from real practice days.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                weekDots.forEach { dot ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    if (dot.active) accent.accent else accent.accent.copy(alpha = 0.10f)
                                )
                                .border(
                                    width = if (dot.isToday) 2.dp else 1.dp,
                                    color = if (dot.isToday) accent.onContainer else accent.accent.copy(alpha = 0.22f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (dot.active) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Practiced",
                                    tint = accent.onAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(accent.accent.copy(alpha = 0.35f))
                                )
                            }
                        }
                        Text(
                            text = dot.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (dot.isToday) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = accent.onContainer.copy(alpha = if (dot.isToday) 1f else 0.72f),
                            maxLines = 1
                        )
                    }
                }
            }

            Text(
                text = if (practicedToday) {
                    "Today's goal: ${StreakCalculator.formatDurationCompact(todayDurationSeconds)} of ${dailyGoalMinutes}m · Longest streak $longestStreak ${if (longestStreak == 1) "day" else "days"}"
                } else {
                    "Practice today to keep your streak alive · Longest streak $longestStreak ${if (longestStreak == 1) "day" else "days"}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = accent.onContainer.copy(alpha = 0.85f)
            )

            HorizontalDivider(color = accent.accent.copy(alpha = 0.16f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactStatItem(
                    label = "Total time",
                    value = totalDurationLabel,
                    valueColor = accent.onContainer,
                    labelColor = accent.onContainer.copy(alpha = 0.72f),
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(28.dp)
                        .background(accent.accent.copy(alpha = 0.18f))
                )
                CompactStatItem(
                    label = "Sessions",
                    value = totalRecordings.toString(),
                    valueColor = accent.onContainer,
                    labelColor = accent.onContainer.copy(alpha = 0.72f),
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(28.dp)
                        .background(accent.accent.copy(alpha = 0.18f))
                )
                CompactStatItem(
                    label = "Avg score",
                    value = averageScore?.toString() ?: "—",
                    valueColor = if (averageScore != null) accent.onContainer else accent.onContainer.copy(alpha = 0.7f),
                    labelColor = accent.onContainer.copy(alpha = 0.72f),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun RankStripCard(
    rankInfo: RankTierInfo,
    currentRank: PlayerRank,
    playerLevel: Int,
    totalXp: Int,
    tierAccents: List<TierAccent>,
    accent: AccentTriple,
    onClick: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val clampedProgress = rankInfo.tierProgress.coerceIn(0f, 1f)
    AnimatedCard(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.surface,
        borderColor = accent.accent.copy(alpha = 0.30f),
        shape = AppShapes.CardHero
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.md, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.container),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = accent.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "RANK PROGRESS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = accent.accent
                    )
                    Text(
                        text = "Level $playerLevel · ${currentRank.title}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = AppShapes.Pill,
                    color = accent.container
                ) {
                    Text(
                        text = "$totalXp XP",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent.onContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Tier ladder: Bronze -> Silver -> Gold -> Platinum -> Diamond
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top
            ) {
                val tierCount = tierAccents.size.coerceAtLeast(1)
                tierAccents.forEachIndexed { index, tier ->
                    val isCurrentTier = index == rankInfo.tierIndex
                    val isReached = index <= rankInfo.tierIndex
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isCurrentTier) 38.dp else 32.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isCurrentTier -> tier.accent
                                        isReached -> tier.container
                                        else -> MaterialTheme.colorScheme.surfaceContainer
                                    }
                                )
                                .border(
                                    width = if (isCurrentTier) 2.dp else 1.dp,
                                    color = when {
                                        isCurrentTier -> tier.accent
                                        isReached -> tier.accent.copy(alpha = 0.45f)
                                        else -> palette.subtleDivider
                                    },
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    isCurrentTier -> Icons.Rounded.Star
                                    isReached -> Icons.Rounded.Check
                                    else -> Icons.Rounded.Lock
                                },
                                contentDescription = when {
                                    isCurrentTier -> "${tier.name} tier, current tier"
                                    isReached -> "${tier.name} tier, reached"
                                    else -> "${tier.name} tier, locked"
                                },
                                tint = when {
                                    isCurrentTier -> tier.onAccent
                                    isReached -> tier.onContainer
                                    else -> palette.mutedText.copy(alpha = 0.7f)
                                },
                                modifier = Modifier.size(if (isCurrentTier) 19.dp else 15.dp)
                            )
                        }
                        Text(
                            text = tier.name,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (isCurrentTier) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = when {
                                isCurrentTier -> MaterialTheme.colorScheme.onSurface
                                isReached -> palette.mutedText
                                else -> palette.mutedText.copy(alpha = 0.7f)
                            },
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }
                    if (index < tierCount - 1) {
                        Spacer(Modifier.width(0.dp))
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(AppShapes.Pill)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(clampedProgress.coerceAtLeast(0.001f))
                        .height(8.dp)
                        .clip(AppShapes.Pill)
                        .background(accent.accent)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (rankInfo.nextTierName != null) {
                        "${rankInfo.xpToNextTier} XP to ${rankInfo.nextTierName}"
                    } else {
                        "Diamond tier reached — top rank"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = accent.onContainer
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = accent.accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${rankInfo.tierIndex + 1}/5 · ${rankInfo.tierNames.getOrElse(rankInfo.tierIndex) { "Bronze" }}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.mutedText
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProgressLogsCard(
    earnedBadges: List<Pair<GamificationBadge, String?>>,
    totalBadges: Int,
    completedLevels: Int,
    totalLevels: Int,
    nextLevel: PlayLevel?,
    playXp: Int,
    activityLogs: List<ActivityLogItem>,
    badgeAccent: AccentTriple,
    xpAccent: AccentTriple,
    onPlayClick: () -> Unit,
    onProgressClick: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val levelFraction = if (totalLevels > 0) {
        (completedLevels.toFloat() / totalLevels.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val badgeFraction = if (totalBadges > 0) {
        (earnedBadges.size.toFloat() / totalBadges.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    AnimatedCard(
        containerColor = MaterialTheme.colorScheme.surface,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        shape = AppShapes.CardHero
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.md, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Badges, levels & activity",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Your real progress across Play and reflections",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedText
                    )
                }
                Text(
                    text = "Details",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(AppShapes.Pill)
                        .clickable(onClick = onProgressClick)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                // Levels tile
                Surface(
                    shape = AppShapes.Card,
                    color = xpAccent.container,
                    border = BorderStroke(1.dp, xpAccent.accent.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .weight(1f)
                        .clip(AppShapes.Card)
                        .clickable(onClick = onPlayClick)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = xpAccent.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "PLAY LEVELS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.7.sp
                                ),
                                color = xpAccent.accent
                            )
                        }
                        Text(
                            text = "$completedLevels/$totalLevels",
                            style = NumericTextStyles.StatMedium,
                            color = xpAccent.onContainer,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(AppShapes.Pill)
                                .background(xpAccent.accent.copy(alpha = 0.16f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(levelFraction.coerceAtLeast(0.001f))
                                    .height(5.dp)
                                    .clip(AppShapes.Pill)
                                    .background(xpAccent.accent)
                            )
                        }
                        Text(
                            text = nextLevel?.let { "Next: Lv ${it.level} · ${it.title}" } ?: "All levels cleared",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = xpAccent.onContainer.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Badges tile
                Surface(
                    shape = AppShapes.Card,
                    color = badgeAccent.container,
                    border = BorderStroke(1.dp, badgeAccent.accent.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .weight(1f)
                        .clip(AppShapes.Card)
                        .clickable(onClick = onPlayClick)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = badgeAccent.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "BADGES",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.7.sp
                                ),
                                color = badgeAccent.accent
                            )
                        }
                        Text(
                            text = "${earnedBadges.size}/$totalBadges",
                            style = NumericTextStyles.StatMedium,
                            color = badgeAccent.onContainer,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(AppShapes.Pill)
                                .background(badgeAccent.accent.copy(alpha = 0.16f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(badgeFraction.coerceAtLeast(0.001f))
                                    .height(5.dp)
                                    .clip(AppShapes.Pill)
                                    .background(badgeAccent.accent)
                            )
                        }
                        Text(
                            text = "$playXp Play XP earned",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = badgeAccent.onContainer.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Earned badge chips (real badges only)
            if (earnedBadges.isEmpty()) {
                Text(
                    text = "No badges yet — clear a Play level or finish a reflection to earn your first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    earnedBadges.take(4).forEach { (badge, _) ->
                        Surface(
                            shape = AppShapes.Pill,
                            color = badgeAccent.container,
                            border = BorderStroke(1.dp, badgeAccent.accent.copy(alpha = 0.28f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = badgeAccent.accent,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = badge.title,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = badgeAccent.onContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (earnedBadges.size > 4) {
                        Surface(
                            shape = AppShapes.Pill,
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Text(
                                text = "+${earnedBadges.size - 4} more",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.mutedText,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.subtleDivider)

            Text(
                text = "ACTIVITY LOG",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                color = palette.mutedText
            )

            if (activityLogs.isEmpty()) {
                Text(
                    text = "No activity yet. Record a reflection or clear a Play level to start your log.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activityLogs.forEach { item ->
                        val (icon, tint, container) = when (item.type) {
                            ActivityLogType.LEVEL -> Triple(Icons.Rounded.PlayArrow, xpAccent.accent, xpAccent.container)
                            ActivityLogType.BADGE -> Triple(Icons.Rounded.EmojiEvents, badgeAccent.accent, badgeAccent.container)
                            ActivityLogType.RECORDING -> Triple(Icons.Rounded.Mic, MaterialTheme.colorScheme.primary, palette.brandPrimarySoft)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(container),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = item.dateLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = palette.mutedText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CertificateCard(
    recipientName: String,
    totalXp: Int,
    completedLevels: Int,
    totalLevels: Int,
    earnedBadges: Int,
    badgeTarget: Int,
    currentStreak: Int,
    streakTarget: Int,
    progress: Float,
    unlocked: Boolean,
    accent: AccentTriple,
    onClick: () -> Unit
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val percent = (clampedProgress * 100f).roundToInt()
    AnimatedCard(
        onClick = onClick,
        shape = AppShapes.CardHero,
        containerColor = accent.container,
        borderColor = accent.accent.copy(alpha = 0.38f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.md, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = accent.onAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (unlocked) "CERTIFICATE UNLOCKED" else "CERTIFICATE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = accent.accent
                    )
                    Text(
                        text = "Communication Coach Certificate",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent.onContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = AppShapes.Pill,
                    color = if (unlocked) accent.accent else accent.accent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (unlocked) "Unlocked" else "$percent%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (unlocked) accent.onAccent else accent.onContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        maxLines = 1
                    )
                }
            }

            // Crisp certificate preview
            Surface(
                shape = AppShapes.Card,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (unlocked) 2.dp else 1.dp,
                    color = accent.accent.copy(alpha = if (unlocked) 0.65f else 0.28f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "THE FUTURE YOU",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        ),
                        color = accent.accent
                    )
                    Text(
                        text = recipientName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Communication & Speaking Coach",
                        style = MaterialTheme.typography.bodySmall,
                        color = FutureYouThemeTokens.colors.mutedText,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "$totalXp XP · $completedLevels/$totalLevels levels",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accent.accent,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(5) { index ->
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = if (unlocked || index < (clampedProgress * 5f).roundToInt()) {
                                    accent.accent
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = if (unlocked) {
                            "All goals met — your certificate is ready to view."
                        } else {
                            "Preview · unlock by completing every goal below"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = FutureYouThemeTokens.colors.mutedText,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(AppShapes.Pill)
                    .background(accent.accent.copy(alpha = 0.18f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(clampedProgress.coerceAtLeast(0.001f))
                        .height(8.dp)
                        .clip(AppShapes.Pill)
                        .background(accent.accent)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                CertificateCriterion(
                    label = "Play levels cleared",
                    valueText = "$completedLevels/$totalLevels",
                    met = completedLevels >= totalLevels && totalLevels > 0,
                    accent = accent
                )
                CertificateCriterion(
                    label = "Badges earned",
                    valueText = "$earnedBadges/$badgeTarget",
                    met = earnedBadges >= badgeTarget,
                    accent = accent
                )
                CertificateCriterion(
                    label = "Practice streak",
                    valueText = "$currentStreak/$streakTarget days",
                    met = currentStreak >= streakTarget,
                    accent = accent
                )
            }
        }
    }
}

@Composable
private fun CertificateCriterion(
    label: String,
    valueText: String,
    met: Boolean,
    accent: AccentTriple
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (met) accent.accent else accent.accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (met) Icons.Rounded.Check else Icons.Rounded.Lock,
                contentDescription = if (met) "Goal met" else "Goal not met yet",
                tint = if (met) accent.onAccent else accent.onContainer.copy(alpha = 0.75f),
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = accent.onContainer,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = valueText,
            style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
            color = accent.onContainer,
            maxLines = 1
        )
    }
}

@Composable
private fun CompactStatItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    labelColor: Color? = null
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = NumericTextStyles.StatMedium,
            color = valueColor,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = labelColor ?: FutureYouThemeTokens.colors.mutedText,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordingSessionCard(
    recording: Recording,
    dateLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = FutureYouThemeTokens.colors
    val displayState = recording.toDisplayState()
    val hasCompletedScore = displayState == ReflectionDisplayState.RESULTS_READY && recording.overallScore != null

    val (chipLabel, chipBg, chipFg) = when (displayState) {
        ReflectionDisplayState.RESULTS_READY ->
            Triple("Ready", palette.successContainer, palette.onSuccessContainer)
        ReflectionDisplayState.UPLOADING ->
            Triple(
                recording.uploadProgressPercent?.let { "Uploading $it%" } ?: "Uploading",
                palette.infoContainer,
                palette.onInfoContainer
            )
        ReflectionDisplayState.UPLOAD_COMPLETED ->
            Triple("Uploaded", palette.infoContainer, palette.onInfoContainer)
        ReflectionDisplayState.QUEUED ->
            Triple("Queued", palette.infoContainer, palette.onInfoContainer)
        ReflectionDisplayState.ANALYZING ->
            Triple("Analyzing", palette.infoContainer, palette.onInfoContainer)
        ReflectionDisplayState.WAITING_FOR_INTERNET ->
            Triple("Waiting for internet", palette.warningContainer, palette.onWarningContainer)
        ReflectionDisplayState.AUTH_REQUIRED ->
            Triple("Needs sign-in", palette.warningContainer, palette.onWarningContainer)
        ReflectionDisplayState.TEMPORARY_FAILURE ->
            Triple("Action required", palette.destructiveContainer, palette.destructive)
        ReflectionDisplayState.PERMANENT_FAILURE ->
            Triple("Could not finish", palette.destructiveContainer, palette.destructive)
        ReflectionDisplayState.SAVED_LOCAL ->
            Triple("Saved locally", MaterialTheme.colorScheme.surfaceContainer, palette.mutedText)
    }

    val isSavedToGallery = recording.isVideo && recording.publicExportState == PublicExportState.EXPORTED.name

    AnimatedCard(
        modifier = modifier,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
        ) {
            when {
                hasCompletedScore -> ScoreRingBadge(score = recording.overallScore, size = 48.dp, strokeWidth = 4.dp)
                displayState == ReflectionDisplayState.WAITING_FOR_INTERNET -> {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(palette.warningContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = "Waiting for internet",
                            tint = palette.warning,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
                displayState == ReflectionDisplayState.QUEUED || displayState == ReflectionDisplayState.UPLOAD_COMPLETED -> {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(palette.infoContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HourglassTop,
                            contentDescription = "Queued for analysis",
                            tint = palette.info,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
                displayState == ReflectionDisplayState.UPLOADING || displayState == ReflectionDisplayState.ANALYZING -> {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(palette.infoContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = "Uploading or analyzing",
                            tint = palette.info,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                displayState == ReflectionDisplayState.AUTH_REQUIRED -> {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(palette.warningContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Sign in required",
                            tint = palette.warning,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                displayState == ReflectionDisplayState.TEMPORARY_FAILURE ||
                    displayState == ReflectionDisplayState.PERMANENT_FAILURE -> {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(palette.destructiveContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Action required",
                            tint = palette.destructive,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(palette.brandPrimarySoft, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (recording.isVideo) Icons.Rounded.Videocam else Icons.Rounded.Mic,
                            contentDescription = if (recording.isVideo) "Video reflection" else "Audio reflection",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = recording.prompt,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (recording.isVideo) Icons.Rounded.Videocam else Icons.Rounded.Mic,
                        contentDescription = if (recording.isVideo) "Video" else "Audio",
                        tint = palette.mutedText,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "$dateLabel  •  ${StreakCalculator.formatDurationCompact(recording.durationSeconds.toLong())}" +
                            if (!hasCompletedScore) "  •  —" else "",
                        style = NumericTextStyles.Caption,
                        color = palette.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusChip(
                        label = chipLabel,
                        containerColor = chipBg,
                        contentColor = chipFg
                    )
                    if (isSavedToGallery) {
                        StatusChip(
                            label = "Saved to Gallery",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = palette.mutedText
                        )
                    }
                }
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = palette.mutedText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun timeBasedGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Welcome back"
    }
}

fun formatDuration(seconds: Long): String = StreakCalculator.formatDurationCompact(seconds)
