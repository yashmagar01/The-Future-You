package com.yash.futureyou.presentation.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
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
    CompanionMood.IDLE -> "Kivo, your communication coach"
    CompanionMood.WELCOMING -> "Kivo welcoming you"
    CompanionMood.LISTENING -> "Kivo listening calmly"
    CompanionMood.THINKING -> "Kivo thinking with you"
    CompanionMood.THOUGHTFUL -> "Kivo reflecting thoughtfully"
    CompanionMood.EMPATHETIC -> "Kivo offering gentle support"
    CompanionMood.WAITING -> "Kivo waiting patiently while your reflection is processed"
    CompanionMood.SPEAKING -> "Kivo speaking"
    CompanionMood.CELEBRATING -> "Kivo celebrating your progress"
    CompanionMood.ENCOURAGING -> "Kivo encouraging you"
    CompanionMood.PAUSED -> "Kivo paused"
    CompanionMood.ERROR -> "Kivo alerting you to an issue"
    CompanionMood.SERIOUS -> "Kivo serious and honest"
    CompanionMood.DISAPPOINTED -> "Kivo disappointed but caring"
}

/**
 * Kivo — an original, expressive emerald bird companion for The Future You.
 *
 * Rendering contract: every screen talks to Kivo only through this composable signature, so the
 * renderer can evolve without touching call sites:
 *  1. Frame/sprite player: if WebP/PNG frames exist under
 *     `assets/mascot/kivo/<mood_lowercase>/frame_01.webp ...`, they are decoded scaled to the
 *     requested dp size, held in a bounded LRU cache (24 MB max, well below an 83 MB texture
 *     budget), preloading only the current mood and the next likely mood. Idle frames animate at
 *     a fixed cadence unless reduced motion is enabled, in which case frame 01 is held.
 *  2. Vector fallback: otherwise an original Compose Canvas bird renders with eyes, brows/eyelids,
 *     flapping wings, beak (opens with `audioLevel` while speaking), crest and tail feathers,
 *     feet, a planted ground shadow, and tiny mood props. All geometry lives in a 256 x 256
 *     logical space and animates on the draw/layer phases so frames skip recomposition.
 *
 * Palette: only design-system tokens are used (companionBody, companionBodyDeep,
 * companionHighlight, companionCheek, companionFace, companionRing, warning and the slate
 * accent token exposed as `palette.info`), plus alpha/tone blends.
 */
@Composable
fun CompanionCharacter(
    mood: CompanionMood,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    audioLevel: Float = 0f,
    contentDescription: String? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val animationsEnabled = rememberAnimationsEnabled()
    val resolvedDescription = contentDescription ?: mood.defaultContentDescription()
    val targetPx = remember(size, density) {
        with(density) { size.roundToPx() }.coerceIn(KivoFrameRepository.MIN_TARGET_PX, KivoFrameRepository.MAX_TARGET_PX)
    }
    val hasFrames = remember(context, mood) { KivoFrameRepository.hasFrames(context, mood) }

    if (hasFrames) {
        KivoFramePlayer(
            mood = mood,
            modifier = modifier,
            size = size,
            targetPx = targetPx,
            animationsEnabled = animationsEnabled,
            contentDescription = resolvedDescription,
            audioLevel = audioLevel
        )
    } else {
        KivoVectorBird(
            mood = mood,
            modifier = modifier,
            size = size,
            audioLevel = audioLevel,
            contentDescription = resolvedDescription,
            animationsEnabled = animationsEnabled
        )
    }
}

// =============================================================================
// Frame / sprite-sheet player (assets/mascot/kivo/<mood>/frame_01.webp ...)
// =============================================================================

private object KivoFrameRepository {
    const val MIN_TARGET_PX = 48
    const val MAX_TARGET_PX = 384
    const val FRAME_INTERVAL_MS = 90L
    private const val MAX_FRAMES_PER_MOOD = 16
    private const val MAX_CACHE_BYTES = 24 * 1024 * 1024 // 24 MB, safely inside an 83 MB budget
    private val FRAME_PATTERN = Regex("^frame_\\d+\\.(webp|png)$", RegexOption.IGNORE_CASE)

    private val lock = Any()
    private val frameNameCache = mutableMapOf<CompanionMood, List<String>>()
    private val activeCounts = mutableMapOf<CompanionMood, Int>()
    private var activePlayers = 0

    private val cache = object : LruCache<String, ImageBitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    fun hasFrames(context: Context, mood: CompanionMood): Boolean = frameNames(context, mood).isNotEmpty()

    private fun frameNames(context: Context, mood: CompanionMood): List<String> {
        synchronized(lock) {
            frameNameCache[mood]?.let { return it }
        }
        val dir = "mascot/kivo/${mood.name.lowercase()}"
        val names = runCatching {
            context.applicationContext.assets.list(dir)?.toList().orEmpty()
        }.getOrDefault(emptyList())
            .filter { FRAME_PATTERN.matches(it) }
            .sortedBy { it.substringAfter("frame_").substringBefore('.').toIntOrNull() ?: Int.MAX_VALUE }
            .take(MAX_FRAMES_PER_MOOD)
        synchronized(lock) { frameNameCache[mood] = names }
        return names
    }

    fun loadFrames(context: Context, mood: CompanionMood, targetPx: Int): List<ImageBitmap> {
        val names = frameNames(context, mood)
        if (names.isEmpty()) return emptyList()
        val dir = "mascot/kivo/${mood.name.lowercase()}"
        return names.mapNotNull { name ->
            loadFrame(context, "$dir/$name", cacheKey(mood, name, targetPx), targetPx)
        }
    }

    fun preloadFirstFrame(context: Context, mood: CompanionMood, targetPx: Int) {
        val first = frameNames(context, mood).firstOrNull() ?: return
        val dir = "mascot/kivo/${mood.name.lowercase()}"
        loadFrame(context, "$dir/$first", cacheKey(mood, first, targetPx), targetPx)
    }

    private fun cacheKey(mood: CompanionMood, frameName: String, targetPx: Int): String =
        "${mood.name}:$frameName:$targetPx"

    private fun loadFrame(context: Context, path: String, key: String, targetPx: Int): ImageBitmap? {
        synchronized(lock) { cache.get(key)?.let { return it } }
        val decoded = runCatching { decodeScaled(context, path, targetPx) }.getOrNull() ?: return null
        return synchronized(lock) {
            val existing = cache.get(key)
            if (existing != null) {
                existing
            } else {
                cache.put(key, decoded)
                decoded
            }
        }
    }

