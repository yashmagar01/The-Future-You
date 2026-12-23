package com.yash.futureyou.presentation.learn

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.data.learn.FlashLessonsData
import com.yash.futureyou.data.learn.LessonCard
import com.yash.futureyou.presentation.components.AnimatedBackground
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.FutureYouIconButton
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.FutureYouSecondaryButton
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.viewmodel.LearnViewModel
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun LessonPlayerScreen(
    lessonId: String,
    onBack: () -> Unit,
    onPracticeInPlay: (String) -> Unit,
    viewModel: LearnViewModel = hiltViewModel()
) {
    val palette = FutureYouThemeTokens.colors
    val lesson = remember(lessonId) { FlashLessonsData.findById(lessonId) }
    val progressMap by viewModel.progressMap.collectAsStateWithLifecycle()

    if (lesson == null) {
        AnimatedBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(AppSpacing.lg),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Lesson not found.", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(AppSpacing.md))
                FutureYouPrimaryButton(text = "Back to Learn", onClick = onBack)
            }
        }
        return
    }

    val savedProgress = progressMap[lesson.id]
    val totalCards = lesson.cards.size
    var initialized by remember(lesson.id) { mutableStateOf(false) }
    var index by remember(lesson.id) { mutableIntStateOf(0) }
    var direction by remember(lesson.id) { mutableIntStateOf(1) }
    var completedNow by remember(lesson.id) { mutableStateOf(false) }
    var showRestartConfirm by remember(lesson.id) { mutableStateOf(false) }
    val tryItDoneMap = remember(lesson.id) { mutableStateMapOf<Int, Boolean>() }

    LaunchedEffect(lesson.id, savedProgress?.currentCardIndex, savedProgress?.done) {
        if (!initialized && savedProgress != null) {
            if (!savedProgress.done && savedProgress.currentCardIndex in 0 until totalCards) {
                index = savedProgress.currentCardIndex
            }
            initialized = true
        }
    }

    val isDone = completedNow || savedProgress?.done == true
    val card = lesson.cards[index.coerceIn(0, totalCards - 1)]
    val targetFraction = (index + 1f) / totalCards.coerceAtLeast(1)
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(stiffness = 140f, dampingRatio = 0.85f),
        label = "lesson_card_progress"
    )

    val moveTo: (Int) -> Unit = { nextIndex ->
        val safe = nextIndex.coerceIn(0, totalCards - 1)
        direction = if (safe >= index) 1 else -1
        index = safe
        if (!isDone) {
            viewModel.saveCardPosition(lesson.id, safe)
        }
    }

    AnimatedBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.smPlus),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FutureYouIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Learn",
                    onClick = onBack,
                    size = 42.dp
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = AppSpacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = lesson.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                    Text(
                        text = "Card ${index + 1} of $totalCards",
                        style = NumericTextStyles.Caption,
                        color = palette.mutedText
                    )
                }
                FutureYouIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Restart lesson",
                    onClick = {
                        if (index > 0) showRestartConfirm = true else moveTo(0)
                    },
                    size = 42.dp
                )
            }

            // Animated Progress Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(AppShapes.Pill)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                        .height(8.dp)
                        .clip(AppShapes.Pill)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }

            // Main Card Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = index,
                    transitionSpec = {
                        val enter = slideInHorizontally(tween(240)) { it / 4 * direction } + fadeIn(tween(220))
                        val exit = slideOutHorizontally(tween(220)) { -it / 4 * direction } + fadeOut(tween(180))
                        enter togetherWith exit
                    },
                    label = "lesson_card_slide"
                ) { cardIndex ->
                    val currentCard = lesson.cards[cardIndex]
                    Box(modifier = Modifier.fillMaxWidth()) {
                        AnimatedCard(
                            shape = AppShapes.CardHero,
                            containerColor = MaterialTheme.colorScheme.surface,
                            borderColor = if (currentCard is LessonCard.Recap) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 280.dp)
                                        .padding(AppSpacing.lg),
                                    verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                                ) {
                                    StatusChip(
                                        label = currentCard.kindLabel,
                                        containerColor = when (currentCard) {
                                            is LessonCard.Hook -> palette.warningContainer
                                            is LessonCard.Recap -> palette.successContainer
                                            is LessonCard.Quiz -> palette.infoContainer
                                            else -> palette.brandPrimarySoft
                                        },
                                        contentColor = when (currentCard) {
                                            is LessonCard.Hook -> palette.onWarningContainer
                                            is LessonCard.Recap -> palette.onSuccessContainer
                                            is LessonCard.Quiz -> palette.onInfoContainer
                                            else -> MaterialTheme.colorScheme.primary
                                        }
                                    )

                                    when (currentCard) {
                                        is LessonCard.Hook -> {
                                            Text(
                                                text = currentCard.text,
                                                style = MaterialTheme.typography.headlineMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        is LessonCard.Concept -> {
                                            Text(
                                                text = currentCard.text,
                                                style = MaterialTheme.typography.headlineSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        is LessonCard.Flip -> {
                                            FlipLessonCardContent(
                                                question = currentCard.question,
                                                answer = currentCard.answer
                                            )
                                        }
                                        is LessonCard.SayThis -> {
                                            SayThisCardContent(
                                                dont = currentCard.dont,
                                                say = currentCard.say
                                            )
                                        }
                                        is LessonCard.Quiz -> {
                                            QuizLessonCardContent(
                                                key = "${lesson.id}_$cardIndex",
                                                question = currentCard.question,
                                                options = currentCard.options,
                                                answerIndex = currentCard.answerIndex
                                            )
                                        }
                                        is LessonCard.TryIt -> {
                                            val done = tryItDoneMap[cardIndex] == true
                                            Text(
                                                text = currentCard.task,
                                                style = MaterialTheme.typography.headlineSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Surface(
                                                shape = AppShapes.Pill,
                                                color = if (done) palette.successContainer else palette.brandPrimarySoft,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (done) palette.success else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                                ),
                                                modifier = Modifier
                                                    .clip(AppShapes.Pill)
                                                    .clickable { tryItDoneMap[cardIndex] = !done }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.CheckCircle,
                                                        contentDescription = null,
                                                        tint = if (done) palette.success else MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = if (done) "Completed this practice" else "Mark as tried",
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                        color = if (done) palette.onSuccessContainer else MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                        is LessonCard.Recap -> {
                                            Text(
                                                text = currentCard.text,
                                                style = MaterialTheme.typography.headlineSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(Modifier.height(AppSpacing.xs))
                                            if (isDone) {
                                                StatusChip(
                                                    label = "Lesson completed",
                                                    containerColor = palette.successContainer,
                                                    contentColor = palette.onSuccessContainer
                                                )
                                            } else {
                                                FutureYouPrimaryButton(
                                                    text = "Complete lesson",
                                                    leadingIcon = Icons.Rounded.CheckCircle,
                                                    onClick = {
                                                        completedNow = true
                                                        viewModel.completeLesson(lesson.id)
                                                    }
                                                )
                                            }
                                            FutureYouSecondaryButton(
                                                text = "Practice this in Play Mode (Lv ${lesson.playLevelNumber})",
                                                leadingIcon = Icons.Rounded.PlayArrow,
                                                onClick = {
                                                    if (!isDone) {
                                                        completedNow = true
                                                        viewModel.completeLesson(lesson.id)
                                                    }
                                                    onPracticeInPlay(lesson.playLevelId)
                                                }
                                            )
                                        }
                                        is LessonCard.Unsupported -> {
                                            Text(
                                                text = currentCard.fallbackText,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                if (currentCard is LessonCard.Recap) {
                                    ConfettiOverlay(
                                        modifier = Modifier.matchParentSize(),
                                        triggerKey = cardIndex
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Navigation Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
            ) {
                FutureYouSecondaryButton(
                    text = "Back",
                    enabled = index > 0,
                    onClick = { moveTo(index - 1) },
                    modifier = Modifier.weight(1f)
                )
                if (index < totalCards - 1) {
                    FutureYouPrimaryButton(
                        text = "Next",
                        onClick = { moveTo(index + 1) },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    FutureYouPrimaryButton(
                        text = if (isDone) "Back to Learn" else "Finish",
                        onClick = {
                            if (!isDone) {
                                completedNow = true
                                viewModel.completeLesson(lesson.id)
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showRestartConfirm) {
        AlertDialog(
            onDismissRequest = { showRestartConfirm = false },
            title = { Text("Restart this lesson?") },
            text = { Text("You'll go back to Card 1 of $totalCards. Completed lessons will stay marked as done.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestartConfirm = false
                        moveTo(0)
                    }
                ) {
                    Text("Restart", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestartConfirm = false }) {
                    Text("Keep going")
                }
            }
        )
    }
}

@Composable
private fun FlipLessonCardContent(
    question: String,
    answer: String
) {
    val palette = FutureYouThemeTokens.colors
    var flipped by remember(question) { mutableStateOf(false) }
    val density = LocalDensity.current.density
    val rotationY by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "flip_rotation"
    )

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
        Surface(
            shape = AppShapes.Card,
            color = if (rotationY <= 90f) palette.selectedCardFill else palette.successContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 150.dp)
                .graphicsLayer {
                    this.rotationY = rotationY
                    cameraDistance = 12f * density
                }
                .clip(AppShapes.Card)
                .clickable { flipped = !flipped }
                .semantics {
                    contentDescription = if (flipped) "Answer shown. Tap to show question." else "Question shown. Tap to flip for answer."
                }
        ) {
            Box(
                modifier = Modifier
                    .padding(AppSpacing.md)
                    .graphicsLayer {
                        if (rotationY > 90f) this.rotationY = 180f
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                if (rotationY <= 90f) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "QUESTION",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = question,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "ANSWER",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.onSuccessContainer
                        )
                        Text(
                            text = answer,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.onSuccessContainer
                        )
                    }
                }
            }
        }

        FutureYouSecondaryButton(
            text = if (flipped) "Show question" else "Flip to see answer",
            leadingIcon = Icons.Rounded.Flip,
            onClick = { flipped = !flipped },
            height = 44.dp
        )
    }
}

@Composable
private fun SayThisCardContent(
    dont: String,
    say: String
) {
    val palette = FutureYouThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
        Surface(
            shape = AppShapes.OptionRow,
            color = palette.destructiveContainer,
            border = BorderStroke(1.dp, palette.destructive.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(AppSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = palette.destructive,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Don't say",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.destructive
                    )
                    Text(
                        text = dont,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Surface(
            shape = AppShapes.OptionRow,
            color = palette.successContainer,
            border = BorderStroke(1.dp, palette.success.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(AppSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = palette.success,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Say this",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.onSuccessContainer
                    )
                    Text(
                        text = say,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun QuizLessonCardContent(
    key: String,
    question: String,
    options: List<String>,
    answerIndex: Int
) {
    val palette = FutureYouThemeTokens.colors
    var picked by remember(key) { mutableStateOf<Int?>(null) }
    val shakeOffset = remember(key) { Animatable(0f) }

    LaunchedEffect(picked) {
        if (picked != null && picked != answerIndex) {
            listOf(-14f, 14f, -10f, 10f, -6f, 6f, 0f).forEach { target ->
                shakeOffset.animateTo(target, tween(45))
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
        Text(
            text = question,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        options.forEachIndexed { idx, option ->
            val isSelected = picked == idx
            val isCorrectOption = idx == answerIndex
            val showCorrect = picked != null && isCorrectOption
            val showWrong = isSelected && !isCorrectOption
            val scale by animateFloatAsState(
                targetValue = if (isSelected && isCorrectOption) 1.03f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "quiz_opt_scale"
            )

            Surface(
                shape = AppShapes.OptionRow,
                color = when {
                    showCorrect -> palette.successContainer
                    showWrong -> palette.destructiveContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerLow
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
                    .offset {
                        IntOffset(if (showWrong) shakeOffset.value.roundToInt() else 0, 0)
                    }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(AppShapes.OptionRow)
                    .clickable(enabled = picked == null) {
                        if (picked == null) picked = idx
                    }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${('A' + idx)}.",
                        style = MaterialTheme.typography.labelLarge,
                        color = when {
                            showCorrect -> palette.onSuccessContainer
                            showWrong -> palette.destructive
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                    Text(
                        text = option,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (picked != null) {
            val hit = picked == answerIndex
            Surface(
                shape = AppShapes.OptionRow,
                color = if (hit) palette.successContainer else palette.warningContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (hit) {
                        "Correct!"
                    } else {
                        "Not quite. Right answer: ${options.getOrElse(answerIndex) { "" }}"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (hit) palette.onSuccessContainer else palette.onWarningContainer,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun ConfettiOverlay(
    modifier: Modifier = Modifier,
    triggerKey: Int
) {
    val progress = remember(triggerKey) { Animatable(0f) }
    val pieces = remember(triggerKey) {
        val rng = Random(triggerKey + 17)
        val colors = listOf(
            Color(0xFFFACC15),
            Color(0xFF117E66),
            Color(0xFF34D399),
            Color(0xFF60A5FA),
            Color(0xFFF472B6)
        )
        List(26) { i ->
            ConfettiPiece(
                xFraction = rng.nextFloat(),
                delayFraction = rng.nextFloat() * 0.25f,
                sizeDp = 6f + rng.nextFloat() * 6f,
                color = colors[i % colors.size],
                spin = rng.nextFloat() * 540f - 270f
            )
        }
    }

    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 1600, easing = FastOutSlowInEasing))
    }

    if (progress.value < 0.99f) {
        Canvas(modifier = modifier) {
            pieces.forEach { p ->
                val local = ((progress.value - p.delayFraction) / (1f - p.delayFraction)).coerceIn(0f, 1f)
                if (local > 0f) {
                    val x = p.xFraction * size.width
                    val y = local * size.height * 1.1f
                    val alpha = (1f - local).coerceIn(0f, 1f)
                    val px = p.sizeDp.dp.toPx()
                    rotate(degrees = local * p.spin, pivot = Offset(x, y)) {
                        drawRect(
                            color = p.color.copy(alpha = alpha),
                            topLeft = Offset(x - px / 2f, y - px / 2f),
                            size = Size(px, px)
                        )
                    }
                }
            }
        }
    }
}

private data class ConfettiPiece(
    val xFraction: Float,
    val delayFraction: Float,
    val sizeDp: Float,
    val color: Color,
    val spin: Float
)
