package com.yash.futureyou.presentation.components

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yash.futureyou.presentation.designsystem.ExtendedColors
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.MotionTokens
import com.yash.futureyou.presentation.designsystem.rememberAnimationsEnabled
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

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
    ERROR,

    /** Onboarding reality-check beat: firm slanted brows, steady gaze, still upright posture, subtle amber halo. */
    SERIOUS,

    /** Onboarding wake-up beat: drooped eyelids, head tilt down, slight slump, muted slate halo, slow exhale. */
    DISAPPOINTED
}

fun CompanionMood.defaultContentDescription(): String = when (this) {
    CompanionMood.IDLE -> "Noor, your communication coach"
    CompanionMood.WELCOMING -> "Noor welcoming you"
    CompanionMood.LISTENING -> "Noor listening calmly"
    CompanionMood.THINKING -> "Noor thinking with you"
    CompanionMood.THOUGHTFUL -> "Noor reflecting thoughtfully"
    CompanionMood.EMPATHETIC -> "Noor offering gentle support"
    CompanionMood.WAITING -> "Noor waiting patiently while your reflection is processed"
    CompanionMood.SPEAKING -> "Noor speaking"
    CompanionMood.CELEBRATING -> "Noor celebrating your progress"
    CompanionMood.ENCOURAGING -> "Noor encouraging you"
    CompanionMood.PAUSED -> "Noor paused"
    CompanionMood.ERROR -> "Noor alerting you to an issue"
    CompanionMood.SERIOUS -> "Noor serious and honest"
    CompanionMood.DISAPPOINTED -> "Noor disappointed but caring"
}

