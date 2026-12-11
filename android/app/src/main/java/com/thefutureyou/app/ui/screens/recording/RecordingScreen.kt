package com.thefutureyou.app.ui.screens.recording

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thefutureyou.app.character.CharacterComposable
import com.thefutureyou.app.character.CharacterSize
import com.thefutureyou.app.character.CharacterState
import com.thefutureyou.app.character.CharacterViewModel
import com.thefutureyou.app.character.rememberCharacterViewModel
import com.thefutureyou.app.ui.components.BottomNavigationBar
import com.thefutureyou.app.ui.theme.brandPrimary
import com.thefutureyou.app.ui.theme.brandSecondary

// Recording states
enum class RecordingState {
    PREPARING,
    COUNTDOWN,
    RECORDING,
    PAUSED,
    PROCESSING,
    COMPLETE,
    ERROR
}

@Composable
fun RecordingScreen(
    topic: String,
    modifier: Modifier = Modifier,
    onComplete: (String) -> Unit
) {
    val viewModel = rememberCharacterViewModel()
    var recordingState by remember { mutableStateOf(RecordingState.PREPARING) }
    var countdown by remember { mutableStateOf(3) }
    var recordingTime by remember { mutableStateOf(0L) }
    var audioLevel by remember { mutableStateOf(0f) }
    
    // Character responds to recording state
    androidx.compose.runtime.LaunchedEffect(recordingState) {
        when (recordingState) {
            RecordingState.PREPARING -> viewModel.transitionTo(CharacterState.ENCOURAGING)
            RecordingState.COUNTDOWN -> viewModel.transitionTo(CharacterState.LISTENING)
            RecordingState.RECORDING -> {
                viewModel.transitionTo(CharacterState.LISTENING)
                viewModel.speak("I'm listening. Go ahead.")
            }
            RecordingState.PAUSED -> viewModel.transitionTo(CharacterState.THINKING)
            RecordingState.PROCESSING -> {
                viewModel.transitionTo(CharacterState.THINKING)
                viewModel.speak("Analyzing your speech...")
            }
            RecordingState.COMPLETE -> {
                viewModel.celebrate()
            }
            RecordingState.ERROR -> viewModel.transitionTo(CharacterState.CONCERNED)
        }
    }
    
    // Countdown timer
    androidx.compose.runtime.LaunchedEffect(recordingState) {
        if (recordingState == RecordingState.COUNTDOWN) {
            while (countdown > 0 && recordingState == RecordingState.COUNTDOWN) {
                androidx.compose.runtime.delay(1000)
                countdown--
            }
            if (recordingState == RecordingState.COUNTDOWN) {
                recordingState = RecordingState.RECORDING
                recordingTime = 0
                // Start recording timer
                startRecordingTimer()
            }
        }
    }
    
    // Recording timer
    fun startRecordingTimer() {
        androidx.compose.runtime.LaunchedEffect(Unit) {
            while (recordingState == RecordingState.RECORDING) {
                androidx.compose.runtime.delay(100)
                recordingTime += 100
                // Simulate audio level
                audioLevel = (0.3f + kotlin.random.Random.nextFloat() * 0.7f)
            }
        }
    }
    
    // Auto-complete after 60 seconds for demo
    androidx.compose.runtime.LaunchedEffect(recordingState, recordingTime) {
        if (recordingState == RecordingState.RECORDING && recordingTime >= 60000) {
            stopRecording()
        }
    }
    
    fun stopRecording() {
        recordingState = RecordingState.PROCESSING
        androidx.compose.runtime.delay(2000)
        recordingState = RecordingState.COMPLETE
        androidx.compose.runtime.delay(1500)
        onComplete("session_${System.currentTimeMillis()}")
    }
    
    Surface(
        modifier = modifier.fillMaxWidth().fillMaxHeight(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // Full screen recording experience
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(top = 80.dp, bottom = 120.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(32.dp)
                ) {
                    // Character
                    CharacterComposable(
                        size = CharacterSize.XLARGE,
                        viewModel = viewModel
                    )
                    
                    // State-specific UI
                    when (recordingState) {
                        RecordingState.PREPARING -> PreparingView(onStart = { 
                            recordingState = RecordingState.COUNTDOWN 
                            countdown = 3
                        })
                        RecordingState.COUNTDOWN -> CountdownView(countdown = countdown)
                        RecordingState.RECORDING -> RecordingView(
                            recordingTime = recordingTime,
                            audioLevel = audioLevel,
                            onPause = { recordingState = RecordingState.PAUSED },
                            onStop = { stopRecording() }
                        )
                        RecordingState.PAUSED -> PausedView(
                            recordingTime = recordingTime,
                            onResume = { recordingState = RecordingState.RECORDING },
                            onStop = { stopRecording() }
                        )
                        RecordingState.PROCESSING -> ProcessingView()
                        RecordingState.COMPLETE -> CompleteView(onContinue = {})
                        RecordingState.ERROR -> ErrorView(onRetry = { recordingState = RecordingState.PREPARING })
                    }
                }
            }
            
            // Bottom controls (always visible except in PREPARING)
            if (recordingState != RecordingState.PREPARING) {
                RecordingBottomControls(
                    state = recordingState,
                    recordingTime = recordingTime,
                    onPause = { recordingState = RecordingState.PAUSED },
                    onStop = { stopRecording() }
                )
            }
        }
    }
}

