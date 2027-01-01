package com.yash.futureyou.presentation.play

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yash.futureyou.R
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.rememberAnimationsEnabled
import kotlin.math.sin

/**
 * Compact, relevant visual guide for every one of the 18 Play levels.
 *
 * Uses the official WebP illustrations (level_guide_01..18) with subtle,
 * GPU-friendly graphicsLayer animations on top. Respects reduced-motion settings.
 */
@Composable
fun LevelVisualGuide(
    levelIndex: Int,
    levelId: String,
    isActive: Boolean,
    progress: Float,
    modifier: Modifier = Modifier
) {
    @Suppress("UNUSED_PARAMETER") val id = levelId
    val colors = FutureYouThemeTokens.colors
    val animationsEnabled = rememberAnimationsEnabled()
    val transition = rememberInfiniteTransition(label = "guideAnim")
    val animT by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val t = if (animationsEnabled && isActive) animT else 0.5f
    val p = progress.coerceIn(0f, 1f)

    val resId = when (levelIndex.coerceIn(1, 18)) {
        1 -> R.drawable.level_guide_01
        2 -> R.drawable.level_guide_02
        3 -> R.drawable.level_guide_03
        4 -> R.drawable.level_guide_04
        5 -> R.drawable.level_guide_05
        6 -> R.drawable.level_guide_06
        7 -> R.drawable.level_guide_07
        8 -> R.drawable.level_guide_08
        9 -> R.drawable.level_guide_09
        10 -> R.drawable.level_guide_10
        11 -> R.drawable.level_guide_11
        12 -> R.drawable.level_guide_12
        13 -> R.drawable.level_guide_13
        14 -> R.drawable.level_guide_14
        15 -> R.drawable.level_guide_15
        16 -> R.drawable.level_guide_16
        17 -> R.drawable.level_guide_17
        else -> R.drawable.level_guide_18
    }

    // Level-specific animation values
    val scaleAnim = when (levelIndex) {
        1 -> 1f + 0.04f * sin(t * 2f * Math.PI).toFloat() // Breathing pulse
        4 -> 1f + 0.02f * sin(t * 4f * Math.PI).toFloat() // Subtle pulse
        else -> 1f + 0.015f * sin(t * 2f * Math.PI).toFloat() // Gentle float
    }
    val glowAlpha = when (levelIndex) {
        2, 3, 5, 10, 14, 15 -> 0.3f + 0.2f * sin(t * 3f * Math.PI).toFloat() // Audio-reactive
        else -> 0.15f + 0.1f * sin(t * 2f * Math.PI).toFloat()
    }

    val cardShape = RoundedCornerShape(20.dp)
    val isDark = colors.isDark

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(if (isDark) Color(0xFF1A2E28) else Color.White)
            .border(1.dp, colors.subtleDivider, cardShape)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp),
            contentAlignment = Alignment.Center
        ) {
            // Pop-up card behind the illustration: white fill, clean border, soft shadow.
            Box(
                modifier = Modifier
                    .size(152.dp)
                    .graphicsLayer {
                        scaleX = scaleAnim
                        scaleY = scaleAnim
                        shadowElevation = 8f
                        shape = RoundedCornerShape(16.dp)
                        clip = true
                    }
                    .shadow(8.dp, RoundedCornerShape(16.dp), clip = true)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isDark) Color(0xFF12261F) else Color.White)
                    .border(1.5.dp, colors.brandPrimary.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            )

            // Main illustration on top of the pop-up card
            Image(
                painter = painterResource(id = resId),
                contentDescription = "Level $levelIndex visual guide",
                modifier = Modifier
                    .size(136.dp)
                    .graphicsLayer {
                        scaleX = scaleAnim
                        scaleY = scaleAnim
                    },
                contentScale = ContentScale.Fit
            )

            // L4: Interactive hotspots for spot_mistake
            if (levelIndex == 4) {
                SpotMistakeHotspots(
                    progress = p,
                    onHotspotTapped = { /* Handled by parent */ }
                )
            }
        }

        // Caption
        val caption = when (levelIndex) {
            1 -> "Trace the square: inhale · hold · exhale · hold (4s each)"
            2 -> "Clean pen or exaggerate mouth — speak around it"
            3 -> "Read the card — each phrase lights as you speak"
            4 -> "Tap the 3 pulsing spots to fix each outfit mistake"
            5 -> "Start SLOW, then speed up — keep every sound crisp"
            6 -> "Flip the card: Myth (?) becomes Fact (✓)"
            7 -> "Untangle the message into one clear point"
            8 -> "Take turns — bubbles pop in from each side"
            9 -> "Shoulders back, chin level — eyes to the lens dot"
            10 -> "Pitch melody · steady Pace · confident Pause"
            11 -> "Stack 1 Point · 2 Reason · 3 Example · 4 Point"
            12 -> "Listen fully — let the question land, then answer"
            13 -> "Cross out every filler pill — leave clean bars"
            14 -> "Glide through the gap — a pause replaces 'um'"
            15 -> "Keep the needle in the green band (120–155 WPM)"
            16 -> "Challenge → Action → Result, with a warm spark"
            17 -> "Breathe first — let the spike smooth into a wave"
            else -> "Greeting · Who I Am · Value · Close — light each ring"
        }
        Text(
            text = caption,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            style = MaterialTheme.typography.labelMedium,
            color = colors.mutedText,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Interactive hotspot overlay for L4 (spot_mistake).
 * Three transparent clickable areas that animate into green checkmarks when tapped.
 */
@Composable
private fun SpotMistakeHotspots(
    progress: Float,
    onHotspotTapped: (Int) -> Unit
) {
    val colors = FutureYouThemeTokens.colors
    var tappedHotspots by remember { mutableStateOf(setOf<Int>()) }

    Box(modifier = Modifier.fillMaxSize()) {
        // Hotspot 1: Tie area (center chest)
        Hotspot(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 20.dp),
            index = 1,
            tapped = 1 in tappedHotspots,
            onTap = {
                tappedHotspots = tappedHotspots + 1
                onHotspotTapped(1)
            }
        )
        // Hotspot 2: Left shoulder
        Hotspot(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 20.dp, top = 30.dp),
            index = 2,
            tapped = 2 in tappedHotspots,
            onTap = {
                tappedHotspots = tappedHotspots + 2
                onHotspotTapped(2)
            }
        )
        // Hotspot 3: Shorts/trousers area
        Hotspot(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp),
            index = 3,
            tapped = 3 in tappedHotspots,
            onTap = {
                tappedHotspots = tappedHotspots + 3
                onHotspotTapped(3)
            }
        )
    }
}

@Composable
private fun Hotspot(
    modifier: Modifier,
    index: Int,
    tapped: Boolean,
    onTap: () -> Unit
) {
    val colors = FutureYouThemeTokens.colors
    val shape = RoundedCornerShape(50)

    Box(
        modifier = modifier
            .size(36.dp)
            .clip(shape)
            .background(
                if (tapped) colors.success.copy(alpha = 0.9f)
                else colors.warning.copy(alpha = 0.6f)
            )
            .clickable { if (!tapped) onTap() },
        contentAlignment = Alignment.Center
    ) {
        if (tapped) {
            Text(
                text = "✓",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
        } else {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(shape)
                    .border(2.dp, colors.warning, shape)
            )
        }
    }
}
