package com.yash.futureyou.presentation.play

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.data.play.GamificationBadge
import com.yash.futureyou.data.play.LevelProgress
import com.yash.futureyou.data.play.LevelStatus
import com.yash.futureyou.data.play.PlayLevel
import com.yash.futureyou.data.play.PlayLevelsData
import com.yash.futureyou.data.play.PlayScoring
import com.yash.futureyou.data.play.PlayerRank
import com.yash.futureyou.data.repository.ProgressSyncStatus
import com.yash.futureyou.data.sharedcontent.SharedContentCatalog
import com.yash.futureyou.presentation.components.AnimatedBackground
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.viewmodel.PlayViewModel
import kotlinx.coroutines.launch

@Composable
fun PlayScreen(
    initialLevelId: String? = null,
    onConsumeInitialLevel: () -> Unit = {},
    onStartLevel: (String) -> Unit,
    onOpenAuth: () -> Unit,
    viewModel: PlayViewModel = hiltViewModel()
) {
    val palette = FutureYouThemeTokens.colors
    val progressMap by viewModel.progressMap.collectAsStateWithLifecycle()
    val userState by viewModel.userState.collectAsStateWithLifecycle()
    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()
    val pendingScoreCount by viewModel.pendingScoreCount.collectAsStateWithLifecycle()
    val conflictScoreCount by viewModel.conflictScoreCount.collectAsStateWithLifecycle()
    val conflictScores by viewModel.conflictScores.collectAsStateWithLifecycle()
    val xpBreakdown by viewModel.xpTrustBreakdown.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val lastSyncMessage by viewModel.lastSyncMessage.collectAsStateWithLifecycle()
    val leaderboard by viewModel.leaderboard.collectAsStateWithLifecycle()
    val leaderboardLoading by viewModel.leaderboardLoading.collectAsStateWithLifecycle()
    val leaderboardError by viewModel.leaderboardError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableIntStateOf(0) }

    val levels = viewModel.levels
    val currentLevel = remember(progressMap, levels) { viewModel.nextPlayableLevelOrNull(progressMap) }
    val playerLevelInfo = remember(userState.xp) { PlayScoring.calculatePlayerLevel(userState.xp) }
    val completedCount = remember(progressMap, levels) {
        levels.count { viewModel.statusFor(it, progressMap).status == LevelStatus.COMPLETED }
    }

    // Load real leaderboard for the current level whenever signed in or level advances.
    LaunchedEffect(currentLevel?.id, sessionState.isSignedIn) {
        if (currentLevel != null && sessionState.isSignedIn) {
            viewModel.loadLeaderboard(currentLevel.id)
        }
    }

    // Handle deep link from Learn Mode -> Play level.
    LaunchedEffect(initialLevelId, progressMap) {
        if (!initialLevelId.isNullOrBlank()) {
            val target = PlayLevelsData.findById(initialLevelId)
            onConsumeInitialLevel()
            if (target != null) {
                val status = viewModel.statusFor(target, progressMap).status
                if (status == LevelStatus.LOCKED) {
                    val prev = PlayScoring.getPreviousLevel(target)
                    snackbarHostState.showSnackbar(
                        "Clear Level ${prev?.level ?: target.level - 1} (${prev?.unlockAfterScore ?: target.unlockAfterScore}+) to unlock \"${target.title}\"."
                    )
                } else {
                    onStartLevel(target.id)
                }
            }
        }
    }

    val handleLevelClick: (PlayLevel, LevelProgress) -> Unit = { level, levelProgress ->
        if (levelProgress.status == LevelStatus.LOCKED) {
            val prev = PlayScoring.getPreviousLevel(level)
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Locked: clear Level ${prev?.level ?: level.level - 1} with ${prev?.unlockAfterScore ?: level.unlockAfterScore}+ first."
                )
            }
        } else {
            onStartLevel(level.id)
        }
    }

    val bottomNavClearance = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 98.dp

    AnimatedBackground {
        Box(modifier = Modifier.fillMaxSize()) {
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
                // Header
                item(key = "header") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusChip(
                                label = "Rank ${playerLevelInfo.level} · ${playerLevelInfo.currentRank.title}",
                                containerColor = palette.brandPrimarySoft,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = "Sync Play progress",
                                tint = palette.mutedText,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .clickable { viewModel.syncNow() }
                            )
                        }
                        Text(
                            text = "Play",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "18 interactive speaking levels — practice out loud and earn honest scores.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.mutedText
                        )
                    }
                }

                // Sign in / pending sync / quarantined conflict notice
                if (!sessionState.isSignedIn || pendingScoreCount > 0 || conflictScoreCount > 0 || syncStatus == ProgressSyncStatus.AUTH_REQUIRED) {
                    item(key = "sync_banner") {
                        val isConflict = conflictScoreCount > 0 || syncStatus == ProgressSyncStatus.CONFLICT_FAILED
                        val conflictDetail = conflictScores.lastOrNull()?.lastError ?: lastSyncMessage
                        AnimatedCard(
                            containerColor = palette.warningContainer.copy(alpha = 0.7f),
                            borderColor = palette.warning.copy(alpha = 0.35f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when {
                                        !sessionState.isSignedIn -> "Playing locally. Sign in to sync progress & leaderboard."
                                        syncStatus == ProgressSyncStatus.AUTH_REQUIRED -> "Session expired — sign in again to sync saved scores."
                                        isConflict -> "${maxOf(1, conflictScoreCount)} score submission conflict kept locally (${conflictDetail ?: "session already claimed"}). Pending retries paused without deleting your record."
                                        else -> "$pendingScoreCount score${if (pendingScoreCount == 1) "" else "s"} waiting to retry (${syncStatus.name.lowercase().replace('_', ' ')})."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.onWarningContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                if (!isConflict || !sessionState.isSignedIn || syncStatus == ProgressSyncStatus.AUTH_REQUIRED) {
                                    Surface(
                                        shape = AppShapes.Pill,
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .clip(AppShapes.Pill)
                                            .clickable {
                                                if (!sessionState.isSignedIn || syncStatus == ProgressSyncStatus.AUTH_REQUIRED) onOpenAuth() else viewModel.syncNow()
                                            }
                                    ) {
                                        Text(
                                            text = if (!sessionState.isSignedIn || syncStatus == ProgressSyncStatus.AUTH_REQUIRED) "Sign in" else "Retry",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Stats strip (2×2)
                item(key = "stats_row_1") {
                    Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        PlayStatCard(
                            label = "Total XP",
                            value = userState.xp.toString(),
                            subtitle = playerLevelInfo.nextRank?.let { "${playerLevelInfo.xpNeededForNextLevel} to Lv ${it.level}" } ?: "Max rank",
                            icon = { Icon(Icons.Rounded.Bolt, contentDescription = null, tint = palette.warning, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                        PlayStatCard(
                            label = "Daily Streak",
                            value = "${userState.streak}d",
                            subtitle = PlayScoring.getStreakMultiplierLabel(userState.streak),
                            icon = { Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = palette.warning, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item(key = "stats_row_2") {
                    Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        PlayStatCard(
                            label = "Levels Cleared",
                            value = "$completedCount/${levels.size}",
                            subtitle = "Clear to unlock next",
                            icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = palette.success, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                        PlayStatCard(
                            label = "Badges",
                            value = "${userState.badges.size}/${PlayLevelsData.allBadges.size}",
                            subtitle = "Achievements unlocked",
                            icon = { Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = palette.info, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Auditable XP & verification breakdown
                item(key = "xp_trust_breakdown") {
                    val serverLabel = when (xpBreakdown.serverSummaryStatus) {
                        PlayScoring.ServerSummaryStatus.LOADED -> "${xpBreakdown.serverDerivedXp ?: 0} XP"
                        PlayScoring.ServerSummaryStatus.UNAVAILABLE -> "Unavailable"
                        PlayScoring.ServerSummaryStatus.ERROR -> "Sync error"
                        PlayScoring.ServerSummaryStatus.IDLE -> if (sessionState.isSignedIn) "Checking..." else "Sign in to view"
                    }
                    AnimatedCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "XP Breakdown & Verification",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Local XP updates offline right away; server XP reflects canonical rewards recorded from submitted scores.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedText
                            )
                            XpBreakdownRow(
                                label = "Historical XP",
                                value = "${xpBreakdown.historicalXp} XP",
                                detail = "Imported pre-ledger progress (offline)"
                            )
                            XpBreakdownRow(
                                label = "Local & Streak XP",
                                value = "${xpBreakdown.clientRecordedXp} XP",
                                detail = "Synced plays, reflections & streak bonuses"
                            )
                            XpBreakdownRow(
                                label = "Pending Offline XP",
                                value = "${xpBreakdown.pendingOfflineXp} XP",
                                detail = if (xpBreakdown.pendingSubmissionsCount > 0) {
                                    "${xpBreakdown.pendingSubmissionsCount} queued submission${if (xpBreakdown.pendingSubmissionsCount == 1) "" else "s"} waiting for sync"
                                } else {
                                    "All local play scores acknowledged"
                                }
                            )
                            XpBreakdownRow(
                                label = "Server-derived XP",
                                value = serverLabel,
                                detail = "Canonical level rewards in server ledger (unverified scores)"
                            )
                            XpBreakdownRow(
                                label = "Verified XP",
                                value = "${xpBreakdown.verifiedXp} XP",
                                detail = if (xpBreakdown.verifiedXp == 0) {
                                    "Requires server-side gameplay telemetry verification"
                                } else {
                                    "Independently verified by server"
                                }
                            )
                        }
                    }
                }

                // Tabs
                item(key = "tabs") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer, AppShapes.OptionRow)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            "Path (${levels.size})",
                            "Ranks (${PlayLevelsData.playerRanks.size})",
                            "Trophies (${userState.badges.size})"
                        ).forEachIndexed { idx, label ->
                            val selected = activeTab == idx
                            Surface(
                                shape = AppShapes.Badge,
                                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(AppShapes.Badge)
                                    .clickable { activeTab = idx }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else palette.mutedText,
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    maxLines = 1,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                }

                when (activeTab) {
                    0 -> {
                        if (levels.isEmpty()) {
                            item(key = "play_content_error") {
                                AnimatedCard(
                                    containerColor = palette.warningContainer.copy(alpha = 0.7f),
                                    borderColor = palette.warning.copy(alpha = 0.35f)
                                ) {
                                    Text(
                                        text = SharedContentCatalog.bundle.rejectionReason
                                            ?: "Play content could not be loaded. Please update the app.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.onWarningContainer,
                                        modifier = Modifier.padding(AppSpacing.cardPadding)
                                    )
                                }
                            }
                        }
                        // Winding 18-level progression path
                        itemsIndexed(levels, key = { _, lvl -> lvl.id }) { index, level ->
                            val levelProgress = viewModel.statusFor(level, progressMap)
                            val prevCompleted = index > 0 && viewModel.statusFor(levels[index - 1], progressMap).status == LevelStatus.COMPLETED
                            PlayPathRow(
                                index = index,
                                total = levels.size,
                                level = level,
                                progress = levelProgress,
                                connectAboveCompleted = prevCompleted,
                                connectBelowCompleted = levelProgress.status == LevelStatus.COMPLETED,
                                onClick = { handleLevelClick(level, levelProgress) }
                            )
                        }

                        // Community Leaderboard (real backend only)
                        item(key = "leaderboard") {
                            AnimatedCard(shape = AppShapes.CardHero) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(AppSpacing.cardPadding),
                                    verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.EmojiEvents,
                                            contentDescription = null,
                                            tint = palette.warning
                                        )
                                        Text(
                                            text = "Community Leaderboard",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = currentLevel?.let { "Level ${it.level}: ${it.game.label}" } ?: "Play content unavailable",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.mutedText
                                    )

                                    when {
                                        !sessionState.isSignedIn -> {
                                            Text(
                                                text = "Sign in to compare your scores with real members.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.mutedText
                                            )
                                            FutureYouPrimaryButton(
                                                text = "Sign in for leaderboard",
                                                onClick = onOpenAuth,
                                                height = 44.dp
                                            )
                                        }
                                        leaderboardLoading -> {
                                            Text(
                                                text = "Loading leaderboard…",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.mutedText
                                            )
                                        }
                                        leaderboard.isEmpty() -> {
                                            Text(
                                                text = leaderboardError ?: "No members on this level yet. Clear it to appear here — real members only.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.mutedText
                                            )
                                        }
                                        else -> {
                                            leaderboard.forEachIndexed { idx, entry ->
                                                val isMe = sessionState.userId != null && entry.userId == sessionState.userId
                                                Surface(
                                                    shape = AppShapes.OptionRow,
                                                    color = if (isMe) palette.selectedCardFill else MaterialTheme.colorScheme.surfaceContainerLow,
                                                    border = if (isMe) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) else null,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                            modifier = Modifier.weight(1f)
                                                        ) {
                                                            Text(
                                                                text = "#${idx + 1}",
                                                                style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                                                                color = palette.mutedText
                                                            )
                                                            Text(
                                                                text = if (isMe) "${entry.name} (you)" else entry.name,
                                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                                    fontWeight = if (isMe) FontWeight.Bold else FontWeight.Medium
                                                                ),
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                        Text(
                                                            text = "${entry.score}",
                                                            style = NumericTextStyles.StatMedium,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        items(PlayLevelsData.playerRanks, key = { it.level }) { rank ->
                            RankCard(
                                rank = rank,
                                currentXp = userState.xp,
                                isCurrent = playerLevelInfo.level == rank.level
                            )
                        }
                    }

                    2 -> {
                        items(PlayLevelsData.allBadges, key = { it.id }) { badge ->
                            val isEarned = PlayScoring.hasBadge(userState.badges, badge.id)
                            BadgeCard(
                                badge = badge,
                                earned = isEarned,
                                unlockedAt = userState.badgeDates[badge.id]
                            )
                        }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomNavClearance)
            )
        }
    }
}

@Composable
private fun XpBreakdownRow(
    label: String,
    value: String,
    detail: String
) {
    val palette = FutureYouThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PlayStatCard(
    label: String,
    value: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = FutureYouThemeTokens.colors
    AnimatedCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                icon()
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = palette.mutedText,
                    maxLines = 1
                )
            }
            Text(
                text = value,
                style = NumericTextStyles.StatLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PlayPathRow(
    index: Int,
    total: Int,
    level: PlayLevel,
    progress: LevelProgress,
    connectAboveCompleted: Boolean,
    connectBelowCompleted: Boolean,
    onClick: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val isLocked = progress.status == LevelStatus.LOCKED
    val isCompleted = progress.status == LevelStatus.COMPLETED
    val isCurrent = progress.status == LevelStatus.AVAILABLE
    val currentLeft = index % 2 == 0
    val neighborLeft = !currentLeft

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Winding S-shaped connector rail on the left
        Box(
            modifier = Modifier
                .width(64.dp)
                .fillMaxSize()
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val leftX = size.width * 0.28f
                val rightX = size.width * 0.72f
                val cx = if (currentLeft) leftX else rightX
                val neighborX = if (neighborLeft) leftX else rightX
                val cy = size.height / 2f
                val activeColor = palette.brandPrimary
                val pendingColor = if (palette.isDark) Color(0xFF475569) else Color(0xFF9DBDD0)
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 10f), 0f)

                if (index > 0) {
                    val topPath = Path().apply {
                        moveTo(neighborX, -14f)
                        cubicTo(neighborX, cy * 0.45f, cx, cy * 0.55f, cx, cy)
                    }
                    drawPath(
                        path = topPath,
                        color = if (connectAboveCompleted) activeColor else pendingColor,
                        style = Stroke(
                            width = 5f,
                            cap = StrokeCap.Round,
                            pathEffect = if (connectAboveCompleted) null else dash
                        )
                    )
                }
                if (index < total - 1) {
                    val bottomPath = Path().apply {
                        moveTo(cx, cy)
                        cubicTo(cx, cy + (size.height - cy) * 0.45f, neighborX, size.height * 0.78f, neighborX, size.height + 14f)
                    }
                    drawPath(
                        path = bottomPath,
                        color = if (connectBelowCompleted) activeColor else pendingColor,
                        style = Stroke(
                            width = 5f,
                            cap = StrokeCap.Round,
                            pathEffect = if (connectBelowCompleted) null else dash
                        )
                    )
                }

                // Halo ring
                drawCircle(
                    color = when {
                        isLocked -> pendingColor.copy(alpha = 0.28f)
                        else -> palette.brandPrimarySoft
                    },
                    radius = 22f,
                    center = Offset(cx, cy)
                )
                // Node dot
                drawCircle(
                    color = if (isLocked) palette.floatingNavBg else activeColor,
                    radius = 16f,
                    center = Offset(cx, cy)
                )
                if (isLocked) {
                    drawCircle(
                        color = pendingColor,
                        radius = 16f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 3f)
                    )
                }
            }
        }

        // Level card
        AnimatedCard(
            onClick = onClick,
            borderColor = when {
                isCurrent -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                isCompleted -> palette.success.copy(alpha = 0.30f)
                else -> MaterialTheme.colorScheme.outlineVariant
            },
            modifier = Modifier
                .weight(1f)
                .alpha(if (isLocked) 0.72f else 1f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PlayLevelThumbnail(level = level, locked = isLocked, current = isCurrent)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = level.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = level.tagline,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "+${level.xpReward} XP · ${PlayScoring.formatTaskDuration(level.task.durationSec)}",
                            style = NumericTextStyles.Caption.copy(fontSize = 11.sp),
                            color = palette.mutedText
                        )
                        if (isCompleted) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                repeat(3) { s ->
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = if (s < progress.stars) Color(0xFFF59E0B) else MaterialTheme.colorScheme.outlineVariant,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(
                            when {
                                isLocked -> MaterialTheme.colorScheme.surfaceContainer
                                isCurrent -> MaterialTheme.colorScheme.primary
                                else -> palette.brandPrimarySoft
                            },
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.PlayArrow,
                        contentDescription = if (isLocked) "Locked" else "Start level",
                        tint = when {
                            isLocked -> palette.mutedText
                            isCurrent -> MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RankCard(
    rank: PlayerRank,
    currentXp: Int,
    isCurrent: Boolean
) {
    val palette = FutureYouThemeTokens.colors
    val unlocked = currentXp >= rank.minXp
    AnimatedCard(
        borderColor = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.alpha(if (unlocked) 1f else 0.7f)
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Level ${rank.level}: ${rank.title}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isCurrent) {
                            StatusChip(
                                label = "CURRENT",
                                containerColor = palette.successContainer,
                                contentColor = palette.onSuccessContainer
                            )
                        }
                    }
                    Text(
                        text = "${rank.minXp} XP required",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedText
                    )
                }
                Icon(
                    imageVector = if (unlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (unlocked) palette.success else palette.mutedText
                )
            }
            Text(
                text = rank.description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = palette.success, modifier = Modifier.size(15.dp))
                Text(
                    text = "Perk: ${rank.perk}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun BadgeCard(
    badge: GamificationBadge,
    earned: Boolean,
    unlockedAt: String?
) {
    val palette = FutureYouThemeTokens.colors
    AnimatedCard(
        borderColor = if (earned) palette.warning.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.alpha(if (earned) 1f else 0.68f)
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = badge.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                StatusChip(
                    label = badge.rarity.uppercase(),
                    containerColor = when (badge.rarity) {
                        "Legendary" -> palette.warningContainer
                        "Epic" -> palette.infoContainer
                        "Rare" -> palette.brandPrimarySoft
                        else -> MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = when (badge.rarity) {
                        "Legendary" -> palette.onWarningContainer
                        "Epic" -> palette.onInfoContainer
                        "Rare" -> MaterialTheme.colorScheme.primary
                        else -> palette.mutedText
                    }
                )
            }
            Text(
                text = badge.description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText
            )
            Text(
                text = "Target: ${badge.criteria}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.mutedText
            )
            if (earned) {
                Text(
                    text = "Unlocked${unlockedAt?.take(10)?.let { " · $it" } ?: ""}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.success
                )
            }
        }
    }
}
