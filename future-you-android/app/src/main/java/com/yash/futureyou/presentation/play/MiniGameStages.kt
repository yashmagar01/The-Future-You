package com.yash.futureyou.presentation.play

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.yash.futureyou.data.play.CameraMode
import com.yash.futureyou.data.play.ChoiceItem
import com.yash.futureyou.data.play.GameKind
import com.yash.futureyou.data.play.OrderItem
import com.yash.futureyou.data.play.PlayLevel
import com.yash.futureyou.data.play.PlayScoring
import com.yash.futureyou.data.play.QuizItem
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.FutureYouSecondaryButton
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

data class UnsupportedFallbackSpec(
    val levelTitle: String,
    val prompt: String,
    val generalInstructions: String,
    val rawGameKind: String,
    val requiresMic: Boolean = false,
    val requiresCamera: Boolean = false
)

sealed interface MiniGameStageRoute {
    data object NativeGame : MiniGameStageRoute
    data class GuidedFallback(val spec: UnsupportedFallbackSpec) : MiniGameStageRoute
}

fun resolveMiniGameStageRoute(level: PlayLevel): MiniGameStageRoute {
    val game = level.game
    if (game.kind != GameKind.UNSUPPORTED) return MiniGameStageRoute.NativeGame
    val primaryPrompt = game.prompt?.takeIf { it.isNotBlank() } ?: level.prompt
    val instructions = buildString {
        append("This challenge mechanic (")
        append(game.rawKind.ifBlank { "unknown" })
        append(") requires a newer version of The Future You. ")
        if (level.task.instruction.isNotBlank()) {
            append(level.task.instruction)
        } else {
            append("Practice the prompt calmly at your own pace, then continue when ready.")
        }
    }
    return MiniGameStageRoute.GuidedFallback(
        UnsupportedFallbackSpec(
            levelTitle = level.title,
            prompt = primaryPrompt,
            generalInstructions = instructions,
            rawGameKind = game.rawKind,
            requiresMic = false,
            requiresCamera = false
        )
    )
}

@Composable
fun MiniGameStageRouter(
    level: PlayLevel,
    onFinish: (Int) -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val game = level.game
    val route = remember(level.id, game.kind, game.rawKind) { resolveMiniGameStageRoute(level) }

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
        if (route is MiniGameStageRoute.NativeGame && game.howToPlay.isNotBlank()) {
            Surface(
                shape = AppShapes.OptionRow,
                color = palette.infoContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, palette.info.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "HOW TO PLAY",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.onInfoContainer
                    )
                    Text(
                        text = game.howToPlay,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        when (game.kind) {
            GameKind.SWIPE_QUIZ -> SwipeQuizStage(
                items = game.quiz,
                enableAudioPrompt = false,
                onFinish = onFinish
            )
            GameKind.LISTENING_QUIZ -> SwipeQuizStage(
                items = game.quiz,
                enableAudioPrompt = true,
                onFinish = onFinish
            )
            GameKind.DRAG_ORDER -> OrderPuzzleStage(
                items = game.order,
                onFinish = onFinish
            )
            GameKind.KARAOKE -> KaraokeStage(
                phrases = game.phrases,
                onFinish = onFinish
            )
            GameKind.BREATHING -> BreathingStage(
                showCamera = game.camera == CameraMode.LIVE,
                challenges = game.challenges,
                onFinish = onFinish
            )
            GameKind.POSTURE_HOLD -> PostureHoldStage(
                challenges = game.challenges,
                onFinish = onFinish
            )
            GameKind.FILLER_HUNT -> FillerHuntStage(
                text = game.fillers.orEmpty(),
                onFinish = onFinish
            )
            GameKind.SAY_THREE_WAYS -> SayThreeWaysStage(
                emotions = game.emotions,
                onFinish = onFinish
            )
            GameKind.PITCH_BUILDER -> PitchBuilderStage(
                choices = game.choices,
                onFinish = onFinish
            )
            GameKind.CURVEBALL -> CurveballStage(
                topics = game.topics,
                onFinish = onFinish
            )
            GameKind.UNSUPPORTED -> UnsupportedGameFallbackStage(
                spec = (route as MiniGameStageRoute.GuidedFallback).spec,
                onFinish = onFinish
            )
        }
    }
}

@Composable
private fun UnsupportedGameFallbackStage(
    spec: UnsupportedFallbackSpec,
    onFinish: (Int) -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
        Surface(
            shape = AppShapes.Card,
            color = palette.warningContainer.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(AppSpacing.md),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "GUIDED PRACTICE FALLBACK",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.onWarningContainer
                )
                Text(
                    text = spec.levelTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = spec.prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = spec.generalInstructions,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText
                )
            }
        }
        FutureYouPrimaryButton(
            text = "Complete guided practice",
            onClick = { onFinish(100) }
        )
    }
}

