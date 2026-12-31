package com.yash.futureyou.presentation.play

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.rememberAnimationsEnabled
import kotlin.math.cos
import kotlin.math.sin

/**
 * Compact, relevant animated vector "Visual Guide" for every one of the 18 Play levels.
 *
 * One dispatcher ([LevelVisualGuide]) maps the level number to a distinct Canvas scene.
 * Scenes are drawn in a fixed 360x176 design space that is uniformly scaled to fit, so
 * nothing clips on narrow screens. All [Path]s are remembered and re-wound per frame;
 * only colors (value classes) and a handful of shared [Stroke]s are used, so the draw loop
 * stays allocation-light. When system animations are disabled a clean static frame is shown.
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
    when (levelIndex.coerceIn(1, 18)) {
        1 -> BreathingGuide(modifier, isActive, progress)
        2 -> PenMouthGuide(modifier, isActive, progress)
        3 -> ReadAloudGuide(modifier, isActive, progress)
        4 -> OutfitGuide(modifier, isActive, progress)
        5 -> TongueTwisterGuide(modifier, isActive, progress)
        6 -> ConfidenceFlipGuide(modifier, isActive, progress)
        7 -> SevenCsGuide(modifier, isActive, progress)
        8 -> ConversationGuide(modifier, isActive, progress)
        9 -> EyeContactGuide(modifier, isActive, progress)
        10 -> Voice3PGuide(modifier, isActive, progress)
        11 -> PrepGuide(modifier, isActive, progress)
        12 -> ListeningGuide(modifier, isActive, progress)
        13 -> FillerHuntGuide(modifier, isActive, progress)
        14 -> CleanSpeechGuide(modifier, isActive, progress)
        15 -> SteadyPaceGuide(modifier, isActive, progress)
        16 -> StoryArcGuide(modifier, isActive, progress)
        17 -> CalmPressureGuide(modifier, isActive, progress)
        else -> BossPitchGuide(modifier, isActive, progress)
    }
}

// -------------------------------------------------------------------------------------
// Shared scaffolding
// -------------------------------------------------------------------------------------

private const val GUIDE_W = 360f
private const val GUIDE_H = 176f

private val GuideStroke2 = Stroke(2.5f, cap = StrokeCap.Round)
private val GuideStroke3 = Stroke(3.5f, cap = StrokeCap.Round)
private val GuideStroke4 = Stroke(5f, cap = StrokeCap.Round)
private val GuideStroke6 = Stroke(7f, cap = StrokeCap.Round)

/** Reused scratch path for one-shot marks (checks, arrows) so no Path is allocated per frame. */
private val scratchPath = Path()

private data class GuideColors(
    val emerald: Color,
    val emeraldDeep: Color,
    val mint: Color,
    val amber: Color,
    val slate: Color,
    val ink: Color,
    val muted: Color,
    val surface: Color,
    val onSurface: Color,
    val divider: Color,
    val softEmerald: Color,
    val softAmber: Color
)

@Composable
private fun rememberGuideColors(): GuideColors {
    val p = FutureYouThemeTokens.colors
    val m = MaterialTheme.colorScheme
    return GuideColors(
        emerald = p.brandPrimary,
        emeraldDeep = p.brandPrimaryDeep,
        mint = p.companionHighlight,
        amber = p.warning,
        slate = p.info,
        ink = m.onSurface,
        muted = p.mutedText,
        surface = m.surface,
        onSurface = m.onSurface,
        divider = p.subtleDivider,
        softEmerald = p.brandPrimarySoft,
        softAmber = p.warningContainer
    )
}