/**
 * Noor — an original, minimal geometric pebble companion for The Future You.
 *
 * Rendering contract: every screen talks to Noor only through this composable signature, so the
 * internal renderer can later be swapped (for example to a single Rive state machine) without
 * touching any call site. The current renderer is a pure Compose Canvas vector rig:
 *  - zero bitmap/PNG frame sequences and zero extra dependencies,
 *  - geometry lives in a fixed 256 x 256 logical space and is scaled once per draw,
 *  - reusable Path / Stroke / Brush objects are cached with `remember`,
 *  - animated values are read only inside `graphicsLayer` / the draw lambda so per-frame updates
 *    skip recomposition and only invalidate the layer or draw phase,
 *  - reduced motion renders a static expressive pose per mood (no idle loops or blinks).
 *
 * Palette: only design-system tokens are used (companionBody, companionBodyDeep,
 * companionHighlight, companionCheek, companionFace, companionRing, warning and the slate
 * accent token exposed as `palette.info`, i.e. SlateAccent / DarkAccent), plus alpha/tone blends.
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

    // Prefer the bundled Rive rig when res/raw/noor_companion.riv is present and satisfies the
    // CompanionRiveContract; otherwise (or while it loads / on any failure) render the Compose
    // Canvas rig below. Both paths share this single call site so callers never change.
    CompanionRiveOrCanvas(
        mood = mood,
        modifier = modifier,
        size = size,
        audioLevel = audioLevel,
        contentDescription = contentDescription,
        isDark = palette.isDark,
        animationsEnabled = animationsEnabled,
        canvasFallback = {
            CompanionCanvasCharacter(
                mood = mood,
                modifier = modifier,
                size = size,
                audioLevel = audioLevel,
                contentDescription = contentDescription
            )
        }
    )
}

@Composable
private fun CompanionCanvasCharacter(
    mood: CompanionMood,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    audioLevel: Float = 0f,
    contentDescription: String? = null
) {
    val palette = FutureYouThemeTokens.colors
    val animationsEnabled = rememberAnimationsEnabled()

    // ---- Idle motion clocks -------------------------------------------------------------
    // One slow master loop (6 s) and integer cycle multipliers per mood keep motion seamless
    // while staying smooth when the shared onboarding character changes mood in place.
    val infinite = rememberInfiniteTransition(label = "noor_loop")
    val phaseState: State<Float> = if (animationsEnabled) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "noor_phase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val blinkState: State<Float> = if (animationsEnabled && mood != CompanionMood.CELEBRATING && mood != CompanionMood.PAUSED) {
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
            label = "noor_blink"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    val smoothedAudioState: State<Float> = animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = if (animationsEnabled) tween(durationMillis = 90) else snap(),
        label = "noor_audio"
    )

    // ---- Pose animation -----------------------------------------------------------------
    // When mood changes on a mounted instance, brows, eyelids, gaze, mouth, posture and arms
    // tween to the new pose instead of snapping / recreating the character.
    val poseTransition = updateTransition(targetState = mood, label = "noor_pose")
    val tiltState = poseTransition.animatePose(animationsEnabled, "noor_tilt") { it.tilt }
    val slumpState = poseTransition.animatePose(animationsEnabled, "noor_slump") { it.slump }
    val browSlantState = poseTransition.animatePose(animationsEnabled, "noor_brow_slant") { it.browSlant }
    val browLiftState = poseTransition.animatePose(animationsEnabled, "noor_brow_lift") { it.browLift }
    val eyeOpenState = poseTransition.animatePose(animationsEnabled, "noor_eye_open") { it.eyeOpen }
    val eyeSmileState = poseTransition.animatePose(animationsEnabled, "noor_eye_smile") { it.eyeSmile }
    val gazeXState = poseTransition.animatePose(animationsEnabled, "noor_gaze_x") { it.gazeX }
    val gazeYState = poseTransition.animatePose(animationsEnabled, "noor_gaze_y") { it.gazeY }
    val mouthCurveState = poseTransition.animatePose(animationsEnabled, "noor_mouth_curve") { it.mouthCurve }
    val mouthFlatState = poseTransition.animatePose(animationsEnabled, "noor_mouth_flat") { it.mouthFlat }
    val wobbleState = poseTransition.animatePose(animationsEnabled, "noor_wobble") { it.wobble }
    val cheekState = poseTransition.animatePose(animationsEnabled, "noor_cheek") { it.cheek }
    val armLxState = poseTransition.animatePose(animationsEnabled, "noor_arm_lx") { it.armLx }
    val armLyState = poseTransition.animatePose(animationsEnabled, "noor_arm_ly") { it.armLy }
    val armRxState = poseTransition.animatePose(animationsEnabled, "noor_arm_rx") { it.armRx }
    val armRyState = poseTransition.animatePose(animationsEnabled, "noor_arm_ry") { it.armRy }
    val propState = poseTransition.animatePose(animationsEnabled, "noor_props") { it.prop }

    // ---- Cached colors (tokens only; derived tone blends are recomputed only on theme/mood) ----
    val isDark = palette.isDark
    val lineColor = if (isDark) palette.companionHighlight else palette.companionBodyDeep
    val scleraColor = if (isDark) palette.companionHighlight else lerpColor(palette.companionHighlight, palette.companionFace, 0.55f)
    val pupilColor = palette.companionBodyDeep
    val glintColor = if (isDark) palette.companionHighlight else palette.companionFace
    val lidColor = palette.companionFace

    val bodyPrimary = when (mood) {
        CompanionMood.ERROR -> palette.warning
        else -> palette.companionBody
    }
    val bodyDeep = when (mood) {
        CompanionMood.ERROR -> darken(palette.warning, 0.72f)
        else -> palette.companionBodyDeep
    }
    val highlightColor = palette.companionHighlight
    val cheekColor = palette.companionCheek

    val haloAccent = when (mood) {
        CompanionMood.SERIOUS, CompanionMood.ERROR -> palette.warning
        CompanionMood.DISAPPOINTED, CompanionMood.EMPATHETIC -> palette.info
        else -> palette.companionBody
    }
    val waveColor = palette.companionHighlight
    val slateColor = palette.info

    val bodyShadeBrush = remember(bodyPrimary, bodyDeep) {
        Brush.verticalGradient(
            colors = listOf(bodyPrimary, bodyPrimary, bodyDeep),
            startY = 34f,
            endY = 210f
        )
    }
    val glowBrush = remember(haloAccent) {
        Brush.radialGradient(
            colors = listOf(
                haloAccent.copy(alpha = 0.85f),
                haloAccent.copy(alpha = 0.26f),
                Color.Transparent
            ),
            center = Offset(128f, 128f),
            radius = 142f
        )
    }

    // ---- Cached geometry / strokes (logical 256 space) ----------------------------------
    val rig = remember { NoorRig() }
    val rippleStroke = remember { Stroke(width = 5.5f) }
    val mouthStroke = remember { Stroke(width = 7.5f, cap = StrokeCap.Round, join = StrokeJoin.Round) }
    val waveStroke = remember { Stroke(width = 5.5f, cap = StrokeCap.Round) }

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
                val unit = this.size.width / 256f
                val phase = phaseState.value
                val phaseRad = phase * TWO_PI
                val slump = slumpState.value
                val celebrating = mood == CompanionMood.CELEBRATING
                val air = if (animationsEnabled && celebrating) abs(sin(phaseRad * 3f)) else 0f
                val bob = if (!animationsEnabled) {
                    0f
                } else {
                    when (mood) {
                        CompanionMood.CELEBRATING -> -air * 18f
                        CompanionMood.SPEAKING -> sin(phaseRad * 2f) * 2.2f
                        CompanionMood.SERIOUS, CompanionMood.DISAPPOINTED, CompanionMood.PAUSED -> 0f
                        else -> sin(phaseRad * 2f) * 2.8f
                    }
                }
                val swayAmp = when (mood) {
                    CompanionMood.CELEBRATING -> 2.2f
                    CompanionMood.SERIOUS, CompanionMood.DISAPPOINTED, CompanionMood.PAUSED -> 0f
                    CompanionMood.THINKING -> 0.8f
                    else -> 1.0f
                }
                val sway = if (animationsEnabled) sin(phaseRad * 2f) * swayAmp else 0f
                val breath = if (animationsEnabled && (mood == CompanionMood.DISAPPOINTED || mood == CompanionMood.PAUSED)) {
                    sin(phaseRad * 2f) * 0.012f
                } else {
                    0f
                }
                // Whole-body motion happens on the render layer: no recomposition per frame.
                translationY = (bob + slump * 3f) * unit
                rotationZ = tiltState.value + sway
                scaleX = 1f + slump * 0.035f - air * 0.025f
                scaleY = 1f - slump * 0.055f + air * 0.04f - breath
                transformOrigin = TransformOrigin(0.5f, 0.9f)
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val phase = phaseState.value
            val phaseRad = phase * TWO_PI
            val blink = blinkState.value
            val audio = smoothedAudioState.value
            val slump = slumpState.value
            val browSlant = browSlantState.value
            val browLift = browLiftState.value
            val eyeOpen = eyeOpenState.value
            val eyeSmile = eyeSmileState.value
            val gazeX = gazeXState.value
            val gazeY = gazeYState.value
            val mouthCurve = mouthCurveState.value
            val mouthFlat = mouthFlatState.value
            val wobble = wobbleState.value
            val cheek = cheekState.value
            val armLx = armLxState.value
            val armLy = armLyState.value
            val armRx = armRxState.value
            val armRy = armRyState.value
            val propAlpha = propState.value

            val celebrating = mood == CompanionMood.CELEBRATING
            val listening = mood == CompanionMood.LISTENING
            val speaking = mood == CompanionMood.SPEAKING
            val audioEnergy = if (animationsEnabled) audio else 0f
            val air = if (animationsEnabled && celebrating) abs(sin(phaseRad * 3f)) else 0f
            val bob = if (!animationsEnabled) {
                0f
            } else {
                when (mood) {
                    CompanionMood.CELEBRATING -> -air * 18f
                    CompanionMood.SPEAKING -> sin(phaseRad * 2f) * 2.2f
                    CompanionMood.SERIOUS, CompanionMood.DISAPPOINTED, CompanionMood.PAUSED -> 0f
                    else -> sin(phaseRad * 2f) * 2.8f
                }
            }
            // Inverse of the layer translation keeps the ground shadow planted on the floor.
            val groundY = 238f - (bob + slump * 3f)
            val breathe = if (animationsEnabled) 0.5f + 0.5f * sin(phaseRad * 2f) else 0.5f

            val scaleFactor = this.size.width / 256f
            scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = Offset.Zero) {

                // 1. Soft ground oval shadow (shrinks/fades as Noor jumps or floats up).
                val shadowScale = 1f - air * 0.22f
                drawOval(
                    color = if (isDark) bodyDeep else palette.companionRing.copy(alpha = 1f),
                    topLeft = Offset(128f - 76f * shadowScale, groundY - 11f * (0.8f + 0.2f * shadowScale)),
                    size = Size(152f * shadowScale, 22f * (0.8f + 0.2f * shadowScale)),
                    alpha = (if (isDark) 0.55f else 0.30f) * (1f - air * 0.28f)
                )

                // 2. Halo: breathing glow + flat backing disc + ripple/static ring.
                val glowAlpha = when (mood) {
                    CompanionMood.SERIOUS -> 0.46f
                    CompanionMood.DISAPPOINTED -> 0.36f
                    CompanionMood.EMPATHETIC -> 0.42f
                    CompanionMood.WAITING -> 0.42f + breathe * 0.12f
                    CompanionMood.ERROR -> 0.55f + breathe * 0.15f
                    else -> (0.50f + breathe * 0.24f + if (listening || speaking) audioEnergy * 0.22f else 0f)
                }.coerceIn(0f, 1f)
                val glowRadius = when {
                    listening || speaking -> 138f * (0.98f + audioEnergy * 0.07f)
                    else -> 138f * (0.95f + breathe * 0.05f)
                }
                drawCircle(brush = glowBrush, radius = glowRadius, center = Offset(128f, 128f), alpha = glowAlpha)

                val discAlpha = when {
                    mood == CompanionMood.SERIOUS -> 0.10f
                    mood == CompanionMood.DISAPPOINTED -> 0.09f
                    listening || speaking -> 0.11f + audioEnergy * 0.06f
                    else -> (if (isDark) 0.17f else 0.11f) + breathe * 0.05f
                }
                drawCircle(
                    color = haloAccent,
                    radius = 104f + breathe * 4f,
                    center = Offset(128f, 128f),
                    alpha = discAlpha
                )
                val ringAnimated = animationsEnabled && mood != CompanionMood.WAITING &&
                    mood != CompanionMood.PAUSED && mood != CompanionMood.SERIOUS &&
                    mood != CompanionMood.DISAPPOINTED
                if (ringAnimated) {
                    val ringAlpha = ((1f - phase) * (if (isDark) 0.44f else 0.38f)).coerceIn(0f, 0.5f)
                    drawCircle(
                        color = haloAccent,
                        radius = 102f + phase * 44f,
                        center = Offset(128f, 128f),
                        alpha = ringAlpha,
                        style = rippleStroke
                    )
                } else {
                    drawCircle(
                        color = haloAccent,
                        radius = 106f + if (mood == CompanionMood.WAITING) breathe * 4f else 0f,
                        center = Offset(128f, 128f),
                        alpha = if (mood == CompanionMood.SERIOUS || mood == CompanionMood.DISAPPOINTED) 0.20f else 0.28f,
                        style = rippleStroke
                    )
                }

                // 3. Stubby capsule arms behind the body (pivoted at the shoulders).
                val armWave = if (!animationsEnabled) {
                    0f
                } else {
                    when (mood) {
                        CompanionMood.WELCOMING, CompanionMood.ENCOURAGING -> sin(phaseRad * 4f) * 0.30f
                        CompanionMood.CELEBRATING -> sin(phaseRad * 3f) * 0.16f
                        CompanionMood.SPEAKING -> sin(phaseRad * 3f) * 0.16f
                        else -> 0f
                    }
                }
                drawNoorArm(
                    shoulderX = 56f, shoulderY = 148f,
                    vx = armLx, vy = armLy,
                    wave = if (celebrating) -armWave else 0f,
                    limbColor = bodyDeep, handColor = bodyPrimary
                )
                drawNoorArm(
                    shoulderX = 200f, shoulderY = 148f,
                    vx = armRx, vy = armRy,
                    wave = armWave,
                    limbColor = bodyDeep, handColor = bodyPrimary
                )

                // 4. Little two-leaf sprout peeking above the pebble.
                drawLine(
                    color = bodyDeep,
                    start = Offset(128f, 46f),
                    end = Offset(128f, 26f),
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
                rotate(degrees = -34f, pivot = Offset(128f, 26f)) {
                    drawOval(
                        color = highlightColor,
                        topLeft = Offset(109f, 16f),
                        size = Size(20f, 11f),
                        alpha = 0.92f
                    )
                }
                rotate(degrees = 34f, pivot = Offset(128f, 26f)) {
                    drawOval(
                        color = highlightColor,
                        topLeft = Offset(127f, 16f),
                        size = Size(20f, 11f),
                        alpha = 0.92f
                    )
                }

                // 5. Flat modern pebble body + subtle inner shade (gradient cached) + rim highlight.
                drawRoundRect(
                    brush = bodyShadeBrush,
                    topLeft = Offset(38f, 34f),
                    size = Size(180f, 176f),
                    cornerRadius = CornerRadius(64f, 64f)
                )
                drawOval(
                    color = highlightColor,
                    topLeft = Offset(70f, 50f),
                    size = Size(58f, 17f),
                    alpha = 0.40f
                )

                // 6. Face panel, soft cheeks, oval face.
                drawRoundRect(
                    color = palette.companionFace,
                    topLeft = Offset(56f, 82f),
                    size = Size(144f, 98f),
                    cornerRadius = CornerRadius(46f, 46f)
                )
                if (cheek > 0.02f) {
                    drawOval(
                        color = cheekColor,
                        topLeft = Offset(59f, 155f),
                        size = Size(22f, 11f),
                        alpha = 0.42f * cheek
                    )
                    drawOval(
                        color = cheekColor,
                        topLeft = Offset(175f, 155f),
                        size = Size(22f, 11f),
                        alpha = 0.42f * cheek
                    )
                }

                // 7. Oversized expressive eyes: clipped sclera + movable pupil + drooping upper lid.
                val effectiveEyeOpen = (eyeOpen * blink).coerceIn(0f, 1.15f)
                if (eyeSmile > 0.6f) {
                    // Happy closed arc eyes (celebrating / big smile)
                    drawPath(path = rig.happyLeftEye, color = lineColor, style = mouthStroke)
                    drawPath(path = rig.happyRightEye, color = lineColor, style = mouthStroke)
                } else {
                    val idleGlance = if (animationsEnabled && (mood == CompanionMood.IDLE || mood == CompanionMood.WELCOMING || mood == CompanionMood.ENCOURAGING)) {
                        sin(phaseRad * 2f) * 1.6f
                    } else {
                        0f
                    }
                    val px = (gazeX + idleGlance).coerceIn(-10f, 10f)
                    val py = gazeY.coerceIn(-8f, 9f)
                    drawNoorEye(rig.leftEyeClip, 96f, 130f, effectiveEyeOpen, px, py, scleraColor, pupilColor, glintColor, lidColor, lineColor)
                    drawNoorEye(rig.rightEyeClip, 160f, 130f, effectiveEyeOpen, px, py, scleraColor, pupilColor, glintColor, lidColor, lineColor)
                }

                // 8. Articulated brows: slant, lift and curve carry most of the emotion.
                val browBaseY = 90f - browLift
                drawNoorBrow(eyeCx = 96f, dir = -1f, baseY = browBaseY, slant = browSlant, color = lineColor, alpha = 0.88f)
                drawNoorBrow(eyeCx = 160f, dir = 1f, baseY = browBaseY, slant = browSlant, color = lineColor, alpha = 0.88f)

                // 9. Modular mouth: talking capsule / listening bars / thinking "o" / curve-flat-wobble.
                when (mood) {
                    CompanionMood.SPEAKING -> {
                        val talk = if (animationsEnabled) {
                            (0.30f + 0.70f * audioEnergy) * (0.78f + 0.22f * sin(phaseRad * 12f))
                        } else {
                            0.45f
                        }.coerceIn(0f, 1f)
                        val openH = 7f + 17f * talk
                        val openW = 26f + 8f * talk
                        drawRoundRect(
                            color = lineColor,
                            topLeft = Offset(128f - openW / 2f, 165f - openH / 2f),
                            size = Size(openW, openH),
                            cornerRadius = CornerRadius(openH / 2f, openH / 2f)
                        )
                    }
                    CompanionMood.LISTENING -> {
                        val energy = 0.35f + 0.65f * audioEnergy
                        for (i in -2..2) {
                            val weight = 1f - 0.18f * abs(i)
                            val osc = if (animationsEnabled) {
                                0.5f + 0.5f * sin(phaseRad * 12f + i * 1.1f)
                            } else {
                                0.35f + 0.15f * weight
                            }
                            val barH = (7f + 17f * energy * weight * (0.35f + 0.65f * osc)).coerceIn(6f, 30f)
                            drawRoundRect(
                                color = lineColor,
                                topLeft = Offset(128f + i * 10f - 3f, 164f - barH / 2f),
                                size = Size(6f, barH),
                                cornerRadius = CornerRadius(3f, 3f)
                            )
                        }
                    }
                    CompanionMood.THINKING -> {
                        drawCircle(color = lineColor, radius = 6.5f, center = Offset(137f, 163f))
                    }
                    CompanionMood.PAUSED -> {
                        drawLine(
                            color = lineColor,
                            start = Offset(118f, 162f),
                            end = Offset(138f, 162f),
                            strokeWidth = 7f,
                            cap = StrokeCap.Round
                        )
                    }
                    else -> {
                        rig.mouth.rewind()
                        if (wobble > 0.2f) {
                            // Soft wobbly droop for disappointed / empathetic / error beats.
                            rig.mouth.moveTo(108f, 163f)
                            rig.mouth.quadraticBezierTo(118f, 163f - 8f * wobble, 128f, 161f)
                            rig.mouth.quadraticBezierTo(138f, 163f + 6f * wobble, 148f, 160f)
                        } else {
                            val halfW = 16f + mouthCurve.coerceAtLeast(0f) * 3f
                            val rawDy = if (mouthCurve >= 0f) 6f + mouthCurve * 10f else mouthCurve * 18f
                            val dy = rawDy * (1f - mouthFlat)
                            rig.mouth.moveTo(128f - halfW, 160f)
                            rig.mouth.quadraticBezierTo(128f, 160f + dy, 128f + halfW, 160f)
                        }
                        drawPath(path = rig.mouth, color = lineColor, style = mouthStroke)
                    }
                }

                // 10. Cheap vector mood props, faded in only while their mood is active.
                if (propAlpha > 0.02f) {
                    drawNoorProps(
                        mood = mood,
                        alpha = propAlpha,
                        phase = phase,
                        phaseRad = phaseRad,
                        audioEnergy = audioEnergy,
                        animationsEnabled = animationsEnabled,
                        palette = palette,
                        rig = rig,
                        waveColor = waveColor,
                        waveStroke = waveStroke,
                        slateColor = slateColor
                    )
                }
            }
        }
    }
}

// =============================================================================
// Pose table — one static expressive pose per mood (also the reduced-motion pose).
// Arm values are vectors in logical px from each shoulder; drawNoorArm normalizes length.
// =============================================================================

private data class NoorPose(
    val tilt: Float,
    val slump: Float,
    val browSlant: Float,
    val browLift: Float,
    val eyeOpen: Float,
    val eyeSmile: Float,
    val gazeX: Float,
    val gazeY: Float,
    val mouthCurve: Float,
    val mouthFlat: Float,
    val wobble: Float,
    val cheek: Float,
    val armLx: Float,
    val armLy: Float,
    val armRx: Float,
    val armRy: Float,
    val prop: Float
)

private val NoorPoses: Map<CompanionMood, NoorPose> = mapOf(
    CompanionMood.IDLE to NoorPose(
        tilt = 0f, slump = 0f, browSlant = 0f, browLift = 2f, eyeOpen = 1f, eyeSmile = 0f,
        gazeX = 0f, gazeY = 0f, mouthCurve = 0.10f, mouthFlat = 0f, wobble = 0f, cheek = 0.60f,
        armLx = -17f, armLy = 50f, armRx = 17f, armRy = 50f, prop = 0f
    ),
    CompanionMood.WELCOMING to NoorPose(
        tilt = 5f, slump = 0f, browSlant = -0.15f, browLift = 5f, eyeOpen = 1.05f, eyeSmile = 0.25f,
        gazeX = 2f, gazeY = 0f, mouthCurve = 0.85f, mouthFlat = 0f, wobble = 0f, cheek = 1f,
        armLx = -20f, armLy = 48f, armRx = 36f, armRy = -34f, prop = 0f
    ),
    CompanionMood.LISTENING to NoorPose(
        tilt = -2f, slump = 0f, browSlant = -0.10f, browLift = 4f, eyeOpen = 1.12f, eyeSmile = 0f,
        gazeX = 0f, gazeY = 0f, mouthCurve = 0.20f, mouthFlat = 0f, wobble = 0f, cheek = 0.70f,
        armLx = -22f, armLy = 46f, armRx = 22f, armRy = 46f, prop = 1f
    ),
    CompanionMood.THINKING to NoorPose(
        tilt = 6f, slump = 0f, browSlant = 0.25f, browLift = 3f, eyeOpen = 0.95f, eyeSmile = 0f,
        gazeX = 7f, gazeY = -6f, mouthCurve = 0f, mouthFlat = 0f, wobble = 0f, cheek = 0.45f,
        armLx = -16f, armLy = 52f, armRx = -34f, armRy = 24f, prop = 1f
    ),
    CompanionMood.THOUGHTFUL to NoorPose(
        tilt = -2f, slump = 0f, browSlant = 0.15f, browLift = 0f, eyeOpen = 0.92f, eyeSmile = 0f,
        gazeX = -2f, gazeY = -4f, mouthCurve = 0.05f, mouthFlat = 0.85f, wobble = 0f, cheek = 0.55f,
        armLx = -18f, armLy = 50f, armRx = 18f, armRy = 50f, prop = 0f
    ),
    CompanionMood.EMPATHETIC to NoorPose(
        tilt = -5f, slump = 0.25f, browSlant = -0.70f, browLift = 3f, eyeOpen = 0.90f, eyeSmile = 0f,
        gazeX = 0f, gazeY = 5f, mouthCurve = -0.25f, mouthFlat = 0f, wobble = 0.35f, cheek = 0.50f,
        armLx = -22f, armLy = 46f, armRx = 34f, armRy = 22f, prop = 1f
    ),
    CompanionMood.WAITING to NoorPose(
        tilt = 0f, slump = 0f, browSlant = 0f, browLift = 2f, eyeOpen = 0.90f, eyeSmile = 0f,
        gazeX = 0f, gazeY = 0f, mouthCurve = 0.15f, mouthFlat = 0f, wobble = 0f, cheek = 0.50f,
        armLx = -17f, armLy = 50f, armRx = 17f, armRy = 50f, prop = 0f
    ),
    CompanionMood.SPEAKING to NoorPose(
        tilt = 0f, slump = 0f, browSlant = -0.10f, browLift = 4f, eyeOpen = 1.02f, eyeSmile = 0f,
        gazeX = 0f, gazeY = 0f, mouthCurve = 0.40f, mouthFlat = 0f, wobble = 0f, cheek = 0.90f,
        armLx = -20f, armLy = 48f, armRx = 30f, armRy = 14f, prop = 1f
    ),
    CompanionMood.CELEBRATING to NoorPose(
        tilt = 0f, slump = 0f, browSlant = -0.15f, browLift = 6f, eyeOpen = 1f, eyeSmile = 1f,
        gazeX = 0f, gazeY = 0f, mouthCurve = 1f, mouthFlat = 0f, wobble = 0f, cheek = 1f,
        armLx = -34f, armLy = -40f, armRx = 34f, armRy = -40f, prop = 1f
    ),
    CompanionMood.ENCOURAGING to NoorPose(
        tilt = -5f, slump = 0f, browSlant = -0.20f, browLift = 5f, eyeOpen = 1.02f, eyeSmile = 0.30f,
        gazeX = 0f, gazeY = 0f, mouthCurve = 0.80f, mouthFlat = 0f, wobble = 0f, cheek = 0.95f,
        armLx = -20f, armLy = 48f, armRx = 38f, armRy = -30f, prop = 1f
    ),
    CompanionMood.PAUSED to NoorPose(
        tilt = 0f, slump = 0.20f, browSlant = 0f, browLift = 1f, eyeOpen = 0f, eyeSmile = 0f,
        gazeX = 0f, gazeY = 0f, mouthCurve = 0.10f, mouthFlat = 0f, wobble = 0f, cheek = 0.45f,
        armLx = -14f, armLy = 52f, armRx = 14f, armRy = 52f, prop = 0f
    ),
    CompanionMood.ERROR to NoorPose(
        tilt = -3f, slump = 0.20f, browSlant = -0.45f, browLift = 7f, eyeOpen = 1.05f, eyeSmile = 0f,
        gazeX = 0f, gazeY = 0f, mouthCurve = -0.50f, mouthFlat = 0f, wobble = 0.60f, cheek = 0.35f,
        armLx = -34f, armLy = 6f, armRx = 34f, armRy = 6f, prop = 1f
    ),
    CompanionMood.SERIOUS to NoorPose(
        tilt = 0f, slump = 0f, browSlant = 0.95f, browLift = -1f, eyeOpen = 0.82f, eyeSmile = 0f,
        gazeX = 0f, gazeY = 0f, mouthCurve = 0f, mouthFlat = 1f, wobble = 0f, cheek = 0.30f,
        armLx = -15f, armLy = 52f, armRx = 15f, armRy = 52f, prop = 1f
    ),
    CompanionMood.DISAPPOINTED to NoorPose(
        tilt = 6f, slump = 1f, browSlant = -0.55f, browLift = -2f, eyeOpen = 0.58f, eyeSmile = 0f,
        gazeX = 1f, gazeY = 6f, mouthCurve = -0.85f, mouthFlat = 0f, wobble = 0.90f, cheek = 0.30f,
        armLx = -11f, armLy = 56f, armRx = 11f, armRy = 56f, prop = 1f
    )
)

private fun poseSpec(animationsEnabled: Boolean): FiniteAnimationSpec<Float> =
    if (animationsEnabled) {
        tween(durationMillis = 420, easing = MotionTokens.easeEmphasized)
    } else {
        snap()
    }

@Composable
private fun Transition<CompanionMood>.animatePose(
    animationsEnabled: Boolean,
    label: String,
    selector: (NoorPose) -> Float
): State<Float> = animateFloat(
    transitionSpec = { poseSpec(animationsEnabled) },
    label = label
) { state -> selector(NoorPoses.getValue(state)) }

// =============================================================================
// Drawing helpers (all coordinates are in the 256 x 256 logical space)
// =============================================================================

private class NoorRig {
    val leftEyeClip: Path = Path().apply {
        addRoundRect(RoundRect(Rect(71f, 102f, 121f, 158f), CornerRadius(25f, 25f)))
    }
    val rightEyeClip: Path = Path().apply {
        addRoundRect(RoundRect(Rect(135f, 102f, 185f, 158f), CornerRadius(25f, 25f)))
    }
    val happyLeftEye: Path = Path().apply {
        moveTo(75f, 134f)
        quadraticBezierTo(96f, 110f, 117f, 134f)
    }
    val happyRightEye: Path = Path().apply {
        moveTo(139f, 134f)
        quadraticBezierTo(160f, 110f, 181f, 134f)
    }
    val mouth: Path = Path()

    /** 4-point sparkle centered on the origin, radius 12. */
    val star: Path = Path().apply {
        moveTo(0f, -12f)
        quadraticBezierTo(2.5f, -2.5f, 12f, 0f)
        quadraticBezierTo(2.5f, 2.5f, 0f, 12f)
        quadraticBezierTo(-2.5f, 2.5f, -12f, 0f)
        quadraticBezierTo(-2.5f, -2.5f, 0f, -12f)
        close()
    }

    /** Soft heart centered near the origin, about 22 px wide. */
    val heart: Path = Path().apply {
        moveTo(0f, 8f)
        cubicTo(-2f, 4f, -11f, 1f, -11f, -5f)
        cubicTo(-11f, -10f, -7f, -12f, -3.5f, -11.5f)
        cubicTo(-1.5f, -11f, -0.5f, -9.5f, 0f, -8f)
        cubicTo(0.5f, -9.5f, 1.5f, -11f, 3.5f, -11.5f)
        cubicTo(7f, -12f, 11f, -10f, 11f, -5f)
        cubicTo(11f, 1f, 2f, 4f, 0f, 8f)
        close()
    }

    /** Slate droplet centered near the origin. */
    val droplet: Path = Path().apply {
        moveTo(0f, -10f)
        cubicTo(7f, -1f, 9f, 3f, 6f, 7f)
        cubicTo(3f, 10f, -3f, 10f, -6f, 7f)
        cubicTo(-9f, 3f, -7f, -1f, 0f, -10f)
        close()
    }
}

