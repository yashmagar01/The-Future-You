package com.yash.futureyou.presentation.recording

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.presentation.theme.GhostButton
import com.yash.futureyou.presentation.theme.PrimaryButton
import com.yash.futureyou.presentation.theme.Spacing
import com.yash.futureyou.presentation.theme.dataTextStyles
import com.yash.futureyou.presentation.viewmodel.RecordingViewModel
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun RecordingScreen(
    onComplete: (String) -> Unit,
    onCancel: () -> Unit,
    viewModel: RecordingViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }

    var recordingState by remember { mutableStateOf(RecordingState.READY) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    val promptIndex by viewModel.currentPromptIndex.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val currentPrompt = remember(promptIndex) { viewModel.getCurrentPrompt() }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        permissionDenied = !granted
        if (granted && viewModel.startCapture()) {
            recordingState = RecordingState.RECORDING
        }
    }

    LaunchedEffect(recordingState) {
        while (recordingState == RecordingState.RECORDING) {
            delay(1000L)
            elapsedSeconds += 1
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (recordingState == RecordingState.RECORDING || recordingState == RecordingState.PAUSED) {
                viewModel.cancelCapture()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.screenPadding),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GhostButton(onClick = { viewModel.nextPrompt() }, enabled = recordingState == RecordingState.READY) {
                Text("Next Prompt", style = MaterialTheme.typography.labelMedium)
            }
            IconButton(onClick = {
                viewModel.cancelCapture()
                onCancel()
            }) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Cancel recording",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = currentPrompt,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = Spacing.sm)
            )

            Spacer(Modifier.height(Spacing.xl))

            Box(
                modifier = Modifier.size(200.dp),
                contentAlignment = Alignment.Center
            ) {
                if (recordingState == RecordingState.RECORDING) {
                    val pulse by animateFloatAsState(
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = keyframes {
                                durationMillis = 1500
                                0.8f at 0
                                1.2f at 750
                                0.8f at 1500
                            },
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "pulse"
                    )
                    Box(
                        modifier = Modifier
                            .size(200.dp * pulse)
                            .graphicsLayer { alpha = (1.3f - pulse).coerceIn(0f, 1f) }
                            .background(Color.Transparent, CircleShape)
                            .border(3.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), CircleShape)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .background(
                            color = when (recordingState) {
                                RecordingState.READY -> MaterialTheme.colorScheme.primaryContainer
                                RecordingState.RECORDING -> MaterialTheme.colorScheme.primary
                                RecordingState.PAUSED -> MaterialTheme.colorScheme.secondaryContainer
                                RecordingState.DONE -> MaterialTheme.colorScheme.tertiaryContainer
                            },
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (recordingState) {
                            RecordingState.READY -> "Ready"
                            RecordingState.RECORDING -> formatTime(elapsedSeconds)
                            RecordingState.PAUSED -> "Paused\n${formatTime(elapsedSeconds)}"
                            RecordingState.DONE -> "Captured\n${formatTime(elapsedSeconds)}"
                        },
                        style = MaterialTheme.dataTextStyles.TabularHeadline,
                        color = when (recordingState) {
                            RecordingState.READY -> MaterialTheme.colorScheme.onPrimaryContainer
                            RecordingState.RECORDING -> MaterialTheme.colorScheme.onPrimary
                            RecordingState.PAUSED -> MaterialTheme.colorScheme.onSecondaryContainer
                            RecordingState.DONE -> MaterialTheme.colorScheme.onTertiaryContainer
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(Spacing.md)
                    )
                }
            }

            if (permissionDenied) {
                Spacer(Modifier.height(Spacing.md))
                Text(
                    text = "Microphone permission is required to record audio reflections.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }
            if (!errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            when (recordingState) {
                RecordingState.READY -> {
                    PrimaryButton(onClick = {
                        if (hasAudioPermission) {
                            if (viewModel.startCapture()) {
                                elapsedSeconds = 0
                                recordingState = RecordingState.RECORDING
                            }
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }) {
                        Text("Start Recording", style = MaterialTheme.typography.labelLarge)
                    }
                }
                RecordingState.RECORDING -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconButton(
                            onClick = {
                                viewModel.pauseCapture()
                                recordingState = RecordingState.PAUSED
                            },
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Pause,
                                contentDescription = "Pause recording",
                                modifier = Modifier.size(28.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = {
                                viewModel.stopCapture()
                                recordingState = RecordingState.DONE
                            },
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = "Stop recording",
                                modifier = Modifier.size(28.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                RecordingState.PAUSED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PrimaryButton(
                            onClick = {
                                viewModel.resumeCapture()
                                recordingState = RecordingState.RECORDING
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Resume", style = MaterialTheme.typography.labelLarge)
                        }
                        TextButton(onClick = {
                            viewModel.stopCapture()
                            recordingState = RecordingState.DONE
                        }) {
                            Text("Finish", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                RecordingState.DONE -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GhostButton(onClick = {
                            viewModel.cancelCapture()
                            recordingState = RecordingState.READY
                            elapsedSeconds = 0
                        }) {
                            Text("Retake", style = MaterialTheme.typography.labelLarge)
                        }
                        PrimaryButton(
                            onClick = {
                                viewModel.saveCapturedRecording(elapsedSeconds) { savedId ->
                                    onComplete(savedId)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save Reflection", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

enum class RecordingState {
    READY, RECORDING, PAUSED, DONE
}

fun formatTime(seconds: Int): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
