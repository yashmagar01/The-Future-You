package com.yash.futureyou.presentation.play

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yash.futureyou.data.play.PlayLevel
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens

private data class ThumbTone(
    val bg: Color,
    val border: Color,
    val stroke: Color,
    val accent: Color
)

private fun toneForLevel(level: PlayLevel, locked: Boolean, current: Boolean, isDark: Boolean): ThumbTone {
    if (isDark) {
        return when {
            locked -> ThumbTone(Color(0xFF1F232A), Color(0xFF2E333D), Color(0xFF6B7280), Color(0xFF474E5A))
            level.level == 18 -> ThumbTone(Color(0xFF332915), Color(0xFF5D4822), Color(0xFFF6A823), Color(0xFFAD7B2C))
            current -> ThumbTone(Color(0xFF153830), Color(0xFF246153), Color(0xFF2EB89A), Color(0xFF66CEB7))
            level.difficulty <= 5 -> ThumbTone(Color(0xFF18312B), Color(0xFF275046), Color(0xFF46C2A5), Color(0xFF77BFA9))
            level.difficulty <= 12 -> ThumbTone(Color(0xFF182936), Color(0xFF294356), Color(0xFF49A0DF), Color(0xFF76B1DC))
            else -> ThumbTone(Color(0xFF292136), Color(0xFF433557), Color(0xFFB395D6), Color(0xFF8C73AB))
        }
    }
    return when {
        locked -> ThumbTone(Color(0xFFF5F7F6), Color(0xFFD9E1DE), Color(0xFF9DBDB0), Color(0xFFC3D3CD))
        level.level == 18 -> ThumbTone(Color(0xFFFAF4E8), Color(0xFFE4D5B7), Color(0xFF8A5A14), Color(0xFFC6A66B))
        current -> ThumbTone(Color(0xFFEAF4EF), Color(0xFFB9D1C7), Color(0xFF0F7D63), Color(0xFF8FBFAE))
        level.difficulty <= 5 -> ThumbTone(Color(0xFFEEF5F1), Color(0xFFCFE1D8), Color(0xFF2E7D66), Color(0xFF9CC5B5))
        level.difficulty <= 12 -> ThumbTone(Color(0xFFEDF3F6), Color(0xFFCFDEE6), Color(0xFF3D6B7D), Color(0xFFA4BFCC))
        else -> ThumbTone(Color(0xFFF3F0F5), Color(0xFFDDD5E3), Color(0xFF6A5878), Color(0xFFBCAFC8))
    }
}

/**
 * Native Compose vector thumbnails matching frontend/src/components/play/LevelThumbnail.tsx.
 */
