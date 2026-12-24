package com.yash.futureyou.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yash.futureyou.presentation.designsystem.AppElevation
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.MotionTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.designsystem.rememberAnimationsEnabled

/**
 * Calm atmospheric backdrop inspired by Regain's subtle radial top tint,
 * tuned strictly to The Future You's emerald + warm-paper / deep-charcoal palette.
 */
@Composable
fun AnimatedBackground(
    modifier: Modifier = Modifier,
    topTint: Color = FutureYouThemeTokens.colors.glowTop,
    secondaryTint: Color = FutureYouThemeTokens.colors.glowSecondary,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Soft top emerald wash
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(topTint, Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.04f),
                    radius = size.width * 1.05f
                ),
                radius = size.width * 1.05f,
                center = Offset(size.width * 0.5f, size.height * 0.04f)
            )
            // Secondary calm teal-blue balance accent
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryTint, Color.Transparent),
                    center = Offset(size.width * 0.94f, size.height * 0.30f),
                    radius = size.width * 0.62f
                ),
                radius = size.width * 0.62f,
                center = Offset(size.width * 0.94f, size.height * 0.30f)
            )
            // Subtle lower-left green grounding wash so long scrolled screens stay balanced
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(topTint.copy(alpha = topTint.alpha * 0.55f), Color.Transparent),
                    center = Offset(size.width * 0.10f, size.height * 0.88f),
                    radius = size.width * 0.78f
                ),
                radius = size.width * 0.78f,
                center = Offset(size.width * 0.10f, size.height * 0.88f)
            )
        }
        content()
    }
}

@Composable
fun CircularProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 186.dp,
    strokeWidth: Dp = 14.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    progressColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable () -> Unit
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (animationsEnabled) {
            tween(durationMillis = MotionTokens.progressFillMs, easing = MotionTokens.easeEmphasized)
        } else {
            tween(durationMillis = 0)
        },
        label = "ring_progress"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0.005f) {
                drawArc(
                    color = progressColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        content()
    }
}

@Composable
fun ScoreRingBadge(
    score: Int?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    strokeWidth: Dp = 4.dp
) {
    val palette = FutureYouThemeTokens.colors
    val color = when {
        score == null -> MaterialTheme.colorScheme.outline
        score >= 75 -> palette.success
        score >= 50 -> palette.warning
        else -> palette.destructive
    }
    CircularProgressRing(
        progress = (score ?: 0) / 100f,
        size = size,
        strokeWidth = strokeWidth,
        progressColor = color,
        modifier = modifier
    ) {
        Text(
            text = score?.toString() ?: "—",
            style = NumericTextStyles.Caption.copy(
                fontWeight = FontWeight.Bold,
                fontSize = if (size >= 48.dp) 13.sp else 11.sp
            ),
            color = if (score != null) MaterialTheme.colorScheme.onSurface else palette.mutedText
        )
    }
}

@Composable
fun MetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    progress: Float? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val palette = FutureYouThemeTokens.colors
    AnimatedCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = NumericTextStyles.StatLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            if (progress != null) {
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(AppShapes.Pill)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .height(5.dp)
                            .clip(AppShapes.Pill)
                            .background(accentColor)
                    )
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    mood: CompanionMood = CompanionMood.WELCOMING,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    AnimatedCard(
        modifier = modifier,
        shape = AppShapes.CardHero
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            CompanionCharacter(mood = mood, size = 76.dp)
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = FutureYouThemeTokens.colors.mutedText,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(AppSpacing.xs))
                FutureYouPrimaryButton(
                    text = actionLabel,
                    onClick = onAction,
                    modifier = Modifier.fillMaxWidth(0.86f),
                    height = 48.dp
                )
            }
        }
    }
}

@Composable
fun LoadingState(
    label: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(AppSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
    ) {
        CompanionCharacter(mood = CompanionMood.THINKING, size = 84.dp)
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = FutureYouThemeTokens.colors.mutedText,
                textAlign = TextAlign.Center
            )
        }
    }
}

data class NavTabItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
)

/**
 * Floating split-pill bottom navigation bar inspired by Regain's signature
 * bottom navigation shell, tuned to 5 real tabs for The Future You.
 */
@Composable
fun FloatingPillBottomNav(
    items: List<NavTabItem>,
    selectedRoute: String,
    onSelect: (NavTabItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = FutureYouThemeTokens.colors
    val animationsEnabled = rememberAnimationsEnabled()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        MaterialTheme.colorScheme.background.copy(alpha = 0.88f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = AppShapes.FloatingNav,
            color = palette.floatingNavBg,
            shadowElevation = AppElevation.nav,
            modifier = Modifier
                .fillMaxWidth()
                .height(AppSpacing.floatingNavHeight)
                .border(1.dp, palette.floatingNavBorder, AppShapes.FloatingNav)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                items.forEach { item ->
                    val isSelected = item.route == selectedRoute
                    val iconColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else palette.navInactiveIcon,
                        animationSpec = MotionTokens.stateTween(),
                        label = "nav_icon_tint"
                    )
                    val indicatorAlpha by animateFloatAsState(
                        targetValue = if (isSelected) 1f else 0f,
                        animationSpec = MotionTokens.stateTween(),
                        label = "nav_pill_alpha"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected && animationsEnabled) 1.08f else 1f,
                        animationSpec = MotionTokens.snappySpring(),
                        label = "nav_icon_scale"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(AppShapes.FloatingNav)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelect(item) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 2.dp, vertical = 3.dp)
                                .graphicsLayer { alpha = indicatorAlpha }
                                .background(palette.brandPrimarySoft, AppShapes.FloatingNav)
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.icon,
                                contentDescription = item.label,
                                tint = iconColor,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 10.sp
                                ),
                                color = iconColor,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }
        }
    }
}
