package com.yash.futureyou.presentation.play

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.yash.futureyou.R
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.BrandPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin

/** Everything needed to render or share a level-complete certificate. */
data class LevelShareData(
    val levelNumber: Int,
    val levelTitle: String,
    val badgeName: String,
    val stars: Int,
    val score: Int,
    val xpEarned: Int,
    val streak: Int,
    val recipientName: String? = null,
    val issuedDateLabel: String = "",
    val certificateId: String = ""
) {
    /** Name always shown on the certificate; falls back to the app's standard member label. */
    val recipientDisplayName: String
        get() = recipientName?.trim()?.takeIf { it.isNotEmpty() } ?: "Future You Member"
}

private val ShareCardShape = RoundedCornerShape(28.dp)
private val ShareQuote = "One step closer to your Future You."

/**
 * Certificate shown on the mission finish screen.
 *
 * Premium diploma treatment over the emerald/deep-pine gradient: double gold frame,
 * "Certificate of Completion" eyebrow with rules, celebrating Kivo, level seal pill, title,
 * badge, stars, score/XP/streak chips, recipient line, issue date + certificate ID, and the
 * signature quote. The matching high-resolution PNG is produced by [LevelShareRenderer].
 */
@Composable
fun LevelShareCard(
    data: LevelShareData,
    modifier: Modifier = Modifier
) {
    val gold = Color(0xFFF4D47C)
    val goldDeep = Color(0xFFC9962E)
    val goldFrameBrush = Brush.linearGradient(listOf(gold, Color(0xFFE9BD57), goldDeep, gold))

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.66f)
            .clip(ShareCardShape)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to BrandPalette.EmeraldPrimary,
                        0.52f to BrandPalette.EmeraldDark,
                        1f to BrandPalette.DarkBackground
                    )
                )
            )
            .border(BorderStroke(1.6.dp, goldFrameBrush), ShareCardShape)
    ) {
        // Inner hairline frame for the engraved-certificate look.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(7.dp)
                .border(BorderStroke(1.dp, gold.copy(alpha = 0.45f)), RoundedCornerShape(22.dp))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_brand_mark_dark),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = "THE FUTURE YOU",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = AppShapes.Pill,
                    color = gold.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, gold.copy(alpha = 0.75f))
                ) {
                    Text(
                        text = "LVL ${data.levelNumber}",
                        color = gold,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(7.dp))
            CertificateEyebrow(text = "CERTIFICATE OF COMPLETION", gold = gold)
            Spacer(Modifier.height(2.dp))

            Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                CompanionCharacter(
                    mood = CompanionMood.CELEBRATING,
                    size = 92.dp,
                    contentDescription = "Kivo celebrating level ${data.levelNumber}"
                )
            }

            Surface(
                shape = AppShapes.Pill,
                color = Color.White.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.38f))
            ) {
                Text(
                    text = "LEVEL ${data.levelNumber} COMPLETE",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }

            Spacer(Modifier.height(3.dp))

            Text(
                text = data.levelTitle,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 20.sp
                ),
                textAlign = TextAlign.Center,
                maxLines = 2
            )
            Text(
                text = data.badgeName,
                color = BrandPalette.EmeraldLight,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                textAlign = TextAlign.Center,
                maxLines = 1
            )

            Spacer(Modifier.height(5.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { index ->
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = if (index < data.stars) "Star earned" else "Star empty",
                        tint = if (index < data.stars) BrandPalette.DarkWarning else Color.White.copy(alpha = 0.24f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(Modifier.height(7.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShareStatChip("${data.score}", "/ 100", Modifier.weight(1f))
                ShareStatChip("+${data.xpEarned}", "XP", Modifier.weight(1f))
                ShareStatChip("${data.streak}", "day streak", Modifier.weight(1f))
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = "THIS CERTIFIES THAT",
                color = gold,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.8.sp
                ),
                maxLines = 1
            )
            Text(
                text = data.recipientDisplayName,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "has completed every mission requirement",
                color = Color.White.copy(alpha = 0.78f),
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                maxLines = 1
            )

            Spacer(Modifier.weight(1f))

            if (data.issuedDateLabel.isNotBlank() || data.certificateId.isNotBlank()) {
                Text(
                    text = listOf(data.issuedDateLabel, data.certificateId)
                        .filter { it.isNotBlank() }
                        .joinToString("   ·   "),
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.4.sp),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                Spacer(Modifier.height(4.dp))
            }

            Text(
                text = "“$ShareQuote”",
                color = Color.White.copy(alpha = 0.94f),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontStyle = FontStyle.Italic
                ),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CertificateEyebrow(text: String, gold: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(gold.copy(alpha = 0.55f))
        )
        Text(
            text = text,
            color = gold,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp
            ),
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(gold.copy(alpha = 0.55f))
        )
    }
}

@Composable
private fun ShareStatChip(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = value,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                maxLines = 1
            )
            Text(
                text = label,
                color = BrandPalette.EmeraldLight.copy(alpha = 0.92f),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                maxLines = 1
            )
        }
    }
}

