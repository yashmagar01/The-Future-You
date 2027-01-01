@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.yash.futureyou.presentation.play

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yash.futureyou.audio.KivoAudioManager
import com.yash.futureyou.data.play.GameKind
import com.yash.futureyou.data.play.PlayLevel
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.CircularProgressRing
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil

/**
 * Unified mission stage dispatcher: every one of the 12 Play game kinds renders through
 * [PlayMissionStage] with the shared goal line, Kivo hint bubble, step progress, and primary CTA.
 */
@Composable
internal fun PlayMissionStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish,
    modifier: Modifier = Modifier,
    audio: KivoAudioManager? = null,
    onAnswer: (Boolean) -> Unit = {}
) {
    val game = level.game
    val safeHint: (String) -> Unit = { text -> onHint(capWords(text)) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
        when (game.kind) {
            GameKind.BREATHING -> MissionBreathingStage(level, onStep, safeHint, onFinish)
            GameKind.KARAOKE -> MissionKaraokeStage(level, onStep, safeHint, onFinish, onAnswer, audio)
            GameKind.READ_ALOUD -> MissionReadAloudStage(level, onStep, safeHint, onFinish, audio)
            GameKind.SPOT_MISTAKE -> MissionSpotMistakeStage(level, onStep, safeHint, onFinish, onAnswer)
            GameKind.SWIPE_QUIZ -> MissionSwipeQuizStage(level, onStep, safeHint, onFinish, onAnswer)
            GameKind.PITCH_BUILDER -> MissionPitchBuilderStage(level, onStep, safeHint, onFinish, onAnswer)
            GameKind.POSTURE_HOLD -> MissionPostureHoldStage(level, onStep, safeHint, onFinish)
            GameKind.SAY_THREE_WAYS -> MissionSayThreeWaysStage(level, onStep, safeHint, onFinish, audio)
            GameKind.DRAG_ORDER -> MissionDragOrderStage(level, onStep, safeHint, onFinish, onAnswer)
            GameKind.LISTENING_QUIZ -> MissionListeningQuizStage(level, onStep, safeHint, onFinish, onAnswer, audio)
            GameKind.FILLER_HUNT -> MissionFillerHuntStage(level, onStep, safeHint, onFinish, onAnswer)
            GameKind.CURVEBALL -> MissionCurveballStage(level, onStep, safeHint, onFinish, audio)
            GameKind.UNSUPPORTED -> MissionUnsupportedStage(level, onFinish)
        }
    }
}

/* ------------------------------------------------------------------ */
/* 1. Square Breathing (breathing)                                    */
/* ------------------------------------------------------------------ */

private enum class BreathPhase { IDLE, INHALE, HOLD_FULL, READY_EXHALE, EXHALE, HOLD_EMPTY }

