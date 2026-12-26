package com.yash.futureyou.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.MotionTokens
import com.yash.futureyou.presentation.designsystem.rememberAnimationsEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class CompanionMood {
    IDLE,
    WELCOMING,
    LISTENING,
    THINKING,
    THOUGHTFUL,
    EMPATHETIC,
    WAITING,
    SPEAKING,
    CELEBRATING,
    ENCOURAGING,
    PAUSED,
    ERROR
}

fun CompanionMood.defaultContentDescription(): String = when (this) {
    CompanionMood.IDLE -> "Saarthi, your communication coach"
    CompanionMood.WELCOMING -> "Saarthi welcoming you"
    CompanionMood.LISTENING -> "Saarthi listening calmly"
    CompanionMood.THINKING -> "Saarthi analyzing your reflection"
    CompanionMood.THOUGHTFUL -> "Saarthi reflecting thoughtfully"
    CompanionMood.EMPATHETIC -> "Saarthi offering gentle support"
    CompanionMood.WAITING -> "Saarthi waiting patiently while your reflection is processed"
    CompanionMood.SPEAKING -> "Saarthi speaking"
    CompanionMood.CELEBRATING -> "Saarthi celebrating your progress"
    CompanionMood.ENCOURAGING -> "Saarthi encouraging you"
    CompanionMood.PAUSED -> "Saarthi paused"
    CompanionMood.ERROR -> "Saarthi alerting you to an issue"
}

/**
 * Original vector companion character for The Future You ("Saarthi").
 * Drawn with Compose Canvas so it scales crisply, adapts cleanly to both
 * light and dark themes, respects system reduced-motion settings, and reacts
 * to live app events without copying any third-party artwork.
 */
