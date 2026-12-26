package com.yash.futureyou.presentation.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WifiOff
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
import androidx.compose.ui.graphics.Color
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun HomeScreen(
    onRecordClick: () -> Unit,
    onRecordingClick: (String) -> Unit,
    onProfileClick: () -> Unit,
    onProgressClick: () -> Unit = {},
    onLearnClick: () -> Unit = {},
    onPlayClick: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val palette = FutureYouThemeTokens.colors
    val recordings by viewModel.recordings.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val totalRecordings by viewModel.totalRecordings.collectAsStateWithLifecycle()
    val totalDuration by viewModel.totalDuration.collectAsStateWithLifecycle()
    val streakStats by viewModel.streakStats.collectAsStateWithLifecycle()
    val averageScore by viewModel.averageScore.collectAsStateWithLifecycle()
    val latestAnalyzed by viewModel.latestAnalyzed.collectAsStateWithLifecycle()
    val dailyGoalMinutes by viewModel.dailyGoalMinutes.collectAsStateWithLifecycle()

    val dateFormat = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
    val greeting = remember { timeBasedGreeting() }
    val userName = profile?.displayName?.takeIf { it.isNotBlank() }
    val goalSubtitle = profile?.primaryGoal?.takeIf { it.isNotBlank() }
        ?: "Practice calmly, measure clearly, grow daily"

    val dailyGoalSeconds = (dailyGoalMinutes * 60L).coerceAtLeast(60L)
    val todayProgress = (streakStats.todayDurationSeconds.toFloat() / dailyGoalSeconds.toFloat()).coerceIn(0f, 1f)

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
        streakStats.practicedToday -> CompanionMood.ENCOURAGING
        recordings.isEmpty() -> CompanionMood.WELCOMING
        else -> CompanionMood.IDLE
    }

    val companionMessage = remember(recordings, latestAnalyzed, streakStats, hasProcessing, hasNeedsAttention, profile) {
        when {
            hasProcessing -> "Saarthi is working on your latest reflection. You can leave the app anytime."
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
            streakStats.practicedToday ->
                "You practiced today (${StreakCalculator.formatDurationCompact(streakStats.todayDurationSeconds)}). Keep that momentum steady."
            recordings.isNotEmpty() ->
                "Ready for a quick drill? Tap Saarthi to jump into Play practice."
            profile?.primaryGoal?.isNotBlank() == true ->
                "Working toward \"${profile!!.primaryGoal}\". Start with one calm 60-second reflection."
            else ->
                "Hi, I'm Saarthi, your speaking coach. Record a short reflection to unlock real feedback."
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
                            color = if (streakStats.currentStreak > 0) palette.warningContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (streakStats.currentStreak > 0) palette.warning.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = if (streakStats.currentStreak > 0) palette.warning else palette.mutedText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${streakStats.currentStreak}",
                                    style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                                    color = if (streakStats.currentStreak > 0) palette.onWarningContainer else palette.mutedText
                                )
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

            // Hero Progress Ring Card (inspired by Regain's central daily ring)
            item(key = "hero_ring") {
                AnimatedCard(
                    onClick = onProgressClick,
                    shape = AppShapes.CardHero
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppSpacing.md, vertical = AppSpacing.md),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressRing(
                            progress = todayProgress,
                            size = 144.dp,
                            strokeWidth = 12.dp,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            progressColor = MaterialTheme.colorScheme.primary
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = StreakCalculator.formatDurationCompact(streakStats.todayDurationSeconds),
                                    style = NumericTextStyles.StatLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "of ${dailyGoalMinutes}m goal",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedText
                                )
                            }
                        }

                        Spacer(Modifier.height(AppSpacing.mdPlus))
                        HorizontalDivider(color = palette.subtleDivider)
                        Spacer(Modifier.height(AppSpacing.md))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompactStatItem(
                                label = "Sessions",
                                value = totalRecordings.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(28.dp)
                                    .background(palette.subtleDivider)
                            )
                            CompactStatItem(
                                label = "Total Time",
                                value = viewModel.formatDuration(totalDuration),
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(28.dp)
                                    .background(palette.subtleDivider)
                            )
                            CompactStatItem(
                                label = "Avg Score",
                                value = averageScore?.toString() ?: "—",
                                valueColor = if (averageScore != null) MaterialTheme.colorScheme.primary else palette.mutedText,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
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
                                    text = "Saarthi · Guided practice",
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

@Composable
private fun CompactStatItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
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
            color = FutureYouThemeTokens.colors.mutedText,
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