@Composable
private fun GuideStage(
    modifier: Modifier,
    active: Boolean,
    progress: Float,
    caption: String,
    content: DrawScope.(t: Float, p: Float, text: android.graphics.Paint) -> Unit
) {
    val colors = rememberGuideColors()
    val animationsEnabled = rememberAnimationsEnabled()
    val transition = rememberInfiniteTransition(label = "levelGuide")
    val animT by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val textPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    val t = if (animationsEnabled && active) animT else 0.32f
    val p = progress.coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surface)
            .border(1.dp, colors.divider, RoundedCornerShape(22.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(138.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val u = minOf(size.width / GUIDE_W, size.height / GUIDE_H)
                val ox = (size.width - GUIDE_W * u) / 2f
                val oy = (size.height - GUIDE_H * u) / 2f
                translate(ox, oy) {
                    scale(u, u, Offset.Zero) {
                        content(t, p, textPaint)
                    }
                }
            }
        }
        Text(
            text = caption,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            style = MaterialTheme.typography.labelMedium,
            color = colors.muted,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Draw centered text in the fixed design space (call inside the scaled stage). */
private fun DrawScope.gText(
    paint: android.graphics.Paint,
    text: String,
    cx: Float,
    y: Float,
    size: Float,
    color: Color,
    align: android.graphics.Paint.Align = android.graphics.Paint.Align.CENTER
) {
    paint.color = color.toArgb()
    paint.textSize = size
    paint.textAlign = align
    drawContext.canvas.nativeCanvas.drawText(text, cx, y, paint)
}

private fun DrawScope.gCheck(cx: Float, cy: Float, s: Float, color: Color, width: Float = 6f) {
    scratchPath.rewind()
    scratchPath.moveTo(cx - s * 0.5f, cy + s * 0.05f)
    scratchPath.lineTo(cx - s * 0.12f, cy + s * 0.42f)
    scratchPath.lineTo(cx + s * 0.55f, cy - s * 0.45f)
    drawPath(
        scratchPath,
        color = color,
        style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.gArrow(from: Offset, to: Offset, color: Color, width: Float = 5f) {
    drawLine(color, from, to, strokeWidth = width, cap = StrokeCap.Round)
    val dir = (to - from)
    val len = maxOf(0.001f, kotlin.math.sqrt(dir.x * dir.x + dir.y * dir.y))
    val ux = dir.x / len
    val uy = dir.y / len
    val head = 14f
    val base = Offset(to.x - ux * head, to.y - uy * head)
    val px = -uy
    val py = ux
    scratchPath.rewind()
    scratchPath.moveTo(to.x, to.y)
    scratchPath.lineTo(base.x + px * head * 0.55f, base.y + py * head * 0.55f)
    scratchPath.lineTo(base.x - px * head * 0.55f, base.y - py * head * 0.55f)
    scratchPath.close()
    drawPath(scratchPath, color = color)
}

// -------------------------------------------------------------------------------------
// L1 — Square Breathing
// -------------------------------------------------------------------------------------

@Composable
private fun BreathingGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Trace the square: inhale · hold · exhale · hold (4s each)") { t, _, tp ->
        val l = 118f; val top = 26f; val r = 242f; val b = 150f
        drawRoundRect(
            color = c.emerald.copy(alpha = 0.10f),
            topLeft = Offset(l, top),
            size = Size(r - l, b - top),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(26f, 26f)
        )
        drawRoundRect(
            color = c.emerald,
            topLeft = Offset(l, top),
            size = Size(r - l, b - top),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(26f, 26f),
            style = GuideStroke4
        )
        // Expanding lung rings inside the square.
        val breath = 0.5f + 0.5f * sin(t * 2.0 * Math.PI).toFloat()
        drawCircle(c.mint.copy(alpha = 0.25f + 0.25f * breath), radius = 26f + 16f * breath, center = Offset(180f, 88f))
        drawCircle(c.emerald.copy(alpha = 0.35f), radius = 18f + 10f * breath, center = Offset(180f, 88f), style = GuideStroke2)
        // Traveling dot around the perimeter.
        val side = 124f
        val perimeter = side * 4f
        var d = t * perimeter
        val seg = (d / side).toInt().coerceIn(0, 3)
        d %= perimeter
        val (dx, dy) = when (seg) {
            0 -> Offset(l + d, top)
            1 -> Offset(r, top + (d - side))
            2 -> Offset(r - (d - side * 2f), b)
            else -> Offset(l, b - (d - side * 3f))
        }
        drawCircle(c.amber, radius = 11f, center = Offset(dx, dy))
        drawCircle(Color.White, radius = 4f, center = Offset(dx, dy))
        val label = when (seg) { 0 -> "INHALE 4"; 1 -> "HOLD 4"; 2 -> "EXHALE 4"; else -> "HOLD 4" }
        gText(tp, label, 180f, 168f, 15f, c.emeraldDeep)
    }
}

// -------------------------------------------------------------------------------------
// L2 — Pen-in-Mouth Drill
// -------------------------------------------------------------------------------------

@Composable
private fun PenMouthGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Clean pen or exaggerate mouth — speak around it") { t, _, tp ->
        val jaw = sin(t * 2.0 * Math.PI).toFloat() * 3f
        // Head + face.
        drawCircle(c.amber.copy(alpha = 0.22f), radius = 46f, center = Offset(150f, 82f))
        drawCircle(c.emeraldDeep, radius = 5f, center = Offset(134f, 74f))
        drawCircle(c.emeraldDeep, radius = 5f, center = Offset(166f, 74f))
        drawLine(c.emeraldDeep, Offset(128f, 62f), Offset(140f, 65f), strokeWidth = 4f, cap = StrokeCap.Round)
        drawLine(c.emeraldDeep, Offset(172f, 62f), Offset(160f, 65f), strokeWidth = 4f, cap = StrokeCap.Round)
        // Jaw / mouth moving.
        drawOval(c.emeraldDeep.copy(alpha = 0.55f), topLeft = Offset(132f, 92f + jaw), size = Size(36f, 12f - jaw * 0.4f))
        // Pen held between lips.
        drawRoundRect(c.slate, topLeft = Offset(108f, 90f), size = Size(96f, 9f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.5f, 4.5f))
        drawRoundRect(c.amber, topLeft = Offset(196f, 89f), size = Size(16f, 11f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f))
        // Sound waves.
        val wave = 0.5f + 0.5f * sin(t * 2.0 * Math.PI).toFloat()
        for (i in 0 until 3) {
            val rr = 14f + i * 12f + wave * 4f
            drawArc(
                color = c.emerald.copy(alpha = 0.75f - i * 0.22f),
                startAngle = -35f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(232f - rr, 96f - rr),
                size = Size(rr * 2f, rr * 2f),
                style = GuideStroke3
            )
        }
        gText(tp, "PEN DRILL", 288f, 40f, 14f, c.slate)
    }
}