@Composable
fun PlayLevelThumbnail(
    level: PlayLevel,
    locked: Boolean,
    current: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = FutureYouThemeTokens.colors.isDark
    val tone = toneForLevel(level, locked, current, isDark)
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .size(58.dp)
            .alpha(if (locked) 0.72f else 1f)
            .clip(shape)
            .background(tone.bg)
            .border(1.dp, tone.border, shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(9.dp)) {
            val s = size.minDimension / 80f
            fun p(x: Float, y: Float) = Offset(x * s, y * s)
            val main = Stroke(width = 2.8f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val heavy = Stroke(width = 3.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)

            when (level.id) {
                "level-calm-grounded" -> {
                    drawCircle(tone.accent, 16f * s, p(40f, 37f), style = main)
                    drawArc(tone.stroke, -90f, 90f, false, p(24f, 21f), Size(32f * s, 32f * s), style = heavy)
                    drawCircle(tone.stroke, 3f * s, p(40f, 21f))
                    val wave = Path().apply {
                        moveTo(20f * s, 63f * s)
                        cubicTo(27f * s, 57f * s, 33f * s, 69f * s, 40f * s, 63f * s)
                        cubicTo(47f * s, 57f * s, 53f * s, 69f * s, 60f * s, 63f * s)
                    }
                    drawPath(wave, tone.accent, style = main)
                }
                "level-build-confidence" -> {
                    val steps = Path().apply {
                        moveTo(16f * s, 62f * s); lineTo(16f * s, 50f * s); lineTo(28f * s, 50f * s)
                        lineTo(28f * s, 40f * s); lineTo(40f * s, 40f * s); lineTo(40f * s, 30f * s)
                        lineTo(52f * s, 30f * s); lineTo(52f * s, 20f * s); lineTo(64f * s, 20f * s)
                    }
                    drawPath(steps, tone.stroke, style = main)
                    drawCircle(tone.accent, 5f * s, p(24f, 24f))
                }
                "level-1" -> {
                    val bubble = Path().apply {
                        moveTo(18f * s, 20f * s); lineTo(62f * s, 20f * s); lineTo(62f * s, 49f * s)
                        lineTo(42f * s, 49f * s); lineTo(32f * s, 58f * s); lineTo(32f * s, 49f * s)
                        lineTo(18f * s, 49f * s); close()
                    }
                    drawPath(bubble, tone.stroke, style = main)
                    drawLine(tone.stroke, p(27f, 31f), p(53f, 31f), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                    drawLine(tone.accent, p(27f, 40f), p(53f, 40f), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                }
                "level-2" -> {
                    drawRoundRect(tone.stroke, p(19f, 16f), Size(42f * s, 48f * s), CornerRadius(7f * s, 7f * s), style = main)
                    listOf(30f, 42f, 54f).forEach { y ->
                        val chk = Path().apply {
                            moveTo(27f * s, y * s); lineTo(31f * s, (y + 3f) * s); lineTo(36f * s, (y - 4f) * s)
                        }
                        drawPath(chk, tone.stroke, style = main)
                        drawLine(tone.accent, p(42f, y), p(53f, y), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                    }
                }
                "level-3" -> {
                    drawRoundRect(tone.stroke, p(14f, 18f), Size(34f * s, 22f * s), CornerRadius(6f * s, 6f * s), style = main)
                    drawRoundRect(tone.accent, p(32f, 38f), Size(34f * s, 20f * s), CornerRadius(6f * s, 6f * s), style = main)
                    drawCircle(tone.stroke, 2.2f * s, p(26f, 29f))
                    drawCircle(tone.stroke, 2.2f * s, p(34f, 29f))
                    drawCircle(tone.accent, 2.2f * s, p(49f, 48f))
                }
                "level-4" -> {
                    val eye = Path().apply {
                        moveTo(14f * s, 38f * s)
                        quadraticBezierTo(40f * s, 14f * s, 66f * s, 38f * s)
                        quadraticBezierTo(40f * s, 62f * s, 14f * s, 38f * s)
                    }
                    drawPath(eye, tone.stroke, style = main)
                    drawCircle(tone.stroke, 7f * s, p(40f, 38f), style = main)
                    drawCircle(tone.stroke, 2.8f * s, p(40f, 38f))
                }
                "level-5" -> {
                    val wave = Path().apply {
                        moveTo(14f * s, 40f * s); lineTo(22f * s, 40f * s); lineTo(28f * s, 24f * s)
                        lineTo(34f * s, 56f * s); lineTo(40f * s, 18f * s); lineTo(46f * s, 58f * s)
                        lineTo(52f * s, 30f * s); lineTo(58f * s, 44f * s); lineTo(66f * s, 40f * s)
                    }
                    drawPath(wave, tone.stroke, style = main)
                }
                "level-6" -> {
                    drawRoundRect(tone.stroke, p(18f, 16f), Size(36f * s, 13f * s), CornerRadius(3f * s, 3f * s), style = main)
                    drawRoundRect(tone.accent, p(26f, 34f), Size(36f * s, 13f * s), CornerRadius(3f * s, 3f * s), style = main)
                    drawRoundRect(tone.stroke, p(18f, 52f), Size(36f * s, 13f * s), CornerRadius(3f * s, 3f * s), style = main)
                }
                "level-7" -> {
                    drawCircle(tone.stroke, 14f * s, p(36f, 36f), style = main)
                    drawArc(tone.accent, -50f, 100f, false, p(42f, 22f), Size(20f * s, 28f * s), style = main)
                    drawArc(tone.accent, -55f, 110f, false, p(46f, 16f), Size(26f * s, 40f * s), style = main)
                }
                "level-8" -> {
                    drawCircle(tone.stroke, 20f * s, p(40f, 40f), style = main)
                    drawLine(tone.stroke, p(26f, 54f), p(54f, 26f), strokeWidth = 3f * s, cap = StrokeCap.Round)
                }
                "level-clean-speech" -> {
                    drawCircle(tone.stroke, 7f * s, p(24f, 54f), style = main)
                    drawCircle(tone.accent, 7f * s, p(42f, 54f), style = main)
                    drawLine(tone.stroke, p(29f, 49f), p(58f, 18f), strokeWidth = 2.8f * s, cap = StrokeCap.Round)
                    drawLine(tone.accent, p(38f, 48f), p(62f, 28f), strokeWidth = 2.8f * s, cap = StrokeCap.Round)
                }
                "level-steady-pace" -> {
                    drawCircle(tone.stroke, 20f * s, p(40f, 42f), style = main)
                    drawLine(tone.stroke, p(40f, 28f), p(40f, 42f), strokeWidth = 2.8f * s, cap = StrokeCap.Round)
                    drawLine(tone.stroke, p(40f, 42f), p(50f, 48f), strokeWidth = 2.8f * s, cap = StrokeCap.Round)
                    drawLine(tone.accent, p(31f, 17f), p(49f, 17f), strokeWidth = 2.8f * s, cap = StrokeCap.Round)
                }
                "level-9" -> {
                    val book = Path().apply {
                        moveTo(40f * s, 24f * s)
                        lineTo(18f * s, 20f * s); lineTo(18f * s, 56f * s); lineTo(40f * s, 60f * s)
                        lineTo(62f * s, 56f * s); lineTo(62f * s, 20f * s); close()
                    }
                    drawPath(book, tone.stroke, style = main)
                    drawLine(tone.stroke, p(40f, 24f), p(40f, 60f), strokeWidth = 2.6f * s)
                }
                "level-10" -> {
                    drawRoundRect(tone.stroke, p(18f, 20f), Size(44f * s, 30f * s), CornerRadius(8f * s, 8f * s), style = main)
                    drawCircle(tone.stroke, 2.2f * s, p(32f, 31f))
                    drawCircle(tone.stroke, 2.2f * s, p(48f, 31f))
                    val smile = Path().apply {
                        moveTo(30f * s, 38f * s)
                        quadraticBezierTo(40f * s, 46f * s, 50f * s, 38f * s)
                    }
                    drawPath(smile, tone.accent, style = main)
                }
                "level-11" -> {
                    val shield = Path().apply {
                        moveTo(40f * s, 16f * s); lineTo(59f * s, 23f * s); lineTo(59f * s, 40f * s)
                        quadraticBezierTo(59f * s, 56f * s, 40f * s, 64f * s)
                        quadraticBezierTo(21f * s, 56f * s, 21f * s, 40f * s)
                        lineTo(21f * s, 23f * s); close()
                    }
                    drawPath(shield, tone.stroke, style = main)
                    drawLine(tone.accent, p(30f, 40f), p(50f, 40f), strokeWidth = 2.8f * s, cap = StrokeCap.Round)
                }
                "level-12" -> {
                    drawRoundRect(tone.stroke, p(19f, 17f), Size(42f * s, 46f * s), CornerRadius(10f * s, 10f * s), style = main)
                    val bolt = Path().apply {
                        moveTo(44f * s, 24f * s); lineTo(32f * s, 42f * s); lineTo(40f * s, 42f * s)
                        lineTo(36f * s, 56f * s); lineTo(49f * s, 38f * s); lineTo(41f * s, 38f * s); close()
                    }
                    drawPath(bolt, tone.accent)
                    drawPath(bolt, tone.stroke, style = main)
                }
                "level-pitch-command" -> {
                    drawCircle(tone.stroke, 18f * s, p(37f, 42f), style = main)
                    drawCircle(tone.accent, 10f * s, p(37f, 42f), style = main)
                    drawCircle(tone.stroke, 3.2f * s, p(37f, 42f))
                    drawLine(tone.stroke, p(48f, 30f), p(62f, 18f), strokeWidth = 2.8f * s, cap = StrokeCap.Round)
                }
                "level-full-command" -> {
                    val crown = Path().apply {
                        moveTo(19f * s, 53f * s); lineTo(24f * s, 29f * s); lineTo(35f * s, 41f * s)
                        lineTo(40f * s, 23f * s); lineTo(45f * s, 41f * s); lineTo(56f * s, 29f * s)
                        lineTo(61f * s, 53f * s); close()
                    }
                    drawPath(crown, tone.stroke, style = main)
                    drawLine(tone.accent, p(20f, 61f), p(60f, 61f), strokeWidth = 3f * s, cap = StrokeCap.Round)
                }
                else -> {
                    drawCircle(tone.stroke, 18f * s, p(40f, 40f), style = main)
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(3.dp)
                .background(
                    color = if (isDark) Color(0xCC1C1F26) else Color(0xE6FFFFFF),
                    shape = RoundedCornerShape(6.dp)
                )
                .padding(horizontal = 4.dp, vertical = 1.dp)
        ) {
            Text(
                text = level.level.toString().padStart(2, '0'),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = tone.stroke
            )
        }
    }
}
