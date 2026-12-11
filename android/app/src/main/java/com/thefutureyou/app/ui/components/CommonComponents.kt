package com.thefutureyou.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thefutureyou.app.ui.navigation.BottomNavItems
import com.thefutureyou.app.ui.navigation.AppRoutes
import com.thefutureyou.app.ui.theme.brandPrimary
import com.thefutureyou.app.ui.theme.brandSecondary

// Bottom Navigation Bar with animated indicator
@Composable
fun BottomNavigationBar(
    navController: androidx.navigation.NavHostController,
    modifier: Modifier = Modifier
) {
    val currentRoute = navController.currentBackStackEntryAsState()?.destination?.route ?: ""
    val selectedIndex = remember { mutableStateOf(0) }
    
    // Update selected index based on route
    androidx.compose.runtime.LaunchedEffect(currentRoute) {
        val index = BottomNavItems.indexOfFirst { item ->
            currentRoute.startsWith(item.route) || currentRoute.contains(item.route)
        }
        if (index >= 0) {
            selectedIndex.value = index
        }
    }
    
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
            .padding(bottom = 8.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItems.forEachIndexed { index, item ->
                val isSelected = selectedIndex.value == index
                
                val iconColor by animateColorAsState(
                    targetValue = if (isSelected) brandPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(200)
                )
                
                val labelColor by animateColorAsState(
                    targetValue = if (isSelected) brandPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(200)
                )
                
                val indicatorScale by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0f,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 300f)
                )
                
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Animated indicator
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height(4.dp)
                            .graphicsLayer { scaleX = indicatorScale }
                            .background(brandPrimary, RoundedCornerShape(2.dp))
                            .align(Alignment.TopCenter)
                            .offset(y = -4.dp)
                    )
                    
                    IconButton(
                        onClick = {
                            if (!isSelected) {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    avoidMultipleCopies = true
                                    launchSingleTop = true
                                }
                            }
                        },
                        modifier = Modifier.padding(vertical = 4.dp),
                        contentColor = iconColor
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.contentDescription,
                                modifier = Modifier.size(24.dp),
                                tint = iconColor
                            )
                            Text(
                                text = item.label,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = labelColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

// Floating Action Button for recording
@Composable
fun RecordingFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isRecording: Boolean = false
) {
    val scale by animateFloatAsState(
        targetValue = if (isRecording) 1.1f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 200f)
    )
    
    val rotation by animateFloatAsState(
        targetValue = if (isRecording) 360f else 0f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(2000, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
        )
    )
    
    val backgroundColor by animateColorAsState(
        targetValue = if (isRecording) MaterialTheme.colorScheme.error else brandPrimary,
        animationSpec = tween(300)
    )
    
    Box(
        modifier = modifier
            .size(64.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = if (isRecording) rotation else 0f
            }
            .align(Alignment.BottomEnd)
            .padding(16.dp)
    ) {
        androidx.compose.material3.FloatingActionButton(
            onClick = onClick,
            containerColor = backgroundColor,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(50.dp),
            modifier = Modifier.size(64.dp)
        ) {
            Icon(
                imageVector = if (isRecording) 
                    androidx.compose.material.icons.filled.Stop 
                else 
                    androidx.compose.material.icons.filled.Mic,
                contentDescription = if (isRecording) "Stop Recording" else "Start Recording",
                modifier = Modifier.size(28.dp)
            )
        }
        
        // Recording pulse ring
        if (isRecording) {
            RecordingPulseRing(modifier = Modifier.size(80.dp).align(Alignment.Center))
        }
    }
}

@Composable
fun RecordingPulseRing(modifier: Modifier = Modifier) {
    val pulse by remember {
        mutableStateOf(0f)
    }
    
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            pulse.animateTo(1f, animationSpec = tween(1000)) {
                pulse = 0f
            }
        }
    }
    
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = 1f + pulse
                scaleY = 1f + pulse
                alpha = 1f - pulse
            }
            .background(
                Color.Transparent,
                androidx.compose.foundation.shape.CircleShape
            )
            .border(2.dp, MaterialTheme.colorScheme.error, androidx.compose.foundation.shape.CircleShape)
    )
}