// -------------------------------------------------------------------------------------
// L3 — Read Out Loud
// -------------------------------------------------------------------------------------

@Composable
private fun ReadAloudGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Read the card — each phrase lights as you speak") { t, _, tp ->
        // Microphone badge.
        drawCircle(c.emerald, radius = 34f, center = Offset(74f, 88f))
        drawRoundRect(Color.White, topLeft = Offset(66f, 66f), size = Size(16f, 30f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f))
        drawArc(Color.White, startAngle = 0f, sweepAngle = 180f, useCenter = false, topLeft = Offset(60f, 78f), size = Size(28f, 26f), style = GuideStroke3)
        drawLine(Color.White, Offset(74f, 104f), Offset(74f, 114f), strokeWidth = 4f, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(66f, 114f), Offset(82f, 114f), strokeWidth = 4f, cap = StrokeCap.Round)
        // Word bars lighting left-to-right.
        val bars = listOf(54f to 150f, 84f to 196f, 114f to 168f)
        bars.forEachIndexed { i, (y, w) ->
            val lit = ((t * 1.4f) - i * 0.28f).coerceIn(0f, 1f)
            drawRoundRect(c.divider, topLeft = Offset(132f, y), size = Size(w, 18f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(9f, 9f))
            drawRoundRect(c.emerald.copy(alpha = 0.35f + 0.65f * lit), topLeft = Offset(132f, y), size = Size(w * lit, 18f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(9f, 9f))
        }
        // Bouncing voice wave.
        val baseY = 150f
        scratchPath.rewind()
        for (x in 132..320 step 6) {
            val amp = 6f + 10f * (0.5f + 0.5f * sin((x * 0.12f) + t * 6.28f))
            val yy = baseY + sin((x * 0.18f) + t * 6.28f) * amp
            if (x == 132) scratchPath.moveTo(x.toFloat(), yy) else scratchPath.lineTo(x.toFloat(), yy)
        }
        drawPath(scratchPath, color = c.mint, style = GuideStroke3)
    }
}

// -------------------------------------------------------------------------------------
// L4 — Fix the Interview Outfit
// -------------------------------------------------------------------------------------

@Composable
private fun OutfitGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Tap the 3 pulsing spots to fix each outfit mistake") { t, p, tp ->
        // Professional figure.
        drawCircle(c.amber.copy(alpha = 0.22f), radius = 24f, center = Offset(180f, 44f))
        drawRoundRect(c.emeraldDeep, topLeft = Offset(150f, 66f), size = Size(60f, 78f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f, 16f))
        // Shirt + tie.
        scratchPath.rewind()
        scratchPath.moveTo(170f, 68f); scratchPath.lineTo(190f, 68f); scratchPath.lineTo(184f, 92f); scratchPath.lineTo(176f, 92f); scratchPath.close()
        drawPath(scratchPath, color = Color.White)
        scratchPath.rewind()
        scratchPath.moveTo(180f, 72f); scratchPath.lineTo(186f, 84f); scratchPath.lineTo(180f, 118f); scratchPath.lineTo(174f, 84f); scratchPath.close()
        drawPath(scratchPath, color = c.amber)
        // Shoulders / arms.
        drawRoundRect(c.emerald, topLeft = Offset(128f, 74f), size = Size(26f, 66f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(13f, 13f))
        drawRoundRect(c.emerald, topLeft = Offset(206f, 74f), size = Size(26f, 66f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(13f, 13f))
        // Trousers / shorts.
        drawRoundRect(c.slate, topLeft = Offset(158f, 140f), size = Size(20f, 26f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f))
        drawRoundRect(c.slate, topLeft = Offset(182f, 140f), size = Size(20f, 26f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f))
        // Three mistake spots that pop into checks in sequence.
        val spots = listOf(Offset(214f, 78f), Offset(180f, 96f), Offset(206f, 150f))
        spots.forEachIndexed { i, pos ->
            val phase = ((t * 1.2f) - i * 0.33f).coerceIn(0f, 1f)
            val fixed = p > 0f && (p * 3f).toInt() > i || phase > 0.82f
            if (fixed) {
                drawCircle(c.emerald.copy(alpha = 0.18f), radius = 16f, center = pos)
                gCheck(pos.x, pos.y, 18f, c.emerald, 5f)
            } else {
                val pulse = 1f + 0.18f * sin(t * 6.28f + i)
                drawCircle(c.amber.copy(alpha = 0.25f), radius = 15f * pulse, center = pos)
                drawCircle(c.amber, radius = 9f, center = pos, style = GuideStroke3)
            }
        }
    }
}

