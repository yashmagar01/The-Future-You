package com.yash.futureyou.presentation.designsystem

import android.animation.ValueAnimator
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode

object MotionTokens {
    const val pressDurationMs = 120
    const val quickStateMs = 200
    const val cardTransitionMs = 280
    const val screenTransitionMs = 300
    const val progressFillMs = 650
    const val celebrationMs = 1100
    const val companionIdleLoopMs = 4200
    const val companionBlinkCycleMs = 4400

    val easeStandard = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    val easeEmphasized = CubicBezierEasing(0.16f, 1.0f, 0.3f, 1.0f)
    val easeExit = FastOutSlowInEasing

    fun <T> snappySpring() = spring<T>(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> gentleSpring() = spring<T>(
        dampingRatio = 0.86f,
        stiffness = Spring.StiffnessLow
    )

    fun <T> screenTween() = tween<T>(
        durationMillis = screenTransitionMs,
        easing = easeEmphasized
    )

    fun <T> stateTween(durationMs: Int = quickStateMs) = tween<T>(
        durationMillis = durationMs,
        easing = easeStandard
    )
}

/**
 * Respects Android's animator duration scale (Accessibility -> Remove animations).
 */
@Composable
fun rememberAnimationsEnabled(): Boolean {
    val inPreview = LocalInspectionMode.current
    return remember(inPreview) {
        if (inPreview) true
        else runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
    }
}