    fun retainOnly(moods: Set<CompanionMood>) {
        synchronized(lock) {
            val keepMoods = moods + activeCounts.keys
            val keepPrefixes = keepMoods.map { "${it.name}:" }
            val staleKeys = cache.snapshot().keys.filter { key ->
                keepPrefixes.none { prefix -> key.startsWith(prefix) }
            }
            staleKeys.forEach { cache.remove(it) }
        }
    }

    fun onPlayerAttached(mood: CompanionMood) {
        synchronized(lock) {
            activePlayers += 1
            activeCounts[mood] = (activeCounts[mood] ?: 0) + 1
        }
    }

    fun onPlayerDetached(mood: CompanionMood) {
        synchronized(lock) {
            activePlayers = (activePlayers - 1).coerceAtLeast(0)
            val nextCount = (activeCounts[mood] ?: 1) - 1
            if (nextCount <= 0) activeCounts.remove(mood) else activeCounts[mood] = nextCount
            if (activePlayers == 0) {
                // No Kivo on screen: release every decoded frame immediately.
                cache.evictAll()
                frameNameCache.clear()
            }
        }
    }

    private fun decodeScaled(context: Context, path: String, targetPx: Int): ImageBitmap? {
        val assets = context.applicationContext.assets
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
        val srcW = bounds.outWidth
        val srcH = bounds.outHeight
        if (srcW <= 0 || srcH <= 0) return null

        var sample = 1
        val longestSrc = maxOf(srcW, srcH)
        while (longestSrc / (sample * 2) >= targetPx) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }
        val decoded = assets.open(path).use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val longestDecoded = maxOf(decoded.width, decoded.height)
        val finalBitmap = if (longestDecoded > targetPx) {
            val ratio = targetPx.toFloat() / longestDecoded.toFloat()
            val outW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
            val outH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(decoded, outW, outH, true)
            if (scaled !== decoded) decoded.recycle()
            scaled
        } else {
            decoded
        }
        return finalBitmap.asImageBitmap()
    }
}

/** Only the current mood and the next most likely transition are kept warm in memory. */
private fun nextLikelyMood(mood: CompanionMood): CompanionMood = when (mood) {
    CompanionMood.IDLE -> CompanionMood.WELCOMING
    CompanionMood.WELCOMING -> CompanionMood.LISTENING
    CompanionMood.LISTENING -> CompanionMood.THINKING
    CompanionMood.THINKING -> CompanionMood.SPEAKING
    CompanionMood.THOUGHTFUL -> CompanionMood.SPEAKING
    CompanionMood.EMPATHETIC -> CompanionMood.ENCOURAGING
    CompanionMood.WAITING -> CompanionMood.THINKING
    CompanionMood.SPEAKING -> CompanionMood.CELEBRATING
    CompanionMood.CELEBRATING -> CompanionMood.ENCOURAGING
    CompanionMood.ENCOURAGING -> CompanionMood.WELCOMING
    CompanionMood.PAUSED -> CompanionMood.IDLE
    CompanionMood.ERROR -> CompanionMood.ENCOURAGING
    CompanionMood.SERIOUS -> CompanionMood.THINKING
    CompanionMood.DISAPPOINTED -> CompanionMood.ENCOURAGING
}