// -------------------------------------------------------------------------------------
// L5 — Tongue Twisters
// -------------------------------------------------------------------------------------

@Composable
private fun TongueTwisterGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Start SLOW, then speed up — keep every sound crisp") { t, _, tp ->
        // Flowing ribbon wave.
        scratchPath.rewind()
        for (x in 30..330 step 5) {
            val yy = 92f + sin(x * 0.045f + t * 5f) * 26f
            if (x == 30) scratchPath.moveTo(x.toFloat(), yy) else scratchPath.lineTo(x.toFloat(), yy)
        }
        drawPath(scratchPath, color = c.mint, style = Stroke(12f, cap = StrokeCap.Round))
        scratchPath.rewind()
        for (x in 30..330 step 5) {
            val yy = 92f + sin(x * 0.045f + t * 5f + 1.4f) * 20f
            if (x == 30) scratchPath.moveTo(x.toFloat(), yy) else scratchPath.lineTo(x.toFloat(), yy)
        }
        drawPath(scratchPath, color = c.emerald, style = GuideStroke3)
        // Sparkles.
        for (i in 0 until 3) {
            val sx = 250f + i * 26f
            val sy = 46f + sin(t * 6.28f + i) * 6f
            drawCircle(c.amber, radius = 3.5f, center = Offset(sx, sy))
        }
        // Metronome speed dots: SLOW -> NORMAL.
        val speed = (t * 2f).toInt() % 2
        drawCircle(if (speed == 0) c.amber else c.divider, radius = 9f, center = Offset(140f, 150f))
        drawCircle(if (speed == 1) c.emerald else c.divider, radius = 9f, center = Offset(220f, 150f))
    }
}

// -------------------------------------------------------------------------------------
// L6 — Build Your Confidence (Myth vs Fact flip)
// -------------------------------------------------------------------------------------

@Composable
private fun ConfidenceFlipGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Flip the card: Myth (?) becomes Fact (✓)") { t, _, tp ->
        val flip = (sin(t * 2.0 * Math.PI) * 0.5 + 0.5).toFloat() // 0..1
        val scaleX = if (flip < 0.5f) 1f - flip * 2f else (flip - 0.5f) * 2f
        val showFact = flip >= 0.5f
        // Left myth card.
        drawRoundRect(c.amber.copy(alpha = 0.9f), topLeft = Offset(56f, 40f), size = Size(110f, 120f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(18f, 18f))
        gText(tp, "?", 111f, 118f, 64f, Color.White)
        // Right fact card with flip scale.
        val cardW = 110f * scaleX.coerceAtLeast(0.08f)
        val left = 194f + (110f - cardW) / 2f
        drawRoundRect(c.emerald, topLeft = Offset(left, 40f), size = Size(cardW, 120f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(18f, 18f))
        if (scaleX > 0.5f) gCheck(249f, 100f, 40f, Color.White, 9f)
        // Upward confidence ring.
        val pulse = 0.5f + 0.5f * sin(t * 6.28f)
        drawCircle(c.mint.copy(alpha = 0.3f + 0.3f * pulse), radius = 12f + 8f * pulse, center = Offset(180f, 26f), style = GuideStroke2)
    }
}

// -------------------------------------------------------------------------------------
// L7 — The 7 Cs (tangled -> clear)
// -------------------------------------------------------------------------------------

@Composable
private fun SevenCsGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Untangle the message into one clear point") { t, _, tp ->
        // Tangled scribble.
        scratchPath.rewind()
        val cx = 108f; val cy = 92f
        for (i in 0..60) {
            val a = i * 0.55f + t * 1.5f
            val rad = 10f + (i % 5) * 9f
            val x = cx + cos(a) * rad
            val y = cy + sin(a * 1.3f) * rad
            if (i == 0) scratchPath.moveTo(x, y) else scratchPath.lineTo(x, y)
        }
        drawPath(scratchPath, color = c.slate.copy(alpha = 0.7f), style = GuideStroke3)
        // Arrow to clarity bar.
        gArrow(Offset(176f, 92f), Offset(214f, 92f), c.emerald, 5f)
        // Clean emerald bar.
        val grow = 0.6f + 0.4f * (0.5f + 0.5f * sin(t * 6.28f))
        drawRoundRect(c.emerald, topLeft = Offset(226f, 78f), size = Size(104f * grow, 28f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f, 14f))
        drawRoundRect(c.mint.copy(alpha = 0.8f), topLeft = Offset(226f, 116f), size = Size(70f * grow, 14f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(7f, 7f))
    }
}

