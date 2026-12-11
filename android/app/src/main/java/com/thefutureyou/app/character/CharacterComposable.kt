package com.thefutureyou.app.character

import androidx.compose.animation.animateFloatAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.rememberLottieComposition

// Character sizes
enum class CharacterSize(val dimension: androidx.compose.ui.unit.Dp) {
    SMALL(60.dp),
    MEDIUM(120.dp),
    LARGE(200.dp),
    XLARGE(280.dp)
}

// Main Character Composable
@Composable
fun Character(
    modifier: Modifier = Modifier,
    size: CharacterSize = CharacterSize.MEDIUM,
    viewModel: CharacterViewModel = rememberCharacterViewModel(),
    onAnimationComplete: ((CharacterAnimation) -> Unit)? = null
) {
    val currentState by androidx.compose.runtime.snapshotFlow { viewModel.currentState }
        .collectAsStateWithLifecycle()
    
    val speechProgress by androidx.compose.runtime.snapshotFlow { viewModel.speechProgress }
        .collectAsStateWithLifecycle()
    
    // Load Lottie composition for current state
    val animationSpec = CharacterStateAnimationMap[currentState] ?: CharacterAnimation.IDLE
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(
        getLottieResourceId(animationSpec.resourceName)
    ))
    
    // Animation progress
    val progress by remember { mutableStateOf(0f) }
    val isPlaying by remember { mutableStateOf(true) }
    
    // Scale animation for state transitions
    val scale by animateFloatAsState(
        targetValue = if (currentState == CharacterState.TRANSITIONING) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 200f)
    )
    
    // Opacity for smooth transitions
    val opacity by animateFloatAsState(
        targetValue = if (currentState == CharacterState.TRANSITIONING) 0.7f else 1f,
        animationSpec = tween(150)
    )
    
    // Mouth animation for speaking
    val mouthOpenness = speechProgress
    
    Box(
        modifier = modifier
            .size(size.dimension)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = opacity
            },
        contentAlignment = Alignment.Center
    ) {
        // Main character animation
        composition?.let { comp ->
            LottieAnimation(
                composition = comp,
                progress = progress,
                iterations = if (animationSpec.loop) LottieAnimation.Iterations.Infinite else 1,
                contentDescription = "The Future You companion character - ${currentState.name}"
            )
        }
        
        // Speaking mouth overlay (if speaking)
        if (currentState == CharacterState.SPEAKING && mouthOpenness > 0) {
            SpeakingMouthIndicator(
                modifier = Modifier.size(size.dimension * 0.3f),
                openness = mouthOpenness
            )
        }
        
        // State indicator dots (subtle)
        if (currentState != CharacterState.IDLE && currentState != CharacterState.SPEAKING) {
            StateIndicator(state = currentState, size = size)
        }
    }
    
    // Progress animation driver
    androidx.compose.runtime.LaunchedEffect(currentState, composition) {
        if (composition != null) {
            val duration = composition.duration
            if (animationSpec.loop) {
                // Loop animation
                while (true) {
                    progress.animateTo(1f, animationSpec = tween(duration = duration.toInt())) {
                        progress = 0f
                    }
                }
            } else {
                // One-shot animation
                progress = 0f
                progress.animateTo(1f, animationSpec = tween(duration = duration.toInt())) {
                    onAnimationComplete?.invoke(animationSpec)
                }
            }
        }
    }
}