@Composable
private fun KivoFramePlayer(
    mood: CompanionMood,
    modifier: Modifier,
    size: Dp,
    targetPx: Int,
    animationsEnabled: Boolean,
    contentDescription: String,
    audioLevel: Float
) {
    val context = LocalContext.current
    val nextMood = remember(mood) { nextLikelyMood(mood) }

    DisposableEffect(mood, targetPx) {
        KivoFrameRepository.onPlayerAttached(mood)
        onDispose { KivoFrameRepository.onPlayerDetached(mood) }
    }

    val frames by produceState<List<ImageBitmap>>(
        initialValue = emptyList(),
        key1 = mood,
        key2 = targetPx
    ) {
        KivoFrameRepository.retainOnly(setOf(mood, nextMood))
        val loaded = withContext(Dispatchers.IO) {
            KivoFrameRepository.loadFrames(context, mood, targetPx)
        }
        value = loaded
        if (loaded.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                KivoFrameRepository.preloadFirstFrame(context, nextMood, targetPx)
            }
        }
    }

    if (frames.isEmpty()) {
        // Loading (or all frames failed to decode): keep Kivo visible with the vector bird.
        KivoVectorBird(
            mood = mood,
            modifier = modifier,
            size = size,
            audioLevel = audioLevel,
            contentDescription = contentDescription,
            animationsEnabled = animationsEnabled
        )
        return
    }

    var frameIndex by remember(frames) { mutableIntStateOf(0) }
    LaunchedEffect(frames, animationsEnabled) {
        if (!animationsEnabled || frames.size <= 1) {
            frameIndex = 0
            return@LaunchedEffect
        }
        while (true) {
            delay(KivoFrameRepository.FRAME_INTERVAL_MS)
            frameIndex = (frameIndex + 1) % frames.size
        }
    }

    val frame = frames[frameIndex.coerceIn(0, frames.lastIndex)]
    val semModifier = modifier.semantics {
        this.contentDescription = contentDescription
        this.role = Role.Image
    }
    val palette = FutureYouThemeTokens.colors

    // Sprite-frame Kivo keeps the same mood acting and audio reactivity as the vector bird:
    // distinct whole-body posture/motion per mood plus an audio-driven halo and attentive pulse.
    val floatTransition = rememberInfiniteTransition(label = "kivo_frame_loop")
    val phaseState: State<Float> = if (animationsEnabled) {
        floatTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "kivo_frame_phase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val smoothedAudioState: State<Float> = animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = if (animationsEnabled) tween(durationMillis = 90) else snap(),
        label = "kivo_frame_audio"
    )
    val haloAccent = when (mood) {
        CompanionMood.SERIOUS, CompanionMood.ERROR -> palette.warning
        CompanionMood.DISAPPOINTED, CompanionMood.EMPATHETIC -> palette.info
        else -> palette.companionBody
    }
    val haloBrush = remember(haloAccent) {
        Brush.radialGradient(
            colors = listOf(
                haloAccent.copy(alpha = 0.58f),
                haloAccent.copy(alpha = 0.20f),
                Color.Transparent
            ),
            center = Offset(128f, 136f),
            radius = 142f
        )
    }

    Box(modifier = semModifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val phaseRad = phaseState.value * TWO_PI
            val audio = if (animationsEnabled) smoothedAudioState.value else 0f
            val breathe = if (animationsEnabled) 0.5f + 0.5f * sin(phaseRad * 2f) else 0.5f
            val scaleFactor = this.size.width / 256f
            scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = Offset.Zero) {
                val glowAlpha = when (mood) {
                    CompanionMood.PAUSED -> 0.18f + breathe * 0.05f
                    CompanionMood.SERIOUS -> 0.34f + audio * 0.22f
                    CompanionMood.DISAPPOINTED -> 0.28f + audio * 0.18f
                    CompanionMood.EMPATHETIC -> 0.36f + audio * 0.22f
                    else -> (0.42f + breathe * 0.14f + audio * 0.25f).coerceAtMost(0.92f)
                }
                val glowRadius = 136f * (0.94f + breathe * 0.04f + audio * 0.07f)
                drawCircle(
                    brush = haloBrush,
                    radius = glowRadius,
                    center = Offset(128f, 136f),
                    alpha = glowAlpha.coerceIn(0f, 1f)
                )
                // Audio-reactive speaking rings: shown whenever a bundled Kivo clip is playing.
                if (animationsEnabled && audio > 0.06f && mood != CompanionMood.PAUSED) {
                    drawCircle(
                        color = haloAccent,
                        radius = 104f + audio * 18f,
                        center = Offset(128f, 136f),
                        alpha = (audio * 0.55f).coerceIn(0f, 0.55f),
                        style = Stroke(width = 4.5f)
                    )
                }
            }
        }
        Image(
            bitmap = frame,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val phaseRad = phaseState.value * TWO_PI
                    val audio = if (animationsEnabled) smoothedAudioState.value else 0f
                    val unit = this.size.width / 256f
                    transformOrigin = TransformOrigin(0.5f, 0.9f)
                    when (mood) {
                        CompanionMood.CELEBRATING -> {
                            val air = if (animationsEnabled) abs(sin(phaseRad * 3f)) else 0f
                            translationY = -air * 14f * unit
                            rotationZ = if (animationsEnabled) sin(phaseRad * 3f) * 5f else 0f
                            scaleX = 1f + air * 0.04f
                            scaleY = 1f + air * 0.04f
                        }
                        CompanionMood.WELCOMING -> {
                            rotationZ = 3.5f + if (animationsEnabled) sin(phaseRad * 2f) * 2.2f else 0f
                            translationY = if (animationsEnabled) sin(phaseRad * 2f) * 2.5f * unit else 0f
                        }
                        CompanionMood.SERIOUS -> {
                            rotationZ = 0f
                            translationY = 0f
                            scaleX = 1f
                            scaleY = 1f
                        }
                        CompanionMood.DISAPPOINTED -> {
                            rotationZ = 3.5f
                            translationY = 3f * unit
                            scaleX = 1.02f
                            scaleY = 0.965f
                        }
                        CompanionMood.EMPATHETIC -> {
                            rotationZ = -3.5f + if (animationsEnabled) sin(phaseRad * 2f) * 1.2f else 0f
                            translationY = if (animationsEnabled) sin(phaseRad * 2f) * 1.5f * unit else 0f
                        }
                        CompanionMood.LISTENING -> {
                            rotationZ = -2f + if (animationsEnabled) sin(phaseRad * 2f) * 1.6f else 0f
                        }
                        CompanionMood.THINKING, CompanionMood.THOUGHTFUL -> {
                            val baseTilt = if (mood == CompanionMood.THINKING) 3.5f else -2.5f
                            rotationZ = if (animationsEnabled) baseTilt + sin(phaseRad * 2f) * 1.5f else baseTilt
                        }
                        CompanionMood.SPEAKING -> {
                            rotationZ = if (animationsEnabled) sin(phaseRad * 6f) * 1.2f else 0f
                            scaleX = 1f + audio * 0.035f
                            scaleY = 1f + audio * 0.035f
                        }
                        CompanionMood.ENCOURAGING -> {
                            rotationZ = -3f + if (animationsEnabled) sin(phaseRad * 4f) * 2f else 0f
                            translationY = if (animationsEnabled) -abs(sin(phaseRad * 4f)) * 4f * unit else 0f
                        }
                        CompanionMood.ERROR -> {
                            rotationZ = if (animationsEnabled) sin(phaseRad * 14f) * 2.2f else 0f
                            translationY = if (animationsEnabled) sin(phaseRad * 3f) * 1.5f * unit else 0f
                        }
                        CompanionMood.PAUSED -> {
                            rotationZ = 0f
                            translationY = 2f * unit
                            scaleX = 0.97f
                            scaleY = 0.97f
                        }
                        else -> {
                            rotationZ = if (animationsEnabled) sin(phaseRad * 2f) * 1.5f else 0f
                        }
                    }
                    // Any mood gets a small attentive lift + pulse while Kivo's clip is playing.
                    if (mood != CompanionMood.CELEBRATING && mood != CompanionMood.PAUSED && audio > 0.02f) {
                        scaleX += audio * 0.022f
                        scaleY += audio * 0.022f
                        translationY -= audio * 2.2f * unit
                    }
                }
        )
    }
}

// =============================================================================
// Original Compose vector bird fallback ("Kivo")
// =============================================================================