// -------------------------------------------------------------------------------------
// L8 — Starting a Conversation
// -------------------------------------------------------------------------------------

@Composable
private fun ConversationGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Take turns — bubbles pop in from each side") { t, _, tp ->
        val popL = (t * 2f).coerceIn(0f, 1f)
        val popR = ((t - 0.35f) * 2f).coerceIn(0f, 1f)
        // Left bubble.
        val wL = 132f * popL
        drawRoundRect(c.emerald, topLeft = Offset(34f, 44f), size = Size(wL, 52f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(18f, 18f))
        if (popL > 0.6f) {
            drawCircle(Color.White.copy(alpha = 0.85f), radius = 5f, center = Offset(70f, 70f))
            drawCircle(Color.White.copy(alpha = 0.85f), radius = 5f, center = Offset(92f, 70f))
            drawCircle(Color.White.copy(alpha = 0.85f), radius = 5f, center = Offset(114f, 70f))
        }
        // Right bubble.
        val wR = 132f * popR
        drawRoundRect(c.mint, topLeft = Offset(194f + (132f - wR), 96f), size = Size(wR, 52f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(18f, 18f))
        if (popR > 0.6f) {
            drawCircle(c.emeraldDeep.copy(alpha = 0.7f), radius = 5f, center = Offset(240f, 122f))
            drawCircle(c.emeraldDeep.copy(alpha = 0.7f), radius = 5f, center = Offset(262f, 122f))
            drawCircle(c.emeraldDeep.copy(alpha = 0.7f), radius = 5f, center = Offset(284f, 122f))
        }
        // Waving hand arc between.
        val wave = sin(t * 6.28f)
        rotate(degrees = wave * 14f, pivot = Offset(180f, 92f)) {
            drawArc(c.amber, startAngle = 200f, sweepAngle = 120f, useCenter = false, topLeft = Offset(150f, 66f), size = Size(60f, 60f), style = GuideStroke4)
        }
    }
}

// -------------------------------------------------------------------------------------
// L9 — Eye Contact & Body Language
// -------------------------------------------------------------------------------------

@Composable
private fun EyeContactGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Shoulders back, chin level — eyes to the lens dot") { t, _, tp ->
        val straighten = 0.5f + 0.5f * sin(t * 2.0 * Math.PI).toFloat()
        // Alignment halo.
        drawCircle(c.emerald.copy(alpha = 0.12f + 0.1f * straighten), radius = 78f, center = Offset(180f, 104f))
        drawCircle(c.emerald.copy(alpha = 0.5f), radius = 78f, center = Offset(180f, 104f), style = GuideStroke2)
        // Shoulders + head silhouette.
        drawRoundRect(c.emeraldDeep, topLeft = Offset(118f, 118f), size = Size(124f, 46f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(26f, 26f))
        drawCircle(c.emerald, radius = 34f, center = Offset(180f, 84f))
        // Eyes looking up toward lens dot.
        val look = -3f + straighten * 2f
        drawCircle(Color.White, radius = 8f, center = Offset(168f, 82f))
        drawCircle(Color.White, radius = 8f, center = Offset(192f, 82f))
        drawCircle(c.emeraldDeep, radius = 4f, center = Offset(168f, 82f + look))
        drawCircle(c.emeraldDeep, radius = 4f, center = Offset(192f, 82f + look))
        // Camera lens target + sight line.
        drawLine(c.muted.copy(alpha = 0.6f), Offset(180f, 46f), Offset(180f, 20f), strokeWidth = 2.5f, cap = StrokeCap.Round)
        drawCircle(c.amber, radius = 9f, center = Offset(180f, 16f))
        drawCircle(Color.White, radius = 3.5f, center = Offset(180f, 16f))
    }
}

// -------------------------------------------------------------------------------------
// L10 — Voice 3P (Pitch, Pace, Pause)
// -------------------------------------------------------------------------------------

@Composable
private fun Voice3PGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Pitch melody · steady Pace · confident Pause") { t, _, tp ->
        // Pitch: high-low wave.
        scratchPath.rewind()
        for (x in 28..112 step 4) {
            val yy = 60f + sin(x * 0.16f + t * 5f) * 22f
            if (x == 28) scratchPath.moveTo(x.toFloat(), yy) else scratchPath.lineTo(x.toFloat(), yy)
        }
        drawPath(scratchPath, color = c.emerald, style = GuideStroke3)
        gText(tp, "PITCH", 70f, 120f, 13f, c.muted)
        // Pace: dots fast -> steady.
        for (i in 0 until 6) {
            val yy = 44f + i * 16f
            val on = ((t * 1.6f) - i * 0.12f).let { v -> (v % 1f + 1f) % 1f }
            drawCircle(if (on < 0.5f) c.amber else c.emerald, radius = 6f, center = Offset(180f, yy))
        }
        gText(tp, "PACE", 180f, 150f, 13f, c.muted)
        // Pause: bars with a clean gap.
        val heights = listOf(26f, 40f, 20f, 0f, 34f, 46f, 24f)
        heights.forEachIndexed { i, h ->
            if (h > 0f) {
                val x = 240f + i * 15f
                val pulse = 0.7f + 0.3f * sin(t * 6.28f + i)
                drawRoundRect(c.slate.copy(alpha = pulse), topLeft = Offset(x, 96f - h), size = Size(9f, h), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.5f, 4.5f))
            }
        }
        gText(tp, "PAUSE", 285f, 120f, 13f, c.muted)
    }
}