/* 1 & 7. Swipe Quiz + Listening Quiz (swipe gesture or buttons, 8s timer, 3 hearts, TTS clip) */
@Composable
private fun SwipeQuizStage(
    items: List<QuizItem>,
    enableAudioPrompt: Boolean,
    onFinish: (Int) -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val context = LocalContext.current
    val tts = remember(enableAudioPrompt) {
        if (enableAudioPrompt) PlayTtsSpeaker(context) else null
    }
    DisposableEffect(tts) {
        onDispose { tts?.shutdown() }
    }

    if (items.isEmpty()) {
        FutureYouPrimaryButton(text = "Continue", onClick = { onFinish(100) })
        return
    }

    var index by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<Boolean?>(null) }
    var timedOut by remember { mutableStateOf(false) }
    var streak by remember { mutableIntStateOf(0) }
    var bestStreak by remember { mutableIntStateOf(0) }
    var lives by remember { mutableIntStateOf(PlayScoring.QUIZ_LIVES) }
    var points by remember { mutableIntStateOf(0) }
    var timeLeft by remember { mutableDoubleStateOf(PlayScoring.QUIZ_TIMER_SECONDS) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }

    val item = items[index.coerceIn(0, items.lastIndex)]
    val answered = picked != null || timedOut

    fun commitAnswer(answer: Boolean) {
        if (answered) return
        picked = answer
        dragOffsetX = 0f
        if (answer == item.answer) {
            val nextStreak = streak + 1
            val gained = 10 + min(5, nextStreak - 1) * 2 + if (timeLeft > 4.0) 3 else 0
            correct += 1
            streak = nextStreak
            bestStreak = max(bestStreak, nextStreak)
            points += gained
        } else {
            streak = 0
            lives = max(0, lives - 1)
        }
    }

    LaunchedEffect(index, answered, lives) {
        if (answered || lives <= 0) return@LaunchedEffect
        timeLeft = PlayScoring.QUIZ_TIMER_SECONDS
        dragOffsetX = 0f
        if (enableAudioPrompt) {
            tts?.speak(item.text)
        }
        val startedMs = System.currentTimeMillis()
        while (!answered && timeLeft > 0.0) {
            delay(100L)
            timeLeft = max(0.0, PlayScoring.QUIZ_TIMER_SECONDS - (System.currentTimeMillis() - startedMs) / 1000.0)
        }
        if (!answered && timeLeft <= 0.0 && lives > 0) {
            timedOut = true
            streak = 0
            lives = max(0, lives - 1)
        }
    }

    val confidencePct = ((correct.toFloat() / items.size) * 100f).roundToInt()

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
        // HUD row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Round ${index + 1}/${items.size}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.mutedText
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = if (streak >= 2) palette.warning else palette.mutedText,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${streak}x",
                        style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                        color = if (streak >= 2) palette.warning else palette.mutedText
                    )
                }
                Text(
                    text = "$points pts",
                    style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(PlayScoring.QUIZ_LIVES) { heartIdx ->
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = if (heartIdx < lives) palette.destructive else MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // Confidence meter + timer bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (answered) "Locked" else "${kotlin.math.ceil(timeLeft).toInt()}s — swipe or tap",
                style = MaterialTheme.typography.labelSmall,
                color = if (timeLeft <= 3.0 && !answered) palette.destructive else palette.mutedText
            )
            Text(
                text = "Confidence $confidencePct%",
                style = NumericTextStyles.Caption,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(AppShapes.Pill)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((timeLeft / PlayScoring.QUIZ_TIMER_SECONDS).toFloat().coerceIn(0f, 1f))
                    .height(7.dp)
                    .clip(AppShapes.Pill)
                    .background(if (timeLeft <= 3.0) palette.destructive else MaterialTheme.colorScheme.primary)
            )
        }

        // Swipeable statement card
        val swipeBorder = when {
            dragOffsetX > 40f -> palette.success
            dragOffsetX < -40f -> palette.destructive
            answered && picked == item.answer -> palette.success
            answered -> palette.warning
            else -> MaterialTheme.colorScheme.outlineVariant
        }

        Surface(
            shape = AppShapes.CardHero,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, swipeBorder),
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
                .graphicsLayer {
                    rotationZ = (dragOffsetX / 30f).coerceIn(-10f, 10f)
                }
                .pointerInput(index, answered) {
                    if (answered) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                dragOffsetX > 120f -> commitAnswer(true)
                                dragOffsetX < -120f -> commitAnswer(false)
                                else -> dragOffsetX = 0f
                            }
                        },
                        onDragCancel = { dragOffsetX = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            dragOffsetX += dragAmount
                        }
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
            ) {
                if (enableAudioPrompt) {
                    Surface(
                        shape = AppShapes.Pill,
                        color = palette.brandPrimarySoft,
                        modifier = Modifier
                            .clip(AppShapes.Pill)
                            .clickable { tts?.speak(item.text) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = "Replay clip",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Listen again",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Text(
                    text = item.text,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                if (!answered && abs(dragOffsetX) > 36f) {
                    StatusChip(
                        label = if (dragOffsetX > 0) "Power move" else "Trap",
                        containerColor = if (dragOffsetX > 0) palette.successContainer else palette.destructiveContainer,
                        contentColor = if (dragOffsetX > 0) palette.onSuccessContainer else palette.destructive
                    )
                }
            }
        }

        if (!answered) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                Surface(
                    shape = AppShapes.OptionRow,
                    color = palette.destructiveContainer,
                    border = BorderStroke(1.dp, palette.destructive.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(AppShapes.OptionRow)
                        .clickable { commitAnswer(false) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = palette.destructive)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Trap",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.destructive
                        )
                    }
                }
                Surface(
                    shape = AppShapes.OptionRow,
                    color = palette.success,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(AppShapes.OptionRow)
                        .clickable { commitAnswer(true) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Power move",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        } else {
            val hit = !timedOut && picked == item.answer
            Surface(
                shape = AppShapes.OptionRow,
                color = if (hit) palette.successContainer else palette.warningContainer,
                border = BorderStroke(
                    1.dp,
                    if (hit) palette.success.copy(alpha = 0.4f) else palette.warning.copy(alpha = 0.4f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = when {
                            timedOut -> "Time's up — here's the trick"
                            hit -> "Nice read!"
                            else -> "Close — here's the trick"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (hit) palette.onSuccessContainer else palette.onWarningContainer
                    )
                    Text(
                        text = item.explain,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        val isFinal = index + 1 >= items.size || (lives <= 0 && answered)
        FutureYouPrimaryButton(
            text = if (isFinal) "See your score" else "Next card",
            enabled = answered,
            onClick = {
                if (isFinal) {
                    onFinish(PlayScoring.computeQuizScore(correct, items.size, bestStreak, points))
                } else {
                    index += 1
                    picked = null
                    timedOut = false
                    dragOffsetX = 0f
                }
            }
        )
    }
}

/* 2. Tap-to-order puzzle */
@Composable
private fun OrderPuzzleStage(
    items: List<OrderItem>,
    onFinish: (Int) -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val correctIds = remember(items) { items.map { it.id } }
    val shuffled = remember(items) { items.shuffled(Random(System.currentTimeMillis())) }
    val picked = remember(items) { mutableStateListOf<String>() }
    var checked by remember(items) { mutableStateOf(false) }
    var finalScore by remember(items) { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
        Text(
            text = "Tap the cards in the right order.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.mutedText,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        shuffled.forEach { item ->
            val pos = picked.indexOf(item.id)
            val isPicked = pos >= 0
            val isCorrectPos = checked && isPicked && correctIds.getOrNull(pos) == item.id

            Surface(
                shape = AppShapes.OptionRow,
                color = when {
                    checked && isCorrectPos -> palette.successContainer
                    checked && isPicked -> palette.destructiveContainer
                    isPicked -> palette.selectedCardFill
                    else -> MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    width = if (isPicked) 1.5.dp else 1.dp,
                    color = when {
                        checked && isCorrectPos -> palette.success
                        checked && isPicked -> palette.destructive
                        isPicked -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AppShapes.OptionRow)
                    .clickable(enabled = !checked) {
                        if (isPicked) picked.remove(item.id) else picked.add(item.id)
                    }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .background(
                                if (isPicked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isPicked) "${pos + 1}" else "·",
                            style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                            color = if (isPicked) MaterialTheme.colorScheme.onPrimary else palette.mutedText
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = item.hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedText
                        )
                    }
                }
            }
        }

        if (checked) {
            Text(
                text = if (finalScore == 100) "Perfect order!" else "$finalScore% in order — correct sequence: ${items.joinToString(" → ") { it.label }}",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (finalScore == 100) palette.success else palette.warning,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            if (!checked && picked.isNotEmpty()) {
                FutureYouSecondaryButton(
                    text = "Reset",
                    leadingIcon = Icons.Rounded.Refresh,
                    onClick = { picked.clear() },
                    modifier = Modifier.weight(0.45f)
                )
            }
            if (!checked) {
                FutureYouPrimaryButton(
                    text = "Check order",
                    enabled = picked.size == items.size,
                    onClick = {
                        val hits = picked.indices.count { i -> picked[i] == correctIds.getOrNull(i) }
                        finalScore = PlayScoring.clampScore((hits.toDouble() / max(1, items.size)) * 100.0)
                        checked = true
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {
                FutureYouPrimaryButton(
                    text = "Continue",
                    onClick = { onFinish(finalScore) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/* 3. Karaoke reading (6 full seconds per line!) */
@Composable
private fun KaraokeStage(
    phrases: List<String>,
    onFinish: (Int) -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    if (phrases.isEmpty()) {
        FutureYouPrimaryButton(text = "Continue", onClick = { onFinish(100) })
        return
    }

    var index by remember { mutableIntStateOf(0) }
    var lives by remember { mutableIntStateOf(3) }
    var secondsLeft by remember { mutableIntStateOf(6) }
    val nailed = remember { mutableStateListOf<Boolean>() }
    val done = index >= phrases.size

    LaunchedEffect(index) {
        if (index >= phrases.size) return@LaunchedEffect
        secondsLeft = 6
        repeat(6) {
            delay(1000L)
            secondsLeft = max(0, secondsLeft - 1)
        }
        nailed.add(false)
        lives = max(0, lives - 1)
        index += 1
    }

    val progress = index.toFloat() / phrases.size
    val nailedCount = nailed.count { it }

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusChip(
                label = "Clear the lines",
                containerColor = palette.successContainer,
                contentColor = palette.onSuccessContainer
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(3) { h ->
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = if (h < lives) palette.destructive else MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Text(
                    text = "$index/${phrases.size}",
                    style = NumericTextStyles.Caption,
                    color = palette.mutedText
                )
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
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .height(8.dp)
                    .clip(AppShapes.Pill)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }

        phrases.forEachIndexed { i, line ->
            val isCurrent = i == index
            val isDone = i < index
            val wasNailed = nailed.getOrNull(i) == true

            Surface(
                shape = AppShapes.OptionRow,
                color = when {
                    isCurrent -> palette.selectedCardFill
                    isDone && wasNailed -> palette.successContainer.copy(alpha = 0.55f)
                    isDone -> palette.destructiveContainer.copy(alpha = 0.55f)
                    else -> MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    width = if (isCurrent) 2.dp else 1.dp,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (isDone) 0.78f else 1f)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .background(
                                when {
                                    isCurrent -> MaterialTheme.colorScheme.primary
                                    isDone && wasNailed -> palette.success
                                    isDone -> palette.destructive
                                    else -> MaterialTheme.colorScheme.surfaceContainer
                                },
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isDone) (if (wasNailed) "✓" else "✕") else "${i + 1}",
                            style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                            color = if (isCurrent || isDone) Color.White else palette.mutedText
                        )
                    }
                    Text(
                        text = line,
                        style = if (isCurrent) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (isCurrent) {
                        Text(
                            text = "${secondsLeft}s",
                            style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                            color = if (secondsLeft <= 2) palette.destructive else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        FutureYouPrimaryButton(
            text = if (done) "Boss cleared! Continue" else "Nailed it — next line",
            onClick = {
                if (done) {
                    onFinish(PlayScoring.clampScore((nailedCount.toDouble() / phrases.size) * 100.0))
                } else {
                    nailed.add(true)
                    index += 1
                }
            }
        )
    }
}

/* 4. Breathing game with live CameraX mirror */
@Composable
private fun BreathingStage(
    showCamera: Boolean,
    challenges: List<String>,
    onFinish: (Int) -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val camLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPermission = granted
    }
    LaunchedEffect(showCamera) {
        if (showCamera && !hasCameraPermission) {
            camLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val steps = remember {
        listOf(
            Triple("Breathe in", 4, 1.18f),
            Triple("Breathe out", 6, 0.80f),
            Triple("Breathe in", 4, 1.18f),
            Triple("Breathe out", 6, 0.80f)
        )
    }
    val cumulative = remember { listOf(4.0, 10.0, 14.0, 20.0) }
    val total = 20.0

    var elapsed by remember { mutableDoubleStateOf(0.0) }
    var tipIndex by remember { mutableIntStateOf(0) }
    val hitSteps = remember { mutableStateListOf(false, false, false, false) }
    var lastHitLabel by remember { mutableStateOf<String?>(null) }
    var combo by remember { mutableIntStateOf(0) }
    var bestCombo by remember { mutableIntStateOf(0) }
    val done = elapsed >= total

    LaunchedEffect(done) {
        if (done) return@LaunchedEffect
        val startedMs = System.currentTimeMillis()
        while (elapsed < total) {
            delay(100L)
            elapsed = min(total, (System.currentTimeMillis() - startedMs) / 1000.0)
        }
    }
    LaunchedEffect(done) {
        if (done) return@LaunchedEffect
        while (!done) {
            delay(2600L)
            tipIndex += 1
        }
    }

    val stepIdx = cumulative.indexOfFirst { elapsed < it }.let { if (it < 0) 3 else it }
    val current = steps[stepIdx]
    val stepStart = if (stepIdx == 0) 0.0 else cumulative[stepIdx - 1]
    val stepElapsed = elapsed - stepStart
    val remaining = max(0, kotlin.math.ceil(current.second - stepElapsed).toInt())
    val hits = hitSteps.count { it }
    val calmMeter = ((elapsed / total) * 60 + (hits / 4.0) * 40).roundToInt()
    val score = PlayScoring.computeBreathingScore(hits, bestCombo)
    val animatedScale by animateFloatAsState(
        targetValue = if (done) 1f else current.third,
        animationSpec = tween(durationMillis = current.second * 1000),
        label = "breath_circle"
    )
    val tipText = if (challenges.isNotEmpty()) {
        challenges[tipIndex % challenges.size]
    } else {
        "Sit tall, relax your shoulders, keep your chin level."
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
    ) {
        if (showCamera) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(AppShapes.Card)
                    .background(Color(0xFF0F171A))
            ) {
                if (hasCameraPermission && cameraError == null) {
                    PlayCameraPreview(
                        enableVideoCapture = false,
                        modifier = Modifier.fillMaxSize(),
                        onCameraError = { cameraError = it }
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(AppSpacing.md),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.VideocamOff, contentDescription = null, tint = Color.LightGray)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = cameraError ?: "Camera mirror optional — follow the breathing circle below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.LightGray,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                        .padding(10.dp)
                ) {
                    Column {
                        Text(
                            text = "LIVE MIRROR (no pose tracking)",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = Color(0xFF7BE8CC)
                        )
                        Text(
                            text = tipText,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                    }
                }
            }
        }

        Text(
            text = if (done) "Calm meter $calmMeter% · $hits/4 beats synced" else "${current.first} · ${remaining}s left",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        Box(
            modifier = Modifier
                .size(152.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .graphicsLayer {
                        scaleX = animatedScale
                        scaleY = animatedScale
                    }
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xFF2EB89A), Color(0xFF117E66))))
                    .clickable(enabled = !done) {
                        if (!hitSteps[stepIdx]) {
                            hitSteps[stepIdx] = true
                            combo += 1
                            bestCombo = max(bestCombo, combo)
                            lastHitLabel = if (stepElapsed <= 2.2) "Perfect sync!" else "Synced!"
                        } else {
                            lastHitLabel = "Synced!"
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Air, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                    Text(
                        text = if (done) "CALM" else "TAP BEAT",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }

        lastHitLabel?.let { label ->
            StatusChip(
                label = label,
                containerColor = palette.successContainer,
                contentColor = palette.onSuccessContainer
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            steps.indices.forEach { i ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .background(
                                when {
                                    hitSteps[i] -> palette.success
                                    i == stepIdx && !done -> palette.brandPrimarySoft
                                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                CircleShape
                            )
                            .border(
                                1.5.dp,
                                if (hitSteps[i] || (i == stepIdx && !done)) palette.success else MaterialTheme.colorScheme.outlineVariant,
                                CircleShape
                            )
                    )
                    Text(
                        text = if (i % 2 == 0) "IN" else "OUT",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = palette.mutedText
                    )
                }
            }
        }

        FutureYouPrimaryButton(
            text = if (done) "Claim calm power ($score pts)" else "Breathe with the circle…",
            enabled = done,
            onClick = { onFinish(score) }
        )
    }
}

/* 5. Live Posture Hold (4 × 8s checkpoints + honest camera mirror) */
@Composable
private fun PostureHoldStage(
    challenges: List<String>,
    onFinish: (Int) -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val context = LocalContext.current
    val cues = remember(challenges) {
        challenges.ifEmpty { listOf("Sit tall", "Shoulders relaxed", "Chin level", "Feet planted") }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val camLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPermission = granted
    }
    LaunchedEffect(Unit) {
        if (!hasCameraPermission) camLauncher.launch(Manifest.permission.CAMERA)
    }

    var active by remember { mutableIntStateOf(0) }
    var progressSec by remember { mutableDoubleStateOf(0.0) }
    var holding by remember { mutableStateOf(false) }
    val doneIndices = remember { mutableStateListOf<Int>() }
    val finishedAll = doneIndices.size >= cues.size
    val checkpointDuration = 8.0

    LaunchedEffect(holding, active, finishedAll) {
        if (!holding || finishedAll) return@LaunchedEffect
        val startOffset = progressSec
        val startedMs = System.currentTimeMillis()
        while (holding && !finishedAll) {
            delay(100L)
            val next = min(checkpointDuration, startOffset + (System.currentTimeMillis() - startedMs) / 1000.0)
            progressSec = next
            if (next >= checkpointDuration) {
                holding = false
                if (!doneIndices.contains(active)) doneIndices.add(active)
                progressSec = 0.0
                if (active + 1 < cues.size) active += 1
                break
            }
        }
    }

    val score = PlayScoring.clampScore((doneIndices.size.toDouble() / cues.size) * 100.0)

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(AppShapes.Card)
                .background(Color(0xFF0F171A))
        ) {
            if (hasCameraPermission && cameraError == null) {
                PlayCameraPreview(
                    enableVideoCapture = false,
                    modifier = Modifier.fillMaxSize(),
                    onCameraError = { cameraError = it }
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().padding(AppSpacing.md),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.VideocamOff, contentDescription = null, tint = Color.LightGray)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = cameraError ?: "No camera — hold each posture cue with the timer below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                    .padding(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text(
                                text = "Self-check mirror (no automated pose score)",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = Color.White
                            )
                        }
                        Text(
                            text = "${"%.1f".format(progressSec)}s / 8s",
                            style = NumericTextStyles.Caption,
                            color = Color.White
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(AppShapes.Pill)
                            .background(Color.White.copy(alpha = 0.25f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((progressSec / checkpointDuration).toFloat().coerceIn(0f, 1f))
                                .height(6.dp)
                                .clip(AppShapes.Pill)
                                .background(Color(0xFF2EB89A))
                        )
                    }
                }
            }
        }

        cues.forEachIndexed { idx, cue ->
            val isDone = doneIndices.contains(idx)
            val isCurrent = idx == active && !finishedAll
            Surface(
                shape = AppShapes.OptionRow,
                color = when {
                    isDone -> palette.successContainer
                    isCurrent -> palette.selectedCardFill
                    else -> MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    1.dp,
                    if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isDone) "✓" else "${idx + 1}",
                        style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                        color = if (isDone || isCurrent) MaterialTheme.colorScheme.primary else palette.mutedText
                    )
                    Text(
                        text = cue,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (!finishedAll) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                FutureYouPrimaryButton(
                    text = when {
                        holding -> "Pause checkpoint"
                        progressSec > 0.0 -> "Resume checkpoint ${active + 1}"
                        else -> "Start checkpoint ${active + 1}"
                    },
                    onClick = { holding = !holding },
                    modifier = Modifier.weight(1f)
                )
                FutureYouSecondaryButton(
                    text = "Finish ($score)",
                    enabled = doneIndices.isNotEmpty(),
                    onClick = {
                        holding = false
                        onFinish(score)
                    },
                    modifier = Modifier.weight(0.55f)
                )
            }
        } else {
            FutureYouPrimaryButton(
                text = "All ${cues.size} checkpoints done — continue",
                onClick = { onFinish(100) }
            )
        }
    }
}

/* 6. Filler Hunt (20s countdown, exact filler word set) */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FillerHuntStage(
    text: String,
    onFinish: (Int) -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val words = remember(text) { text.split(Regex("\\s+")).filter { it.isNotBlank() } }
    val fillerIndexes = remember(words) {
        words.mapIndexedNotNull { idx, word ->
            val clean = word.replace(Regex("[^a-zA-Z]"), "").lowercase()
            if (clean in PlayScoring.FILLER_WORDS) idx else null
        }.toSet()
    }
    val tapped = remember { mutableStateMapOf<Int, Boolean>() }
    var secondsLeft by remember { mutableIntStateOf(20) }
    var finished by remember { mutableStateOf(false) }

    fun finishHunt() {
        if (finished) return
        finished = true
        val found = fillerIndexes.count { tapped[it] == true }
        val wrong = tapped.entries.count { (idx, hit) -> hit && idx !in fillerIndexes }
        onFinish(PlayScoring.computeFillerHuntScore(found, fillerIndexes.size, wrong))
    }

    LaunchedEffect(finished) {
        if (finished) return@LaunchedEffect
        while (secondsLeft > 0 && !finished) {
            delay(1000L)
            secondsLeft -= 1
        }
        if (!finished) finishHunt()
    }

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tap every filler word",
                style = MaterialTheme.typography.labelMedium,
                color = palette.mutedText
            )
            Text(
                text = "${secondsLeft}s left",
                style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                color = if (secondsLeft <= 5) palette.destructive else MaterialTheme.colorScheme.primary
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(AppShapes.Pill)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((secondsLeft / 20f).coerceIn(0f, 1f))
                    .height(7.dp)
                    .clip(AppShapes.Pill)
                    .background(if (secondsLeft <= 5) palette.destructive else MaterialTheme.colorScheme.primary)
            )
        }

        Surface(
            shape = AppShapes.Card,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            FlowRow(
                modifier = Modifier.padding(AppSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                words.forEachIndexed { idx, word ->
                    val isTapped = tapped[idx] == true
                    val isFiller = idx in fillerIndexes
                    Surface(
                        shape = AppShapes.Badge,
                        color = when {
                            isTapped && isFiller -> palette.success
                            isTapped -> palette.destructive
                            else -> MaterialTheme.colorScheme.surfaceContainer
                        },
                        modifier = Modifier
                            .clip(AppShapes.Badge)
                            .clickable(enabled = !finished) { tapped[idx] = true }
                    ) {
                        Text(
                            text = word,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = if (isTapped) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = "Tap um, uh, like, basically, so, you, know…",
            style = MaterialTheme.typography.bodySmall,
            color = palette.mutedText,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        FutureYouPrimaryButton(
            text = if (finished) "Scored" else "I found them all",
            enabled = !finished,
            onClick = { finishHunt() }
        )
    }
}

/* 8. Say Three Ways */
@Composable
private fun SayThreeWaysStage(
    emotions: List<String>,
    onFinish: (Int) -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val done = remember { mutableStateListOf<String>() }

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
        Surface(
            shape = AppShapes.Card,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(AppSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "THE LINE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.mutedText
                )
                Text(
                    text = "“I’m fine, thanks for asking.”",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Self-practice drill — pitch & tone scoring is not measured on-device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText,
                    textAlign = TextAlign.Center
                )
            }
        }

        emotions.forEach { emotion ->
            val isDone = done.contains(emotion)
            Surface(
                shape = AppShapes.OptionRow,
                color = if (isDone) palette.successContainer else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (isDone) 1.5.dp else 1.dp,
                    color = if (isDone) palette.success else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AppShapes.OptionRow)
                    .clickable { if (!isDone) done.add(emotion) }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Say it $emotion",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isDone) "✓ said it" else "Tap when done",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDone) palette.onSuccessContainer else palette.mutedText
                    )
                }
            }
        }

        FutureYouPrimaryButton(
            text = if (done.size < emotions.size) "${done.size}/${emotions.size} versions done" else "All three — continue",
            enabled = done.size >= emotions.size,
            onClick = { onFinish(100) }
        )
    }
}

/* 9. Pitch Builder (pick the strongest real-life line) */
@Composable
private fun PitchBuilderStage(
    choices: List<ChoiceItem>,
    onFinish: (Int) -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    var picked by remember { mutableStateOf<Int?>(null) }
    val correctIndex = choices.indexOfFirst { it.correct }
    val isCorrect = picked != null && picked == correctIndex

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
        Text(
            text = "Which line would actually work in real life? Choose the strongest one.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.mutedText,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        choices.forEachIndexed { idx, choice ->
            val selected = picked == idx
            val showCorrect = picked != null && idx == correctIndex
            val showWrong = selected && !isCorrect

            Surface(
                shape = AppShapes.OptionRow,
                color = when {
                    showCorrect -> palette.successContainer
                    showWrong -> palette.destructiveContainer
                    else -> MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    width = if (showCorrect || showWrong) 1.5.dp else 1.dp,
                    color = when {
                        showCorrect -> palette.success
                        showWrong -> palette.destructive
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AppShapes.OptionRow)
                    .clickable(enabled = picked == null) { picked = idx }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .background(
                                when {
                                    showCorrect -> palette.success
                                    showWrong -> palette.destructive
                                    else -> MaterialTheme.colorScheme.surfaceContainer
                                },
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                showCorrect -> "✓"
                                showWrong -> "✕"
                                else -> "${('A' + idx)}"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (showCorrect || showWrong) Color.White else palette.mutedText
                        )
                    }
                    Text(
                        text = choice.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (picked != null) {
            Surface(
                shape = AppShapes.OptionRow,
                color = if (isCorrect) palette.successContainer else palette.warningContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = if (isCorrect) "Power move! +100 pts" else "Good try — the best line is marked green.",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isCorrect) palette.onSuccessContainer else palette.onWarningContainer
                    )
                    Text(
                        text = if (isCorrect) "That one is clear, warm, and real." else "Warm and specific always beats generic or braggy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        FutureYouPrimaryButton(
            text = if (isCorrect) "Lock it in" else "Learn & continue",
            enabled = picked != null,
            onClick = { onFinish(if (isCorrect) 100 else 55) }
        )
    }
}

/* 10. Curveball Roulette (animated spin + 5-second countdown) */
@Composable
private fun CurveballStage(
    topics: List<String>,
    onFinish: (Int) -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    var spinning by remember { mutableStateOf(false) }
    var topic by remember { mutableStateOf<String?>(null) }
    var countdown by remember { mutableStateOf<Int?>(null) }
    var ready by remember { mutableStateOf(false) }
    var spinTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(spinTrigger) {
        if (spinTrigger == 0 || topics.isEmpty()) return@LaunchedEffect
        spinning = true
        ready = false
        countdown = null
        repeat(16) {
            topic = topics.random()
            delay(95L)
        }
        topic = topics.random()
        spinning = false
        for (sec in 5 downTo 1) {
            countdown = sec
            delay(1000L)
        }
        countdown = 0
        ready = true
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
    ) {
        Surface(
            shape = AppShapes.CardHero,
            color = palette.selectedCardFill,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "YOUR CURVEBALL",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = topic ?: "Spin to get a surprise topic",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                if (countdown != null && countdown!! > 0) {
                    Text(
                        text = "$countdown",
                        style = NumericTextStyles.HeroScore,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (ready) {
                    StatusChip(
                        label = "Time! Answer out loud now.",
                        containerColor = palette.successContainer,
                        contentColor = palette.onSuccessContainer
                    )
                }
            }
        }

        if (!ready) {
            FutureYouPrimaryButton(
                text = when {
                    spinning -> "Spinning…"
                    countdown != null -> "Get ready…"
                    else -> "Spin the wheel"
                },
                enabled = !spinning && countdown == null,
                onClick = { spinTrigger += 1 }
            )
        } else {
            FutureYouPrimaryButton(
                text = "I answered — continue",
                leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                onClick = { onFinish(90) }
            )
        }
    }
}
