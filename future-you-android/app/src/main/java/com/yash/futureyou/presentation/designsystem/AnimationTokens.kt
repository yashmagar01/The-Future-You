package com.yash.futureyou.presentation.designsystem

import android.animation.ValueAnimator
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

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
 * Respects Android's animator duration scale (Accessibility -> Remove animations) and refreshes
 * whenever the host lifecycle resumes so toggling system settings applies immediately.
 */
@Composable
fun rememberAnimationsEnabled(): Boolean {
    val inPreview = LocalInspectionMode.current
    if (inPreview) return true
    // lifecycle-runtime-compose is pinned to 2.7.0 in app/build.gradle.kts, where
    // androidx.lifecycle.compose.LocalLifecycleOwner does not yet exist (added in 2.8.0).
    val lifecycleOwner = LocalLifecycleOwner.current
    var animationsEnabled by remember {
        mutableStateOf(runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                animationsEnabled = runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    return animationsEnabled
}
