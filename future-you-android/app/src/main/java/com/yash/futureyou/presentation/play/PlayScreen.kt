package com.yash.futureyou.presentation.play

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.audio.KivoSfx
import com.yash.futureyou.audio.rememberKivoAudioManager
import com.yash.futureyou.data.play.GameKind
import com.yash.futureyou.data.play.GamificationBadge
import com.yash.futureyou.data.play.LevelProgress
import com.yash.futureyou.data.play.LevelStatus
import com.yash.futureyou.data.play.PlayLevel
import com.yash.futureyou.data.play.PlayLevelsData
import com.yash.futureyou.data.play.PlayScoring
import com.yash.futureyou.data.play.PlayTaskType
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
import com.yash.futureyou.presentation.designsystem.MotionTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.designsystem.rememberAnimationsEnabled
import com.yash.futureyou.presentation.viewmodel.PlayViewModel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val animationsEnabled = rememberAnimationsEnabled()
    val audio = rememberKivoAudioManager()

    var activeTab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showGuide by remember { mutableStateOf(false) }
    var interactiveLevelCsv by rememberSaveable { mutableStateOf("") }
    val interactiveLevels = remember(interactiveLevelCsv) {
        interactiveLevelCsv.split(",").filter { it.isNotBlank() }.toSet()
    }

    val levels = viewModel.levels
    val sortedLevels = remember(levels) { levels.sortedBy { it.level } }
    val categories = remember(sortedLevels) {
        val tiers = sortedLevels.map { levelTier(it.category) }.distinct()
        listOf("All") + tiers
    }
    val filteredLevels = remember(sortedLevels, searchQuery, selectedCategory) {
        val trimmed = searchQuery.trim().lowercase()
        sortedLevels.filter { level ->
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
    val currentLevel = remember(progressMap, sortedLevels) { viewModel.nextPlayableLevelOrNull(progressMap) }
    val playerLevelInfo = remember(userState.xp) { PlayScoring.calculatePlayerLevel(userState.xp) }
    val completedCount = remember(progressMap, sortedLevels) {
        sortedLevels.count { viewModel.statusFor(it, progressMap).status == LevelStatus.COMPLETED }
    }

    // Group levels into 3-level stages (6 stages x 3 levels = 18 levels), with a chest after each stage.
    val stages = remember(filteredLevels, progressMap, isFiltering) {
        filteredLevels.chunked(3).mapIndexed { stageIdx, chunk ->
            StageUi(
                index = stageIdx,
                title = if (isFiltering) {
                    "Matching topics ${stageIdx + 1}"
                } else {
                    StageTitles.getOrElse(stageIdx) { "Stage ${stageIdx + 1}" }
                },
                levels = chunk.map { level ->
                    LevelUi(
                        level = level,
                        progress = viewModel.statusFor(level, progressMap),
                        skills = skillsFor(level)
                    )
                }
            )
        }
    }
    val pathLayout = remember(stages) { buildPathLayout(stages) }
    val activeOrdinal = currentLevel?.let { pathLayout.levelOrdinals[it.id] } ?: -1
    val activeStageIndex = stages.indexOfFirst { stage -> stage.levels.any { it.level.id == currentLevel?.id } }
        .takeIf { it >= 0 } ?: (((currentLevel?.level ?: 1) - 1) / 3).coerceIn(0, (stages.size - 1).coerceAtLeast(0))

    // Path item index inside the LazyColumn (used by "Jump to current level" and sticky unit tracking).
    val pathIndex = 1 +
        (if (levels.isNotEmpty()) 1 else 0) +
        (if (levels.isNotEmpty() && filteredLevels.isEmpty()) 1 else 0)

    // ---- Kivo jump animation across active nodes -----------------------------------------
    var settledRow by rememberSaveable { mutableStateOf(-1) }
    var jumpFromRow by remember { mutableIntStateOf(-1) }
    var jumpToRow by remember { mutableIntStateOf(-1) }
    val jumpProgress = remember { Animatable(1f) }
    var sparkleTrigger by remember { mutableIntStateOf(0) }
    val progressReady = progressMap.isNotEmpty()

    LaunchedEffect(activeOrdinal, progressReady, isFiltering, pathLayout) {
        if (activeOrdinal < 0) return@LaunchedEffect
        if (isFiltering) {
            jumpFromRow = activeOrdinal
            jumpToRow = activeOrdinal
            jumpProgress.snapTo(1f)
            return@LaunchedEffect
        }
        // Returning from a session: wait for persisted progress before deciding where Kivo is.
        if (!progressReady && settledRow > 0) return@LaunchedEffect
        if (settledRow < 0) {
            settledRow = activeOrdinal
            jumpFromRow = activeOrdinal
            jumpToRow = activeOrdinal
            jumpProgress.snapTo(1f)
            return@LaunchedEffect
        }
        if (settledRow == activeOrdinal) {
            if (jumpToRow !in pathLayout.allNodes.indices) {
                jumpFromRow = activeOrdinal
                jumpToRow = activeOrdinal
                jumpProgress.snapTo(1f)
            }
            return@LaunchedEffect
        }
        val previous = settledRow
        jumpFromRow = previous
        jumpToRow = activeOrdinal
        settledRow = activeOrdinal
        jumpProgress.snapTo(0f)
        if (animationsEnabled) {
            audio.playSfx(KivoSfx.HOP)
            jumpProgress.animateTo(1f, tween(durationMillis = 950, easing = MotionTokens.easeEmphasized))
            sparkleTrigger += 1
            audio.playSfx(KivoSfx.SPARKLE)
        } else {
            jumpProgress.snapTo(1f)
        }
    }

    val displayedKivoRow = when {
        jumpToRow in pathLayout.allNodes.indices -> jumpToRow
        !progressReady && settledRow in pathLayout.allNodes.indices -> settledRow
        else -> activeOrdinal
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
        audio.playSfx(KivoSfx.TAP_POP)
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

    // Which stage is currently in view under the pinned unit header.
    val focusedStageIndex by remember(pathIndex, pathLayout, activeStageIndex, stages.size, activeTab, isFiltering) {
        derivedStateOf {
            if (stages.isEmpty()) return@derivedStateOf 0
            if (isFiltering) return@derivedStateOf activeStageIndex.coerceIn(0, stages.lastIndex)
            val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == pathIndex }
                ?: return@derivedStateOf activeStageIndex.coerceIn(0, stages.lastIndex)
            if (info.size == 0) return@derivedStateOf 0
            val yInPathPx = (-info.offset).coerceAtLeast(0).toFloat()
            val idx = pathLayout.stageLayouts.indexOfLast { layout ->
                with(density) { layout.topY.toPx() } <= yInPathPx + 24f
            }
            if (idx >= 0) idx.coerceIn(0, stages.lastIndex) else 0
        }
    }

    // Show the floating jump button only when the active node is scrolled out of view.
    val activeNodeVisible by remember(pathIndex, activeOrdinal, pathLayout, activeTab, stages.size) {
        derivedStateOf {
            if (activeTab != 0 || activeOrdinal !in pathLayout.allNodes.indices) return@derivedStateOf true
            val layoutInfo = listState.layoutInfo
            if (layoutInfo.totalItemsCount == 0) return@derivedStateOf true
            val info = layoutInfo.visibleItemsInfo.firstOrNull { it.index == pathIndex }
                ?: return@derivedStateOf false
            val nodeY = info.offset + with(density) { pathLayout.allNodes[activeOrdinal].pos.centerY.toPx() }
            val topLimit = 32f
            val bottomLimit = layoutInfo.viewportEndOffset - with(density) { 132.dp.toPx() }
            nodeY in topLimit..bottomLimit
        }
    }
    val showJumpButton = activeTab == 0 &&
        levels.isNotEmpty() &&
        filteredLevels.isNotEmpty() &&
        activeOrdinal in pathLayout.allNodes.indices &&
        !activeNodeVisible

    val bottomNavClearance = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 98.dp
    val focusedStage = stages.getOrNull(focusedStageIndex)
    val focusedCompleted = focusedStage?.levels?.count { it.progress.status == LevelStatus.COMPLETED } ?: 0
    val showSyncBanner = !sessionState.isSignedIn ||
        pendingScoreCount > 0 ||
        conflictScoreCount > 0 ||
        syncStatus == ProgressSyncStatus.AUTH_REQUIRED

    AnimatedBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Top bar: title, rank + XP summary, sync
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.screenHorizontal)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Play",
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Level ${playerLevelInfo.level} · ${playerLevelInfo.currentRank.title} · ${userState.xp} XP · $completedCount/${levels.size} levels",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = "Sync Play progress",
                            tint = palette.mutedText,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { viewModel.syncNow() }
                                .padding(7.dp)
                        )
                    }

                    Spacer(Modifier.height(AppSpacing.sm))

                    // Tabs: Path, Ranks, Trophies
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
                                    modifier = Modifier.padding(vertical = 9.dp),
                                    maxLines = 1,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // Sticky unit header with title, progress indicator and compact guide button
                    if (activeTab == 0 && focusedStage != null) {
                        Spacer(Modifier.height(AppSpacing.sm))
                        StickyUnitHeader(
                            unitNumber = focusedStage.index + 1,
                            unitTitle = focusedStage.title,
                            completedInUnit = focusedCompleted,
                            totalInUnit = focusedStage.levels.size,
                            surfaceColor = playCardSurface,
                            onClickGuide = { showGuide = true }
                        )
                    }
                    Spacer(Modifier.height(AppSpacing.sm))
                }

                val activePulse: State<Float> = if (animationsEnabled) {
                    val pulseTransition = rememberInfiniteTransition(label = "play_active_pulse")
                    pulseTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1500, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "play_active_pulse_value"
                    )
                } else {
                    remember { mutableFloatStateOf(0f) }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    state = listState,
                    contentPadding = PaddingValues(
                        start = AppSpacing.screenHorizontal,
                        end = AppSpacing.screenHorizontal,
                        top = 2.dp,
                        bottom = bottomNavClearance + 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                ) {
                    when (activeTab) {
                        0 -> {
                            // Current mission card (Kivo briefing + dialogue mode toggle + sync notice)
                            item(key = "play_overview") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CurrentMissionCard(
                                        level = currentLevel,
                                        skills = currentLevel?.let { skillsFor(it) }.orEmpty(),
                                        dialogueApplicable = currentLevel?.let { isDialogueApplicable(it) } == true,
                                        interactive = currentLevel?.id in interactiveLevels,
                                        onToggleInteractive = { wantInteractive ->
                                            currentLevel?.id?.let { id ->
                                                val next = interactiveLevels.toMutableSet()
                                                if (wantInteractive) next += id else next -= id
                                                interactiveLevelCsv = next.joinToString(",")
                                            }
                                        },
                                        onClickStart = { currentLevel?.let { onStartLevel(it.id) } },
                                        surfaceColor = playCardSurface
                                    )
                                    if (showSyncBanner) {
                                        val isConflict = conflictScoreCount > 0 || syncStatus == ProgressSyncStatus.CONFLICT_FAILED
                                        val conflictDetail = conflictScores.lastOrNull()?.lastError ?: lastSyncMessage
                                        SyncNoticeBanner(
                                            signedIn = sessionState.isSignedIn,
                                            authRequired = syncStatus == ProgressSyncStatus.AUTH_REQUIRED,
                                            pendingCount = pendingScoreCount,
                                            isConflict = isConflict,
                                            conflictDetail = conflictDetail,
                                            onAction = {
                                                if (!sessionState.isSignedIn || syncStatus == ProgressSyncStatus.AUTH_REQUIRED) {
                                                    onOpenAuth()
                                                } else {
                                                    viewModel.syncNow()
                                                }
                                            }
                                        )
                                    }
                                }
                            }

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
                                                val count = if (cat == "All") {
                                                    levels.size
                                                } else {
                                                    levels.count { levelTier(it.category) == cat }
                                                }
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

                                if (filteredLevels.isEmpty()) {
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
                            }

                            if (levels.isNotEmpty() && filteredLevels.isNotEmpty()) {
                                // LSRW skill legend
                                item(key = "lsrw_legend") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(AppShapes.Pill)
                                            .background(playCardSurface)
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LsrwSkill.entries.forEach { skill ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                LsrwBadge(skill)
                                                Text(
                                                    text = skill.label,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                    color = palette.mutedText,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }

                                // Winding stage path with level nodes, chests, connectors and Kivo
                                item(key = "play_path") {
                                    PlayPath(
                                        layout = pathLayout,
                                        currentLevelId = currentLevel?.id,
                                        kivoFromRow = if (jumpFromRow in pathLayout.allNodes.indices) jumpFromRow else displayedKivoRow,
                                        kivoToRow = displayedKivoRow,
                                        jumpProgress = { jumpProgress.value },
                                        sparkleTrigger = sparkleTrigger,
                                        pulse = activePulse,
                                        animationsEnabled = animationsEnabled,
                                        onClickLevel = handleLevelClick,
                                        onClickChest = { stage, unlocked ->
                                            if (unlocked) audio.playSfx(KivoSfx.CHEST_OPEN)
                                            scope.launch {
                                                val unit = stage.index + 1
                                                snackbarHostState.showSnackbar(
                                                    if (unlocked) {
                                                        "Unit $unit chest unlocked — all ${stage.levels.size} levels cleared!"
                                                    } else {
                                                        "Unit $unit chest: clear all ${stage.levels.size} levels in this stage to unlock it."
                                                    }
                                                )
                                            }
                                        }
                                    )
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
                                    isCurrent = playerLevelInfo.currentRank.level == rank.level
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
            }

            // Floating "Jump to current level" button when the active node is scrolled away.
            if (showJumpButton && activeOrdinal in pathLayout.allNodes.indices) {
                val activeY = pathLayout.allNodes[activeOrdinal].pos.centerY
                Surface(
                    shape = AppShapes.Pill,
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = bottomNavClearance)
                        .clip(AppShapes.Pill)
                        .clickable {
                            scope.launch {
                                val scrollOffset = with(density) {
                                    (activeY - 190.dp).roundToPx().coerceAtLeast(0)
                                }
                                listState.animateScrollToItem(pathIndex, scrollOffset)
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Jump to current level" + (currentLevel?.let { " · Lv ${it.level}" } ?: ""),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomNavClearance + if (showJumpButton) 52.dp else 0.dp)
            )
        }
    }
    if (showGuide) {
        PlayGuideDialog(
            xpBreakdown = xpBreakdown,
            signedIn = sessionState.isSignedIn,
            onDismiss = { showGuide = false }
        )
    }
}

private val StageTitles = listOf(
    "Paper Warm-Up",
    "Visual Break & First Challenges",
    "Clarity & Connection",
    "Voice, Structure & Listening",
    "Habits, Clean Speech & Pace",
    "Story, Composure & Command"
)

private val PathXFracs = listOf(0.16f, 0.5f, 0.84f, 0.5f)
private const val TWO_PI_PATH = 6.2831855f
private val StageHeaderHeight = 46.dp
private val LevelRowHeight = 158.dp
private val ChestRowHeight = 104.dp
private val LevelNodeSize = 64.dp
private val ChestNodeSize = 54.dp
private val NodeTopPad = 6.dp

private enum class LsrwSkill(val letter: String, val label: String, val explanation: String) {
    LISTENING("L", "Listening", "Listening — tune in to meaning, tone and cues."),
    SPEAKING("S", "Speaking", "Speaking — practice out loud with your voice."),
    READING("R", "Reading", "Reading — read prompts, phrases and quick checks."),
    WRITING("W", "Writing", "Writing — organize structure and word choices.")
}

private data class LevelUi(
    val level: PlayLevel,
    val progress: LevelProgress,
    val skills: List<LsrwSkill>
)

private data class StageUi(
    val index: Int,
    val title: String,
    val levels: List<LevelUi>
)

private data class NodePos(
    val xFraction: Float,
    val centerY: Dp
)

private data class PathNode(
    val pos: NodePos,
    val completed: Boolean,
    val levelId: String?
)

private data class StageLayout(
    val stage: StageUi,
    val topY: Dp,
    val height: Dp,
    val levelPositions: List<NodePos>,
    val chestPosition: NodePos
)

private data class PathLayout(
    val stageLayouts: List<StageLayout>,
    val allNodes: List<PathNode>,
    val levelOrdinals: Map<String, Int>,
    val totalHeight: Dp
)

private fun buildPathLayout(stages: List<StageUi>): PathLayout {
    var y = 0.dp
    var rowSeq = 0
    val stageLayouts = mutableListOf<StageLayout>()
    val allNodes = mutableListOf<PathNode>()
    val levelOrdinals = mutableMapOf<String, Int>()
    stages.forEach { stage ->
        val top = y
        y += StageHeaderHeight
        val levelPositions = stage.levels.map { levelUi ->
            val pos = NodePos(
                xFraction = PathXFracs[rowSeq % PathXFracs.size],
                centerY = y + NodeTopPad + LevelNodeSize / 2
            )
            levelOrdinals[levelUi.level.id] = allNodes.size
            allNodes += PathNode(
                pos = pos,
                completed = levelUi.progress.status == LevelStatus.COMPLETED,
                levelId = levelUi.level.id
            )
            rowSeq++
            y += LevelRowHeight
            pos
        }
        val chestDone = stage.levels.isNotEmpty() &&
            stage.levels.all { it.progress.status == LevelStatus.COMPLETED }
        val chestPos = NodePos(
            xFraction = PathXFracs[rowSeq % PathXFracs.size],
            centerY = y + NodeTopPad + ChestNodeSize / 2
        )
        allNodes += PathNode(pos = chestPos, completed = chestDone, levelId = null)
        rowSeq++
        y += ChestRowHeight
        stageLayouts += StageLayout(
            stage = stage,
            topY = top,
            height = y - top,
            levelPositions = levelPositions,
            chestPosition = chestPos
        )
    }
    return PathLayout(
        stageLayouts = stageLayouts,
        allNodes = allNodes,
        levelOrdinals = levelOrdinals,
        totalHeight = y
    )
}

private fun skillsFor(level: PlayLevel): List<LsrwSkill> {
    val skills = linkedSetOf<LsrwSkill>()
    val task = level.task.type
    val kind = level.game.kind
    if (task == PlayTaskType.LISTENING || kind == GameKind.LISTENING_QUIZ) {
        skills += LsrwSkill.LISTENING
    }
    if (level.game.needsMic ||
        level.game.speakSeconds > 0 ||
        kind in setOf(
            GameKind.READ_ALOUD,
            GameKind.KARAOKE,
            GameKind.SAY_THREE_WAYS,
            GameKind.POSTURE_HOLD,
            GameKind.BREATHING
        ) ||
        task in setOf(
            PlayTaskType.ARTICULATION,
            PlayTaskType.CONVERSATION,
            PlayTaskType.VOICE,
            PlayTaskType.STORYTELLING,
            PlayTaskType.HUMOR,
            PlayTaskType.PRESSURE,
            PlayTaskType.COMPOSURE,
            PlayTaskType.EYE_CONTACT
        )
    ) {
        skills += LsrwSkill.SPEAKING
    }
    if (level.game.phrases.isNotEmpty() ||
        level.game.quiz.isNotEmpty() ||
        level.game.order.isNotEmpty() ||
        level.game.orderRounds.isNotEmpty() ||
        level.game.choices.isNotEmpty() ||
        kind in setOf(
            GameKind.KARAOKE,
            GameKind.SWIPE_QUIZ,
            GameKind.DRAG_ORDER,
            GameKind.PITCH_BUILDER,
            GameKind.FILLER_HUNT,
            GameKind.READ_ALOUD,
            GameKind.SPOT_MISTAKE,
            GameKind.LISTENING_QUIZ
        )
    ) {
        skills += LsrwSkill.READING
    }
    if (task in setOf(PlayTaskType.STRUCTURE, PlayTaskType.CLARITY, PlayTaskType.HABITS) ||
        kind in setOf(GameKind.DRAG_ORDER, GameKind.PITCH_BUILDER)
    ) {
        skills += LsrwSkill.WRITING
    }
    if (skills.isEmpty()) skills += LsrwSkill.SPEAKING
    return LsrwSkill.entries.filter { it in skills }
}

private fun isDialogueApplicable(level: PlayLevel): Boolean {
    val task = level.task.type
    val kind = level.game.kind
    return task == PlayTaskType.CONVERSATION ||
        task == PlayTaskType.LISTENING ||
        task == PlayTaskType.STORYTELLING ||
        task == PlayTaskType.HUMOR ||
        task == PlayTaskType.PRESSURE ||
        kind == GameKind.PITCH_BUILDER ||
        kind == GameKind.SAY_THREE_WAYS ||
        kind == GameKind.LISTENING_QUIZ ||
        kind == GameKind.CURVEBALL
}

@Composable
private fun StickyUnitHeader(
    unitNumber: Int,
    unitTitle: String,
    completedInUnit: Int,
    totalInUnit: Int,
    surfaceColor: Color,
    onClickGuide: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val progress = if (totalInUnit > 0) {
        (completedInUnit.toFloat() / totalInUnit.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    Surface(
        shape = AppShapes.Card,
        color = surfaceColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "UNIT $unitNumber",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    Text(
                        text = "$completedInUnit/$totalInUnit cleared",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = palette.mutedText,
                        maxLines = 1
                    )
                }
                Text(
                    text = unitTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(AppShapes.Pill)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(5.dp)
                            .clip(AppShapes.Pill)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClickGuide)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "Play guide and XP details",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CurrentMissionCard(
    level: PlayLevel?,
    skills: List<LsrwSkill>,
    dialogueApplicable: Boolean,
    interactive: Boolean,
    onToggleInteractive: (Boolean) -> Unit,
    onClickStart: () -> Unit,
    surfaceColor: Color
) {
    val palette = FutureYouThemeTokens.colors
    AnimatedCard(
        containerColor = surfaceColor,
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
        shape = AppShapes.CardHero
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (level == null) {
                Text(
                    text = "Play content unavailable",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CompanionCharacter(
                        mood = if (dialogueApplicable && interactive) CompanionMood.LISTENING else CompanionMood.ENCOURAGING,
                        size = 58.dp,
                        contentDescription = "Kivo, your Play guide"
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "CURRENT MISSION",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Level ${level.level} · ${level.title}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = level.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (dialogueApplicable) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.OptionRow)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        ModeSegment(
                            label = "Guided",
                            selected = !interactive,
                            onClick = { onToggleInteractive(false) },
                            modifier = Modifier.weight(1f)
                        )
                        ModeSegment(
                            label = "Interactive dialogue",
                            selected = interactive,
                            onClick = { onToggleInteractive(true) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = if (interactive) {
                            "Interactive dialogue · ${
                                level.game.howToPlay.ifBlank { "Kivo runs this mission as a back-and-forth conversation." }
                            }"
                        } else {
                            "Guided · ${level.task.instruction}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedText,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = level.task.instruction,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "+${level.xpReward} XP · ${PlayScoring.formatTaskDuration(level.task.durationSec)}",
                        style = NumericTextStyles.Caption.copy(fontSize = 11.sp),
                        color = palette.mutedText,
                        maxLines = 1
                    )
                    skills.forEach { LsrwBadge(it) }
                    Spacer(Modifier.weight(1f))
                    Surface(
                        shape = AppShapes.Pill,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(AppShapes.Pill)
                            .clickable(onClick = onClickStart)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Start",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = FutureYouThemeTokens.colors
    Surface(
        shape = AppShapes.Badge,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = modifier
            .clip(AppShapes.Badge)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.onPrimary else palette.mutedText,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SyncNoticeBanner(
    signedIn: Boolean,
    authRequired: Boolean,
    pendingCount: Int,
    isConflict: Boolean,
    conflictDetail: String?,
    onAction: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        !signedIn -> "Sign in to back up progress and join the leaderboard."
                        authRequired -> "Please sign in again to sync your saved scores."
                        isConflict -> "One saved score needs attention. Your local progress is safe."
                        else -> "$pendingCount score${if (pendingCount == 1) "" else "s"} saved on phone and waiting to sync."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onWarningContainer
                )
                if (isConflict && !conflictDetail.isNullOrBlank()) {
                    Text(
                        text = conflictDetail,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onWarningContainer.copy(alpha = 0.8f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (!isConflict || !signedIn || authRequired) {
                Surface(
                    shape = AppShapes.Pill,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .clip(AppShapes.Pill)
                        .clickable(onClick = onAction)
                ) {
                    Text(
                        text = if (!signedIn || authRequired) "Sign in" else "Retry",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LsrwBadge(skill: LsrwSkill, modifier: Modifier = Modifier) {
    val palette = FutureYouThemeTokens.colors
    val (bg, fg) = when (skill) {
        LsrwSkill.LISTENING -> palette.infoContainer to palette.onInfoContainer
        LsrwSkill.SPEAKING -> palette.brandPrimarySoft to MaterialTheme.colorScheme.primary
        LsrwSkill.READING -> palette.warningContainer to palette.onWarningContainer
        LsrwSkill.WRITING -> palette.successContainer to palette.onSuccessContainer
    }
    Box(
        modifier = modifier
            .clip(AppShapes.Badge)
            .background(bg)
            .padding(horizontal = 5.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = skill.letter,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
private fun PlayGuideDialog(
    xpBreakdown: PlayScoring.XpTrustBreakdown,
    signedIn: Boolean,
    onDismiss: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val serverLabel = when (xpBreakdown.serverSummaryStatus) {
        PlayScoring.ServerSummaryStatus.LOADED -> "${xpBreakdown.serverDerivedXp ?: 0} XP"
        PlayScoring.ServerSummaryStatus.UNAVAILABLE -> "Unavailable"
        PlayScoring.ServerSummaryStatus.ERROR -> "Sync error"
        PlayScoring.ServerSummaryStatus.IDLE -> if (signedIn) "Checking..." else "Sign in to view"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Play guide",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Follow the winding path from level 1 to 18. Clear a level to unlock the next one and Kivo jumps ahead. Each unit has 3 levels and a chest that unlocks when all 3 are cleared.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText
                )
                Text(
                    text = "LSRW skills",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                LsrwSkill.entries.forEach { skill ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LsrwBadge(skill)
                        Text(
                            text = skill.explanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedText
                        )
                    }
                }
                Text(
                    text = "How XP works",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Got it",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    )
}

@Composable
private fun PlayPath(
    layout: PathLayout,
    currentLevelId: String?,
    kivoFromRow: Int,
    kivoToRow: Int,
    jumpProgress: () -> Float,
    sparkleTrigger: Int,
    pulse: State<Float>,
    animationsEnabled: Boolean,
    onClickLevel: (PlayLevel, LevelProgress) -> Unit,
    onClickChest: (StageUi, Boolean) -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val sparkle = remember { Animatable(1f) }
    LaunchedEffect(sparkleTrigger, animationsEnabled) {
        if (sparkleTrigger > 0 && animationsEnabled) {
            sparkle.snapTo(0f)
            sparkle.animateTo(1f, tween(durationMillis = 1000, easing = LinearEasing))
        } else {
            sparkle.snapTo(1f)
        }
    }
    // One shared slow clock gives every node and chest a gentle, phase-offset float.
    val floatTransition = rememberInfiniteTransition(label = "path_float")
    val floatPhaseState: State<Float> = if (animationsEnabled) {
        floatTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "path_float_phase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val floatPhase: () -> Float = { floatPhaseState.value }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(layout.totalHeight)
    ) {
        val boxWidth = maxWidth
        val kivoSize = 64.dp

        Column(modifier = Modifier.fillMaxWidth()) {
            layout.stageLayouts.forEach { stageLayout ->
                val stage = stageLayout.stage
                val chestUnlocked = stage.levels.isNotEmpty() &&
                    stage.levels.all { it.progress.status == LevelStatus.COMPLETED }

                // Stage header row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(StageHeaderHeight)
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "UNIT ${stage.index + 1}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stage.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        stage.levels.flatMap { it.skills }.distinct().forEach { LsrwBadge(it) }
                    }
                }

                // 3 level rows per stage
                stage.levels.forEachIndexed { idx, levelUi ->
                    val xFraction = stageLayout.levelPositions.getOrNull(idx)?.xFraction ?: 0.5f
                    PathLevelRow(
                        levelUi = levelUi,
                        xFraction = xFraction,
                        isActive = levelUi.level.id == currentLevelId && levelUi.progress.status != LevelStatus.LOCKED,
                        pulse = pulse,
                        floatPhase = floatPhase,
                        floatSeed = stage.index * 4 + idx,
                        animationsEnabled = animationsEnabled,
                        onClick = { onClickLevel(levelUi.level, levelUi.progress) }
                    )
                }

                // Floating milestone chest node after each stage
                ChestRow(
                    stage = stage,
                    xFraction = stageLayout.chestPosition.xFraction,
                    unlocked = chestUnlocked,
                    floatPhase = floatPhase,
                    floatSeed = stage.index * 4 + 3,
                    animationsEnabled = animationsEnabled,
                    onClick = { onClickChest(stage, chestUnlocked) }
                )
            }
        }

        // Kivo beside the current active node, bouncing over to each newly unlocked node.
        if (kivoToRow in layout.allNodes.indices) {
            val toPos = layout.allNodes[kivoToRow].pos
            val fromPos = layout.allNodes.getOrNull(kivoFromRow)?.pos ?: toPos
            val toSide = if (toPos.xFraction <= 0.56f) 64.dp else (-64.dp)
            val fromSide = if (fromPos.xFraction <= 0.56f) 64.dp else (-64.dp)
            val toCenterX = (boxWidth * toPos.xFraction + toSide)
                .coerceIn(kivoSize / 2, (boxWidth - kivoSize / 2).coerceAtLeast(kivoSize / 2))
            val fromCenterX = (boxWidth * fromPos.xFraction + fromSide)
                .coerceIn(kivoSize / 2, (boxWidth - kivoSize / 2).coerceAtLeast(kivoSize / 2))
            val toCenterY = toPos.centerY
            val fromCenterY = fromPos.centerY

            // Sparkle burst on landing.
            Canvas(
                modifier = Modifier
                    .offset(x = toCenterX - 80.dp, y = toCenterY - 96.dp)
                    .size(160.dp)
            ) {
                val p = sparkle.value
                if (p < 1f) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val alpha = (1f - p).coerceIn(0f, 1f)
                    for (i in 0 until 10) {
                        val angle = (i * 36f + 18f) * PI.toFloat() / 180f
                        val distScale = if (i % 2 == 0) 1f else 0.72f
                        val radius = (18.dp.toPx() + 50.dp.toPx() * p) * distScale
                        val px = center.x + cos(angle) * radius
                        val py = center.y + sin(angle) * radius - 14.dp.toPx() * p
                        val dotColor = if (i % 2 == 0) palette.warning else palette.companionHighlight
                        drawCircle(
                            color = dotColor.copy(alpha = alpha),
                            radius = (if (i % 2 == 0) 5.dp else 3.5.dp).toPx() * (0.65f + 0.35f * (1f - p)),
                            center = Offset(px, py)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .offset(x = toCenterX - kivoSize / 2, y = toCenterY - kivoSize / 2)
                    .size(kivoSize)
                    .graphicsLayer {
                        val t = jumpProgress().coerceIn(0f, 1f)
                        val deltaX = (fromCenterX - toCenterX).toPx() * (1f - t)
                        val deltaY = (fromCenterY - toCenterY).toPx() * (1f - t)
                        val hop = if (t < 1f) sin(t * PI.toFloat()) else 0f
                        translationX = deltaX
                        translationY = deltaY - hop * 36.dp.toPx()
                        val scale = 1f + hop * 0.10f
                        scaleX = scale
                        scaleY = scale
                        rotationZ = hop * (if (toCenterX >= fromCenterX) 7f else -7f)
                    },
                contentAlignment = Alignment.Center
            ) {
                CompanionCharacter(
                    mood = CompanionMood.ENCOURAGING,
                    size = kivoSize,
                    contentDescription = "Kivo beside your current level"
                )
            }
        }
    }
}

@Composable
private fun PathLevelRow(
    levelUi: LevelUi,
    xFraction: Float,
    isActive: Boolean,
    pulse: State<Float>,
    floatPhase: () -> Float,
    floatSeed: Int,
    animationsEnabled: Boolean,
    onClick: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val level = levelUi.level
    val progress = levelUi.progress
    val isCompleted = progress.status == LevelStatus.COMPLETED
    val isLocked = progress.status == LevelStatus.LOCKED
    val topicIcon = remember(level.level) { topicIconFor(level) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(LevelRowHeight)
    ) {
        val width = maxWidth
        val centerX = width * xFraction
        val nodeLeft = (centerX - LevelNodeSize / 2)
            .coerceIn(0.dp, (width - LevelNodeSize).coerceAtLeast(0.dp))
        fun bobDp(): Float = if (!animationsEnabled) {
            0f
        } else {
            sin((floatPhase() + floatSeed * 0.19f) * TWO_PI_PATH) * 3.2f
        }

        // Gentle pulse halo behind the active node (floats with the node).
        if (isActive && animationsEnabled && !isLocked) {
            val haloSize = LevelNodeSize + 36.dp
            Canvas(
                modifier = Modifier
                    .offset(
                        x = (centerX - haloSize / 2).coerceIn(0.dp, (width - haloSize).coerceAtLeast(0.dp)),
                        y = NodeTopPad - 18.dp
                    )
                    .size(haloSize)
                    .graphicsLayer { translationY = bobDp().dp.toPx() }
            ) {
                val p = pulse.value.coerceIn(0f, 1f)
                val radius = LevelNodeSize.toPx() / 2f + 5.dp.toPx() + p * 12.dp.toPx()
                drawCircle(
                    color = palette.brandPrimary.copy(alpha = (1f - p) * 0.45f),
                    radius = radius,
                    center = Offset(size.width / 2f, size.height / 2f),
                    style = Stroke(width = 3.dp.toPx())
                )
            }
        }

        // Soft floating shadow underneath each node.
        Canvas(
            modifier = Modifier
                .offset(x = centerX - 27.dp, y = NodeTopPad + LevelNodeSize - 3.dp)
                .size(54.dp, 9.dp)
                .graphicsLayer { translationY = bobDp().dp.toPx() * 0.55f }
        ) {
            drawOval(
                color = palette.mutedText.copy(alpha = if (isLocked) 0.10f else if (isActive) 0.24f else 0.16f)
            )
        }

        // Main floating circular node with its topic icon.
        Surface(
            shape = CircleShape,
            color = when {
                isCompleted -> palette.brandPrimary
                isActive -> MaterialTheme.colorScheme.surface
                isLocked -> MaterialTheme.colorScheme.surfaceContainerHigh
                else -> MaterialTheme.colorScheme.surface
            },
            border = when {
                isCompleted && isActive -> BorderStroke(3.dp, palette.companionHighlight)
                isCompleted -> BorderStroke(2.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.30f))
                isActive -> BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
                isLocked -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant)
                else -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            },
            shadowElevation = when {
                isActive -> 8.dp
                isLocked -> 0.dp
                else -> 3.dp
            },
            modifier = Modifier
                .offset(x = nodeLeft, y = NodeTopPad)
                .size(LevelNodeSize)
                .graphicsLayer { translationY = bobDp().dp.toPx() }
                .clip(CircleShape)
                .clickable(onClick = onClick)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = topicIcon,
                    contentDescription = "Level ${level.level} ${level.title}, " + when {
                        isCompleted -> "completed, ${progress.stars} of 3 stars"
                        isActive -> "current level"
                        isLocked -> "locked"
                        else -> "available"
                    },
                    tint = when {
                        isCompleted -> MaterialTheme.colorScheme.onPrimary
                        isLocked -> palette.mutedText.copy(alpha = 0.72f)
                        else -> MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        // Small status badge on the node corner keeps progress legible alongside the topic icon.
        val badgeSize = 22.dp
        Surface(
            shape = CircleShape,
            color = when {
                isCompleted -> MaterialTheme.colorScheme.surface
                isActive -> palette.brandPrimary
                isLocked -> MaterialTheme.colorScheme.surfaceContainerHigh
                else -> palette.brandPrimarySoft
            },
            border = BorderStroke(
                1.5.dp,
                if (isCompleted) palette.brandPrimary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier
                .offset(
                    x = nodeLeft + LevelNodeSize - badgeSize - 1.dp,
                    y = NodeTopPad + LevelNodeSize - badgeSize - 1.dp
                )
                .size(badgeSize)
                .graphicsLayer { translationY = bobDp().dp.toPx() }
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = when {
                        isCompleted -> Icons.Rounded.Check
                        isLocked -> Icons.Rounded.Lock
                        else -> Icons.Rounded.PlayArrow
                    },
                    contentDescription = null,
                    tint = when {
                        isCompleted -> palette.brandPrimary
                        isActive -> MaterialTheme.colorScheme.onPrimary
                        isLocked -> palette.mutedText
                        else -> palette.brandPrimary
                    },
                    modifier = Modifier.size(if (isCompleted || isLocked) 13.dp else 15.dp)
                )
            }
        }

        // 3-star strip directly below the circle.
        val starStripWidth = 62.dp
        Surface(
            shape = AppShapes.Pill,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                1.dp,
                when {
                    isActive -> palette.brandPrimary.copy(alpha = 0.45f)
                    isCompleted -> palette.warning.copy(alpha = 0.40f)
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.70f)
                }
            ),
            modifier = Modifier
                .offset(
                    x = (centerX - starStripWidth / 2).coerceIn(0.dp, (width - starStripWidth).coerceAtLeast(0.dp)),
                    y = NodeTopPad + LevelNodeSize + 6.dp
                )
                .width(starStripWidth)
                .height(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { starIdx ->
                    val earned = starIdx < progress.stars
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = when {
                            earned -> palette.warning
                            isActive -> palette.mutedText.copy(alpha = 0.50f)
                            isLocked -> MaterialTheme.colorScheme.outlineVariant
                            else -> palette.mutedText.copy(alpha = 0.35f)
                        },
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        // Level title + LSRW badges
        Column(
            modifier = Modifier
                .offset(
                    x = (centerX - 58.dp).coerceIn(0.dp, (width - 116.dp).coerceAtLeast(0.dp)),
                    y = NodeTopPad + LevelNodeSize + 28.dp
                )
                .width(116.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = level.title,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontWeight = if (isActive || isCompleted) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = when {
                    isActive -> MaterialTheme.colorScheme.primary
                    isCompleted -> MaterialTheme.colorScheme.onSurface
                    else -> palette.mutedText
                },
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.alpha(if (isLocked) 0.82f else 1f)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.alpha(if (isLocked) 0.72f else 1f)
            ) {
                levelUi.skills.forEach { LsrwBadge(it) }
            }
        }
    }
}

@Composable
private fun ChestRow(
    stage: StageUi,
    xFraction: Float,
    unlocked: Boolean,
    floatPhase: () -> Float,
    floatSeed: Int,
    animationsEnabled: Boolean,
    onClick: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(ChestRowHeight)
    ) {
        val width = maxWidth
        val centerX = width * xFraction
        val nodeLeft = (centerX - ChestNodeSize / 2)
            .coerceIn(0.dp, (width - ChestNodeSize).coerceAtLeast(0.dp))
        val remaining = stage.levels.count { it.progress.status != LevelStatus.COMPLETED }
        fun bobDp(): Float = if (!animationsEnabled) {
            0f
        } else {
            sin((floatPhase() + floatSeed * 0.19f) * TWO_PI_PATH) * 3.6f
        }

        // Warm glow halo around unlocked milestone chests.
        if (unlocked && animationsEnabled) {
            Canvas(
                modifier = Modifier
                    .offset(x = nodeLeft - 14.dp, y = NodeTopPad - 14.dp)
                    .size(ChestNodeSize + 28.dp)
                    .graphicsLayer { translationY = bobDp().dp.toPx() }
            ) {
                val breathe = 0.5f + 0.5f * sin(floatPhase() * TWO_PI_PATH * 2f)
                drawCircle(
                    color = palette.warning.copy(alpha = 0.14f + 0.10f * breathe),
                    radius = size.minDimension / 2f
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = if (unlocked) palette.warningContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(
                2.dp,
                if (unlocked) palette.warning.copy(alpha = 0.72f) else MaterialTheme.colorScheme.outlineVariant
            ),
            shadowElevation = if (unlocked) 6.dp else 2.dp,
            modifier = Modifier
                .offset(x = nodeLeft, y = NodeTopPad)
                .size(ChestNodeSize)
                .graphicsLayer { translationY = bobDp().dp.toPx() }
                .clip(CircleShape)
                .clickable(onClick = onClick)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (unlocked) Icons.Rounded.Inventory2 else Icons.Rounded.Lock,
                    contentDescription = if (unlocked) {
                        "Unit ${stage.index + 1} chest unlocked"
                    } else {
                        "Unit ${stage.index + 1} chest locked"
                    },
                    tint = if (unlocked) palette.warning else palette.mutedText,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        // Small sparkle badge on unlocked chests.
        if (unlocked) {
            Surface(
                shape = CircleShape,
                color = palette.warning,
                modifier = Modifier
                    .offset(
                        x = nodeLeft + ChestNodeSize - 20.dp,
                        y = NodeTopPad - 1.dp
                    )
                    .size(18.dp)
                    .graphicsLayer { translationY = bobDp().dp.toPx() }
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .offset(
                    x = (centerX - 64.dp).coerceIn(0.dp, (width - 128.dp).coerceAtLeast(0.dp)),
                    y = NodeTopPad + ChestNodeSize + 4.dp
                )
                .width(128.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = "Unit ${stage.index + 1} chest",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = if (unlocked) MaterialTheme.colorScheme.onSurface else palette.mutedText,
                maxLines = 1
            )
            Text(
                text = if (unlocked) {
                    "Unlocked · all ${stage.levels.size} cleared"
                } else {
                    "Clear $remaining/${stage.levels.size} to open"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = if (unlocked) palette.warning else palette.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** One distinct topic icon per canonical Play level (L1-L18). */
private fun topicIconFor(level: PlayLevel): ImageVector = when (level.level) {
    1 -> Icons.Rounded.Air
    2 -> Icons.Rounded.Edit
    3 -> Icons.Rounded.RecordVoiceOver
    4 -> Icons.Rounded.Checkroom
    5 -> Icons.Rounded.ChatBubble
    6 -> Icons.Rounded.FitnessCenter
    7 -> Icons.Rounded.Forum
    8 -> Icons.Rounded.WavingHand
    9 -> Icons.Rounded.Visibility
    10 -> Icons.Rounded.GraphicEq
    11 -> Icons.Rounded.AccountTree
    12 -> Icons.Rounded.Hearing
    13 -> Icons.Rounded.Block
    14 -> Icons.Rounded.AutoFixHigh
    15 -> Icons.Rounded.Speed
    16 -> Icons.Rounded.AutoStories
    17 -> Icons.Rounded.SelfImprovement
    18 -> Icons.Rounded.Mic
    else -> Icons.Rounded.Star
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