@Composable
fun PreparingView(onStart: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Text(
            text = "Ready to record?",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = androidx.compose.ui.text.TextAlign.Center
        )
        
        Text(
            text = "Take a deep breath. When you're ready, tap the button to begin.",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.TextAlign.Center
        )
        
        androidx.compose.material3.FilledButton(
            onClick = onStart,
            modifier = Modifier
                .width(200.dp)
                .height(56.dp),
            colors = androidx.compose.material3.ButtonDefaults.filledButtonColors(
                containerColor = brandPrimary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            shape = RoundedCornerShape(28.dp)
        ) {
            Text(
                text = "Start Recording",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun CountdownView(countdown: Int) {
    val scale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 200f)
    )
    
    val opacity by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(300)
    )
    
    Box(
        modifier = Modifier
            .size(200.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = opacity
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = countdown.toString(),
            fontSize = 120.sp,
            fontWeight = FontWeight.Bold,
            color = brandPrimary
        )
        
        // Circle progress
        androidx.compose.ui.graphics.Canvas(modifier = Modifier.size(200.dp)) {
            drawArc(
                color = brandPrimary.copy(alpha = 0.3f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = androidx.compose.ui.graphics.Paint.Style.Stroke,
                strokeWidth = 8.dp,
                strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
    }
}

@Composable
fun RecordingView(
    recordingTime: Long,
    audioLevel: Float,
    onPause: () -> Unit,
    onStop: () -> Unit
) {
    val pulseScale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        )
    )
    
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Live indicator
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(MaterialTheme.colorScheme.error, CircleShape)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                        alpha = pulseScale
                    }
            )
            Text(
                text = "LIVE",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
        }
        
        // Timer
        Text(
            text = formatTime(recordingTime),
            fontSize = 48.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
        )
        
        // Audio visualizer
        AudioVisualizer(level = audioLevel)
        
        // Controls
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Pause button
            IconButton(
                onClick = onPause,
                modifier = Modifier.size(64.dp),
                colors = androidx.compose.material3.IconButtonDefaults.iconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Icon(
                    imageVector = androidx.compose.material.icons.filled.Pause,
                    contentDescription = "Pause",
                    modifier = Modifier.size(28.dp)
                )
            }
            
            // Stop button (prominent)
            androidx.compose.material3.FilledButton(
                onClick = onStop,
                modifier = Modifier
                    .width(100.dp)
                    .height(100.dp),
                colors = androidx.compose.material3.ButtonDefaults.filledButtonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = androidx.compose.material.icons.filled.Stop,
                    contentDescription = "Stop Recording",
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

@Composable
fun AudioVisualizer(level: Float) {
    val barCount = 20
    val maxHeight = 60.dp
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 40.dp)
            .height(maxHeight),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        (0 until barCount).forEach { i ->
            val barHeight = maxHeight * (0.1f + level * 0.9f * (0.5f + kotlin.random.Random.nextFloat() * 0.5f))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(barHeight)
                    .background(
                        brandPrimary.copy(alpha = 0.5f + level * 0.5f),
                        RoundedCornerShape(2.dp)
                    )
                    .graphicsLayer {
                        // Animate bars
                    }
            )
        }
    }
}