// -------------------------------------------------------------------------------------
// L11 — PREP structure
// -------------------------------------------------------------------------------------

@Composable
private fun PrepGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Stack 1 Point · 2 Reason · 3 Example · 4 Point") { t, p, tp ->
        val labels = listOf("P", "R", "E", "P")
        val stackProgress = if (p > 0f) p else t
        labels.forEachIndexed { i, label ->
            val appear = (stackProgress * 4f - i).coerceIn(0f, 1f)
            val y = 20f + i * 38f
            val x = 120f + (1f - appear) * 120f
            val col = if (i % 2 == 0) c.emerald else c.mint
            drawRoundRect(col.copy(alpha = 0.35f + 0.65f * appear), topLeft = Offset(x, y), size = Size(120f, 32f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f))
            gText(tp, "${i + 1}  $label", x + 60f, y + 22f, 15f, Color.White)
        }
        // Shimmer.
        val sh = (t * 260f) % 260f
        drawLine(Color.White.copy(alpha = 0.35f), Offset(120f + sh, 24f), Offset(120f + sh - 40f, 148f), strokeWidth = 6f, cap = StrokeCap.Round)
    }
}

// -------------------------------------------------------------------------------------
// L12 — Listen Like a Pro
// -------------------------------------------------------------------------------------

@Composable
private fun ListeningGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Listen fully — let the question land, then answer") { t, _, tp ->
        // Headphones band.
        drawArc(c.emeraldDeep, startAngle = 180f, sweepAngle = 180f, useCenter = false, topLeft = Offset(120f, 44f), size = Size(120f, 120f), style = Stroke(10f, cap = StrokeCap.Round))
        drawRoundRect(c.emerald, topLeft = Offset(112f, 104f), size = Size(26f, 44f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f))
        drawRoundRect(c.emerald, topLeft = Offset(222f, 104f), size = Size(26f, 44f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f))
        // Incoming sound arcs pulsing inward.
        for (i in 0 until 3) {
            val k = ((t + i * 0.25f) % 1f)
            val rr = 70f - k * 34f
            drawArc(c.mint.copy(alpha = (1f - k) * 0.8f), startAngle = -40f, sweepAngle = 80f, useCenter = false, topLeft = Offset(60f - rr * 0.2f, 88f - rr), size = Size(rr * 2f, rr * 2f), style = GuideStroke3)
        }
        // Thought bubble.
        drawCircle(c.softEmerald, radius = 26f, center = Offset(286f, 60f))
        drawCircle(c.softEmerald, radius = 8f, center = Offset(262f, 86f))
        drawCircle(c.softEmerald, radius = 5f, center = Offset(252f, 98f))
        drawCircle(c.emerald, radius = 4f, center = Offset(278f, 60f))
        drawCircle(c.emerald, radius = 4f, center = Offset(288f, 60f))
        drawCircle(c.emerald, radius = 4f, center = Offset(298f, 60f))
    }
}

// -------------------------------------------------------------------------------------
// L13 — Five Habits to Stop (filler hunt)
// -------------------------------------------------------------------------------------

@Composable
private fun FillerHuntGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Cross out every filler pill — leave clean bars") { t, p, tp ->
        val pills = listOf("um" to 56f, "like" to 150f)
        pills.forEachIndexed { i, (word, x) ->
            val y = 44f + i * 56f
            val swept = if (p > 0f) (p * 2f - i).coerceIn(0f, 1f) else ((t * 1.4f) - i * 0.4f).coerceIn(0f, 1f)
            drawRoundRect(c.amber.copy(alpha = 0.85f), topLeft = Offset(x, y), size = Size(76f, 38f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(19f, 19f))
            gText(tp, word, x + 38f, y + 26f, 18f, Color.White)
            // Cross-out sweep.
            if (swept > 0.05f) {
                drawLine(c.emeraldDeep, Offset(x + 8f, y + 19f), Offset(x + 8f + 60f * swept, y + 19f), strokeWidth = 5f, cap = StrokeCap.Round)
            }
            // Clean bar behind.
            drawRoundRect(c.emerald.copy(alpha = 0.25f + 0.75f * swept), topLeft = Offset(x + 92f, y + 8f), size = Size(150f, 22f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(11f, 11f))
        }
    }
}