// Speaking mouth indicator (simple animated circle)
@Composable
fun SpeakingMouthIndicator(
    modifier: Modifier = Modifier,
    openness: Float
) {
    androidx.compose.animation.animateFloatAsState(
        targetValue = openness,
        animationSpec = tween(50)
    ).value.let { animatedOpenness ->
        Box(
            modifier = modifier
                .graphicsLayer {
                    scaleX = animatedOpenness
                    scaleY = animatedOpenness
                    alpha = animatedOpenness
                }
                .align(Alignment.BottomCenter)
                .offset(y = -8.dp)
        ) {
            androidx.compose.foundation.shape.CircleShape.draw(
                androidx.compose.ui.graphics.Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

// Small state indicator
@Composable
fun StateIndicator(
    state: CharacterState,
    size: CharacterSize
) {
    val (color, icon) = when (state) {
        CharacterState.LISTENING -> androidx.compose.ui.graphics.Color.Cyan to "👂"
        CharacterState.THINKING -> androidx.compose.ui.graphics.Color(0xFF7C3AED) to "💭"
        CharacterState.ENCOURAGING -> androidx.compose.ui.graphics.Color(0xFF0D9488) to "💪"
        CharacterState.CELEBRATING -> androidx.compose.ui.graphics.Color(0xFFF97316) to "🎉"
        CharacterState.HAPPY -> androidx.compose.ui.graphics.Color(0xFF0D9488) to "😊"
        CharacterState.CONCERNED -> androidx.compose.ui.graphics.Color(0xFFF97316) to "🤔"
        CharacterState.SLEEPING -> androidx.compose.ui.graphics.Color.Gray to "😴"
        CharacterState.REACTING_POSITIVE -> androidx.compose.ui.graphics.Color.Green to "✨"
        CharacterState.REACTING_NEUTRAL -> androidx.compose.ui.graphics.Color.Gray to "👁"
        else -> androidx.compose.ui.graphics.Color.Transparent to ""
    }
    
    if (color != androidx.compose.ui.graphics.Color.Transparent) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .align(Alignment.TopEnd)
                .offset(x = 4.dp, y = -4.dp)
                .graphicsLayer { alpha = 0.9f }
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(20.dp)
                    .background(color, androidx.compose.foundation.shape.CircleShape)
            ) {
                androidx.compose.material3.Text(
                    text = icon,
                    fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}

// Helper to get Lottie resource ID (placeholder - actual resources need to be added)
fun getLottieResourceId(name: String): Int {
    // This maps to actual raw resources: R.raw.character_idle, etc.
    // For now, return a placeholder - actual implementation needs resources
    return when (name) {
        "character_idle" -> 0 // R.raw.character_idle
        "character_idle_blink" -> 0
        "character_idle_breathe" -> 0
        "character_idle_look_around" -> 0
        "character_listening" -> 0
        "character_listening_start" -> 0
        "character_listening_end" -> 0
        "character_thinking" -> 0
        "character_thinking_start" -> 0
        "character_speaking" -> 0
        "character_speaking_start" -> 0
        "character_encouraging" -> 0
        "character_encouraging_loop" -> 0
        "character_celebrating" -> 0
        "character_celebrating_loop" -> 0
        "character_happy" -> 0
        "character_concerned" -> 0
        "character_sleeping" -> 0
        "character_react_positive" -> 0
        "character_react_neutral" -> 0
        else -> 0
    }
}

// Simplified character for when Lottie resources aren't available
@Composable
fun SimpleCharacter(
    modifier: Modifier = Modifier,
    size: CharacterSize = CharacterSize.MEDIUM,
    viewModel: CharacterViewModel = rememberCharacterViewModel()
) {
    val currentState by androidx.compose.runtime.snapshotFlow { viewModel.currentState }
        .collectAsStateWithLifecycle()
    
    val speechProgress by androidx.compose.runtime.snapshotFlow { viewModel.speechProgress }
        .collectAsStateWithLifecycle()
    
    val (bodyColor, eyeState, mouthState) = when (currentState) {
        CharacterState.IDLE -> androidx.compose.ui.graphics.Color(0xFF0D9488) to EyeState.OPEN to MouthState.NEUTRAL
        CharacterState.LISTENING -> androidx.compose.ui.graphics.Color(0xFF0D9488) to EyeState.FOCUSED to MouthState.NEUTRAL
        CharacterState.THINKING -> androidx.compose.ui.graphics.Color(0xFF7C3AED) to EyeState.THINKING to MouthState.NEUTRAL
        CharacterState.SPEAKING -> androidx.compose.ui.graphics.Color(0xFF0D9488) to EyeState.OPEN to MouthState.SPEAKING
        CharacterState.ENCOURAGING -> androidx.compose.ui.graphics.Color(0xFF0D9488) to EyeState.WARM to MouthState.SMILE
        CharacterState.CELEBRATING -> androidx.compose.ui.graphics.Color(0xFFF97316) to EyeState.HAPPY to MouthState.BIG_SMILE
        CharacterState.HAPPY -> androidx.compose.ui.graphics.Color(0xFF0D9488) to EyeState.HAPPY to MouthState.SMILE
        CharacterState.CONCERNED -> androidx.compose.ui.graphics.Color(0xFFF97316) to EyeState.CONCERNED to MouthState.NEUTRAL
        CharacterState.SLEEPING -> androidx.compose.ui.graphics.Color(0xFF0D9488) to EyeState.CLOSED to MouthState.NEUTRAL
        CharacterState.REACTING_POSITIVE -> androidx.compose.ui.graphics.Color(0xFF0D9488) to EyeState.HAPPY to MouthState.SMILE
        CharacterState.REACTING_NEUTRAL -> androidx.compose.ui.graphics.Color(0xFF0D9488) to EyeState.OPEN to MouthState.NEUTRAL
        else -> androidx.compose.ui.graphics.Color(0xFF0D9488) to EyeState.OPEN to MouthState.NEUTRAL
    }
    
    Box(
        modifier = modifier.size(size.dimension),
        contentAlignment = Alignment.Center
    ) {
        // Character body (rounded shape)
        Box(
            modifier = Modifier
                .size(size.dimension * 0.85f)
                .background(bodyColor, androidx.compose.foundation.shape.RoundedCornerShape(28.dp))
                .graphicsLayer {
                    // Breathing animation for idle
                    if (currentState == CharacterState.IDLE) {
                        val breath = androidx.compose.animation.animateFloatAsState(
                            targetValue = 1f,
                            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                                animation = androidx.compose.animation.core.tween(4000, delayMillis = 0, easing = androidx.compose.animation.core.LinearEasing),
                                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                            )
                        ).value
                        scaleX = 1f + (breath - 1f) * 0.02f
                        scaleY = 1f - (breath - 1f) * 0.01f
                    }
                }
        ) {
            // Eyes
            CharacterEyes(
                state = eyeState,
                size = size,
                speechProgress = speechProgress
            )
            
            // Mouth
            CharacterMouth(
                state = mouthState,
                size = size,
                speechProgress = speechProgress
            )
        }
    }
}

enum class EyeState { OPEN, FOCUSED, THINKING, WARM, HAPPY, CONCERNED, CLOSED }
enum class MouthState { NEUTRAL, SMILE, BIG_SMILE, SPEAKING }

@Composable
fun CharacterEyes(
    state: EyeState,
    size: CharacterSize,
    speechProgress: Float
) {
    val eyeSize = size.dimension * 0.12f
    val eyeSpacing = size.dimension * 0.25f
    val blinkProgress = androidx.compose.animation.animateFloatAsState(
        targetValue = if (state == EyeState.CLOSED) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(150)
    ).value
    
    // Auto-blink for non-closed states
    val autoBlink by remember {
        androidx.compose.runtime.mutableStateOf(0f)
    }
    
    androidx.compose.runtime.LaunchedEffect(state) {
        if (state != EyeState.CLOSED) {
            while (true) {
                androidx.compose.runtime.delay(3000 + (kotlin.random.Random.nextInt(2000)))
                autoBlink = 1f
                androidx.compose.runtime.delay(150)
                autoBlink = 0f
            }
        }
    }
    
    val effectiveBlink = max(blinkProgress, autoBlink)
    
    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = size.dimension * 0.15f),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(eyeSize)
                .padding(end = eyeSpacing / 2)
                .graphicsLayer { scaleY = 1f - effectiveBlink }
        ) {
            DrawEye(state, effectiveBlink)
        }
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(eyeSize)
                .padding(start = eyeSpacing / 2)
                .graphicsLayer { scaleY = 1f - effectiveBlink }
        ) {
            DrawEye(state, effectiveBlink)
        }
    }
}

