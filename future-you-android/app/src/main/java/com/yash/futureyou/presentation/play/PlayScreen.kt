package com.yash.futureyou.presentation.play

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.lerp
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
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.EmptyState
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.rememberAnimationsEnabled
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
    // Subtle sage-green card tint to match Learn mode without washing out the Play path.
    val playCardSurface = lerp(
        MaterialTheme.colorScheme.surface,
        palette.brandPrimarySoft,
        if (palette.isDark) 0.28f else 0.36f
    )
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
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showXpDetails by remember { mutableStateOf(false) }

    val levels = viewModel.levels
    val categories = remember(levels) {
        val tiers = levels.map { levelTier(it.category) }.distinct()
        listOf("All") + tiers
    }
    val filteredLevels = remember(levels, searchQuery, selectedCategory) {
        val trimmed = searchQuery.trim().lowercase()
        levels.filter { level ->
            val matchesCategory = selectedCategory == "All" || levelTier(level.category) == selectedCategory
            val matchesQuery = trimmed.isEmpty() ||
                level.title.lowercase().contains(trimmed) ||
                level.tagline.lowercase().contains(trimmed) ||
                level.category.lowercase().contains(trimmed) ||
                level.game.label.lowercase().contains(trimmed) ||
                "level ${level.level}".contains(trimmed) ||
                level.level.toString() == trimmed
            matchesCategory && matchesQuery
        }
    }
    val isFiltering = searchQuery.isNotBlank() || selectedCategory != "All"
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
                        AnimatedCard(containerColor = playCardSurface) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                            ) {
                                CompanionCharacter(
                                    mood = CompanionMood.WELCOMING,
                                    size = 72.dp,
                                    contentDescription = "Saarthi, your Future You guide"
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Saarthi · your guide",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Tap Play on any level and I'll read the mission aloud while we practice together.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.mutedText
                                    )
                                }
                            }
                        }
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
                                        !sessionState.isSignedIn -> "Sign in to back up progress and join the leaderboard."
                                        syncStatus == ProgressSyncStatus.AUTH_REQUIRED -> "Please sign in again to sync your saved scores."
                                        isConflict -> "One saved score needs attention. Your local progress is safe."
                                        else -> "$pendingScoreCount score${if (pendingScoreCount == 1) "" else "s"} saved on phone and waiting to sync."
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

                // XP details collapsed by default so the Play path stays clean and approachable
                item(key = "xp_trust_breakdown") {
                    val serverLabel = when (xpBreakdown.serverSummaryStatus) {
                        PlayScoring.ServerSummaryStatus.LOADED -> "${xpBreakdown.serverDerivedXp ?: 0} XP"
                        PlayScoring.ServerSummaryStatus.UNAVAILABLE -> "Unavailable"
                        PlayScoring.ServerSummaryStatus.ERROR -> "Sync error"
                        PlayScoring.ServerSummaryStatus.IDLE -> if (sessionState.isSignedIn) "Checking..." else "Sign in to view"
                    }
                    AnimatedCard(containerColor = playCardSurface) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showXpDetails = !showXpDetails }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "How XP works",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = if (showXpDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (showXpDetails) "Hide XP details" else "Show XP details",
                                    tint = palette.mutedText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (showXpDetails) {
                                Text(
                                    text = "XP updates right away when you practice and backs up automatically when you're online.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedText
                                )
                                XpBreakdownRow(
                                    label = "Earlier offline XP",
                                    value = "${xpBreakdown.historicalXp} XP",
                                    detail = "Progress saved before cloud sync"
                                )
                                XpBreakdownRow(
                                    label = "Practice & Streak XP",
                                    value = "${xpBreakdown.clientRecordedXp} XP",
                                    detail = "Missions, reflections & streak bonuses"
                                )
                                XpBreakdownRow(
                                    label = "Waiting to sync",
                                    value = "${xpBreakdown.pendingOfflineXp} XP",
                                    detail = if (xpBreakdown.pendingSubmissionsCount > 0) {
                                        "${xpBreakdown.pendingSubmissionsCount} score${if (xpBreakdown.pendingSubmissionsCount == 1) "" else "s"} queued to back up"
                                    } else {
                                        "Everything is up to date"
                                    }
                                )
                                XpBreakdownRow(
                                    label = "Cloud confirmed",
                                    value = serverLabel,
                                    detail = "Confirmed from your backed-up scores"
                                )
                                XpBreakdownRow(
                                    label = "Verified XP",
                                    value = "${xpBreakdown.verifiedXp} XP",
                                    detail = if (xpBreakdown.verifiedXp == 0) {
                                        "Added after server verification"
                                    } else {
                                        "Confirmed by server"
                                    }
                                )
                            }
                        }
                    }
                }

                // Tabs
                item(key = "tabs") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(playCardSurface, AppShapes.OptionRow)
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
                        } else {
                            // Topic search & category discovery bar
                            item(key = "topic_search") {
                                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        placeholder = {
                                            Text(
                                                "Search topics (Humor, Pace...)",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Search,
                                                contentDescription = "Search topics",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        trailingIcon = {
                                            if (searchQuery.isNotEmpty()) {
                                                IconButton(onClick = { searchQuery = "" }) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Clear search",
                                                        tint = palette.mutedText
                                                    )
                                                }
                                            }
                                        },
                                        singleLine = true,
                                        shape = AppShapes.Pill,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = playCardSurface,
                                            unfocusedContainerColor = playCardSurface,
                                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                            cursorColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                                        items(categories, key = { it }) { cat ->
                                            val count = if (cat == "All") levels.size else levels.count { levelTier(it.category) == cat }
                                            val selected = selectedCategory == cat
                                            Surface(
                                                shape = AppShapes.Pill,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                                ),
                                                modifier = Modifier
                                                    .clip(AppShapes.Pill)
                                                    .clickable { selectedCategory = cat }
                                            ) {
                                                Text(
                                                    text = "$cat ($count)",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                                    ),
                                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (isFiltering) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Showing ${filteredLevels.size} of ${levels.size} topics",
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                color = palette.mutedText
                                            )
                                            Text(
                                                text = "Show all topics",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .clip(AppShapes.Pill)
                                                    .clickable {
                                                        searchQuery = ""
                                                        selectedCategory = "All"
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (levels.isNotEmpty() && filteredLevels.isEmpty()) {
                            item(key = "no_topics_found") {
                                EmptyState(
                                    title = "No matching topics",
                                    message = if (searchQuery.isNotBlank()) {
                                        "No Play level matches \"${searchQuery.trim()}\". Try another keyword or reset your filters."
                                    } else {
                                        "No Play levels found in this category."
                                    },
                                    mood = CompanionMood.THINKING,
                                    actionLabel = "Show all topics",
                                    onAction = {
                                        searchQuery = ""
                                        selectedCategory = "All"
                                    }
                                )
                            }
                        }

                        // Winding 18-level progression path: one continuous rail with no gaps between rows.
                        item(key = "play_path") {
                            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                filteredLevels.forEachIndexed { index, level ->
                                    val levelProgress = viewModel.statusFor(level, progressMap)
                                    val prevCompleted = index > 0 && viewModel.statusFor(filteredLevels[index - 1], progressMap).status == LevelStatus.COMPLETED
                                    PlayPathRow(
                                        index = index,
                                        total = filteredLevels.size,
                                        level = level,
                                        progress = levelProgress,
                                        connectAboveCompleted = prevCompleted,
                                        connectBelowCompleted = levelProgress.status == LevelStatus.COMPLETED,
                                        onClick = { handleLevelClick(level, levelProgress) }
                                    )
                                }
                            }
                        }

                        // Community Leaderboard (real backend only)
                        item(key = "leaderboard") {
                            AnimatedCard(shape = AppShapes.CardHero, containerColor = playCardSurface) {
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
    val cardSurface = lerp(
        MaterialTheme.colorScheme.surface,
        palette.brandPrimarySoft,
        if (palette.isDark) 0.28f else 0.36f
    )
    AnimatedCard(modifier = modifier, containerColor = cardSurface) {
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
    val animationsEnabled = rememberAnimationsEnabled()
    val flowPhase by if (animationsEnabled) {
        val flowTransition = rememberInfiniteTransition(label = "play_path_flow")
        flowTransition.animateFloat(
            initialValue = 0f,
            targetValue = 32f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "play_path_flow_phase"
        )
    } else {
        remember { mutableStateOf(0f) }
    }
    val cardSurface = lerp(
        MaterialTheme.colorScheme.surface,
        palette.brandPrimarySoft,
        if (palette.isDark) 0.28f else 0.36f
    )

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
                val pendingColor = if (palette.isDark) Color(0xFF3E6358) else Color(0xFFA8CFC0)
                val flowColor = if (palette.isDark) Color(0xFF8BE4CB) else Color(0xFFDFF7EE)

                val drawFlowingSegment = { path: Path, highlighted: Boolean, flowing: Boolean ->
                    // Solid continuous rail (no gaps) so levels read as one connected path.
                    drawPath(
                        path = path,
                        color = pendingColor.copy(alpha = 0.85f),
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )
                    if (highlighted) {
                        drawPath(
                            path = path,
                            color = activeColor,
                            style = Stroke(width = 6f, cap = StrokeCap.Round)
                        )
                    }
                    if (highlighted || flowing) {
                        drawPath(
                            path = path,
                            color = flowColor.copy(alpha = 0.95f),
                            style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                        )
                    }
                }

                val overlap = 28.dp.toPx()
                if (index > 0) {
                    // Smooth S-curve entering this node from the previous node's side.
                    val topPath = Path().apply {
                        moveTo(neighborX, -overlap)
                        cubicTo(neighborX, cy * 0.35f, cx, cy * 0.65f, cx, cy)
                    }
                    drawFlowingSegment(
                        topPath,
                        connectAboveCompleted,
                        isCurrent || isCompleted
                    )
                }
                if (index < total - 1) {
                    // Smooth S-curve leaving this node toward the next node's side.
                    val bottomPath = Path().apply {
                        moveTo(cx, cy)
                        cubicTo(cx, cy + (size.height - cy) * 0.35f, neighborX, cy + (size.height - cy) * 0.65f, neighborX, size.height + overlap)
                    }
                    drawFlowingSegment(
                        bottomPath,
                        connectBelowCompleted,
                        isCurrent || isCompleted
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
            containerColor = cardSurface,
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
    val cardSurface = lerp(
        MaterialTheme.colorScheme.surface,
        palette.brandPrimarySoft,
        if (palette.isDark) 0.28f else 0.36f
    )
    AnimatedCard(
        containerColor = cardSurface,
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
    val cardSurface = lerp(
        MaterialTheme.colorScheme.surface,
        palette.brandPrimarySoft,
        if (palette.isDark) 0.28f else 0.36f
    )
    AnimatedCard(
        containerColor = cardSurface,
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

private fun levelTier(category: String): String {
    val prefix = category.substringBefore("-").trim()
    return if (prefix.isNotEmpty()) prefix else "Other"
}
