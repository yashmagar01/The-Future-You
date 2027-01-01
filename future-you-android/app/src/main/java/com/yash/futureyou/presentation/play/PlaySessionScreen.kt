package com.yash.futureyou.presentation.play

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.audio.KivoAudioManager
import com.yash.futureyou.audio.KivoAudioPaths
import com.yash.futureyou.audio.KivoSfx
import com.yash.futureyou.audio.rememberKivoAudioManager
import com.yash.futureyou.data.play.GamificationBadge
import com.yash.futureyou.data.play.LevelStatus
import com.yash.futureyou.data.play.PlayLevel
import com.yash.futureyou.data.play.PlayLevelsData
import com.yash.futureyou.data.play.PlayScoring
import com.yash.futureyou.data.play.ScoreBreakdown
import com.yash.futureyou.data.play.ScorePart
import com.yash.futureyou.presentation.components.AnimatedBackground
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.FutureYouIconButton
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.FutureYouSecondaryButton
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.viewmodel.PlayViewModel
import java.util.UUID

private const val DEFAULT_KIVO_HINT = "Let's begin — tap below when ready"

@Composable
fun PlaySessionScreen(
    levelId: String,
    onBack: () -> Unit,
    onOpenNextLevel: (String) -> Unit,
    viewModel: PlayViewModel = hiltViewModel()
) {
    val palette = FutureYouThemeTokens.colors
    val level = remember(levelId) { PlayLevelsData.findById(levelId) }
    val lastResult by viewModel.lastResult.collectAsStateWithLifecycle()
    val progressMap by viewModel.progressMap.collectAsStateWithLifecycle()
    val leaderboard by viewModel.leaderboard.collectAsStateWithLifecycle()
    val leaderboardLoading by viewModel.leaderboardLoading.collectAsStateWithLifecycle()
    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()
    val userState by viewModel.userState.collectAsStateWithLifecycle()
    val audio = rememberKivoAudioManager()
    val voiceMuted by KivoAudioManager.muted.collectAsStateWithLifecycle()

    var attempt by remember(levelId) { mutableIntStateOf(0) }
    var finished by remember(levelId) { mutableStateOf(false) }
    var localScore by remember(levelId) { mutableIntStateOf(0) }
    var submittedAttempt by remember(levelId) { mutableIntStateOf(-1) }
    var stepCurrent by remember(levelId) { mutableIntStateOf(1) }
    var stepTotal by remember(levelId) { mutableIntStateOf(1) }
    var hint by remember(levelId) { mutableStateOf(DEFAULT_KIVO_HINT) }

    LaunchedEffect(levelId) {
        viewModel.clearLastResult()
    }

    if (level == null) {
        AnimatedBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(AppSpacing.lg),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "This mission could not be found.",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                FutureYouPrimaryButton(
                    text = "BACK TO PLAY",
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        return
    }

    // Auto-play the bundled level task clip on entry and on each replay.
    LaunchedEffect(level.id, attempt) {
        audio.playLevelVoice(level.voiceAssetPath, level.level)
    }

    // Finish celebration audio: win fanfare + sparkle + bundled completion voice.
    LaunchedEffect(finished, attempt) {
        if (finished) {
            audio.playSfx(KivoSfx.LEVEL_WIN)
            audio.playSfx(KivoSfx.SPARKLE)
            audio.playFeedbackVoice(KivoAudioPaths.FEEDBACK_LEVEL_COMPLETE)
        }
    }

    val onAnswerSfx: (Boolean) -> Unit = { correct ->
        audio.playSfx(if (correct) KivoSfx.CORRECT_CHIME else KivoSfx.WRONG_SOFT)
    }

    val matchingResult = lastResult?.takeIf { it.levelId == level.id }
    val displayScore = matchingResult?.score ?: localScore
    val cleared = matchingResult?.cleared ?: (displayScore >= level.unlockAfterScore)
    val stars = matchingResult?.stars ?: PlayScoring.computeStars(displayScore, level)
    val xpEarned = matchingResult?.xpEarned ?: if (cleared) level.xpReward else 0
    val earnedBadges = remember(matchingResult?.badgesEarned) {
        matchingResult?.badgesEarned
            ?.mapNotNull { badgeId -> PlayScoring.findBadge(badgeId) }
            .orEmpty()
    }
    val myRank = remember(leaderboard, sessionState.userId, matchingResult?.scoreSynced) {
        val userId = sessionState.userId
        if (userId.isNullOrBlank()) 0 else leaderboard.indexOfFirst { it.userId == userId } + 1
    }

    val onStep: (Int, Int) -> Unit = { current, total ->
        val safeTotal = total.coerceAtLeast(1)
        stepTotal = safeTotal
        stepCurrent = current.coerceIn(1, safeTotal)
    }
    val onHint: (String) -> Unit = { message ->
        if (message.isNotBlank()) hint = capWords(message)
    }
    var finishMetrics by remember(levelId) { mutableStateOf<List<ScorePart>>(emptyList()) }
    val onFinish = MissionFinish { rawScore, metrics ->
        if (!finished && submittedAttempt != attempt) {
            submittedAttempt = attempt
            finished = true
            val clamped = rawScore.coerceIn(0, 100)
            val parts = metrics.ifEmpty {
                listOf(ScorePart(label = "Overall", points = clamped, max = 100, detail = "$clamped / 100"))
            }
            finishMetrics = parts
            val breakdown = ScoreBreakdown(total = clamped, parts = parts)
            localScore = clamped
            stepCurrent = stepTotal.coerceAtLeast(1)
            viewModel.submitLevelScore(
                levelId = level.id,
                score = clamped,
                sessionId = "play-${level.id}-${UUID.randomUUID()}",
                breakdown = breakdown
            )
        }
    }

    val resetLocalState: () -> Unit = {
        viewModel.clearLastResult()
        finished = false
        localScore = 0
        finishMetrics = emptyList()
        stepCurrent = 1
        stepTotal = 1
        hint = DEFAULT_KIVO_HINT
    }

    val replay: () -> Unit = {
        resetLocalState()
        attempt += 1
    }

    val goBack: () -> Unit = {
        viewModel.clearLastResult()
        onBack()
    }

    val goNext: () -> Unit = {
        val nextLevel = PlayLevelsData.findByNumber(level.level + 1)
        val nextUnlocked = nextLevel != null &&
            (cleared || viewModel.statusFor(nextLevel, progressMap).status != LevelStatus.LOCKED)
        viewModel.clearLastResult()
        if (nextLevel != null && nextUnlocked) {
            onOpenNextLevel(nextLevel.id)
        } else {
            onBack()
        }
    }

    val shownTotal = stepTotal.coerceAtLeast(1)
    val shownStep = if (finished) shownTotal else stepCurrent.coerceIn(1, shownTotal)
    val progress = if (finished) 1f else (shownStep.toFloat() / shownTotal.toFloat()).coerceIn(0f, 1f)

    AnimatedBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.screenHorizontal, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                FutureYouIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Play",
                    onClick = goBack
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = level.title,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Step $shownStep / $shownTotal",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.brandPrimary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(AppShapes.Pill),
                        color = palette.brandPrimary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                }
                FutureYouIconButton(
                    icon = if (voiceMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (voiceMuted) "Unmute Kivo voice" else "Mute Kivo voice",
                    onClick = {
                        val nextMuted = !voiceMuted
                        audio.setMuted(nextMuted)
                        if (!nextMuted) audio.playLevelVoice(level.voiceAssetPath, level.level)
                    },
                    size = 40.dp
                )
            }

            if (finished) {
                MissionFinishContent(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    level = level,
                    score = displayScore,
                    stars = stars,
                    cleared = cleared,
                    xpEarned = xpEarned,
                    streak = userState.streak,
                    badges = earnedBadges,
                    resultArrived = matchingResult != null,
                    scoreSynced = matchingResult?.scoreSynced == true,
                    leaderboardRank = if (!leaderboardLoading && matchingResult != null && myRank > 0) {
                        myRank to leaderboard.size
                    } else {
                        null
                    },
                    metrics = finishMetrics,
                    recipientName = sessionState.displayName,
                    onNext = goNext,
                    onReplay = replay,
                    onBackToPlay = goBack
                )
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.screenHorizontal)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = level.goal.ifBlank { level.title },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        FutureYouIconButton(
                            icon = if (audio.isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = if (audio.isSpeaking) "Stop level audio" else "Replay level audio",
                            onClick = {
                                if (audio.isSpeaking) audio.stopVoice() else audio.playLevelVoice(level.voiceAssetPath, level.level)
                            },
                            containerColor = if (audio.isSpeaking) palette.brandPrimarySoft else MaterialTheme.colorScheme.surface,
                            contentColor = if (audio.isSpeaking) palette.brandPrimary else MaterialTheme.colorScheme.primary,
                            size = 40.dp
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    KivoBubble(
                        text = capWords(hint),
                        mood = CompanionMood.ENCOURAGING,
                        audioLevel = audio.audioLevel
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LevelVisualGuide(
                        levelIndex = level.level,
                        levelId = level.id,
                        isActive = !finished,
                        progress = progress,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 24.dp)
                    ) {
                        key(level.id, attempt) {
                            PlayMissionStage(
                                level = level,
                                onStep = onStep,
                                onHint = onHint,
                                onFinish = onFinish,
                                audio = audio,
                                onAnswer = onAnswerSfx
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissionFinishContent(
    modifier: Modifier = Modifier,
    level: PlayLevel,
    score: Int,
    stars: Int,
    cleared: Boolean,
    xpEarned: Int,
    streak: Int,
    badges: List<GamificationBadge>,
    resultArrived: Boolean,
    scoreSynced: Boolean,
    leaderboardRank: Pair<Int, Int>?,
    metrics: List<ScorePart>,
    recipientName: String?,
    onNext: () -> Unit,
    onReplay: () -> Unit,
    onBackToPlay: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val syncLabel = when {
        !resultArrived -> "Saving score…"
        scoreSynced -> "Score synced"
        else -> "Saved on device — pending sync"
    }
    val syncContainer = when {
        !resultArrived -> palette.infoContainer
        scoreSynced -> palette.successContainer
        else -> palette.warningContainer
    }
    val syncContent = when {
        !resultArrived -> palette.onInfoContainer
        scoreSynced -> palette.onSuccessContainer
        else -> palette.onWarningContainer
    }
    val badgeName = remember(level.badge) { PlayScoring.findBadge(level.badge)?.title ?: level.badge }
    val certificateDateLabel = remember {
        java.text.SimpleDateFormat("MMMM d, yyyy", java.util.Locale.getDefault()).format(java.util.Date())
    }
    val certificateId = remember(level.level) {
        val dayStamp = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())
        "TFY-L%02d-%s".format(level.level, dayStamp)
    }
    val shareData = remember(
        level.level, level.title, badgeName, stars, score, xpEarned, streak,
        recipientName, certificateDateLabel, certificateId
    ) {
        LevelShareData(
            levelNumber = level.level,
            levelTitle = level.title,
            badgeName = badgeName,
            stars = stars,
            score = score,
            xpEarned = xpEarned,
            streak = streak,
            recipientName = recipientName,
            issuedDateLabel = certificateDateLabel,
            certificateId = certificateId
        )
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AppSpacing.screenHorizontal)
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (cleared) "Mission complete!" else "Mission scored",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Level ${level.level} · ${level.title}",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.mutedText,
            textAlign = TextAlign.Center
        )

        // Wrapped-inspired shareable certificate (with large celebrating Kivo).
        LevelShareCard(
            data = shareData,
            modifier = Modifier.fillMaxWidth()
        )
        ShareLevelCardButton(
            data = shareData,
            modifier = Modifier.fillMaxWidth()
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = AppShapes.Card,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "$score",
                    style = NumericTextStyles.HeroScore.copy(
                        color = if (cleared) palette.brandPrimary else palette.warning
                    )
                )
                Text(
                    text = "out of 100",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedText
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) { index ->
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = if (index < stars) "Star earned" else "Star empty",
                            tint = if (index < stars) palette.warning else MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Text(
                    text = "Pass benchmark: ${level.unlockAfterScore}+",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText
                )
                if (metrics.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        metrics.take(3).forEach { metric ->
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = metric.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.mutedText,
                                    maxLines = 1
                                )
                                Text(
                                    text = metric.detail,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 4
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusChip(
                label = "+$xpEarned XP",
                containerColor = palette.brandPrimarySoft,
                contentColor = palette.brandPrimary
            )
        }

        badges.forEach { badge ->
            StatusChip(
                label = "Badge unlocked: ${badge.title}",
                containerColor = palette.successContainer,
                contentColor = palette.onSuccessContainer
            )
        }

        StatusChip(
            label = syncLabel,
            containerColor = syncContainer,
            contentColor = syncContent,
            dotColor = if (resultArrived && scoreSynced) palette.success else null
        )

        leaderboardRank?.let { (rank, total) ->
            Text(
                text = "Ranked #$rank of $total on this level",
                style = MaterialTheme.typography.labelMedium,
                color = palette.mutedText,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(2.dp))
        FutureYouPrimaryButton(
            text = "NEXT LEVEL",
            onClick = onNext,
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
            height = 58.dp,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FutureYouSecondaryButton(
                text = "REPLAY",
                leadingIcon = Icons.Rounded.Refresh,
                onClick = onReplay,
                height = 48.dp,
                modifier = Modifier.weight(1f)
            )
            FutureYouSecondaryButton(
                text = "BACK TO PLAY",
                onClick = onBackToPlay,
                height = 48.dp,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