@Composable
fun DrawEye(state: EyeState, blink: Float) {
    val eyeColor = when (state) {
        EyeState.FOCUSED -> androidx.compose.ui.graphics.Color(0xFF006D66)
        EyeState.THINKING -> androidx.compose.ui.graphics.Color(0xFF5B21B6)
        EyeState.WARM -> androidx.compose.ui.graphics.Color(0xFF042F2E)
        EyeState.HAPPY -> androidx.compose.ui.graphics.Color(0xFF042F2E)
        EyeState.CONCERNED -> androidx.compose.ui.graphics.Color(0xFF7F1D1D)
        else -> androidx.compose.ui.graphics.Color(0xFF042F2E)
    }
    
    androidx.compose.ui.graphics.Canvas(modifier = Modifier.fillMaxSize()) {
        // Eye white
        drawRoundRect(
            color = androidx.compose.ui.graphics.Color.White,
            topLeft = androidx.compose.ui.unit.Offset(0f, 0f),
            size = androidx.compose.ui.unit.Size(size.width, size.height * (1 - blink)),
            cornerRadius = androidx.compose.ui.unit.Size(size.width / 2, size.height / 2)
        )
        
        // Pupil
        if (blink < 0.9f) {
            val pupilOffset = when (state) {
                EyeState.THINKING -> androidx.compose.ui.unit.Offset(size.width * 0.15f, 0f)
                EyeState.FOCUSED -> androidx.compose.ui.unit.Offset(0f, 0f)
                else -> androidx.compose.ui.unit.Offset(0f, 0f)
            }
            drawCircle(
                color = eyeColor,
                center = androidx.compose.ui.unit.Offset(
                    size.width / 2 + pupilOffset.x,
                    size.height / 2 + pupilOffset.y
                ),
                radius = size.width * 0.35f
            )
            
            // Highlight
            drawCircle(
                color = androidx.compose.ui.graphics.Color.White,
                center = androidx.compose.ui.unit.Offset(
                    size.width / 2 - size.width * 0.15f + pupilOffset.x,
                    size.height / 2 - size.height * 0.15f + pupilOffset.y
                ),
                radius = size.width * 0.1f
            )
        }
    }
}

