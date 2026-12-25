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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.data.learn.FlashLessonsData
import com.yash.futureyou.data.learn.LearnCourseLesson
import com.yash.futureyou.data.learn.LearnCourseSection
import com.yash.futureyou.data.learn.LearnCourseVideo
import com.yash.futureyou.data.learn.LearnCourseVisual
import com.yash.futureyou.data.learn.resolveLearnCoursePosition
import com.yash.futureyou.data.sharedcontent.SharedContentCatalog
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
    val lesson = remember(lessonId) {
        val canonicalId = FlashLessonsData.canonicalId(lessonId)
        SharedContentCatalog.bundle.courseLessons.firstOrNull { it.id == canonicalId }
    }
    val pages = remember(lesson) { lesson?.let(::buildCoursePages).orEmpty() }
    val progressMap by viewModel.progressMap.collectAsStateWithLifecycle()

    if (lesson == null || pages.isEmpty()) {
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
    val totalSteps = pages.size
    var initialized by remember(lesson.id) { mutableStateOf(false) }
    var index by remember(lesson.id) { mutableIntStateOf(0) }
    var direction by remember(lesson.id) { mutableIntStateOf(1) }
    var completedNow by remember(lesson.id) { mutableStateOf(false) }
    var showRestartConfirm by remember(lesson.id) { mutableStateOf(false) }

    LaunchedEffect(lesson.id, savedProgress?.currentCardIndex, savedProgress?.done) {
        if (!initialized && savedProgress != null) {
            index = resolveLearnCoursePosition(savedProgress, totalSteps)
            initialized = true
        }
    }

    val isDone = completedNow || savedProgress?.done == true
    val page = pages[index.coerceIn(0, totalSteps - 1)]
    val targetFraction = (index + 1f) / totalSteps
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(stiffness = 140f, dampingRatio = 0.85f),
        label = "lesson_card_progress"
    )

    val moveTo: (Int) -> Unit = { nextIndex ->
        val safe = nextIndex.coerceIn(0, totalSteps - 1)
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
                        text = "${page.label} · ${index + 1} of $totalSteps",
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
                    val currentPage = pages[cardIndex]
                    Box(modifier = Modifier.fillMaxWidth()) {
                        AnimatedCard(
                            shape = AppShapes.CardHero,
                            containerColor = MaterialTheme.colorScheme.surface,
                            borderColor = if (currentPage is LearnCoursePage.Recap) {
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
                                        label = currentPage.label,
                                        containerColor = when (currentPage) {
                                            is LearnCoursePage.Recap -> palette.successContainer
                                            is LearnCoursePage.Section ->
                                                if (currentPage.section is LearnCourseSection.Check) palette.infoContainer
                                                else palette.brandPrimarySoft
                                            else -> palette.brandPrimarySoft
                                        },
                                        contentColor = when (currentPage) {
                                            is LearnCoursePage.Recap -> palette.onSuccessContainer
                                            is LearnCoursePage.Section ->
                                                if (currentPage.section is LearnCourseSection.Check) palette.onInfoContainer
                                                else MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.primary
                                        }
                                    )

                                    when (currentPage) {
                                        is LearnCoursePage.Section -> CourseSectionContent(
                                            lessonId = lesson.id,
                                            pageIndex = cardIndex,
                                            section = currentPage.section
                                        )
                                        is LearnCoursePage.Visual -> LessonVisualContent(currentPage.visual)
                                        is LearnCoursePage.Recap -> {
                                            Text(
                                                text = "Take this with you",
                                                style = MaterialTheme.typography.titleLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = lesson.recap,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (isDone) {
                                                StatusChip(
                                                    label = "Lesson completed",
                                                    containerColor = palette.successContainer,
                                                    contentColor = palette.onSuccessContainer
                                                )
                                            }
                                            FutureYouSecondaryButton(
                                                text = "Practice this in Play Mode (Lv ${lesson.order})",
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
                                        is LearnCoursePage.Video -> VideoLessonContent(currentPage.video)
                                    }
                                }

                                if (currentPage is LearnCoursePage.Recap) {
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
                if (index < totalSteps - 1) {
                    FutureYouPrimaryButton(
                        text = "Next",
                        onClick = { moveTo(index + 1) },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    FutureYouPrimaryButton(
                        text = if (isDone) "Back to Learn" else "Mark lesson complete",
                        leadingIcon = if (isDone) null else Icons.Rounded.CheckCircle,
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
            text = { Text("You'll go back to Card 1 of $totalSteps. Completed lessons will stay marked as done.") },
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

private sealed class LearnCoursePage(val label: String) {
    data class Section(val section: LearnCourseSection) :
        LearnCoursePage(section.heading ?: "Pause and check")

    data class Visual(val visual: LearnCourseVisual) : LearnCoursePage("Lesson visual")
    object Recap : LearnCoursePage("Recap")
    data class Video(val video: LearnCourseVideo) : LearnCoursePage("Video")
}

private fun buildCoursePages(lesson: LearnCourseLesson): List<LearnCoursePage> {
    val introductionIndex = lesson.sections.indexOfFirst { it is LearnCourseSection.Paragraph }
    return buildList {
        if (introductionIndex >= 0) {
            add(LearnCoursePage.Section(lesson.sections[introductionIndex]))
        }
        lesson.visual?.let { add(LearnCoursePage.Visual(it)) }
        lesson.sections.forEachIndexed { sectionIndex, section ->
            if (sectionIndex != introductionIndex) add(LearnCoursePage.Section(section))
        }
        add(LearnCoursePage.Recap)
        lesson.video?.let { add(LearnCoursePage.Video(it)) }
    }
}

@Composable
private fun CourseSectionContent(
    lessonId: String,
    pageIndex: Int,
    section: LearnCourseSection
) {
    val palette = FutureYouThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
        section.heading?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        when (section) {
            is LearnCourseSection.Paragraph -> section.paragraphs.forEach { paragraph ->
                Text(
                    text = paragraph,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            is LearnCourseSection.Steps -> {
                section.introduction?.let {
                    Text(text = it, style = MaterialTheme.typography.bodyMedium, color = palette.mutedText)
                }
                section.steps.forEachIndexed { itemIndex, item ->
                    CourseLessonItem(index = itemIndex, title = item.title, detail = item.detail)
                }
            }
            is LearnCourseSection.Example -> {
                Text(text = section.context, style = MaterialTheme.typography.bodyMedium)
                section.lines.forEach { line ->
                    Surface(
                        shape = AppShapes.OptionRow,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(AppSpacing.md)) {
                            Text(
                                text = line.speaker,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(text = line.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Text(text = section.explanation, style = MaterialTheme.typography.bodySmall, color = palette.mutedText)
            }
            is LearnCourseSection.Practice -> {
                Text(text = section.instructions, style = MaterialTheme.typography.bodyLarge)
                section.steps.forEachIndexed { itemIndex, step ->
                    Text(text = "${itemIndex + 1}. $step", style = MaterialTheme.typography.bodyMedium)
                }
                section.successSignal?.let {
                    Text(
                        text = "Notice: $it",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.onWarningContainer
                    )
                }
            }
            is LearnCourseSection.Check -> QuizLessonCardContent(
                key = "$lessonId-check-$pageIndex",
                question = section.question,
                options = section.options,
                answerIndex = section.answerIndex,
                explanation = section.explanation
            )
            is LearnCourseSection.ItemsList -> {
                section.introduction?.let {
                    Text(text = it, style = MaterialTheme.typography.bodyMedium, color = palette.mutedText)
                }
                section.items.forEachIndexed { itemIndex, item ->
                    CourseLessonItem(index = itemIndex, title = item.title, detail = item.detail)
                }
            }
            is LearnCourseSection.Unsupported -> {
                section.heading?.let { Text(text = it, style = MaterialTheme.typography.titleMedium) }
                Text(text = section.fallbackText, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun CourseLessonItem(index: Int, title: String, detail: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        verticalAlignment = Alignment.Top
    ) {
        Surface(shape = CircleShape, color = FutureYouThemeTokens.colors.brandPrimarySoft) {
            Text(
                text = (index + 1).toString(),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(text = detail, style = MaterialTheme.typography.bodyMedium, color = FutureYouThemeTokens.colors.mutedText)
        }
    }
}

@Composable
private fun LessonVisualContent(visual: LearnCourseVisual) {
    val palette = FutureYouThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
        StatusChip(
            label = visual.kind.replace('-', ' '),
            containerColor = palette.successContainer,
            contentColor = palette.onSuccessContainer
        )
        Text(text = visual.title, style = MaterialTheme.typography.titleLarge)
        Text(text = visual.description, style = MaterialTheme.typography.bodyMedium, color = palette.mutedText)
        visual.items.forEachIndexed { itemIndex, item ->
            val emphasized = visual.kind == "progression" && itemIndex == visual.items.lastIndex
            Surface(
                shape = AppShapes.OptionRow,
                color = if (emphasized) palette.successContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (emphasized) palette.success.copy(alpha = 0.4f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(AppSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${itemIndex + 1}. ${item.label}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(text = item.detail, style = MaterialTheme.typography.bodySmall, color = palette.mutedText)
                }
            }
        }
        if (visual.sequence.isNotEmpty()) {
            Text(text = "Practice progression", style = MaterialTheme.typography.titleSmall)
            visual.sequence.forEachIndexed { itemIndex, item ->
                Text(text = "${itemIndex + 1}. $item", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun VideoLessonContent(video: LearnCourseVideo) {
    val uriHandler = LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
        Text(text = "Watch and learn more", style = MaterialTheme.typography.titleLarge)
        Text(text = video.title, style = MaterialTheme.typography.bodyLarge)
        FutureYouSecondaryButton(
            text = "Watch video",
            leadingIcon = Icons.Rounded.PlayArrow,
            onClick = { uriHandler.openUri(video.url) }
        )
        Text(
            text = "The lesson content works offline; watching this video needs an internet connection.",
            style = MaterialTheme.typography.bodySmall,
            color = FutureYouThemeTokens.colors.mutedText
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
    answerIndex: Int,
    explanation: String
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
                    text = if (hit) "Correct! $explanation"
                    else "Not quite. Right answer: ${options.getOrElse(answerIndex) { "" }}. $explanation",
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