@Composable
private fun MissionBreathingStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish
) {
    val palette = FutureYouThemeTokens.colors
    val totalRounds = 3
    val cues = remember(level.id) {
        level.game.challenges.filter { it.isNotBlank() }.ifEmpty {
            listOf("Relax your shoulders", "Breathe from your belly", "Keep a soft, easy smile")
        }
    }
    var round by remember(level.id) { mutableIntStateOf(1) }
    var phase by remember(level.id) { mutableStateOf(BreathPhase.IDLE) }
    var secondsLeft by remember(level.id) { mutableIntStateOf(4) }

    ReportStep(round, totalRounds, onStep)

    LaunchedEffect(phase, round) {
        if (phase == BreathPhase.IDLE || phase == BreathPhase.READY_EXHALE) return@LaunchedEffect
        for (second in 4 downTo 1) {
            secondsLeft = second
            delay(1000L)
        }
        when (phase) {
            BreathPhase.INHALE -> {
                secondsLeft = 4
                phase = BreathPhase.HOLD_FULL
            }
            BreathPhase.HOLD_FULL -> {
                secondsLeft = 4
                phase = BreathPhase.READY_EXHALE
            }
            BreathPhase.EXHALE -> {
                secondsLeft = 4
                phase = BreathPhase.HOLD_EMPTY
            }
            BreathPhase.HOLD_EMPTY -> {
                if (round < totalRounds) {
                    round += 1
                    secondsLeft = 4
                    phase = BreathPhase.IDLE
                } else {
                    val result = LevelScoring.breathing(round, totalRounds)
                    onFinish(result.score, result.metrics)
                }
            }
            else -> Unit
        }
    }

    LaunchedEffect(phase, round) {
        val hint = when (phase) {
            BreathPhase.IDLE -> "Round $round of $totalRounds — breathe in when ready"
            BreathPhase.INHALE -> "Breathe in slowly through your nose"
            BreathPhase.HOLD_FULL -> "Hold gently — keep your shoulders soft"
            BreathPhase.READY_EXHALE -> "Release slowly when you are ready"
            BreathPhase.EXHALE -> "Let all the air out slowly"
            BreathPhase.HOLD_EMPTY -> "Pause calmly before the next breath"
        }
        onHint(hint)
    }

    val targetScale = when (phase) {
        BreathPhase.INHALE, BreathPhase.HOLD_FULL -> 1.10f
        BreathPhase.EXHALE, BreathPhase.HOLD_EMPTY -> 0.88f
        else -> 0.96f
    }
    val glowScale by animateFloatAsState(targetScale, tween(850), label = "breath_glow")
    val ringProgress = when (phase) {
        BreathPhase.IDLE -> 0.02f
        BreathPhase.READY_EXHALE -> 1f
        else -> (4 - secondsLeft).coerceIn(0, 4) / 4f
    }
    val phaseTitle = when (phase) {
        BreathPhase.IDLE -> "READY"
        BreathPhase.INHALE -> "BREATHE IN"
        BreathPhase.HOLD_FULL -> "HOLD"
        BreathPhase.READY_EXHALE -> "RELEASE"
        BreathPhase.EXHALE -> "BREATHE OUT"
        BreathPhase.HOLD_EMPTY -> "HOLD"
    }
    val showCount = phase != BreathPhase.IDLE && phase != BreathPhase.READY_EXHALE
    val kivoMood = when (phase) {
        BreathPhase.INHALE, BreathPhase.HOLD_FULL -> CompanionMood.WELCOMING
        BreathPhase.EXHALE, BreathPhase.HOLD_EMPTY -> CompanionMood.PAUSED
        else -> CompanionMood.ENCOURAGING
    }
    val progressColor = when (phase) {
        BreathPhase.INHALE, BreathPhase.HOLD_FULL -> palette.info
        BreathPhase.EXHALE, BreathPhase.HOLD_EMPTY -> palette.success
        else -> palette.brandPrimary
    }

    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressRing(
            progress = ringProgress,
            size = 224.dp,
            strokeWidth = 14.dp,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            progressColor = progressColor,
            modifier = Modifier.graphicsLayer {
                scaleX = glowScale
                scaleY = glowScale
            }
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CompanionCharacter(mood = kivoMood, size = 72.dp)
                Text(
                    text = phaseTitle,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.brandPrimary
                )
                Text(
                    text = if (showCount) "$secondsLeft" else "4 · 4 · 4 · 4",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Round $round of $totalRounds",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedText
                )
            }
        }
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        cues.forEach { cue ->
            PillLabel(
                text = cue,
                containerColor = palette.infoContainer,
                contentColor = palette.onInfoContainer
            )
        }
    }

    when (phase) {
        BreathPhase.IDLE -> FutureYouPrimaryButton(
            text = "HOLD TO INHALE",
            onClick = {
                secondsLeft = 4
                phase = BreathPhase.INHALE
            },
            modifier = Modifier.fillMaxWidth()
        )
        BreathPhase.READY_EXHALE -> FutureYouPrimaryButton(
            text = "RELEASE TO EXHALE",
            onClick = {
                secondsLeft = 4
                phase = BreathPhase.EXHALE
            },
            modifier = Modifier.fillMaxWidth()
        )
        BreathPhase.INHALE -> FutureYouPrimaryButton(text = "INHALING…", onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth())
        BreathPhase.HOLD_FULL -> FutureYouPrimaryButton(text = "HOLDING…", onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth())
        BreathPhase.EXHALE -> FutureYouPrimaryButton(text = "EXHALING…", onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth())
        BreathPhase.HOLD_EMPTY -> FutureYouPrimaryButton(text = "HOLDING…", onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth())
    }
}