private fun DrawScope.drawNoorArm(
    shoulderX: Float,
    shoulderY: Float,
    vx: Float,
    vy: Float,
    wave: Float,
    limbColor: Color,
    handColor: Color
) {
    val length = sqrt(vx * vx + vy * vy)
    if (length < 0.001f) return
    val cosW = cos(wave)
    val sinW = sin(wave)
    val rx = (vx * cosW - vy * sinW) / length
    val ry = (vx * sinW + vy * cosW) / length
    val handX = shoulderX + rx * 52f
    val handY = shoulderY + ry * 52f
    drawLine(
        color = limbColor,
        start = Offset(shoulderX, shoulderY),
        end = Offset(handX, handY),
        strokeWidth = 21f,
        cap = StrokeCap.Round
    )
    drawCircle(color = handColor, radius = 12.5f, center = Offset(handX, handY))
}

private fun DrawScope.drawNoorEye(
    clip: Path,
    cx: Float,
    cy: Float,
    open: Float,
    gazeX: Float,
    gazeY: Float,
    sclera: Color,
    pupil: Color,
    glint: Color,
    lid: Color,
    line: Color
) {
    if (open <= 0.14f) {
        // Serene closed eye.
        drawLine(
            color = line,
            start = Offset(cx - 17f, cy + 3f),
            end = Offset(cx + 17f, cy + 3f),
            strokeWidth = 7f,
            cap = StrokeCap.Round
        )
        return
    }
    clipPath(clip) {
        drawRect(color = sclera)
        val px = cx + gazeX
        val py = cy + gazeY + 1f
        drawCircle(color = pupil, radius = 11.5f, center = Offset(px, py))
        drawCircle(color = glint, radius = 3.3f, center = Offset(px - 4f, py - 4.5f))
        // Upper eyelid: covers more of the eye as `open` decreases.
        val lidBottom = 95f + 63f * (1f - open.coerceIn(0f, 1f))
        if (lidBottom > 95f) {
            drawRect(color = lid, topLeft = Offset(66f, 96f), size = Size(126f, lidBottom - 96f))
        }
    }
}