// -------------------------------------------------------------------------------------
// L14 — Clean Speech
// -------------------------------------------------------------------------------------

@Composable
private fun CleanSpeechGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Glide through the gap — a pause replaces 'um'") { t, _, tp ->
        // Obstacle gap block.
        drawRoundRect(c.amber.copy(alpha = 0.18f), topLeft = Offset(150f, 56f), size = Size(60f, 72f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f, 14f))
        gText(tp, "PAUSE", 180f, 98f, 13f, c.amber)
        // Wave gliding over with a flat gap.
        scratchPath.rewind()
        for (x in 24..336 step 4) {
            val inGap = x in 150..210
            val yy = if (inGap) 92f else 92f + sin(x * 0.12f + t * 6f) * 18f
            if (x == 24) scratchPath.moveTo(x.toFloat(), yy) else scratchPath.lineTo(x.toFloat(), yy)
        }
        drawPath(scratchPath, color = c.emerald, style = GuideStroke3)
        // Moving playhead.
        val hx = 24f + ((t * 312f))
        drawLine(c.emeraldDeep, Offset(hx, 48f), Offset(hx, 136f), strokeWidth = 2.5f, cap = StrokeCap.Round)
        drawCircle(c.emeraldDeep, radius = 6f, center = Offset(hx, 92f))
    }
}

// -------------------------------------------------------------------------------------
// L15 — Steady Pace (speedometer)
// -------------------------------------------------------------------------------------

@Composable
private fun SteadyPaceGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Keep the needle in the green band (120–155 WPM)") { t, _, tp ->
        val cx = 180f; val cy = 132f; val rad = 96f
        // Zones: amber left, emerald center, amber right (semicircle 180..360).
        drawArc(c.amber.copy(alpha = 0.85f), startAngle = 180f, sweepAngle = 42f, useCenter = false, topLeft = Offset(cx - rad, cy - rad), size = Size(rad * 2f, rad * 2f), style = Stroke(22f, cap = StrokeCap.Butt))
        drawArc(c.emerald, startAngle = 222f, sweepAngle = 96f, useCenter = false, topLeft = Offset(cx - rad, cy - rad), size = Size(rad * 2f, rad * 2f), style = Stroke(22f, cap = StrokeCap.Butt))
        drawArc(c.amber.copy(alpha = 0.85f), startAngle = 318f, sweepAngle = 42f, useCenter = false, topLeft = Offset(cx - rad, cy - rad), size = Size(rad * 2f, rad * 2f), style = Stroke(22f, cap = StrokeCap.Butt))
        // Ticks.
        for (i in 0..10) {
            val a = Math.toRadians((180 + i * 18).toDouble())
            val x1 = cx + cos(a).toFloat() * (rad - 16f)
            val y1 = cy + sin(a).toFloat() * (rad - 16f)
            val x2 = cx + cos(a).toFloat() * (rad - 6f)
            val y2 = cy + sin(a).toFloat() * (rad - 6f)
            drawLine(c.ink.copy(alpha = 0.5f), Offset(x1, y1), Offset(x2, y2), strokeWidth = 2.5f)
        }
        // Needle drifting inside green.
        val needleDeg = 235f + (sin(t * 2.0 * Math.PI).toFloat() * 0.5f + 0.5f) * 70f
        val na = Math.toRadians(needleDeg.toDouble())
        drawLine(c.emeraldDeep, Offset(cx, cy), Offset(cx + cos(na).toFloat() * (rad - 26f), cy + sin(na).toFloat() * (rad - 26f)), strokeWidth = 6f, cap = StrokeCap.Round)
        drawCircle(c.emeraldDeep, radius = 10f, center = Offset(cx, cy))
        gText(tp, "WPM", cx, cy - 30f, 14f, c.muted)
    }
}

// -------------------------------------------------------------------------------------
// L16 — Storytelling & Warm Humor (3-node arc)
// -------------------------------------------------------------------------------------