/* ------------------------------------------------------------------ */
/* 2. Karaoke drills (karaoke)                                        */
/* ------------------------------------------------------------------ */

@Composable
private fun MissionKaraokeStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish,
    onAnswer: (Boolean) -> Unit = {},
    audio: KivoAudioManager? = null
) {
    val palette = FutureYouThemeTokens.colors
    val game = level.game
    val rounds = remember(level.id) {
        val phrases = game.phrases.filter { it.isNotBlank() }
        when {
            phrases.isEmpty() -> listOf(listOf(level.prompt))
            phrases.size > 3 -> {
                val chunkSize = ceil(phrases.size / 3.0).toInt().coerceAtLeast(1)
                phrases.chunked(chunkSize).take(3)
            }
            else -> phrases.map { listOf(it) }
        }
    }
    val labels = remember(level.id) { promptParts(game.prompt) }
    val tip = remember(level.id) { game.challenges.firstOrNull { it.isNotBlank() } }
    val isCleanSpeech = remember(level.id) { tip.orEmpty().contains("pause instead", ignoreCase = true) }
    val scope = rememberCoroutineScope()

    var roundIndex by remember(level.id) { mutableIntStateOf(0) }
    var speaking by remember(level.id) { mutableStateOf(false) }
    var spoken by remember(level.id) { mutableStateOf(false) }
    val safeRound = roundIndex.coerceIn(0, rounds.lastIndex)
    val phrases = rounds[safeRound]
    val roundLabel = labels.getOrNull(safeRound)?.uppercase() ?: "SAY IT CLEAR"
    val isLastRound = safeRound == rounds.lastIndex

    ReportStep(safeRound + 1, rounds.size, onStep)

    LaunchedEffect(safeRound) {
        onHint(if (safeRound == 0) "Say it out loud, then tap speak" else "Nice! Keep your words crisp and clear")
    }

    LaunchedEffect(speaking) {
        if (speaking) {
            delay(2800L)
            speaking = false
            spoken = true
            onAnswer(true)
            onHint(if (isLastRound) "Beautiful! Tap FINISH when ready" else "Great! Tap NEXT for the next round")
        }
    }

    StageCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PillLabel(text = roundLabel, containerColor = palette.brandPrimarySoft, contentColor = palette.brandPrimary)
            Text(
                text = "Round ${safeRound + 1} of ${rounds.size}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.mutedText
            )
        }
        phrases.forEach { phrase ->
            Text(
                text = phrase,
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        }
        if (isCleanSpeech && tip != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                StatusChip(
                    label = "0 ums — clean!",
                    containerColor = palette.successContainer,
                    contentColor = palette.onSuccessContainer
                )
            }
        }
        Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            SpeakingWaveform(active = speaking, modifier = Modifier.fillMaxWidth())
        }
    }

    if (!tip.isNullOrBlank()) {
        TipCard(text = tip, badge = "KIVO TIP")
    }

    when {
        speaking -> FutureYouPrimaryButton(
            text = "LISTENING… SPEAK NOW",
            onClick = {},
            enabled = false,
            modifier = Modifier.fillMaxWidth()
        )
        spoken -> FutureYouPrimaryButton(
            text = if (isLastRound) "FINISH ->" else "NEXT ->",
            onClick = {
                if (isLastRound) {
                    val result = LevelScoring.guidedSelfCheck(
                        rounds.size, rounds.size, level.unlockAfterScore, "Karaoke"
                    )
                    onFinish(result.score, result.metrics)
                } else {
                    roundIndex = safeRound + 1
                    speaking = false
                    spoken = false
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        else -> FutureYouPrimaryButton(
            text = "TAP TO SPEAK",
            onClick = {
                // Stop Kivo's level narration so it never talks over the user's practice.
                audio?.stopVoice()
                scope.launch {
                    speaking = true
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/* ------------------------------------------------------------------ */
/* 4. Fix the Interview Outfit (spot_mistake)                         */
/* ------------------------------------------------------------------ */

@Composable
private fun MissionSpotMistakeStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish,
    onAnswer: (Boolean) -> Unit = {}
) {
    val palette = FutureYouThemeTokens.colors
    val mistakes = remember(level.id) {
        val parsed = level.game.challenges.map { parsePair(it, "|") }
        listOf(
            parsed.getOrNull(0)?.takeIf { it.first.isNotBlank() } ?: ("Crooked tie" to "Fixed! Keep your tie straight."),
            parsed.getOrNull(1)?.takeIf { it.first.isNotBlank() } ?: ("Dust on shoulder" to "Nice catch! Always brush shoulders."),
            parsed.getOrNull(2)?.takeIf { it.first.isNotBlank() } ?: ("Casual shorts" to "Smart! Pair blazers with trousers.")
        )
    }
    val fixed = remember(level.id) {
        mutableStateListOf<Boolean>().also { list -> repeat(3) { list.add(false) } }
    }
    val found = fixed.count { it }
    var feedback by remember(level.id) { mutableStateOf<String?>(null) }
    var wrongTaps by remember(level.id) { mutableIntStateOf(0) }
    var wrongNotice by remember(level.id) { mutableStateOf(false) }
    var wrongTapTick by remember(level.id) { mutableIntStateOf(0) }
    val sceneShake = remember(level.id) { Animatable(0f) }
    val sceneInteraction = remember { MutableInteractionSource() }

    ReportStep(found.coerceAtLeast(1), 3, onStep)

    LaunchedEffect(level.id) {
        onHint("Tap the 3 hidden outfit mistakes")
    }

    LaunchedEffect(found) {
        if (found == 3) {
            onHint("All 3 fixed — sharp and ready")
            delay(900L)
            val result = LevelScoring.spotMistake(found, 3, wrongTaps)
            onFinish(result.score, result.metrics)
        }
    }

    LaunchedEffect(wrongTapTick) {
        if (wrongTapTick == 0) return@LaunchedEffect
        sceneShake.snapTo(0f)
        sceneShake.animateTo(1f, tween(55))
        sceneShake.animateTo(-1f, tween(55))
        sceneShake.animateTo(0.3f, tween(55))
        sceneShake.animateTo(0f, tween(55))
        delay(1200L)
        if (wrongTapTick > 0) wrongNotice = false
    }

    val tieFix by animateFloatAsState(if (fixed[0]) 1f else 0f, tween(600), label = "tie_fix")
    val dustFix by animateFloatAsState(if (fixed[1]) 1f else 0f, tween(600), label = "dust_fix")
    val shortsFix by animateFloatAsState(if (fixed[2]) 1f else 0f, tween(700), label = "shorts_fix")

    val transition = rememberInfiniteTransition(label = "mistake_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "mistake_pulse_alpha"
    )

    val registerWrongTap: () -> Unit = {
        if (fixed.count { it } < 3) {
            wrongTaps += 1
            wrongTapTick += 1
            wrongNotice = true
            feedback = null
            onAnswer(false)
            onHint("Not that spot — look closer!")
        }
    }

    val fixMistake: (Int) -> Unit = { index ->
        if (index in 0..2 && !fixed[index]) {
            fixed[index] = true
            wrongNotice = false
            onAnswer(true)
            val message = mistakes[index].second
            feedback = message
            onHint(message)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusChip(
            label = "Found $found/3 · $wrongTaps wrong taps",
            containerColor = if (found == 3) palette.successContainer else palette.infoContainer,
            contentColor = if (found == 3) palette.onSuccessContainer else palette.onInfoContainer
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(3) { index ->
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(if (fixed[index]) palette.success else MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }
    }

    val sceneShape = AppShapes.CardHero
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.92f)
            .graphicsLayer {
                translationX = sceneShake.value * 10.dp.toPx()
            }
            .clip(sceneShape)
            .background(palette.infoContainer.copy(alpha = 0.35f))
            // Taps on the character scene outside the three hotspots count as wrong taps.
            .clickable(
                interactionSource = sceneInteraction,
                indication = null,
                onClick = registerWrongTap
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.54f
            val skin = Color(0xFFE7B58F)
            val hair = Color(0xFF2B2320)
            val blazer = Color(0xFF4B6B88)
            val sleeve = Color(0xFF3D5A73)

            // Floor shadow
            drawOval(
                color = palette.subtleDivider.copy(alpha = 0.55f),
                topLeft = Offset(w * 0.20f, h * 0.92f),
                size = Size(w * 0.68f, h * 0.055f)
            )

            // Legs: shorts lengthen and recolour into smart trousers
            val legTop = h * 0.60f
            val pantsBottom = h * 0.74f + (h * 0.90f - h * 0.74f) * shortsFix
            if (shortsFix < 1f) {
                val skinAlpha = (1f - shortsFix).coerceIn(0f, 1f)
                drawRoundRect(
                    color = skin.copy(alpha = skinAlpha),
                    topLeft = Offset(cx - w * 0.075f, h * 0.72f),
                    size = Size(w * 0.06f, h * 0.19f),
                    cornerRadius = CornerRadius(w * 0.03f)
                )
                drawRoundRect(
                    color = skin.copy(alpha = skinAlpha),
                    topLeft = Offset(cx + w * 0.015f, h * 0.72f),
                    size = Size(w * 0.06f, h * 0.19f),
                    cornerRadius = CornerRadius(w * 0.03f)
                )
            }
            val pantsColor = lerp(Color(0xFFD9B47C), Color(0xFF2F3E55), shortsFix)
            drawRoundRect(
                color = pantsColor,
                topLeft = Offset(cx - w * 0.105f, legTop),
                size = Size(w * 0.09f, pantsBottom - legTop),
                cornerRadius = CornerRadius(w * 0.03f)
            )
            drawRoundRect(
                color = pantsColor,
                topLeft = Offset(cx + w * 0.015f, legTop),
                size = Size(w * 0.09f, pantsBottom - legTop),
                cornerRadius = CornerRadius(w * 0.03f)
            )

            // Shoes
            drawRoundRect(
                color = Color(0xFF1F2933),
                topLeft = Offset(cx - w * 0.13f, h * 0.90f),
                size = Size(w * 0.115f, h * 0.035f),
                cornerRadius = CornerRadius(w * 0.02f)
            )
            drawRoundRect(
                color = Color(0xFF1F2933),
                topLeft = Offset(cx + w * 0.015f, h * 0.90f),
                size = Size(w * 0.115f, h * 0.035f),
                cornerRadius = CornerRadius(w * 0.02f)
            )

            // Arms + hands
            drawRoundRect(
                color = sleeve,
                topLeft = Offset(cx - w * 0.235f, h * 0.34f),
                size = Size(w * 0.075f, h * 0.21f),
                cornerRadius = CornerRadius(w * 0.035f)
            )
            drawRoundRect(
                color = sleeve,
                topLeft = Offset(cx + w * 0.16f, h * 0.34f),
                size = Size(w * 0.075f, h * 0.21f),
                cornerRadius = CornerRadius(w * 0.035f)
            )
            drawCircle(color = skin, radius = w * 0.032f, center = Offset(cx - w * 0.198f, h * 0.56f))
            drawCircle(color = skin, radius = w * 0.032f, center = Offset(cx + w * 0.198f, h * 0.56f))

            // Blazer torso
            drawRoundRect(
                color = blazer,
                topLeft = Offset(cx - w * 0.165f, h * 0.31f),
                size = Size(w * 0.33f, h * 0.30f),
                cornerRadius = CornerRadius(w * 0.045f)
            )

            // Shirt V
            val shirt = Path().apply {
                moveTo(cx - w * 0.055f, h * 0.31f)
                lineTo(cx, h * 0.47f)
                lineTo(cx + w * 0.055f, h * 0.31f)
                close()
            }
            drawPath(shirt, color = Color(0xFFF7F9FB))
            drawLine(Color(0xFF2F4A63), Offset(cx - w * 0.055f, h * 0.31f), Offset(cx, h * 0.47f), strokeWidth = w * 0.008f)
            drawLine(Color(0xFF2F4A63), Offset(cx + w * 0.055f, h * 0.31f), Offset(cx, h * 0.47f), strokeWidth = w * 0.008f)
            drawLine(Color(0xFF2F4A63), Offset(cx, h * 0.47f), Offset(cx, h * 0.60f), strokeWidth = w * 0.008f)
            drawCircle(color = Color(0xFF1F2933), radius = w * 0.008f, center = Offset(cx, h * 0.52f))
            drawCircle(color = Color(0xFF1F2933), radius = w * 0.008f, center = Offset(cx, h * 0.565f))

            // Neck + head
            drawRoundRect(
                color = skin,
                topLeft = Offset(cx - w * 0.035f, h * 0.275f),
                size = Size(w * 0.07f, h * 0.055f),
                cornerRadius = CornerRadius(w * 0.02f)
            )
            drawCircle(color = skin, radius = w * 0.105f, center = Offset(cx, h * 0.19f))
            drawCircle(color = skin, radius = w * 0.022f, center = Offset(cx - w * 0.105f, h * 0.20f))
            drawCircle(color = skin, radius = w * 0.022f, center = Offset(cx + w * 0.105f, h * 0.20f))

            // Hair cap
            val hairCap = Path().apply {
                arcTo(Rect(cx - w * 0.11f, h * 0.08f, cx + w * 0.11f, h * 0.265f), 190f, 160f, true)
                close()
            }
            drawPath(hairCap, color = hair)

            // Eyes, brows, smile
            val eyeY = h * 0.185f
            drawCircle(color = Color(0xFF1F2933), radius = w * 0.012f, center = Offset(cx - w * 0.038f, eyeY))
            drawCircle(color = Color(0xFF1F2933), radius = w * 0.012f, center = Offset(cx + w * 0.038f, eyeY))
            drawLine(hair, Offset(cx - w * 0.052f, h * 0.162f), Offset(cx - w * 0.024f, h * 0.158f), strokeWidth = w * 0.008f, cap = StrokeCap.Round)
            drawLine(hair, Offset(cx + w * 0.052f, h * 0.162f), Offset(cx + w * 0.024f, h * 0.158f), strokeWidth = w * 0.008f, cap = StrokeCap.Round)
            drawArc(
                color = Color(0xFF8C3B2E),
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(cx - w * 0.04f, h * 0.20f),
                size = Size(w * 0.08f, h * 0.045f),
                style = Stroke(width = w * 0.01f, cap = StrokeCap.Round)
            )

            // Tie rotates straight and turns emerald when fixed
            val tiePivot = Offset(cx, h * 0.335f)
            rotate(degrees = 24f * (1f - tieFix), pivot = tiePivot) {
                val tieColor = lerp(Color(0xFFD64545), Color(0xFF1E7F63), tieFix)
                val knot = Path().apply {
                    moveTo(cx - w * 0.022f, h * 0.335f)
                    lineTo(cx + w * 0.022f, h * 0.335f)
                    lineTo(cx + w * 0.014f, h * 0.372f)
                    lineTo(cx - w * 0.014f, h * 0.372f)
                    close()
                }
                drawPath(knot, color = tieColor)
                val blade = Path().apply {
                    moveTo(cx - w * 0.016f, h * 0.372f)
                    lineTo(cx + w * 0.016f, h * 0.372f)
                    lineTo(cx + w * 0.032f, h * 0.475f)
                    lineTo(cx, h * 0.505f)
                    lineTo(cx - w * 0.032f, h * 0.475f)
                    close()
                }
                drawPath(blade, color = tieColor)
            }

            // Shoulder dust brushes away when fixed
            if (dustFix < 1f) {
                val dustAlpha = (1f - dustFix).coerceIn(0f, 1f)
                val baseX = cx - w * 0.205f
                val baseY = h * 0.325f
                val puffs = listOf(
                    -0.02f to 0.0f,
                    0.012f to -0.018f,
                    -0.006f to 0.018f,
                    0.022f to 0.012f,
                    -0.028f to 0.02f,
                    0.004f to -0.032f
                )
                puffs.forEachIndexed { index, (dx, dy) ->
                    val drift = w * 0.05f * dustFix * (0.6f + 0.2f * index)
                    drawCircle(
                        color = Color(0xFFC9B79C).copy(alpha = dustAlpha),
                        radius = w * (0.012f + 0.003f * (index % 3)),
                        center = Offset(baseX + w * dx - drift, baseY + h * dy - drift * 0.7f)
                    )
                }
            }
        }

        val tieSize = 64.dp
        val shortsSize = 72.dp
        MistakeHotspot(
            fixed = fixed[0],
            pulse = pulse,
            size = tieSize,
            description = "Fix mistake: ${mistakes[0].first}",
            modifier = Modifier.offset(
                x = maxWidth * 0.54f - tieSize / 2f,
                y = maxHeight * 0.41f - tieSize / 2f
            ),
            onClick = { fixMistake(0) }
        )
        MistakeHotspot(
            fixed = fixed[1],
            pulse = pulse,
            size = tieSize,
            description = "Fix mistake: ${mistakes[1].first}",
            modifier = Modifier.offset(
                x = maxWidth * 0.32f - tieSize / 2f,
                y = maxHeight * 0.33f - tieSize / 2f
            ),
            onClick = { fixMistake(1) }
        )
        MistakeHotspot(
            fixed = fixed[2],
            pulse = pulse,
            size = shortsSize,
            description = "Fix mistake: ${mistakes[2].first}",
            modifier = Modifier.offset(
                x = maxWidth * 0.54f - shortsSize / 2f,
                y = maxHeight * 0.72f - shortsSize / 2f
            ),
            onClick = { fixMistake(2) }
        )
    }

    feedback?.let { message ->
        Surface(
            shape = AppShapes.OptionRow,
            color = palette.successContainer,
            border = BorderStroke(1.dp, palette.success.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = palette.success,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSuccessContainer
                )
            }
        }
    }

    if (wrongNotice) {
        Surface(
            shape = AppShapes.OptionRow,
            color = palette.warningContainer,
            border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = palette.onWarningContainer,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Not that spot — look closer!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onWarningContainer
                )
            }
        }
    }

    FutureYouPrimaryButton(
        text = if (found >= 3) "NEXT ->" else "FIND ALL 3 MISTAKES ($found/3)",
        onClick = {
            val result = LevelScoring.spotMistake(found, 3, wrongTaps)
            onFinish(result.score, result.metrics)
        },
        enabled = found >= 3,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun MistakeHotspot(
    fixed: Boolean,
    pulse: Float,
    size: Dp,
    description: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    if (fixed) {
        Surface(
            modifier = modifier
                .size(size)
                // Consume taps on an already-fixed hotspot so they are not counted as outside taps.
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = CircleShape,
            color = palette.successContainer.copy(alpha = 0.92f),
            border = BorderStroke(2.dp, palette.success)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = palette.success,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    } else {
        Surface(
            onClick = onClick,
            modifier = modifier
                .size(size)
                .semantics { contentDescription = description },
            shape = CircleShape,
            color = palette.warningContainer.copy(alpha = 0.20f + 0.25f * pulse),
            border = BorderStroke(2.dp, palette.warning.copy(alpha = 0.45f + 0.55f * pulse))
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = palette.onWarningContainer.copy(alpha = 0.70f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Shared small helpers used across mission stage files               */
/* ------------------------------------------------------------------ */

@Composable
internal fun TipCard(text: String, badge: String = "KIVO TIP", modifier: Modifier = Modifier) {
    val palette = FutureYouThemeTokens.colors
    Surface(
        shape = AppShapes.OptionRow,
        color = palette.infoContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, palette.info.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.onInfoContainer
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun MissionUnsupportedStage(level: PlayLevel, onFinish: MissionFinish) {
    val palette = FutureYouThemeTokens.colors
    StageCard(
        containerColor = palette.warningContainer.copy(alpha = 0.65f),
        borderColor = palette.warning.copy(alpha = 0.35f)
    ) {
        SectionLabel("GUIDED PRACTICE FALLBACK", color = palette.onWarningContainer)
        Text(
            text = level.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = level.game.prompt?.takeIf { it.isNotBlank() } ?: level.prompt,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = level.task.instruction.ifBlank { "Practice calmly at your own pace, then continue when ready." },
            style = MaterialTheme.typography.bodySmall,
            color = palette.mutedText
        )
    }
    FutureYouPrimaryButton(
        text = "COMPLETE PRACTICE",
        onClick = {
            val result = LevelScoring.guidedSelfCheck(1, 1, level.unlockAfterScore, "Practice")
            onFinish(result.score, result.metrics)
        },
        modifier = Modifier.fillMaxWidth()
    )
}