/**
 * Writes the card PNG to `cacheDir/shared_cards/`, then launches the system share sheet through
 * [FileProvider] with `image/png` and [Intent.FLAG_GRANT_READ_URI_PERMISSION].
 */
@Composable
fun ShareLevelCardButton(
    data: LevelShareData,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }

    FutureYouPrimaryButton(
        text = if (sharing) "PREPARING CARD…" else "SHARE ON SOCIAL MEDIA",
        leadingIcon = Icons.Rounded.Share,
        enabled = !sharing,
        height = 56.dp,
        modifier = modifier.fillMaxWidth(),
        onClick = {
            if (sharing) return@FutureYouPrimaryButton
            sharing = true
            scope.launch {
                val uri = withContext(Dispatchers.IO) {
                    runCatching { LevelShareRenderer.writeShareCard(context, data) }.getOrNull()
                }
                sharing = false
                if (uri != null) {
                    runCatching {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "I just completed Level ${data.levelNumber}: ${data.levelTitle} on The Future You!"
                            )
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            clipData = ClipData.newUri(
                                context.contentResolver,
                                "Level ${data.levelNumber} certificate",
                                uri
                            )
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share your achievement"))
                    }
                }
            }
        }
    )
}

/** Pure-Canvas offscreen renderer for the shareable PNG so sharing never depends on screen size. */
object LevelShareRenderer {
    const val SHARE_WIDTH = 1080
    const val SHARE_HEIGHT = 1920

