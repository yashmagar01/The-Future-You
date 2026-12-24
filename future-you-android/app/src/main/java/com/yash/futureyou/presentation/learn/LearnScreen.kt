package com.yash.futureyou.presentation.learn

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.data.learn.FlashLesson
import com.yash.futureyou.data.learn.LearnLessonProgress
import com.yash.futureyou.data.learn.LessonLevel
import com.yash.futureyou.data.repository.ProgressSyncStatus
import com.yash.futureyou.data.sharedcontent.SharedContentCatalog
import com.yash.futureyou.presentation.components.AnimatedBackground
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.MotionTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.viewmodel.LearnViewModel
import kotlin.math.roundToInt

@Composable
fun LearnScreen(
    onOpenLesson: (String) -> Unit,
    onPracticePlayLevel: (String) -> Unit,
    onGoToPlay: () -> Unit,
    viewModel: LearnViewModel = hiltViewModel()
) {
    val palette = FutureYouThemeTokens.colors
    val progressMap by viewModel.progressMap.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedLevelFilter.collectAsStateWithLifecycle()

    val lessons = viewModel.lessons
    val totalCount = lessons.size
    val doneCount = lessons.count { progressMap[it.id]?.done == true }
    val percent = if (totalCount == 0) 0 else ((doneCount.toFloat() / totalCount) * 100f).roundToInt()
    val animatedFill by animateFloatAsState(
        targetValue = if (totalCount == 0) 0f else doneCount.toFloat() / totalCount,
        animationSpec = tween(MotionTokens.progressFillMs, easing = MotionTokens.easeEmphasized),
        label = "learn_progress_fill"
    )

    val visibleLevels = if (selectedFilter != null) listOf(selectedFilter!!) else LessonLevel.entries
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
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusChip(
                            label = "Your learning path",
                            containerColor = palette.brandPrimarySoft,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                        StatusChip(
                            label = when (syncStatus) {
                                ProgressSyncStatus.SYNCED -> "Backed up"
                                ProgressSyncStatus.SYNCING -> "Syncing..."
                                ProgressSyncStatus.PENDING_SYNC -> "Waiting to sync"
                                ProgressSyncStatus.OFFLINE_RETRY -> "Saved on phone"
                                ProgressSyncStatus.AUTH_REQUIRED -> "Sign in to back up"
                                ProgressSyncStatus.CONFLICT_FAILED -> "Sync issue · Tap to retry"
                                ProgressSyncStatus.LOCAL_ONLY -> "Saved on phone"
                            },
                            containerColor = when (syncStatus) {
                                ProgressSyncStatus.SYNCED -> palette.successContainer
                                ProgressSyncStatus.AUTH_REQUIRED -> palette.warningContainer
                                ProgressSyncStatus.CONFLICT_FAILED -> palette.warningContainer
                                else -> MaterialTheme.colorScheme.surface
                            },
                            contentColor = when (syncStatus) {
                                ProgressSyncStatus.SYNCED -> palette.onSuccessContainer
                                ProgressSyncStatus.AUTH_REQUIRED -> palette.onWarningContainer
                                ProgressSyncStatus.CONFLICT_FAILED -> palette.onWarningContainer
                                else -> palette.mutedText
                            },
                            dotColor = when (syncStatus) {
                                ProgressSyncStatus.SYNCED -> palette.success
                                ProgressSyncStatus.AUTH_REQUIRED, ProgressSyncStatus.CONFLICT_FAILED -> palette.warning
                                else -> MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier
                                .clip(AppShapes.Pill)
                                .clickable { viewModel.refreshFromCloud() }
                        )
                    }
                    Text(
                        text = "Learn",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Short lessons that make you clearer and more confident on camera.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText
                    )
                }
            }

            // Overall Progress Card
            item(key = "progress_card") {
                AnimatedCard(
                    shape = AppShapes.CardHero,
                    containerColor = palette.selectedCardFill,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AppSpacing.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Your progress",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.mutedText
                                )
                                Text(
                                    text = "$doneCount of $totalCount lessons completed",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "$percent%",
                                style = NumericTextStyles.HeroScore.copy(color = MaterialTheme.colorScheme.primary)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(AppShapes.Pill)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedFill.coerceIn(0f, 1f))
                                    .height(10.dp)
                                    .clip(AppShapes.Pill)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$totalCount short lessons paired with Play missions",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedText,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = AppShapes.Pill,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .clip(AppShapes.Pill)
                                    .clickable { viewModel.refreshFromCloud() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Sync,
                                        contentDescription = "Refresh progress",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Refresh",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Difficulty filter chips (hidden cleanly when content failed to load)
            if (lessons.isEmpty()) {
                item(key = "content_error") {
                    AnimatedCard(
                        containerColor = palette.warningContainer.copy(alpha = 0.8f),
                        borderColor = palette.warning.copy(alpha = 0.4f)
                    ) {
                        Text(
                            text = SharedContentCatalog.bundle.rejectionReason
                                ?: "Learn lessons aren't available right now. Please try restarting or updating the app.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onWarningContainer,
                            modifier = Modifier.padding(AppSpacing.cardPadding)
                        )
                    }
                }
            } else {
                item(key = "filter_chips") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        item {
                            LearnFilterChip(
                                label = "All ($totalCount)",
                                selected = selectedFilter == null,
                                onClick = { viewModel.setLevelFilter(null) }
                            )
                        }
                        items(LessonLevel.entries) { level ->
                            val count = lessons.count { it.level == level }
                            LearnFilterChip(
                                label = "${level.label} ($count)",
                                selected = selectedFilter == level,
                                onClick = {
                                    viewModel.setLevelFilter(if (selectedFilter == level) null else level)
                                }
                            )
                        }
                    }
                }

                // Grouped lesson sections
                visibleLevels.forEach { level ->
                    val itemsForLevel = lessons.filter { it.level == level }
                    val levelDone = itemsForLevel.count { progressMap[it.id]?.done == true }
                    item(key = "section_${level.name}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = AppSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                        ) {
                            val (badgeBg, badgeFg) = difficultyBadgeColors(level, palette.isDark)
                            StatusChip(
                                label = level.label,
                                containerColor = badgeBg,
                                contentColor = badgeFg
                            )
                            Text(
                                text = "${itemsForLevel.size} lessons · $levelDone done",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedText
                            )
                        }
                    }

                    items(itemsForLevel, key = { it.id }) { lesson ->
                        LessonCatalogCard(
                            lesson = lesson,
                            progress = progressMap[lesson.id],
                            onStartOrResume = { onOpenLesson(lesson.id) },
                            onPracticeInPlay = { onPracticePlayLevel(lesson.playLevelId) }
                        )
                    }
                }
            }

            // Learn -> Play handoff card
            item(key = "handoff_card") {
                AnimatedCard(
                    containerColor = palette.selectedCardFill,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                    shape = AppShapes.CardHero
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AppSpacing.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(palette.brandPrimarySoft, AppShapes.OptionRow),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsEsports,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Learned it? Now say it out loud.",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Every lesson links directly to its matching Play level for real speaking practice.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedText
                                )
                            }
                        }
                        FutureYouPrimaryButton(
                            text = "Go to Play",
                            onClick = onGoToPlay,
                            height = 46.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LearnFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = AppShapes.Pill,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .clip(AppShapes.Pill)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun LessonCatalogCard(
    lesson: FlashLesson,
    progress: LearnLessonProgress?,
    onStartOrResume: () -> Unit,
    onPracticeInPlay: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val isDone = progress?.done == true
    val canResume = !isDone && (progress?.currentCardIndex ?: 0) > 0
    val (stripColor, _) = difficultyAccentColors(lesson.level, palette.isDark)

    AnimatedCard(
        onClick = onStartOrResume,
        containerColor = when {
            isDone -> palette.selectedCardFill.copy(alpha = 0.72f)
            else -> MaterialTheme.colorScheme.surface
        },
        borderColor = when {
            isDone -> palette.success.copy(alpha = 0.35f)
            canResume -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.outlineVariant
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(stripColor)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.cardPadding),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(
                                    if (isDone) palette.successContainer else MaterialTheme.colorScheme.surfaceContainer,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isDone) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Completed",
                                    tint = palette.success,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Text(
                                    text = lesson.playLevelNumber.toString().padStart(2, '0'),
                                    style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Text(
                            text = "Lesson ${lesson.playLevelNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mutedText
                        )
                    }

                    StatusChip(
                        label = when {
                            isDone -> "Complete"
                            canResume -> "Resume"
                            else -> "${lesson.minutes} min"
                        },
                        containerColor = when {
                            isDone -> palette.successContainer
                            canResume -> palette.infoContainer
                            else -> MaterialTheme.colorScheme.surfaceContainer
                        },
                        contentColor = when {
                            isDone -> palette.onSuccessContainer
                            canResume -> palette.onInfoContainer
                            else -> palette.mutedText
                        }
                    )
                }

                Text(
                    text = lesson.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MenuBook,
                            contentDescription = null,
                            tint = palette.mutedText,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${lesson.cards.size} cards · ${lesson.minutes} min · Play Lv ${lesson.playLevelNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedText
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = AppShapes.Pill,
                        color = if (isDone) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(AppShapes.Pill)
                            .clickable(onClick = onStartOrResume)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = when {
                                    isDone -> "Replay"
                                    canResume -> "Resume (${(progress?.currentCardIndex ?: 0) + 1}/${lesson.cards.size})"
                                    else -> "Start lesson"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isDone) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }

                    Surface(
                        shape = AppShapes.Pill,
                        color = palette.brandPrimarySoft,
                        modifier = Modifier
                            .height(38.dp)
                            .clip(AppShapes.Pill)
                            .clickable(onClick = onPracticeInPlay)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Play Lv ${lesson.playLevelNumber}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun difficultyBadgeColors(level: LessonLevel, isDark: Boolean): Pair<Color, Color> = when (level) {
    LessonLevel.EASY -> if (isDark) Color(0xFF183A33) to Color(0xFFA8E6D8) else Color(0xFFE2F3EF) to Color(0xFF0A4739)
    LessonLevel.MEDIUM -> if (isDark) Color(0xFF332610) to Color(0xFFFAD388) else Color(0xFFFEF2DC) to Color(0xFF6B3A00)
    LessonLevel.HARD -> if (isDark) Color(0xFF3A1A1C) to Color(0xFFFFCFCB) else Color(0xFFFCE9E9) to Color(0xFF8C1D1D)
}

private fun difficultyAccentColors(level: LessonLevel, isDark: Boolean): Pair<Color, Color> = when (level) {
    LessonLevel.EASY -> (if (isDark) Color(0xFF2EB89A) else Color(0xFF117E66)) to Color.White
    LessonLevel.MEDIUM -> (if (isDark) Color(0xFFF6A823) else Color(0xFFB8670A)) to Color.White
    LessonLevel.HARD -> (if (isDark) Color(0xFFE55858) else Color(0xFFCA2121)) to Color.White
}