@Composable
private fun StoryArcGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Challenge → Action → Result, with a warm spark") { t, p, tp ->
        val nodes = listOf(Offset(56f, 130f), Offset(180f, 86f), Offset(304f, 120f))
        // Curved arc.
        scratchPath.rewind()
        scratchPath.moveTo(nodes[0].x, nodes[0].y)
        scratchPath.quadraticBezierTo(120f, 40f, nodes[1].x, nodes[1].y)
        scratchPath.quadraticBezierTo(250f, 130f, nodes[2].x, nodes[2].y)
        drawPath(scratchPath, color = c.emerald.copy(alpha = 0.35f), style = GuideStroke4)
        // Progress draw-on.
        val drawP = if (p > 0f) p else t
        scratchPath.rewind()
        scratchPath.moveTo(nodes[0].x, nodes[0].y)
        val midX = 120f + (nodes[1].x - 120f) * drawP.coerceAtMost(0.5f) * 2f
        scratchPath.quadraticBezierTo(120f, 40f, midX, 86f + (nodes[1].y - 86f) * drawP)
        drawPath(scratchPath, color = c.emerald, style = GuideStroke4)
        nodes.forEachIndexed { i, pos ->
            val lit = drawP * 3f >= i
            drawCircle(if (lit) c.emerald else c.divider, radius = 15f, center = pos)
            drawCircle(Color.White, radius = 6f, center = pos)
        }
        // End spark.
        val spark = 0.6f + 0.4f * sin(t * 6.28f)
        drawCircle(c.amber.copy(alpha = 0.35f), radius = 16f * spark, center = Offset(318f, 56f))
        drawCircle(c.amber, radius = 7f, center = Offset(318f, 56f))
        gText(tp, "C", nodes[0].x, 160f, 13f, c.muted)
        gText(tp, "A", nodes[1].x, 60f, 13f, c.muted)
        gText(tp, "R", nodes[2].x, 150f, 13f, c.muted)
    }
}

// -------------------------------------------------------------------------------------
// L17 — Calm Under Conflict & Pressure
// -------------------------------------------------------------------------------------

@Composable
private fun CalmPressureGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Breathe first — let the spike smooth into a wave") { t, _, tp ->
        // Breath ring.
        val breath = 0.5f + 0.5f * sin(t * 2.0 * Math.PI).toFloat()
        drawCircle(c.mint.copy(alpha = 0.2f + 0.2f * breath), radius = 24f + 12f * breath, center = Offset(180f, 88f))
        // Jagged amber lightning (left).
        scratchPath.rewind()
        val jag = listOf(
            Offset(30f, 110f), Offset(58f, 70f), Offset(78f, 104f), Offset(104f, 58f),
            Offset(128f, 100f), Offset(150f, 80f)
        )
        jag.forEachIndexed { i, o -> if (i == 0) scratchPath.moveTo(o.x, o.y) else scratchPath.lineTo(o.x, o.y) }
        drawPath(scratchPath, color = c.amber, style = GuideStroke4)
        // Smooth emerald sine (right).
        scratchPath.rewind()
        for (x in 176..330 step 5) {
            val yy = 92f + sin(x * 0.08f + t * 4f) * 18f
            if (x == 176) scratchPath.moveTo(x.toFloat(), yy) else scratchPath.lineTo(x.toFloat(), yy)
        }
        drawPath(scratchPath, color = c.emerald, style = GuideStroke4)
        gText(tp, "PRESSURE", 84f, 150f, 13f, c.amber)
        gText(tp, "CALM", 256f, 150f, 13f, c.emerald)
    }
}

// -------------------------------------------------------------------------------------
// L18 — Pitch & Full Command (trophy + milestone rings)
// -------------------------------------------------------------------------------------

@Composable
private fun BossPitchGuide(modifier: Modifier, active: Boolean, progress: Float) {
    val c = rememberGuideColors()
    GuideStage(modifier, active, progress, "Greeting · Who I Am · Value · Close — light each ring") { t, p, tp ->
        // Stage spotlight beam.
        scratchPath.rewind()
        scratchPath.moveTo(150f, 20f); scratchPath.lineTo(210f, 20f); scratchPath.lineTo(250f, 120f); scratchPath.lineTo(110f, 120f); scratchPath.close()
        drawPath(scratchPath, color = c.mint.copy(alpha = 0.14f))
        // Trophy cup.
        drawRoundRect(c.amber, topLeft = Offset(156f, 44f), size = Size(48f, 44f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f))
        drawArc(c.amber, startAngle = 90f, sweepAngle = 180f, useCenter = false, topLeft = Offset(132f, 48f), size = Size(28f, 30f), style = GuideStroke4)
        drawArc(c.amber, startAngle = -90f, sweepAngle = 180f, useCenter = false, topLeft = Offset(200f, 48f), size = Size(28f, 30f), style = GuideStroke4)
        drawRoundRect(c.amber, topLeft = Offset(172f, 88f), size = Size(16f, 14f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f))
        drawRoundRect(c.emeraldDeep, topLeft = Offset(150f, 102f), size = Size(60f, 12f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f))
        // Milestone rings.
        val rings = listOf("HI", "ME", "VAL", "END")
        val litCount = if (p > 0f) (p * 4f).toInt().coerceIn(0, 4) else ((t * 5f).toInt() % 5).coerceIn(0, 4)
        rings.forEachIndexed { i, label ->
            val x = 60f + i * 80f
            val y = 150f
            val lit = i < litCount
            drawCircle(if (lit) c.emerald else c.divider, radius = 17f, center = Offset(x, y), style = if (lit) GuideStroke4 else GuideStroke2)
            if (lit) gCheck(x, y, 16f, c.emerald, 4f) else gText(tp, label, x, y + 5f, 11f, c.muted)
        }
    }
}