private fun DrawScope.drawNoorBrow(
    eyeCx: Float,
    dir: Float,
    baseY: Float,
    slant: Float,
    color: Color,
    alpha: Float
) {
    val innerX = eyeCx - dir * 16f
    val outerX = eyeCx + dir * 22f
    val innerY = baseY + slant * 7f
    val outerY = baseY - slant * 4f
    drawLine(
        color = color,
        start = Offset(innerX, innerY),
        end = Offset(outerX, outerY),
        strokeWidth = 7.5f,
        cap = StrokeCap.Round,
        alpha = alpha
    )
}

private fun DrawScope.drawNoorProps(
    mood: CompanionMood,
    alpha: Float,
    phase: Float,
    phaseRad: Float,
    audioEnergy: Float,
    animationsEnabled: Boolean,
    palette: ExtendedColors,
    rig: NoorRig,
    waveColor: Color,
    waveStroke: Stroke,
    slateColor: Color
) {
    when (mood) {
        CompanionMood.CELEBRATING -> {
            val spin = if (animationsEnabled) phase * 360f * 1.5f else 0f
            val twinkle = if (animationsEnabled) 0.85f + 0.15f * sin(phaseRad * 3f) else 1f
            drawStar(rig.star, 52f, 60f, 1.0f * twinkle, palette.warning, spin, alpha)
            drawStar(rig.star, 208f, 52f, 0.85f * twinkle, palette.companionHighlight, -spin, alpha)
            drawStar(rig.star, 218f, 182f, 0.60f * twinkle, palette.warning, spin * 0.7f, alpha)
        }
        CompanionMood.LISTENING, CompanionMood.SPEAKING -> {
            val energy = (if (mood == CompanionMood.SPEAKING) 0.30f else 0.25f) +
                (if (animationsEnabled) 0.70f * audioEnergy else 0.25f)
            val waveAlpha = alpha * (0.28f + 0.55f * energy)
            for (k in 0..1) {
                val r = 106f + k * 11f
                val sweep = 16f + k * 8f + energy * 10f
                val a = waveAlpha * (1f - k * 0.30f)
                drawArc(
                    color = waveColor,
                    startAngle = -sweep,
                    sweepAngle = sweep * 2f,
                    useCenter = false,
                    topLeft = Offset(128f - r, 128f - r),
                    size = Size(r * 2f, r * 2f),
                    alpha = a,
                    style = waveStroke
                )
                drawArc(
                    color = waveColor,
                    startAngle = 180f - sweep,
                    sweepAngle = sweep * 2f,
                    useCenter = false,
                    topLeft = Offset(128f - r, 128f - r),
                    size = Size(r * 2f, r * 2f),
                    alpha = a,
                    style = waveStroke
                )
            }
        }
        CompanionMood.THINKING -> {
            for (idx in 0..2) {
                val angle = phaseRad * 2f + idx * TWO_PI / 3f
                drawCircle(
                    color = palette.companionHighlight,
                    radius = 4.5f,
                    center = Offset(214f + cos(angle) * 13f, 58f + sin(angle) * 9f),
                    alpha = alpha * (0.55f + idx * 0.15f)
                )
            }
        }
        CompanionMood.ENCOURAGING -> {
            val pulse = if (animationsEnabled) 1f + 0.09f * sin(phaseRad * 4f) else 1f
            translate(left = 210f, top = 64f) {
                rotate(degrees = 10f, pivot = Offset.Zero) {
                    scale(scaleX = pulse, scaleY = pulse, pivot = Offset.Zero) {
                        drawPath(path = rig.heart, color = palette.companionCheek, alpha = alpha * 0.92f)
                    }
                }
            }
        }
        CompanionMood.ERROR, CompanionMood.SERIOUS -> {
            val strong = mood == CompanionMood.ERROR
            val puff = if (animationsEnabled) 1f + 0.08f * sin(phaseRad * 4f) else 1f
            val baseAlpha = alpha * if (strong) 0.95f else 0.55f
            drawCircle(color = palette.warning, radius = 6f * puff, center = Offset(204f, 66f), alpha = baseAlpha)
            drawCircle(color = palette.warning, radius = 8f * puff, center = Offset(213f, 59f), alpha = baseAlpha)
            drawCircle(color = palette.warning, radius = 5f * puff, center = Offset(222f, 66f), alpha = baseAlpha * 0.9f)
            drawCircle(color = palette.warning, radius = 2.6f * puff, center = Offset(197f, 74f), alpha = baseAlpha * 0.7f)
        }
        CompanionMood.DISAPPOINTED -> {
            // Slow falling slate droplet + short exhale line.
            val fall = if (animationsEnabled) 0.5f - 0.5f * cos(phaseRad * 2f) else 0.3f
            val dropAlpha = alpha * (0.85f - fall * 0.45f)
            translate(left = 213f, top = 82f + fall * 14f) {
                scale(scaleX = 0.95f, scaleY = 0.95f, pivot = Offset.Zero) {
                    drawPath(path = rig.droplet, color = slateColor, alpha = dropAlpha)
                }
            }
            val drift = if (animationsEnabled) (phase * 10f) else 0f
            drawLine(
                color = slateColor,
                start = Offset(178f, 178f),
                end = Offset(192f + drift, 174f),
                strokeWidth = 5f,
                cap = StrokeCap.Round,
                alpha = alpha * 0.42f
            )
        }
        CompanionMood.EMPATHETIC -> {
            val drift = if (animationsEnabled) sin(phaseRad * 2f) * 2.5f else 0f
            drawLine(
                color = slateColor,
                start = Offset(194f, 158f),
                end = Offset(212f + drift, 154f),
                strokeWidth = 5f,
                cap = StrokeCap.Round,
                alpha = alpha * 0.50f
            )
            drawLine(
                color = slateColor,
                start = Offset(198f, 169f),
                end = Offset(212f + drift, 166f),
                strokeWidth = 5f,
                cap = StrokeCap.Round,
                alpha = alpha * 0.36f
            )
        }
        else -> Unit
    }
}

private fun DrawScope.drawStar(
    star: Path,
    x: Float,
    y: Float,
    scaleFactor: Float,
    color: Color,
    rotationDeg: Float,
    alpha: Float
) {
    translate(left = x, top = y) {
        rotate(degrees = rotationDeg, pivot = Offset.Zero) {
            scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = Offset.Zero) {
                drawPath(path = star, color = color, alpha = alpha)
            }
        }
    }
}

// =============================================================================
// Small token-derived color helpers (no hardcoded palette values)
// =============================================================================

private fun darken(color: Color, factor: Float): Color = Color(
    red = color.red * factor,
    green = color.green * factor,
    blue = color.blue * factor,
    alpha = color.alpha
)

private fun lerpColor(start: Color, end: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * t,
        green = start.green + (end.green - start.green) * t,
        blue = start.blue + (end.blue - start.blue) * t,
        alpha = start.alpha + (end.alpha - start.alpha) * t
    )
}

private const val TWO_PI = 2f * PI.toFloat()