    fun writeShareCard(context: Context, data: LevelShareData): android.net.Uri {
        val appContext = context.applicationContext
        val dir = File(appContext.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "level_${data.levelNumber}_complete.png")
        val bitmap = renderBitmap(appContext, data)
        try {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        } finally {
            bitmap.recycle()
        }
        return FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file
        )
    }

    fun renderBitmap(
        context: Context,
        data: LevelShareData,
        width: Int = SHARE_WIDTH,
        height: Int = SHARE_HEIGHT
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = width.toFloat()
        val h = height.toFloat()

        // 1. Deep emerald-to-midnight vertical gradient.
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(
                    android.graphics.Color.parseColor("#09221C"),
                    android.graphics.Color.parseColor("#0E5A49"),
                    android.graphics.Color.parseColor("#061814")
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // 2. Layered diagonal flowing ribbon bands + sweeping curved arcs.
        val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(40, 20, 148, 121)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawLine(0f, 300f, w, 520f, ribbonPaint)
        canvas.drawLine(0f, 1250f, w, 1470f, ribbonPaint)
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(32, 20, 148, 121)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawArc(0f, 0f, 320f, 320f, 45f, 270f, false, arcPaint)
        canvas.drawArc(w - 320f, 1500f, 320f, 320f, 45f, 270f, false, arcPaint)

        // 3. Very faint radial golden-mint spotlight glow centered behind the hero badge/Kivo.
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(16, 214, 239, 231)
        }
        canvas.drawCircle(540f, 900f, 430f, glowPaint)
        val glowCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(20, 214, 239, 231)
        }
        canvas.drawCircle(540f, 900f, 120f, glowCorePaint)

        // 4. Top bar: brand mark + "THE FUTURE YOU", right pill "LVL 01".
        val brandMark = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_brand_mark_dark)
        }.getOrNull()
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            // Paint.letterSpacing is in EM units (fraction of text size), not pixels.
            letterSpacing = 0.14f
        }
        val brandText = "THE FUTURE YOU"
        val brandTextWidth = brandPaint.measureText(brandText)
        val brandStart = (w - (brandTextWidth + 86f)) / 2f
        if (brandMark != null) {
            val markSize = 70
            val markRect = RectF(brandStart, 66f, brandStart + markSize, 66f + markSize)
            canvas.drawBitmap(brandMark, null, markRect, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#D6EFE7")
            }
            canvas.drawCircle(brandStart + 35f, 101f, 34f, markPaint)
        }
        canvas.drawText(brandText, brandStart + 86f, 119f, brandPaint)
        val levelPillText = "LVL ${data.levelNumber}"
        val pillGold = android.graphics.Color.parseColor("#F4D47C")
        val levelPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pillGold
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        val levelPillWidth = levelPillPaint.measureText(levelPillText)
        val levelPillRect = RectF(w - (levelPillWidth + 56f), 66f, w - 56f, 66f + 46f)
        val levelPillFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(42, 244, 212, 124)
        }
        canvas.drawRoundRect(levelPillRect, 23f, 23f, levelPillFill)
        val levelPillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(150, 244, 212, 124)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        canvas.drawRoundRect(levelPillRect, 23f, 23f, levelPillStroke)
        canvas.drawText(levelPillText, levelPillRect.centerX(), 96f, levelPillPaint)

        // 5. Hero: gold certificate eyebrow with flanking rules, Kivo ring, stars.
        val goldLight = android.graphics.Color.parseColor("#F4D47C")
        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldLight
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.22f
        }
        val eyebrowText = "CERTIFICATE OF COMPLETION"
        canvas.drawText(eyebrowText, w / 2f, 208f, eyebrowPaint)
        val eyebrowWidth = eyebrowPaint.measureText(eyebrowText)
        val eyebrowRulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(170, 244, 212, 124)
            strokeWidth = 2f
        }
        canvas.drawLine(w / 2f - eyebrowWidth / 2f - 130f, 198f, w / 2f - eyebrowWidth / 2f - 30f, 198f, eyebrowRulePaint)
        canvas.drawLine(w / 2f + eyebrowWidth / 2f + 30f, 198f, w / 2f + eyebrowWidth / 2f + 130f, 198f, eyebrowRulePaint)

        // Ring around the Kivo hero.
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(120, 214, 239, 231)
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        val ringPaint2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(40, 214, 239, 231)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        canvas.drawCircle(540f, 700f, 240f, ringPaint)
        canvas.drawCircle(540f, 700f, 244f, ringPaint2)

        // Stars nestled around Kivo and the ring (kept clear of the badge pill).
        val heroStars = listOf(
            Triple(300f, 330f, 20f),
            Triple(780f, 330f, 16f),
            Triple(262f, 585f, 22f),
            Triple(818f, 585f, 22f)
        )
        heroStars.forEachIndexed { index, (cx, cy, outer) ->
            val star = starPath(cx, cy, outer, outer * 0.42f)
            canvas.drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (index == 1) android.graphics.Color.parseColor("#D6EFE7")
                else android.graphics.Color.parseColor("#F6A823")
                style = Paint.Style.FILL
            })
        }

        drawKivoHero(canvas)

        // 6. Badge pill: earned badge name in a frosted mint pill with a gold hairline.
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#EAFBF6")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.06f
        }
        val badgeText = data.badgeName.uppercase()
        val badgeWidth = badgePaint.measureText(badgeText)
        val badgeRect = RectF((w - badgeWidth) / 2f - 34f, 812f, (w + badgeWidth) / 2f + 34f, 862f)
        val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(78, 214, 239, 231)
        }
        canvas.drawRoundRect(badgeRect, 25f, 25f, badgeFill)
        val badgeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(150, 244, 212, 124)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        canvas.drawRoundRect(badgeRect, 25f, 25f, badgeStroke)
        canvas.drawText(badgeText, w / 2f, 846f, badgePaint)

        // 7. Stats strip: one frameless frosted glass pill bar with 3 columns.
        val stats = listOf(
            "${data.score}" to "SCORE",
            "+${data.xpEarned}" to "XP",
            "${data.streak}" to "DAY STREAK"
        )
        val statsTop = 1050f
        val statsBarLeft = (w - 520f) / 2f
        val statsBarWidth = 520f
        val statsBarHeight = 130f
        // Frameless frosted glass fill: subtle translucent white 8%.
        val statsFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(20, 255, 255, 255)
        }
        val statsBarRect = RectF(statsBarLeft, statsTop, statsBarLeft + statsBarWidth, statsTop + statsBarHeight)
        canvas.drawRoundRect(statsBarRect, 28f, 28f, statsFillPaint)
        // Soft inner dividers between the three columns.
        val statsDividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(45, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val colWidth = statsBarWidth / 3f
        canvas.drawLine(statsBarLeft + colWidth, statsTop + 8f, statsBarLeft + colWidth, statsTop + statsBarHeight - 8f, statsDividerPaint)
        canvas.drawLine(statsBarLeft + colWidth * 2f, statsTop + 8f, statsBarLeft + colWidth * 2f, statsTop + statsBarHeight - 8f, statsDividerPaint)
        val statValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 52f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val statLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D6EFE7")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        stats.forEachIndexed { index, (value, label) ->
            val colCenter = statsBarLeft + colWidth * (index + 0.5f)
            val valueSize = fitTextSize(statValuePaint, value, colWidth * 0.7f, 52f, 28f)
            statValuePaint.textSize = valueSize
            canvas.drawText(value, colCenter, statsTop + 58f, statValuePaint)
            val labelSize = fitTextSize(statLabelPaint, label, colWidth * 0.7f, 24f, 18f)
            statLabelPaint.textSize = labelSize
            canvas.drawText(label, colCenter, statsTop + 100f, statLabelPaint)
        }

        // 7b. Certificate body: ornamental divider, recipient, completion line, level title,
        // signature + gold seal, and the issue date / certificate ID.
        val certGold = android.graphics.Color.parseColor("#F4D47C")

        val dividerY = 1252f
        val bodyDividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(120, 244, 212, 124)
            strokeWidth = 2f
        }
        canvas.drawLine(180f, dividerY, 492f, dividerY, bodyDividerPaint)
        canvas.drawLine(588f, dividerY, 900f, dividerY, bodyDividerPaint)
        val dividerDiamond = Path().apply {
            moveTo(540f, dividerY - 11f)
            lineTo(551f, dividerY)
            lineTo(540f, dividerY + 11f)
            lineTo(529f, dividerY)
            close()
        }
        canvas.drawPath(
            dividerDiamond,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = certGold }
        )

        val certLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = certGold
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.22f
        }
        canvas.drawText("THIS CERTIFIES THAT", w / 2f, 1316f, certLabelPaint)

        val recipientName = data.recipientName?.trim()?.takeIf { it.isNotEmpty() } ?: "Future You Member"
        val recipientPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 58f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val recipientSize = fitTextSize(recipientPaint, recipientName, 860f, 58f, 32f)
        recipientPaint.textSize = recipientSize
        canvas.drawText(recipientName, w / 2f, 1388f, recipientPaint)

        val completedLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D6EFE7")
            textSize = 29f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("has successfully completed every mission requirement", w / 2f, 1438f, completedLinePaint)

        val certTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.03f
        }
        val certTitle = clampTitle(data.levelTitle)
        val certTitleSize = fitTextSize(certTitlePaint, certTitle, 880f, 46f, 28f)
        certTitlePaint.textSize = certTitleSize
        canvas.drawText(certTitle, w / 2f, 1498f, certTitlePaint)

        // Signature block (left).
        val signaturePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
        }
        canvas.drawText("The Future You", 120f, 1628f, signaturePaint)
        val signatureLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(190, 244, 212, 124)
            strokeWidth = 2.5f
        }
        canvas.drawLine(120f, 1646f, 520f, 1646f, signatureLinePaint)
        val signatureLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#9FD8C8")
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Kivo · Your AI Speaking Coach", 120f, 1680f, signatureLabelPaint)

        // Gold seal medallion (right).
        val sealCx = 866f
        val sealCy = 1624f
        val sealR = 74f
        val sealOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                sealCx - sealR, sealCy - sealR, sealCx + sealR, sealCy + sealR,
                intArrayOf(
                    android.graphics.Color.parseColor("#F8E08E"),
                    android.graphics.Color.parseColor("#D9A93F"),
                    android.graphics.Color.parseColor("#B9821C")
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(sealCx, sealCy, sealR, sealOuterPaint)
        val sealInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#0B2B24")
        }
        canvas.drawCircle(sealCx, sealCy, sealR - 10f, sealInnerPaint)
        val sealRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = certGold
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawCircle(sealCx, sealCy, sealR - 18f, sealRingPaint)
        canvas.drawPath(
            starPath(sealCx, sealCy - 12f, 24f, 10f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = certGold }
        )
        val sealTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = certGold
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.1f
        }
        canvas.drawText("LVL ${data.levelNumber}", sealCx, sealCy + 32f, sealTextPaint)

        // Issue date + certificate ID.
        val dateIdText = listOf(data.issuedDateLabel, data.certificateId)
            .filter { it.isNotBlank() }
            .joinToString("   ·   ")
        if (dateIdText.isNotBlank()) {
            val dateIdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(220, 214, 239, 231)
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.04f
            }
            canvas.drawText(dateIdText, w / 2f, 1732f, dateIdPaint)
        }

        // 8. Bottom footer: subtle divider, punchy italic quote in soft muted mint, brand stamp.
        val footerDividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(50, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        canvas.drawLine(0f, 1762f, w, 1762f, footerDividerPaint)
        val quotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(210, 214, 239, 231)
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("\"Calm mind. Clear voice.\"", w / 2f, 1812f, quotePaint)
        val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D6EFE7")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Confidence built daily · The Future You", w / 2f, 1866f, stampPaint)

        // 9. Subtle tiny geometric sparkle/grain dots, tasteful.
        val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(35, 255, 255, 255)
        }
        listOf(
            120f to 500f, 200f to 640f, 900f to 420f, 990f to 620f,
            60f to 1300f, 300f to 1600f, 760f to 1750f, 950f to 1500f
        ).forEach { (x, y) ->
            canvas.drawCircle(x, y, 2f, sparklePaint)
        }

        // 10. Gold double frame — the final certificate border, drawn on top of all artwork.
        val frameOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            shader = LinearGradient(
                0f, 26f, w, h - 26f,
                intArrayOf(
                    android.graphics.Color.parseColor("#F4D47C"),
                    android.graphics.Color.parseColor("#C9962E"),
                    android.graphics.Color.parseColor("#F4D47C")
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(26f, 26f, w - 26f, h - 26f), 34f, 34f, frameOuterPaint)
        val frameInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = android.graphics.Color.argb(150, 244, 212, 124)
        }
        canvas.drawRoundRect(RectF(42f, 42f, w - 42f, h - 42f), 24f, 24f, frameInnerPaint)

        return bitmap
    }

    private fun clampTitle(title: String): String =
        if (title.length <= 34) title else title.take(31).trimEnd() + "…"

    private fun fitTextSize(paint: Paint, text: String, maxWidth: Float, start: Float, min: Float): Float {
        var size = start
        paint.textSize = size
        while (size > min && paint.measureText(text) > maxWidth) {
            size -= 2f
            paint.textSize = size
        }
        return size
    }

    private fun starPath(cx: Float, cy: Float, outer: Float, inner: Float): Path {
        val path = Path()
        for (i in 0 until 10) {
            val radius = if (i % 2 == 0) outer else inner
            val angle = (-90f + i * 36f) * (Math.PI / 180.0)
            val x = cx + (cos(angle) * radius).toFloat()
            val y = cy + (sin(angle) * radius).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun drawKivoHero(canvas: Canvas) {
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 320f, 0f, 610f,
                intArrayOf(
                    android.graphics.Color.parseColor("#6FE3C6"),
                    android.graphics.Color.parseColor("#2FB99C"),
                    android.graphics.Color.parseColor("#0F7A62")
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val bodyDeep = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#0A5C4A")
        }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#0B2B24")
            style = Paint.Style.STROKE
            strokeWidth = 10f
            strokeCap = Paint.Cap.ROUND
        }
        val amber = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#F6A823")
        }
        val amberDeep = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#C77B0A")
        }
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
        }

        // Ground shadow.
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(80, 0, 0, 0)
        }
        canvas.drawOval(RectF(390f, 600f, 690f, 646f), shadow)

        // Tail feathers.
        canvas.save()
        canvas.rotate(18f, 640f, 540f)
        canvas.drawOval(RectF(630f, 520f, 760f, 566f), bodyDeep)
        canvas.restore()
        canvas.save()
        canvas.rotate(-18f, 440f, 540f)
        canvas.drawOval(RectF(320f, 520f, 450f, 566f), bodyDeep)
        canvas.restore()

        // Feet.
        val foot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#C77B0A")
            style = Paint.Style.STROKE
            strokeWidth = 14f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(490f, 570f, 480f, 626f, foot)
        canvas.drawLine(590f, 570f, 600f, 626f, foot)
        canvas.drawLine(480f, 626f, 452f, 634f, foot)
        canvas.drawLine(480f, 626f, 482f, 640f, foot)
        canvas.drawLine(480f, 626f, 508f, 634f, foot)
        canvas.drawLine(600f, 626f, 572f, 634f, foot)
        canvas.drawLine(600f, 626f, 600f, 640f, foot)
        canvas.drawLine(600f, 626f, 628f, 634f, foot)

        // Wings raised in celebration.
        canvas.save()
        canvas.rotate(-28f, 420f, 440f)
        canvas.drawRoundRect(RectF(330f, 360f, 450f, 470f), 54f, 54f, bodyDeep)
        canvas.drawRoundRect(RectF(350f, 380f, 430f, 448f), 40f, 40f, body)
        canvas.restore()
        canvas.save()
        canvas.rotate(28f, 660f, 440f)
        canvas.drawRoundRect(RectF(630f, 360f, 750f, 470f), 54f, 54f, bodyDeep)
        canvas.drawRoundRect(RectF(650f, 380f, 730f, 448f), 40f, 40f, body)
        canvas.restore()

        // Crest feathers.
        canvas.save()
        canvas.rotate(-22f, 490f, 340f)
        canvas.drawOval(RectF(465f, 250f, 505f, 360f), bodyDeep)
        canvas.restore()
        canvas.drawOval(RectF(520f, 232f, 560f, 358f), body)
        canvas.save()
        canvas.rotate(22f, 590f, 340f)
        canvas.drawOval(RectF(575f, 250f, 615f, 360f), bodyDeep)
        canvas.restore()

        // Plump body + belly + highlight.
        canvas.drawOval(RectF(388f, 322f, 692f, 606f), body)
        val belly = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(110, 214, 239, 231)
        }
        canvas.drawOval(RectF(470f, 465f, 610f, 585f), belly)
        val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(80, 255, 255, 255)
        }
        canvas.drawOval(RectF(450f, 350f, 560f, 382f), highlight)

        // Cheeks.
        val cheek = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(120, 246, 168, 35)
        }
        canvas.drawOval(RectF(418f, 480f, 470f, 504f), cheek)
        canvas.drawOval(RectF(610f, 480f, 662f, 504f), cheek)

        // Happy celebrating eyes (closed upward arcs).
        val eyeRectL = RectF(458f, 398f, 528f, 464f)
        val eyeRectR = RectF(552f, 398f, 622f, 464f)
        canvas.drawArc(eyeRectL, 200f, 140f, false, line)
        canvas.drawArc(eyeRectR, 200f, 140f, false, line)

        // Brows.
        canvas.drawLine(456f, 386f, 516f, 378f, line)
        canvas.drawLine(624f, 386f, 564f, 378f, line)

        // Beak.
        val upper = Path().apply {
            moveTo(500f, 470f)
            quadTo(540f, 448f, 580f, 470f)
            lineTo(540f, 510f)
            close()
        }
        canvas.drawPath(upper, amber)
        val lower = Path().apply {
            moveTo(514f, 506f)
            lineTo(566f, 506f)
            lineTo(540f, 556f)
            close()
        }
        canvas.drawPath(lower, amberDeep)
        canvas.drawCircle(526f, 474f, 6f, white)

        // Celebration sparkles.
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#F6A823")
        }
        val mint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#D6EFE7")
        }
        canvas.drawPath(starPath(340f, 300f, 24f, 10f), gold)
        canvas.drawPath(starPath(748f, 286f, 20f, 8f), mint)
        canvas.drawPath(starPath(778f, 470f, 15f, 6f), gold)
        canvas.drawPath(starPath(306f, 486f, 13f, 5f), mint)
    }
}