@Composable
fun CompanionCharacter(
    mood: CompanionMood,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    audioLevel: Float = 0f,
    contentDescription: String? = null
) {
    val palette = FutureYouThemeTokens.colors
    val animationsEnabled = rememberAnimationsEnabled()

    val infinite = rememberInfiniteTransition(label = "companion_loop")

    val floatPhase by if (animationsEnabled) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (mood) {
                        CompanionMood.CELEBRATING -> 900
                        CompanionMood.SPEAKING -> 1100
                        CompanionMood.LISTENING -> 3400
                        CompanionMood.WAITING -> 3600
                        CompanionMood.THINKING, CompanionMood.THOUGHTFUL, CompanionMood.EMPATHETIC -> 3200
                        else -> MotionTokens.companionIdleLoopMs
                    },
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "float_phase"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    val blinkScale by if (animationsEnabled && mood != CompanionMood.CELEBRATING && mood != CompanionMood.PAUSED) {
        infinite.animateFloat(
            initialValue = 1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = MotionTokens.companionBlinkCycleMs
                    1f at 0
                    1f at 3900
                    0.08f at 4020
                    1f at 4160
                    1f at 4400
                },
                repeatMode = RepeatMode.Restart
            ),
            label = "blink_scale"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    }

    val smoothedAudio by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 100),
        label = "audio_level"
    )

    val phaseRad = floatPhase * 2f * PI.toFloat()
    val bobDp = when (mood) {
        CompanionMood.CELEBRATING -> -sin(phaseRad).coerceAtLeast(0f) * 6f
        CompanionMood.SPEAKING -> sin(phaseRad * 2f) * 2.2f
        CompanionMood.LISTENING -> sin(phaseRad) * 0.9f
        CompanionMood.WAITING -> sin(phaseRad) * 1.4f
        CompanionMood.PAUSED -> 0f
        else -> sin(phaseRad) * 2.8f
    }
    val tiltDeg = when (mood) {
        CompanionMood.WELCOMING -> sin(phaseRad) * 4f
        CompanionMood.ENCOURAGING -> -4f + sin(phaseRad) * 2f
        CompanionMood.THINKING -> 4.5f + sin(phaseRad) * 1.5f
        CompanionMood.THOUGHTFUL -> sin(phaseRad) * 1.0f
        CompanionMood.EMPATHETIC -> -3.0f + sin(phaseRad) * 1.0f
        CompanionMood.WAITING -> sin(phaseRad) * 0.6f
        CompanionMood.LISTENING -> sin(phaseRad) * 0.5f
        CompanionMood.CELEBRATING -> sin(phaseRad * 2f) * 5f
        CompanionMood.ERROR -> -2.5f
        else -> sin(phaseRad) * 1.2f
    }

    val bodyPrimary = if (mood == CompanionMood.ERROR) palette.warning else palette.companionBody
    val bodyDeep = if (mood == CompanionMood.ERROR) Color(0xFF8C4E08) else palette.companionBodyDeep
    val highlight = if (mood == CompanionMood.ERROR) Color(0xFFFFD89B) else palette.companionHighlight
    val haloColor = when (mood) {
        CompanionMood.ERROR -> palette.warning.copy(alpha = 0.34f)
        CompanionMood.CELEBRATING -> palette.brandPrimary.copy(alpha = 0.44f)
        CompanionMood.LISTENING -> palette.brandPrimary.copy(alpha = 0.24f + smoothedAudio * 0.14f)
        CompanionMood.WAITING -> palette.brandPrimary.copy(alpha = 0.22f)
        else -> palette.companionRing
    }
    val pulseAccentColor = when (mood) {
        CompanionMood.ERROR -> palette.warning
        CompanionMood.CELEBRATING -> palette.warning
        else -> palette.brandPrimary
    }

    val semModifier = if (!contentDescription.isNullOrBlank()) {
        modifier.semantics {
            this.contentDescription = contentDescription
            this.role = Role.Image
        }
    } else {
        modifier
    }

    Box(
        modifier = semModifier
            .size(size)
            .graphicsLayer {
                translationY = if (animationsEnabled) bobDp * density else 0f
                rotationZ = if (animationsEnabled) tiltDeg else 0f
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h * 0.54f

            // Noticeable layered emerald halo behind companion (reduced-motion keeps static disc visible)
            val breathWave = if (animationsEnabled) (0.5f + 0.5f * sin(phaseRad)) else 0.35f
            val haloScale = when (mood) {
                CompanionMood.LISTENING -> 0.43f + smoothedAudio * 0.05f + breathWave * 0.025f
                CompanionMood.WAITING -> 0.44f + breathWave * 0.04f
                CompanionMood.CELEBRATING -> 0.48f + breathWave * 0.06f
                else -> 0.45f + breathWave * 0.065f
            }
            val outerAlpha = when (mood) {
                CompanionMood.LISTENING -> (0.20f + breathWave * 0.10f).coerceIn(0f, 0.34f)
                CompanionMood.WAITING -> (0.20f + breathWave * 0.14f).coerceIn(0f, 0.40f)
                else -> (0.34f + breathWave * 0.24f).coerceIn(0f, 0.72f)
            }
            // Outer breathing glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        haloColor.copy(alpha = (haloColor.alpha * (0.85f + breathWave * 0.35f)).coerceIn(0f, 0.85f)),
                        pulseAccentColor.copy(alpha = outerAlpha * 0.38f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = w * haloScale * 1.20f
                ),
                radius = w * haloScale * 1.20f,
                center = Offset(cx, cy)
            )
            // Crisp green circular disc backing so Saarthi stands out cleanly on light surfaces
            drawCircle(
                color = pulseAccentColor.copy(alpha = if (palette.isDark) 0.24f else 0.16f + breathWave * 0.08f),
                radius = w * (0.42f + breathWave * if (mood == CompanionMood.LISTENING || mood == CompanionMood.WAITING) 0.015f else 0.03f),
                center = Offset(cx, cy)
            )
            // Subtle expanding concentric ripple ring (softened during LISTENING and calm static halo when WAITING or reduced motion)
            if (animationsEnabled && mood != CompanionMood.WAITING) {
                val ringRadius = w * (0.40f + floatPhase * if (mood == CompanionMood.LISTENING) 0.09f else 0.17f)
                val baseRingAlpha = when (mood) {
                    CompanionMood.LISTENING -> if (palette.isDark) 0.24f else 0.18f
                    else -> if (palette.isDark) 0.50f else 0.42f
                }
                val ringAlpha = ((1f - floatPhase) * baseRingAlpha).coerceIn(0f, 0.55f)
                drawCircle(
                    color = pulseAccentColor.copy(alpha = ringAlpha),
                    radius = ringRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = (w * 0.022f).coerceAtLeast(1.4f))
                )
            } else {
                // Static crisp emerald border ring when waiting calmly or reduced motion is active
                val staticAlpha = if (mood == CompanionMood.WAITING) {
                    if (palette.isDark) 0.32f else 0.24f
                } else {
                    0.28f
                }
                drawCircle(
                    color = pulseAccentColor.copy(alpha = staticAlpha),
                    radius = w * (if (mood == CompanionMood.WAITING) 0.43f + breathWave * 0.02f else 0.44f),
                    center = Offset(cx, cy),
                    style = Stroke(width = (w * 0.02f).coerceAtLeast(1.2f))
                )
            }

            // Side acoustic fins (subtle sound-wave ears)
            val finOffset = w * (0.015f * sin(phaseRad))
            val finHeight = h * (0.16f + if (mood == CompanionMood.LISTENING) smoothedAudio * 0.08f else 0f)
            drawRoundRect(
                color = bodyDeep,
                topLeft = Offset(w * 0.095f, cy - finHeight / 2f + finOffset),
                size = Size(w * 0.075f, finHeight),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            drawRoundRect(
                color = bodyDeep,
                topLeft = Offset(w * 0.83f, cy - finHeight / 2f - finOffset),
                size = Size(w * 0.075f, finHeight),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )

            // Top crest spark (Saarthi node)
            val crestStemTop = h * 0.14f
            drawLine(
                color = bodyDeep,
                start = Offset(cx, h * 0.25f),
                end = Offset(cx, crestStemTop + h * 0.03f),
                strokeWidth = w * 0.032f,
                cap = StrokeCap.Round
            )
            val crestGlowRadius = w * (0.048f + if (mood == CompanionMood.LISTENING || mood == CompanionMood.SPEAKING) 0.014f * (0.5f + 0.5f * sin(phaseRad * 3f)) else 0f)
            val crestColor = when (mood) {
                CompanionMood.CELEBRATING -> palette.warning
                CompanionMood.ERROR -> palette.warning
                CompanionMood.LISTENING -> highlight
                else -> bodyPrimary
            }
            drawCircle(
                color = crestColor,
                radius = crestGlowRadius,
                center = Offset(cx, crestStemTop)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.72f),
                radius = crestGlowRadius * 0.35f,
                center = Offset(cx - crestGlowRadius * 0.25f, crestStemTop - crestGlowRadius * 0.25f)
            )

            // Pebble rounded body with rich gradient
            val bodyLeft = w * 0.15f
            val bodyTop = h * 0.22f
            val bodyW = w * 0.70f
            val bodyH = h * 0.62f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(bodyPrimary, bodyDeep),
                    startY = bodyTop,
                    endY = bodyTop + bodyH
                ),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = CornerRadius(w * 0.30f, h * 0.28f)
            )

            // Subtle upper specular rim highlight
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(highlight.copy(alpha = 0.42f), Color.Transparent),
                    startY = bodyTop + h * 0.02f,
                    endY = bodyTop + h * 0.18f
                ),
                topLeft = Offset(bodyLeft + w * 0.11f, bodyTop + h * 0.025f),
                size = Size(bodyW - w * 0.22f, h * 0.13f),
                cornerRadius = CornerRadius(w * 0.20f, h * 0.12f)
            )

            // Inner face visor
            val faceLeft = w * 0.22f
            val faceTop = h * 0.34f
            val faceW = w * 0.56f
            val faceH = h * 0.36f
            drawRoundRect(
                color = palette.companionFace,
                topLeft = Offset(faceLeft, faceTop),
                size = Size(faceW, faceH),
                cornerRadius = CornerRadius(w * 0.22f, h * 0.18f)
            )

            // Eyes gaze offset
            val gazeX = when (mood) {
                CompanionMood.THINKING -> w * 0.028f
                CompanionMood.IDLE -> sin(phaseRad) * w * 0.018f
                CompanionMood.WELCOMING -> cos(phaseRad) * w * 0.014f
                else -> 0f
            }
            val gazeY = when (mood) {
                CompanionMood.THINKING -> -h * 0.02f
                CompanionMood.THOUGHTFUL -> -h * 0.006f
                CompanionMood.EMPATHETIC -> h * 0.016f
                CompanionMood.ENCOURAGING -> -h * 0.005f
                else -> 0f
            }

            val eyeInk = if (palette.isDark) Color(0xFFE9FBF6) else Color(0xFF15201E)
            val leftEye = Offset(w * 0.39f + gazeX, h * 0.49f + gazeY)
            val rightEye = Offset(w * 0.61f + gazeX, h * 0.49f + gazeY)
            val eyeR = w * 0.052f

            when (mood) {
                CompanionMood.CELEBRATING -> {
                    drawHappyArcEye(leftEye, eyeR * 1.15f, eyeInk, w * 0.028f)
                    drawHappyArcEye(rightEye, eyeR * 1.15f, eyeInk, w * 0.028f)
                }
                CompanionMood.PAUSED -> {
                    // Serene resting closed eyes
                    drawLine(
                        color = eyeInk,
                        start = Offset(leftEye.x - eyeR, leftEye.y),
                        end = Offset(leftEye.x + eyeR, leftEye.y),
                        strokeWidth = w * 0.026f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = eyeInk,
                        start = Offset(rightEye.x - eyeR, rightEye.y),
                        end = Offset(rightEye.x + eyeR, rightEye.y),
                        strokeWidth = w * 0.026f,
                        cap = StrokeCap.Round
                    )
                }
                else -> {
                    val baseEyeHeight = when (mood) {
                        CompanionMood.LISTENING -> 1.04f
                        CompanionMood.WAITING -> 0.94f
                        else -> 1f
                    }
                    val vScale = blinkScale.coerceAtLeast(0.08f) * baseEyeHeight
                    for (center in listOf(leftEye, rightEye)) {
                        drawRoundRect(
                            color = eyeInk,
                            topLeft = Offset(center.x - eyeR, center.y - eyeR * 1.22f * vScale),
                            size = Size(eyeR * 2f, eyeR * 2.44f * vScale),
                            cornerRadius = CornerRadius(eyeR, eyeR)
                        )
                        if (vScale > 0.45f) {
                            drawCircle(
                                color = Color.White.copy(alpha = if (palette.isDark) 0.9f else 0.95f),
                                radius = eyeR * 0.36f,
                                center = Offset(center.x - eyeR * 0.30f, center.y - eyeR * 0.42f * vScale)
                            )
                        }
                    }
                    if (mood == CompanionMood.ERROR || mood == CompanionMood.EMPATHETIC) {
                        // Gentle supportive raised brows (concerned / empathetic, not angry)
                        drawLine(
                            color = eyeInk.copy(alpha = 0.65f),
                            start = Offset(leftEye.x - eyeR * 0.95f, leftEye.y - eyeR * 1.45f),
                            end = Offset(leftEye.x + eyeR * 0.65f, leftEye.y - eyeR * 1.95f),
                            strokeWidth = w * 0.02f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = eyeInk.copy(alpha = 0.65f),
                            start = Offset(rightEye.x - eyeR * 0.65f, rightEye.y - eyeR * 1.95f),
                            end = Offset(rightEye.x + eyeR * 0.95f, rightEye.y - eyeR * 1.45f),
                            strokeWidth = w * 0.02f,
                            cap = StrokeCap.Round
                        )
                    } else if (mood == CompanionMood.THOUGHTFUL) {
                        // Calm serious straight brows for reflective pause
                        drawLine(
                            color = eyeInk.copy(alpha = 0.72f),
                            start = Offset(leftEye.x - eyeR * 1.0f, leftEye.y - eyeR * 1.75f),
                            end = Offset(leftEye.x + eyeR * 0.95f, leftEye.y - eyeR * 1.50f),
                            strokeWidth = w * 0.022f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = eyeInk.copy(alpha = 0.72f),
                            start = Offset(rightEye.x - eyeR * 0.95f, rightEye.y - eyeR * 1.50f),
                            end = Offset(rightEye.x + eyeR * 1.0f, rightEye.y - eyeR * 1.75f),
                            strokeWidth = w * 0.022f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // Soft blush cheeks
            val cheekAlpha = if (mood == CompanionMood.CELEBRATING || mood == CompanionMood.WELCOMING) 0.48f else 0.28f
            drawOval(
                color = palette.companionCheek.copy(alpha = cheekAlpha),
                topLeft = Offset(w * 0.27f, h * 0.56f),
                size = Size(w * 0.095f, h * 0.048f)
            )
            drawOval(
                color = palette.companionCheek.copy(alpha = cheekAlpha),
                topLeft = Offset(w * 0.635f, h * 0.56f),
                size = Size(w * 0.095f, h * 0.048f)
            )

            // Expressive mouth
            val mouthY = h * 0.605f
            when (mood) {
                CompanionMood.SPEAKING -> {
                    val talkH = h * (0.025f + (0.5f + 0.5f * sin(phaseRad * 4f)) * 0.038f)
                    drawRoundRect(
                        color = eyeInk,
                        topLeft = Offset(cx - w * 0.05f, mouthY - talkH / 2f),
                        size = Size(w * 0.10f, talkH),
                        cornerRadius = CornerRadius(talkH, talkH)
                    )
                }
                CompanionMood.LISTENING -> {
                    val waveAmp = 0.014f + smoothedAudio * 0.03f
                    val barW = w * 0.022f
                    val gap = w * 0.036f
                    for (i in -2..2) {
                        val weight = 1f - kotlin.math.abs(i) * 0.22f
                        val hBar = h * (0.018f + waveAmp * weight * (0.65f + 0.35f * sin(phaseRad * 3f + i)))
                        drawRoundRect(
                            color = palette.brandPrimary,
                            topLeft = Offset(cx + i * gap - barW / 2f, mouthY - hBar / 2f),
                            size = Size(barW, hBar),
                            cornerRadius = CornerRadius(barW, barW)
                        )
                    }
                }
                CompanionMood.CELEBRATING -> {
                    val path = Path().apply {
                        moveTo(cx - w * 0.075f, mouthY - h * 0.01f)
                        quadraticBezierTo(cx, mouthY + h * 0.07f, cx + w * 0.075f, mouthY - h * 0.01f)
                    }
                    drawPath(
                        path = path,
                        color = eyeInk,
                        style = Stroke(width = w * 0.026f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                CompanionMood.ERROR, CompanionMood.EMPATHETIC -> {
                    val path = Path().apply {
                        moveTo(cx - w * 0.055f, mouthY + h * 0.018f)
                        quadraticBezierTo(cx, mouthY - h * 0.016f, cx + w * 0.055f, mouthY + h * 0.018f)
                    }
                    drawPath(
                        path = path,
                        color = eyeInk,
                        style = Stroke(width = w * 0.022f, cap = StrokeCap.Round)
                    )
                }
                CompanionMood.THOUGHTFUL -> {
                    val path = Path().apply {
                        moveTo(cx - w * 0.052f, mouthY + h * 0.004f)
                        quadraticBezierTo(cx, mouthY - h * 0.008f, cx + w * 0.052f, mouthY + h * 0.004f)
                    }
                    drawPath(
                        path = path,
                        color = eyeInk,
                        style = Stroke(width = w * 0.022f, cap = StrokeCap.Round)
                    )
                }
                CompanionMood.THINKING -> {
                    drawCircle(
                        color = eyeInk,
                        radius = w * 0.024f,
                        center = Offset(cx + w * 0.02f, mouthY)
                    )
                }
                else -> {
                    val path = Path().apply {
                        moveTo(cx - w * 0.058f, mouthY - h * 0.008f)
                        quadraticBezierTo(cx, mouthY + h * 0.04f, cx + w * 0.058f, mouthY - h * 0.008f)
                    }
                    drawPath(
                        path = path,
                        color = eyeInk,
                        style = Stroke(width = w * 0.023f, cap = StrokeCap.Round)
                    )
                }
            }

            // Orbiting state accents
            if (mood == CompanionMood.THINKING) {
                for (idx in 0..2) {
                    val angle = phaseRad + idx * (2f * PI.toFloat() / 3f)
                    val dotX = w * 0.80f + cos(angle) * w * 0.06f
                    val dotY = h * 0.16f + sin(angle) * h * 0.035f
                    drawCircle(
                        color = palette.brandPrimary.copy(alpha = 0.45f + idx * 0.22f),
                        radius = w * 0.026f,
                        center = Offset(dotX, dotY)
                    )
                }
            }

            if (mood == CompanionMood.CELEBRATING) {
                drawSparkle(Offset(w * 0.16f, h * 0.22f), w * 0.06f, palette.warning, floatPhase * 90f)
                drawSparkle(Offset(w * 0.84f, h * 0.19f), w * 0.055f, palette.brandPrimary, -floatPhase * 90f)
                drawSparkle(Offset(w * 0.86f, h * 0.72f), w * 0.04f, palette.warning.copy(alpha = 0.85f), floatPhase * 60f)
            }
        }
    }
}

private fun DrawScope.drawHappyArcEye(center: Offset, radius: Float, color: Color, strokeWidth: Float) {
    val path = Path().apply {
        moveTo(center.x - radius, center.y + radius * 0.35f)
        quadraticBezierTo(center.x, center.y - radius * 0.95f, center.x + radius, center.y + radius * 0.35f)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color, rotationDeg: Float) {
    rotate(degrees = rotationDeg, pivot = center) {
        val path = Path().apply {
            moveTo(center.x, center.y - radius)
            quadraticBezierTo(center.x, center.y, center.x + radius, center.y)
            quadraticBezierTo(center.x, center.y, center.x, center.y + radius)
            quadraticBezierTo(center.x, center.y, center.x - radius, center.y)
            quadraticBezierTo(center.x, center.y, center.x, center.y - radius)
            close()
        }
        drawPath(path, color = color)
    }
}