@Composable
private fun KivoVectorBird(
    mood: CompanionMood,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    audioLevel: Float = 0f,
    contentDescription: String = mood.defaultContentDescription(),
    animationsEnabled: Boolean = rememberAnimationsEnabled()
) {
    val palette = FutureYouThemeTokens.colors

    // ---- Idle motion clocks -------------------------------------------------------------
    val infinite = rememberInfiniteTransition(label = "kivo_loop")
    val phaseState: State<Float> = if (animationsEnabled) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "kivo_phase"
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
            label = "kivo_blink"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    val smoothedAudioState: State<Float> = animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = if (animationsEnabled) tween(durationMillis = 90) else snap(),
        label = "kivo_audio"
    )

    // ---- Pose animation -----------------------------------------------------------------
    val poseTransition = updateTransition(targetState = mood, label = "kivo_pose")
    val tiltState = poseTransition.animatePose(animationsEnabled, "kivo_tilt") { it.tilt }
    val slumpState = poseTransition.animatePose(animationsEnabled, "kivo_slump") { it.slump }
    val browSlantState = poseTransition.animatePose(animationsEnabled, "kivo_brow_slant") { it.browSlant }
    val browLiftState = poseTransition.animatePose(animationsEnabled, "kivo_brow_lift") { it.browLift }
    val eyeOpenState = poseTransition.animatePose(animationsEnabled, "kivo_eye_open") { it.eyeOpen }
    val eyeSmileState = poseTransition.animatePose(animationsEnabled, "kivo_eye_smile") { it.eyeSmile }
    val gazeXState = poseTransition.animatePose(animationsEnabled, "kivo_gaze_x") { it.gazeX }
    val gazeYState = poseTransition.animatePose(animationsEnabled, "kivo_gaze_y") { it.gazeY }
    val beakOpenState = poseTransition.animatePose(animationsEnabled, "kivo_beak_open") { it.beakOpen }
    val cheekState = poseTransition.animatePose(animationsEnabled, "kivo_cheek") { it.cheek }
    val wingLxState = poseTransition.animatePose(animationsEnabled, "kivo_wing_lx") { it.wingLx }
    val wingLyState = poseTransition.animatePose(animationsEnabled, "kivo_wing_ly") { it.wingLy }
    val wingRxState = poseTransition.animatePose(animationsEnabled, "kivo_wing_rx") { it.wingRx }
    val wingRyState = poseTransition.animatePose(animationsEnabled, "kivo_wing_ry") { it.wingRy }
    val propState = poseTransition.animatePose(animationsEnabled, "kivo_props") { it.prop }

    // ---- Cached colors (tokens only; derived tone blends recomputed on theme/mood) -------
    val isDark = palette.isDark
    val lineColor = if (isDark) darken(palette.companionBody, 0.42f) else palette.companionBodyDeep
    val scleraColor = if (isDark) {
        palette.companionHighlight
    } else {
        lerpColor(palette.companionHighlight, palette.companionFace, 0.62f)
    }
    val pupilColor = if (isDark) Color(0xFF0A1512) else palette.companionBodyDeep
    val glintColor = if (isDark) palette.companionHighlight else palette.companionFace
    val bellyColor = if (isDark) palette.companionHighlight else palette.companionFace
    val bellyAlpha = if (isDark) 0.22f else 0.90f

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
    val beakColor = palette.warning
    val beakDeep = when (mood) {
        CompanionMood.ERROR -> darken(palette.warning, 0.58f)
        else -> darken(palette.warning, 0.74f)
    }

    val haloAccent = when (mood) {
        CompanionMood.SERIOUS, CompanionMood.ERROR -> palette.warning
        CompanionMood.DISAPPOINTED, CompanionMood.EMPATHETIC -> palette.info
        else -> palette.companionBody
    }
    val slateColor = palette.info

    val bodyShadeBrush = remember(bodyPrimary, bodyDeep) {
        Brush.verticalGradient(
            colors = listOf(bodyPrimary, bodyPrimary, bodyDeep),
            startY = 70f,
            endY = 224f
        )
    }
    val glowBrush = remember(haloAccent) {
        Brush.radialGradient(
            colors = listOf(
                haloAccent.copy(alpha = 0.85f),
                haloAccent.copy(alpha = 0.26f),
                Color.Transparent
            ),
            center = Offset(128f, 136f),
            radius = 142f
        )
    }

    // ---- Cached geometry / strokes (logical 256 space) ----------------------------------
    val rig = remember { KivoRig() }
    val rippleStroke = remember { Stroke(width = 5.5f) }
    val mouthStroke = remember { Stroke(width = 7.0f, cap = StrokeCap.Round, join = StrokeJoin.Round) }
    val waveStroke = remember { Stroke(width = 5.5f, cap = StrokeCap.Round) }
    val browStroke = remember { Stroke(width = 3.8f, cap = StrokeCap.Round) }

    val semModifier = modifier.semantics {
        this.contentDescription = contentDescription
        this.role = Role.Image
    }

    Box(
        modifier = semModifier
            .size(size)
            .graphicsLayer {
                val unit = this.size.width / 256f
                val phase = phaseState.value
                val phaseRad = phase * TWO_PI
                val slump = slumpState.value
                val speakingAudio = if (animationsEnabled) smoothedAudioState.value else 0f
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
                val audioLift = if (mood == CompanionMood.PAUSED) 0f else speakingAudio * 2.2f
                translationY = (bob + slump * 3f - audioLift) * unit
                rotationZ = tiltState.value + sway
                scaleX = 1f + slump * 0.035f - air * 0.025f + speakingAudio * 0.018f
                scaleY = 1f - slump * 0.055f + air * 0.04f - breath + speakingAudio * 0.024f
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
            val poseBeakOpen = beakOpenState.value
            val cheek = cheekState.value
            val wingLx = wingLxState.value
            val wingLy = wingLyState.value
            val wingRx = wingRxState.value
            val wingRy = wingRyState.value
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
            val groundY = 236f - (bob + slump * 3f)
            val breathe = if (animationsEnabled) 0.5f + 0.5f * sin(phaseRad * 2f) else 0.5f

            val scaleFactor = this.size.width / 256f
            scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = Offset.Zero) {

                // 1. Soft ground oval shadow (shrinks/fades as Kivo hops or floats up).
                val shadowScale = 1f - air * 0.22f
                drawOval(
                    color = if (isDark) bodyDeep else palette.companionRing.copy(alpha = 1f),
                    topLeft = Offset(128f - 68f * shadowScale, groundY - 10f * (0.8f + 0.2f * shadowScale)),
                    size = Size(136f * shadowScale, 20f * (0.8f + 0.2f * shadowScale)),
                    alpha = (if (isDark) 0.55f else 0.30f) * (1f - air * 0.28f)
                )

                // 2. Halo: breathing glow + flat backing disc + ripple/static ring.
                // Audio energy from the bundled Kivo voice lifts the halo in every mood.
                val glowAlpha = when (mood) {
                    CompanionMood.SERIOUS -> 0.46f + audioEnergy * 0.22f
                    CompanionMood.DISAPPOINTED -> 0.36f + audioEnergy * 0.18f
                    CompanionMood.EMPATHETIC -> 0.42f + audioEnergy * 0.22f
                    CompanionMood.WAITING -> 0.42f + breathe * 0.12f
                    CompanionMood.ERROR -> 0.55f + breathe * 0.15f + audioEnergy * 0.18f
                    CompanionMood.PAUSED -> 0.38f
                    else -> (0.46f + breathe * 0.22f + audioEnergy * 0.24f)
                }.coerceIn(0f, 1f)
                val glowRadius = when {
                    listening || speaking || audioEnergy > 0.01f -> 136f * (0.98f + audioEnergy * 0.07f)
                    else -> 136f * (0.95f + breathe * 0.05f)
                }
                drawCircle(brush = glowBrush, radius = glowRadius, center = Offset(128f, 136f), alpha = glowAlpha)

                val discAlpha = when {
                    mood == CompanionMood.SERIOUS -> 0.10f + audioEnergy * 0.08f
                    mood == CompanionMood.DISAPPOINTED -> 0.09f + audioEnergy * 0.07f
                    listening || speaking -> 0.11f + audioEnergy * 0.06f
                    else -> (if (isDark) 0.17f else 0.11f) + breathe * 0.05f + audioEnergy * 0.05f
                }
                drawCircle(
                    color = haloAccent,
                    radius = 104f + breathe * 4f,
                    center = Offset(128f, 136f),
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
                        center = Offset(128f, 136f),
                        alpha = ringAlpha,
                        style = rippleStroke
                    )
                } else {
                    drawCircle(
                        color = haloAccent,
                        radius = 106f + if (mood == CompanionMood.WAITING) breathe * 4f else 0f,
                        center = Offset(128f, 136f),
                        alpha = if (mood == CompanionMood.SERIOUS || mood == CompanionMood.DISAPPOINTED) 0.20f else 0.28f,
                        style = rippleStroke
                    )
                }

                // --------------------------------------------------------------------------------
                // Kivo — exact reference proportions.
                // Wide plump near-circular ball body · 3 plump leaf tufts · tucked teardrop
                // wings + lower-right tail · crisp white-mint belly · big close-set round eyes
                // · compact diamond orange beak · three-toed feet on the soft ground shadow.
                // Mood is expressed ONLY via lids / brows / gaze / wing angle / beak opening.
                // --------------------------------------------------------------------------------
                val beakTop = if (mood == CompanionMood.ERROR) beakColor else Color(0xFFE87E04)
                val beakLower = if (mood == CompanionMood.ERROR) beakDeep else Color(0xFFC76400)

                // Pose-table rest pose for the wings is (-20, 42) left / (20, 42) right.
                val wingLOffX = (wingLx + 20f).coerceAtMost(12f)
                val wingLOffY = (wingLy - 42f).coerceIn(-70f, 10f)
                val wingROffX = (wingRx - 20f).coerceAtLeast(-12f)
                val wingROffY = (wingRy - 42f).coerceIn(-70f, 10f)

                // 0 = wide open, 1 = shut. Eyes rest open; only the brief blink and the
                // explicitly drowsy moods lower the lid. `blink` is an openness factor
                // (1 = open, 0.08 = mid-blink), so opening the eyes is the resting state.
                val lidDrop = kivoLidDrop(eyeOpen = eyeOpen, blinkOpenness = blink, mood = mood)
                val beakGap = (poseBeakOpen + audioEnergy * 0.35f).coerceIn(0f, 1f) * 8f
                val eyeR = 20f
                val eyeCY = 122f
                val pupilDX = (gazeX * 0.9f).coerceIn(-8f, 8f)
                val pupilDY = (gazeY * 0.8f).coerceIn(-7f, 7f)

                fun drawThreeToedFoot(footX: Float) {
                    drawLine(beakTop, Offset(footX, 220f), Offset(footX, 232f), strokeWidth = 5.5f, cap = StrokeCap.Round)
                    drawLine(beakTop, Offset(footX, 232f), Offset(footX - 9f, 240f), strokeWidth = 4.5f, cap = StrokeCap.Round)
                    drawLine(beakTop, Offset(footX, 232f), Offset(footX, 242f), strokeWidth = 4.5f, cap = StrokeCap.Round)
                    drawLine(beakTop, Offset(footX, 232f), Offset(footX + 9f, 240f), strokeWidth = 4.5f, cap = StrokeCap.Round)
                }

                fun drawKivoEye(eyeCX: Float) {
                    val sclera = Path().apply {
                        addArc(Rect(eyeCX - eyeR, eyeCY - eyeR, eyeCX + eyeR, eyeCY + eyeR), 0f, 360f)
                    }
                    drawCircle(color = scleraColor, radius = eyeR, center = Offset(eyeCX, eyeCY))

                    val pcx = eyeCX + pupilDX
                    val pcy = eyeCY + 2f + pupilDY
                    if (mood == CompanionMood.CELEBRATING && eyeSmile > 0.55f) {
                        // Happy crescent eye (^ ^) reserved for CELEBRATING.
                        val happy = Path().apply {
                            moveTo(pcx - 12f, pcy + 10f)
                            quadraticBezierTo(pcx, pcy - 2f, pcx + 12f, pcy + 10f)
                        }
                        drawPath(path = happy, color = pupilColor, style = mouthStroke)
                    } else {
                        drawCircle(color = pupilColor, radius = 10.5f, center = Offset(pcx, pcy))
                        drawCircle(color = glintColor, radius = 3.4f, center = Offset(pcx - 3.6f, pcy - 4.2f))
                        drawCircle(color = glintColor, radius = 1.6f, center = Offset(pcx + 3.4f, pcy + 3.6f))
                    }

                    // Smooth upper lid, clipped to the eyeball, with a softly bulging lower edge.
                    clipPath(path = sclera) {
                        val lidBottom = eyeCY - eyeR + 2f * eyeR * lidDrop
                        val lid = Path().apply {
                            moveTo(eyeCX - eyeR - 4f, eyeCY - eyeR - 4f)
                            lineTo(eyeCX + eyeR + 4f, eyeCY - eyeR - 4f)
                            lineTo(eyeCX + eyeR + 4f, lidBottom)
                            quadraticBezierTo(eyeCX, lidBottom + 7f * lidDrop, eyeCX - eyeR - 4f, lidBottom)
                            close()
                        }
                        drawPath(path = lid, color = bodyPrimary)
                    }
                }

                // 1. Three-toed feet — tucked under the belly, planted on the ground shadow.
                drawThreeToedFoot(111f)
                drawThreeToedFoot(145f)

                // 2. Small feather tail peeking out from the lower-right, behind the body.
                val tailPath = Path().apply {
                    moveTo(188f, 176f)
                    quadraticBezierTo(226f, 188f, 242f, 216f)
                    quadraticBezierTo(214f, 216f, 184f, 204f)
                    close()
                }
                drawPath(path = tailPath, color = bodyDeep)

                // 3. Wide, plump, near-circular ball body (168 x 150 ≈ 1.08 x 0.96) + emerald shade.
                val bodyPath = Path().apply {
                    moveTo(128f, 77f)
                    quadraticBezierTo(198f, 80f, 212f, 150f)
                    quadraticBezierTo(213f, 220f, 128f, 227f)
                    quadraticBezierTo(43f, 220f, 44f, 150f)
                    quadraticBezierTo(46f, 80f, 128f, 77f)
                    close()
                }
                drawPath(path = bodyPath, brush = bodyShadeBrush)

                // 4. Crisp white-mint belly patch, centred in the lower half of the ball.
                drawOval(
                    color = bellyColor,
                    topLeft = Offset(72f, 146f),
                    size = Size(112f, 80f),
                    alpha = bellyAlpha
                )

                // 5. Two compact teardrop wings tucked against the lower-left / lower-right curve.
                translate(left = wingLOffX, top = wingLOffY) {
                    val wingL = Path().apply {
                        moveTo(76f, 158f)
                        quadraticBezierTo(48f, 174f, 50f, 206f)
                        quadraticBezierTo(68f, 202f, 80f, 176f)
                        close()
                    }
                    drawPath(path = wingL, color = bodyDeep, alpha = 0.92f)
                }
                translate(left = wingROffX, top = wingROffY) {
                    val wingR = Path().apply {
                        moveTo(180f, 158f)
                        quadraticBezierTo(208f, 174f, 206f, 206f)
                        quadraticBezierTo(188f, 202f, 176f, 176f)
                        close()
                    }
                    drawPath(path = wingR, color = bodyDeep, alpha = 0.92f)
                }

                // 6. Three plump leaf tufts — centre taller & brighter, sides angled ~29° & darker.
                val tuftLeft = Path().apply {
                    moveTo(120f, 90f)
                    quadraticBezierTo(99f, 74f, 74f, 60f)
                    quadraticBezierTo(76f, 100f, 112f, 101f)
                    close()
                }
                drawPath(path = tuftLeft, color = bodyDeep)
                val tuftRight = Path().apply {
                    moveTo(136f, 90f)
                    quadraticBezierTo(157f, 74f, 182f, 60f)
                    quadraticBezierTo(180f, 100f, 144f, 101f)
                    close()
                }
                drawPath(path = tuftRight, color = bodyDeep)
                val tuftCenter = Path().apply {
                    moveTo(128f, 90f)
                    quadraticBezierTo(108f, 58f, 126f, 28f)
                    quadraticBezierTo(146f, 58f, 128f, 90f)
                    close()
                }
                drawPath(path = tuftCenter, color = bodyPrimary)

                // 7. Big round eyes, close together, framing the top of the beak.
                drawKivoEye(107f)
                drawKivoEye(149f)

                // 8. Tiny corner lash ticks on the calm / caring / neutral moods.
                val lashMood = mood == CompanionMood.IDLE || mood == CompanionMood.WELCOMING ||
                    mood == CompanionMood.LISTENING || mood == CompanionMood.THINKING ||
                    mood == CompanionMood.EMPATHETIC || mood == CompanionMood.DISAPPOINTED
                if (lashMood) {
                    drawLine(lineColor, Offset(86f, 116f), Offset(77f, 111f), strokeWidth = 3f, cap = StrokeCap.Round)
                    drawLine(lineColor, Offset(86f, 123f), Offset(76f, 122f), strokeWidth = 3f, cap = StrokeCap.Round)
                    drawLine(lineColor, Offset(170f, 116f), Offset(179f, 111f), strokeWidth = 3f, cap = StrokeCap.Round)
                    drawLine(lineColor, Offset(170f, 123f), Offset(180f, 122f), strokeWidth = 3f, cap = StrokeCap.Round)
                }

                // 9. Gentle expressive curved brows — slant carries the emotion, lift the surprise.
                val browY = 96f - browLift
                val slant = browSlant * 7f
                val leftBrow = Path().apply {
                    moveTo(84f, browY + slant)
                    quadraticBezierTo(104f, browY - 7f, 124f, browY - slant * 0.6f)
                }
                drawPath(path = leftBrow, color = lineColor, style = browStroke)
                val rightBrow = Path().apply {
                    moveTo(172f, browY + slant)
                    quadraticBezierTo(152f, browY - 7f, 132f, browY - slant * 0.6f)
                }
                drawPath(path = rightBrow, color = lineColor, style = browStroke)

                // 10. Compact diamond beak resting on the top centre edge of the belly.
                if (beakGap > 0.6f) {
                    drawOval(
                        color = darken(beakLower, 0.45f),
                        topLeft = Offset(111f, 149f),
                        size = Size(34f, beakGap + 3f)
                    )
                }
                val beakUpperPath = Path().apply {
                    moveTo(128f, 130f)
                    lineTo(110f, 151f)
                    lineTo(146f, 151f)
                    close()
                }
                drawPath(path = beakUpperPath, color = beakTop)
                translate(left = 0f, top = beakGap) {
                    val beakLowerPath = Path().apply {
                        moveTo(110f, 151f)
                        lineTo(146f, 151f)
                        lineTo(128f, 171f)
                        close()
                    }
                    drawPath(path = beakLowerPath, color = beakLower)
                }
                drawOval(color = highlightColor, topLeft = Offset(123f, 137f), size = Size(9f, 3.5f), alpha = 0.5f)

                // 11. Rosy cheeks on the bare body beside the belly.
                drawOval(color = cheekColor, topLeft = Offset(56f, 146f), size = Size(20f, 12f), alpha = cheek * 0.65f)
                drawOval(color = cheekColor, topLeft = Offset(180f, 146f), size = Size(20f, 12f), alpha = cheek * 0.65f)
                                // 12. Cheap vector mood props, faded in only while their mood is active.
                if (propAlpha > 0.02f) {
                    drawKivoProps(
                        mood = mood,
                        alpha = propAlpha,
                        phase = phase,
                        phaseRad = phaseRad,
                        audioEnergy = audioEnergy,
                        animationsEnabled = animationsEnabled,
                        palette = palette,
                        rig = rig,
                        waveColor = highlightColor,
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
// Wing values are vectors in logical px from each shoulder; drawKivoWing normalizes length.
// =============================================================================

private data class KivoPose(
    val tilt: Float,
    val slump: Float,
    val browSlant: Float,
    val browLift: Float,
    val eyeOpen: Float,
    val eyeSmile: Float,
    val gazeX: Float,
    val gazeY: Float,
    val beakOpen: Float,
    val cheek: Float,
    val wingLx: Float,
    val wingLy: Float,
    val wingRx: Float,
    val wingRy: Float,
    val prop: Float
)

private val KivoPoses: Map<CompanionMood, KivoPose> = mapOf(
    CompanionMood.IDLE to KivoPose(
        tilt = 0f, slump = 0f, browSlant = 0f, browLift = 2f, eyeOpen = 1f, eyeSmile = 0f,
        gazeX = 0f, gazeY = 0f, beakOpen = 0f, cheek = 0.60f,
        wingLx = -20f, wingLy = 42f, wingRx = 20f, wingRy = 42f, prop = 0f
    ),
    CompanionMood.WELCOMING to KivoPose(
        tilt = 5f, slump = 0f, browSlant = -0.15f, browLift = 5f, eyeOpen = 1.05f, eyeSmile = 0.25f,
        gazeX = 2f, gazeY = 0f, beakOpen = 0.14f, cheek = 1f,
        wingLx = -22f, wingLy = 44f, wingRx = 44f, wingRy = -24f, prop = 0f
    ),
    CompanionMood.LISTENING to KivoPose(
        tilt = -2f, slump = 0f, browSlant = -0.10f, browLift = 4f, eyeOpen = 1.12f, eyeSmile = 0f,
        gazeX = 0f, gazeY = 0f, beakOpen = 0f, cheek = 0.70f,
        wingLx = -28f, wingLy = 34f, wingRx = 28f, wingRy = 34f, prop = 1f
    ),
    CompanionMood.THINKING to KivoPose(
        tilt = 6f, slump = 0f, browSlant = 0.25f, browLift = 3f, eyeOpen = 0.95f, eyeSmile = 0f,
        gazeX = 7f, gazeY = -6f, beakOpen = 0f, cheek = 0.45f,
        wingLx = -22f, wingLy = 42f, wingRx = -26f, wingRy = 22f, prop = 1f
    ),
    CompanionMood.THOUGHTFUL to KivoPose(
        tilt = -2f, slump = 0f, browSlant = 0.15f, browLift = 0f, eyeOpen = 0.92f, eyeSmile = 0f,
        gazeX = -2f, gazeY = -4f, beakOpen = 0f, cheek = 0.55f,
        wingLx = -24f, wingLy = 38f, wingRx = 24f, wingRy = 38f, prop = 1f
    ),
    CompanionMood.EMPATHETIC to KivoPose(
        tilt = -5f, slump = 0.25f, browSlant = -0.70f, browLift = 3f, eyeOpen = 0.90f, eyeSmile = 0f,
        gazeX = 0f, gazeY = 5f, beakOpen = 0.05f, cheek = 0.50f,
        wingLx = -34f, wingLy = 20f, wingRx = 34f, wingRy = 22f, prop = 1f
    ),
    CompanionMood.WAITING to KivoPose(
        tilt = 0f, slump = 0f, browSlant = 0f, browLift = 2f, eyeOpen = 0.90f, eyeSmile = 0f,
        gazeX = 0f, gazeY = 0f, beakOpen = 0f, cheek = 0.50f,
        wingLx = -20f, wingLy = 42f, wingRx = 20f, wingRy = 42f, prop = 0f
    ),
    CompanionMood.SPEAKING to KivoPose(
        tilt = 0f, slump = 0f, browSlant = -0.10f, browLift = 4f, eyeOpen = 1.02f, eyeSmile = 0f,
        gazeX = 0f, gazeY = 0f, beakOpen = 0.55f, cheek = 0.90f,
        wingLx = -28f, wingLy = 30f, wingRx = 32f, wingRy = 24f, prop = 1f
    ),
    CompanionMood.CELEBRATING to KivoPose(
        tilt = 0f, slump = 0f, browSlant = -0.15f, browLift = 6f, eyeOpen = 1f, eyeSmile = 1f,
        gazeX = 0f, gazeY = 0f, beakOpen = 0.55f, cheek = 1f,
        wingLx = -36f, wingLy = -38f, wingRx = 36f, wingRy = -38f, prop = 1f
    ),
    CompanionMood.ENCOURAGING to KivoPose(
        tilt = -5f, slump = 0f, browSlant = -0.20f, browLift = 5f, eyeOpen = 1.02f, eyeSmile = 0.30f,
        gazeX = 0f, gazeY = 0f, beakOpen = 0.22f, cheek = 0.95f,
        wingLx = -24f, wingLy = 42f, wingRx = 42f, wingRy = -26f, prop = 1f
    ),
    CompanionMood.PAUSED to KivoPose(
        tilt = 0f, slump = 0.20f, browSlant = 0f, browLift = 1f, eyeOpen = 0f, eyeSmile = 0f,
        gazeX = 0f, gazeY = 0f, beakOpen = 0f, cheek = 0.45f,
        wingLx = -18f, wingLy = 42f, wingRx = 18f, wingRy = 42f, prop = 0f
    ),
    CompanionMood.ERROR to KivoPose(
        tilt = -3f, slump = 0.20f, browSlant = -0.45f, browLift = 7f, eyeOpen = 1.05f, eyeSmile = 0f,
        gazeX = 0f, gazeY = 0f, beakOpen = 0.35f, cheek = 0.35f,
        wingLx = -40f, wingLy = -8f, wingRx = 40f, wingRy = -8f, prop = 1f
    ),
    CompanionMood.SERIOUS to KivoPose(
        tilt = 0f, slump = 0f, browSlant = 0.95f, browLift = -1f, eyeOpen = 0.82f, eyeSmile = 0f,
        gazeX = 0f, gazeY = 0f, beakOpen = 0.04f, cheek = 0.30f,
        wingLx = -16f, wingLy = 44f, wingRx = 16f, wingRy = 44f, prop = 1f
    ),
    CompanionMood.DISAPPOINTED to KivoPose(
        tilt = 6f, slump = 1f, browSlant = -0.55f, browLift = -2f, eyeOpen = 0.58f, eyeSmile = 0f,
        gazeX = 1f, gazeY = 6f, beakOpen = 0.04f, cheek = 0.30f,
        wingLx = -14f, wingLy = 46f, wingRx = 14f, wingRy = 46f, prop = 1f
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
    selector: (KivoPose) -> Float
): State<Float> = animateFloat(
    transitionSpec = { poseSpec(animationsEnabled) },
    label = label
) { state -> selector(KivoPoses.getValue(state)) }

// =============================================================================
// Drawing helpers (all coordinates are in the 256 x 256 logical space)
// =============================================================================

private class KivoRig {
    val leftEyeClip: Path = Path().apply {
        addOval(Rect(73f, 100f, 119f, 152f))
    }
    val rightEyeClip: Path = Path().apply {
        addOval(Rect(137f, 100f, 183f, 152f))
    }
    val happyLeftEye: Path = Path().apply {
        moveTo(75f, 131f)
        quadraticBezierTo(96f, 107f, 117f, 131f)
    }
    val happyRightEye: Path = Path().apply {
        moveTo(139f, 131f)
        quadraticBezierTo(160f, 107f, 181f, 131f)
    }
    val upperBeak: Path = Path()
    val lowerBeak: Path = Path()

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

private fun DrawScope.drawKivoWing(
    shoulderX: Float,
    shoulderY: Float,
    vx: Float,
    vy: Float,
    wave: Float,
    outerColor: Color,
    innerColor: Color
) {
    val length = sqrt(vx * vx + vy * vy)
    if (length < 0.001f) return
    val cosW = cos(wave)
    val sinW = sin(wave)
    val rx = (vx * cosW - vy * sinW) / length
    val ry = (vx * sinW + vy * cosW) / length
    val tipX = shoulderX + rx * 46f
    val tipY = shoulderY + ry * 46f
    drawLine(
        color = outerColor,
        start = Offset(shoulderX, shoulderY),
        end = Offset(tipX, tipY),
        strokeWidth = 27f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = innerColor,
        start = Offset(shoulderX + rx * 8f, shoulderY + ry * 8f),
        end = Offset(shoulderX + rx * 38f, shoulderY + ry * 38f),
        strokeWidth = 13f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawKivoEye(
    clip: Path,
    cx: Float,
    cy: Float,
    open: Float,
    gazeX: Float,
    gazeY: Float,
    sclera: Color,
    pupil: Color,
    glint: Color,
    lidBrush: Brush,
    line: Color
) {
    if (open <= 0.14f) {
        // Serene closed eye.
        drawLine(
            color = line,
            start = Offset(cx - 16f, cy + 3f),
            end = Offset(cx + 16f, cy + 3f),
            strokeWidth = 6.5f,
            cap = StrokeCap.Round
        )
        return
    }
    clipPath(clip) {
        drawRect(color = sclera, topLeft = Offset(cx - 26f, cy - 30f), size = Size(52f, 60f))
        val px = cx + gazeX
        val py = cy + gazeY + 1f
        drawCircle(color = pupil, radius = 12f, center = Offset(px, py))
        drawCircle(color = glint, radius = 3.4f, center = Offset(px - 4.2f, py - 4.8f))
        // Upper eyelid: covers more of the eye as `open` decreases.
        val lidBottom = 98f + 56f * (1f - open.coerceIn(0f, 1f))
        if (lidBottom > 98f) {
            drawRect(
                brush = lidBrush,
                topLeft = Offset(cx - 26f, 96f),
                size = Size(52f, lidBottom - 96f)
            )
        }
    }
    drawPath(path = clip, color = line, alpha = 0.55f, style = Stroke(width = 2.4f))
    // Tiny feather lash at the outer corner.
    val outerX = if (cx < 128f) cx - 21f else cx + 21f
    drawLine(
        color = line,
        start = Offset(outerX, cy - 10f),
        end = Offset(outerX + if (cx < 128f) -5f else 5f, cy - 18f),
        strokeWidth = 3.5f,
        cap = StrokeCap.Round,
        alpha = 0.8f
    )
}

private fun DrawScope.drawKivoBrow(
    eyeCx: Float,
    dir: Float,
    baseY: Float,
    slant: Float,
    color: Color,
    alpha: Float
) {
    val innerX = eyeCx - dir * 15f
    val outerX = eyeCx + dir * 21f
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

private fun DrawScope.drawKivoProps(
    mood: CompanionMood,
    alpha: Float,
    phase: Float,
    phaseRad: Float,
    audioEnergy: Float,
    animationsEnabled: Boolean,
    palette: ExtendedColors,
    rig: KivoRig,
    waveColor: Color,
    waveStroke: Stroke,
    slateColor: Color
) {
    when (mood) {
        CompanionMood.WELCOMING -> {
            // Friendly greeting sparkles beside the raised wing.
            val twinkle = if (animationsEnabled) 0.80f + 0.20f * sin(phaseRad * 4f) else 1f
            drawStar(rig.star, 214f, 70f, 0.62f * twinkle, palette.warning, if (animationsEnabled) phase * 140f else 0f, alpha)
            drawStar(rig.star, 226f, 96f, 0.42f * twinkle, waveColor, if (animationsEnabled) -phase * 110f else 0f, alpha * 0.85f)
        }
        CompanionMood.THOUGHTFUL -> {
            // Slow rising thought dots above the tilt of the head.
            val drift = if (animationsEnabled) (0.5f + 0.5f * sin(phaseRad * 2f)) else 0.5f
            drawCircle(color = slateColor, radius = 4.2f, center = Offset(208f, 70f - drift * 5f), alpha = alpha * 0.62f)
            drawCircle(color = slateColor, radius = 3.2f, center = Offset(218f, 58f - drift * 7f), alpha = alpha * 0.44f)
            drawCircle(color = waveColor, radius = 2.4f, center = Offset(225f, 45f - drift * 9f), alpha = alpha * 0.32f)
        }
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
                    topLeft = Offset(128f - r, 130f - r),
                    size = Size(r * 2f, r * 2f),
                    alpha = a,
                    style = waveStroke
                )
                drawArc(
                    color = waveColor,
                    startAngle = 180f - sweep,
                    sweepAngle = sweep * 2f,
                    useCenter = false,
                    topLeft = Offset(128f - r, 130f - r),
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
                    center = Offset(212f + cos(angle) * 12f, 64f + sin(angle) * 8f),
                    alpha = alpha * (0.55f + idx * 0.15f)
                )
            }
        }
        CompanionMood.ENCOURAGING -> {
            val pulse = if (animationsEnabled) 1f + 0.09f * sin(phaseRad * 4f) else 1f
            translate(left = 208f, top = 64f) {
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
                start = Offset(178f, 182f),
                end = Offset(192f + drift, 178f),
                strokeWidth = 5f,
                cap = StrokeCap.Round,
                alpha = alpha * 0.42f
            )
        }
        CompanionMood.EMPATHETIC -> {
            val drift = if (animationsEnabled) sin(phaseRad * 2f) * 2.5f else 0f
            val heartPulse = if (animationsEnabled) 1f + 0.08f * sin(phaseRad * 3f) else 1f
            translate(left = 211f, top = 62f + drift * 0.6f) {
                rotate(degrees = -8f, pivot = Offset.Zero) {
                    scale(scaleX = 0.82f * heartPulse, scaleY = 0.82f * heartPulse, pivot = Offset.Zero) {
                        drawPath(path = rig.heart, color = slateColor, alpha = alpha * 0.72f)
                    }
                }
            }
            drawLine(
                color = slateColor,
                start = Offset(196f, 158f),
                end = Offset(214f + drift, 154f),
                strokeWidth = 5f,
                cap = StrokeCap.Round,
                alpha = alpha * 0.50f
            )
            drawLine(
                color = slateColor,
                start = Offset(200f, 169f),
                end = Offset(214f + drift, 166f),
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
