@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.yash.futureyou.presentation.play

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yash.futureyou.data.play.OrderItem
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

internal fun capWords(text: String, maxWords: Int = 10): String {
    val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    if (words.size <= maxWords) return words.joinToString(" ")
    return words.take(maxWords).joinToString(" ") + "…"
}

internal fun normalizeWord(raw: String): String =
    raw.lowercase().filter { it.isLetterOrDigit() || it == '\'' }

internal fun splitWords(raw: String): List<String> =
    raw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }

internal fun tokenizeWords(raw: String): List<String> =
    splitWords(raw).map { normalizeWord(it) }.filter { it.isNotBlank() }

/**
 * Longest-common-subsequence alignment returning the indices of target words that were spoken
 * (in order), so read-aloud highlighting stays accurate even if a word is skipped or repeated.
 */
internal fun matchedTargetIndices(targetWords: List<String>, spokenWords: List<String>): Set<Int> {
    val n = targetWords.size
    val m = spokenWords.size
    if (n == 0 || m == 0) return emptySet()
    val a = targetWords.map { normalizeWord(it) }
    val b = spokenWords.map { normalizeWord(it) }
    val dp = Array(n + 1) { IntArray(m + 1) }
    for (i in n - 1 downTo 0) {
        for (j in m - 1 downTo 0) {
            dp[i][j] = if (a[i].isNotEmpty() && a[i] == b[j]) {
                dp[i + 1][j + 1] + 1
            } else {
                maxOf(dp[i + 1][j], dp[i][j + 1])
            }
        }
    }
    val matched = mutableSetOf<Int>()
    var i = 0
    var j = 0
    while (i < n && j < m) {
        when {
            a[i].isNotEmpty() && a[i] == b[j] -> {
                matched += i
                i++
                j++
            }
            dp[i + 1][j] >= dp[i][j + 1] -> i++
            else -> j++
        }
    }
    return matched
}

internal fun parsePair(raw: String, separator: String = "||"): Pair<String, String> {
    val parts = raw.split(separator, limit = 2)
    return parts[0].trim() to (parts.getOrNull(1)?.trim().orEmpty())
}

internal fun promptParts(prompt: String?): List<String> =
    prompt.orEmpty().split("|").map { it.trim() }.filter { it.isNotEmpty() }

internal fun shuffledOrder(items: List<OrderItem>, seed: Int): List<OrderItem> {
    if (items.size <= 1) return items
    var out = items.shuffled(Random(seed))
    if (out.map { it.id } == items.map { it.id }) {
        out = out.drop(1) + out.first()
    }
    return out
}

internal fun penaltyScore(wrong: Int, penalty: Int = 8, floor: Int = 76): Int =
    maxOf(floor, 100 - penalty * wrong)

@Composable
internal fun ReportStep(current: Int, total: Int, onStep: (Int, Int) -> Unit) {
    val safeTotal = total.coerceAtLeast(1)
    val safeCurrent = current.coerceIn(1, safeTotal)
    LaunchedEffect(safeCurrent, safeTotal) { onStep(safeCurrent, safeTotal) }
}

@Composable
internal fun KivoBubble(
    text: String,
    modifier: Modifier = Modifier,
    mood: CompanionMood = CompanionMood.ENCOURAGING,
    badge: String? = null,
    audioLevel: State<Float>? = null
) {
    val palette = FutureYouThemeTokens.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        KivoBubbleAvatar(mood = mood, audioLevel = audioLevel)
        Surface(
            shape = AppShapes.SpeechBubble,
            color = palette.brandPrimarySoft,
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (!badge.isNullOrBlank()) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.brandPrimary
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Isolates the speaking-pulse read to the tiny bubble avatar so the rest of the bubble stays idle. */
@Composable
private fun KivoBubbleAvatar(mood: CompanionMood, audioLevel: State<Float>?) {
    CompanionCharacter(
        mood = mood,
        size = 46.dp,
        audioLevel = audioLevel?.value ?: 0f
    )
}

@Composable
internal fun StageCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    AnimatedCard(
        modifier = modifier,
        onClick = onClick,
        selected = selected,
        containerColor = containerColor,
        borderColor = borderColor,
        shape = AppShapes.Card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = color
    )
}

@Composable
internal fun PillLabel(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier, shape = AppShapes.Pill, color = containerColor) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor
        )
    }
}

@Composable
internal fun SpeakingWaveform(active: Boolean, modifier: Modifier = Modifier) {
    val palette = FutureYouThemeTokens.colors
    val transition = rememberInfiniteTransition(label = "speak_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
        label = "speak_wave_phase"
    )
    Row(
        modifier = modifier.height(44.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        repeat(11) { index ->
            val wave = abs(sin(phase * 2f * PI + index * 0.72f)).toFloat()
            val fraction = if (active) 0.22f + 0.78f * wave else 0.12f + 0.08f * (index % 3)
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height((44f * fraction).dp)
                    .clip(AppShapes.Pill)
                    .background(if (active) palette.brandPrimary else palette.subtleDivider)
            )
        }
    }
}

internal enum class OptionTone { NEUTRAL, SELECTED, CORRECT, WRONG, MUTED }

@Composable
internal fun OptionCard(
    text: String,
    tone: OptionTone,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val palette = FutureYouThemeTokens.colors
    val container = when (tone) {
        OptionTone.NEUTRAL -> MaterialTheme.colorScheme.surface
        OptionTone.SELECTED -> palette.selectedCardFill
        OptionTone.CORRECT -> palette.successContainer
        OptionTone.WRONG -> palette.warningContainer
        OptionTone.MUTED -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = when (tone) {
        OptionTone.NEUTRAL -> MaterialTheme.colorScheme.outlineVariant
        OptionTone.SELECTED -> palette.selectedCardBorder
        OptionTone.CORRECT -> palette.success
        OptionTone.WRONG -> palette.warning
        OptionTone.MUTED -> palette.subtleDivider
    }
    val contentColor = when (tone) {
        OptionTone.CORRECT -> palette.onSuccessContainer
        OptionTone.WRONG -> palette.onWarningContainer
        OptionTone.MUTED -> palette.mutedText
        else -> MaterialTheme.colorScheme.onSurface
    }
    AnimatedCard(
        modifier = modifier,
        onClick = onClick,
        selected = tone == OptionTone.SELECTED,
        containerColor = container,
        borderColor = border,
        shape = AppShapes.OptionRow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor
            )
            trailing?.invoke()
        }
    }
}

internal fun scorePercent(ratio: Double): Int = (ratio * 100.0).roundToInt().coerceIn(0, 100)