@Composable
fun PausedView(
    recordingTime: Long,
    onResume: () -> Unit,
    onStop: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Text(
            text = "Paused",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        
        Text(
            text = formatTime(recordingTime),
            fontSize = 48.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
        )
        
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            androidx.compose.material3.OutlinedButton(
                onClick = onStop,
                modifier = Modifier.width(140.dp).height(56.dp),
                colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                    borderColor = MaterialTheme.colorScheme.error
                ),
                shape = RoundedCornerShape(28.dp)
            ) {
                Text(text = "Stop", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            
            androidx.compose.material3.FilledButton(
                onClick = onResume,
                modifier = Modifier.width(140.dp).height(56.dp),
                colors = androidx.compose.material3.ButtonDefaults.filledButtonColors(
                    containerColor = brandPrimary
                ),
                shape = RoundedCornerShape(28.dp)
            ) {
                Text(text = "Resume", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun ProcessingView() {
    val rotation by animateFloatAsState(
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
        )
    )
    
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .graphicsLayer { rotationZ = rotation }
        ) {
            androidx.compose.ui.graphics.Canvas(modifier = Modifier.size(80.dp)) {
                drawArc(
                    color = brandPrimary,
                    startAngle = -90f,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = androidx.compose.ui.graphics.Paint.Style.Stroke,
                    strokeWidth = 4.dp,
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                )
                drawArc(
                    color = brandPrimary.copy(alpha = 0.2f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = androidx.compose.ui.graphics.Paint.Style.Stroke,
                    strokeWidth = 4.dp
                )
            }
        }
        
        Text(
            text = "Analyzing your speech...",
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        
        Text(
            text = "This usually takes a few seconds",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
    }
}

@Composable
fun CompleteView(onContinue: () -> Unit) {
    val scale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 200f)
    )
    
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
        ) {
            Icon(
                imageVector = androidx.compose.material.icons.filled.CheckCircle,
                contentDescription = "Complete",
                tint = MaterialTheme.colorScheme.success,
                modifier = Modifier.size(120.dp)
            )
        }
        
        Text(
            text = "Recording Complete!",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        
        Text(
            text = "Your analysis is ready",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        
        androidx.compose.material3.FilledButton(
            onClick = onContinue,
            modifier = Modifier.width(200.dp).height(56.dp),
            shape = RoundedCornerShape(28.dp)
        ) {
            Text(text = "View Analysis", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun ErrorView(onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Icon(
            imageVector = androidx.compose.material.icons.filled.Error,
            contentDescription = "Error",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(80.dp)
        )
        
        Text(
            text = "Something went wrong",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        
        Text(
            text = "Please try again or check your permissions",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.TextAlign.Center
        )
        
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            androidx.compose.material3.OutlinedButton(
                onClick = onRetry,
                modifier = Modifier.width(140.dp).height(56.dp),
                shape = RoundedCornerShape(28.dp)
            ) {
                Text(text = "Retry", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun RecordingBottomControls(
    state: RecordingState,
    recordingTime: Long,
    onPause: () -> Unit,
    onStop: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Time display
            Text(
                text = formatTime(recordingTime),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
            )
            
            // Controls based on state
            when (state) {
                RecordingState.RECORDING -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        IconButton(
                            onClick = onPause,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(
                                imageVector = androidx.compose.material.icons.filled.Pause,
                                contentDescription = "Pause",
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        androidx.compose.material3.FilledButton(
                            onClick = onStop,
                            modifier = Modifier.width(80.dp).height(56.dp),
                            colors = androidx.compose.material3.ButtonDefaults.filledButtonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            ),
                            shape = RoundedCornerShape(28.dp)
                        ) {
                            Icon(
                                imageVector = androidx.compose.material.icons.filled.Stop,
                                contentDescription = "Stop",
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
                RecordingState.PAUSED -> {
                    androidx.compose.material3.FilledButton(
                        onClick = onPause, // Resume
                        modifier = Modifier.width(140.dp).height(56.dp),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Text(text = "Resume", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

fun formatTime(millis: Long): String {
    val seconds = millis / 1000
    val minutes = seconds / 60
    val secs = seconds % 60
    return String.format("%02d:%02d", minutes, secs)
}