@Composable
fun CharacterMouth(
    state: MouthState,
    size: CharacterSize,
    speechProgress: Float
) {
    val mouthWidth = size.dimension * 0.35f
    val mouthHeight = size.dimension * 0.08f
    
    Box(
        modifier = Modifier
            .size(mouthWidth, mouthHeight)
            .align(Alignment.BottomCenter)
            .offset(y = -size.dimension * 0.12f)
    ) {
        androidx.compose.ui.graphics.Canvas(modifier = Modifier.fillMaxSize()) {
            val openness = when (state) {
                MouthState.SPEAKING -> speechProgress * 0.6f + 0.1f
                MouthState.SMILE -> 0.3f
                MouthState.BIG_SMILE -> 0.5f
                else -> 0.05f
            }
            
            val smileCurve = when (state) {
                MouthState.SMILE, MouthState.BIG_SMILE -> 1f
                MouthState.SPEAKING -> 0.2f
                else -> 0f
            }
            
            // Draw mouth path
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, size.height / 2)
                cubicTo(
                    size.width / 3, size.height / 2 - size.height * smileCurve * 2,
                    size.width * 2 / 3, size.height / 2 - size.height * smileCurve * 2,
                    size.width, size.height / 2
                )
                // Lower lip for speaking
                if (state == MouthState.SPEAKING) {
                    lineTo(size.width, size.height / 2 + size.height * openness)
                    cubicTo(
                        size.width * 2 / 3, size.height / 2 + size.height * openness - size.height * smileCurve,
                        size.width / 3, size.height / 2 + size.height * openness - size.height * smileCurve,
                        0f, size.height / 2 + size.height * openness
                    )
                    close()
                }
            }
            
            drawPath(
                path = path,
                color = androidx.compose.ui.graphics.Color(0xFF042F2E),
                style = androidx.compose.ui.graphics.Paint.Style.Fill
            )
        }
    }
}