// Character container for screens
@Composable
fun CharacterContainer(
    modifier: Modifier = Modifier,
    size: com.thefutureyou.app.character.CharacterSize = com.thefutureyou.app.character.CharacterSize.LARGE,
    state: com.thefutureyou.app.character.CharacterState? = null,
    onClick: (() -> Unit)? = null
) {
    val viewModel = com.thefutureyou.app.character.rememberCharacterViewModel()
    
    // Override state if provided
    if (state != null) {
        viewModel.transitionTo(state)
    }
    
    com.thefutureyou.app.character.SimpleCharacter(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .pointerInput(Unit) {
                onClick?.let { action ->
                    androidx.compose.foundation.gestures.detectTapGestures(onTap = action)
                }
            },
        size = size,
        viewModel = viewModel
    )
}

// Animated progress ring
@Composable
fun ProgressRing(
    progress: Float, // 0f to 1f
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 80.dp,
    strokeWidth: androidx.compose.ui.unit.Dp = 6.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    progressColor: Color = brandPrimary,
    label: String? = null,
    showIcon: Boolean = false
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(800, delayMillis = 0, easing = androidx.compose.animation.core.LinearEasing)
    )
    
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.ui.graphics.Canvas(modifier = Modifier.size(size)) {
            // Track
            drawCircle(
                color = trackColor,
                center = androidx.compose.ui.unit.Offset(size.width / 2, size.height / 2),
                radius = size.width / 2,
                style = androidx.compose.ui.graphics.Paint.Style.Stroke,
                strokeWidth = strokeWidth
            )
            
            // Progress
            val sweepAngle = 360 * animatedProgress
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = androidx.compose.ui.unit.Offset(strokeWidth / 2, strokeWidth / 2),
                size = androidx.compose.ui.unit.Size(size.width - strokeWidth, size.height - strokeWidth),
                style = androidx.compose.ui.graphics.Paint.Style.Stroke,
                strokeWidth = strokeWidth,
                strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
        
        if (label != null || showIcon) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (showIcon) {
                    Icon(
                        imageVector = androidx.compose.material.icons.filled.CheckCircle,
                        contentDescription = "",
                        tint = progressColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
                label?.let {
                    Text(
                        text = it,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

// Streak indicator with flame animation
@Composable
fun StreakIndicator(
    streakDays: Int,
    modifier: Modifier = Modifier,
    size: StreakSize = StreakSize.MEDIUM
) {
    val flameScale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(1000, delayMillis = 0, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        )
    )
    
    val (iconSize, textSize, containerPadding) = when (size) {
        StreakSize.SMALL -> 16.dp to 12.sp to 8.dp
        StreakSize.MEDIUM -> 24.dp to 16.sp to 12.dp
        StreakSize.LARGE -> 32.dp to 20.sp to 16.dp
    }
    
    Box(
        modifier = modifier
            .padding(containerPadding)
            .background(
                MaterialTheme.colorScheme.secondaryContainer,
                androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = androidx.compose.material.icons.filled.LocalFireDepartment,
                contentDescription = "$streakDays day streak",
                tint = MaterialTheme.colorScheme.warning,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer { scaleX = flameScale; scaleY = flameScale }
            )
            Text(
                text = "${streakDays}d",
                fontSize = textSize,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

enum class StreakSize { SMALL, MEDIUM, LARGE }

// Animated card with hover/press states
@Composable
fun AnimatedCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = nil,
    enabled: Boolean = true,
    elevation: androidx.compose.ui.unit.Dp = 2.dp,
    content: @Composable () -> Unit
) {
    val pressed by remember { mutableStateOf(false) }
    val hovered by remember { mutableStateOf(false) }
    
    val targetElevation = when {
        pressed -> 0.dp
        hovered -> elevation * 2
        else -> elevation
    }
    
    val animatedElevation by animateFloatAsState(
        targetValue = targetElevation.value,
        animationSpec = tween(150)
    )
    
    val targetScale = if (pressed) 0.98f else 1f
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 300f)
    )
    
    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = animatedScale
                scaleY = animatedScale
                shadowElevation = animatedElevation
            }
            .fillMaxWidth()
            .pointerInput(Unit) {
                if (enabled && onClick != null) {
                    androidx.compose.foundation.gestures.detectTapGestures(
                        onPress = { pressed = true },
                        onTap = { onClick() },
                        onTapCancel = { pressed = false }
                    )
                }
            },
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        elevation = animatedElevation,
        border = androidx.compose.ui.graphics.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        content()
    }
}