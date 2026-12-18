package com.yash.futureyou.presentation.analysis

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.util.StreakCalculator
import com.yash.futureyou.presentation.components.AnimatedBackground
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.CircularProgressRing
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.FutureYouIconButton
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.FutureYouSecondaryButton
import com.yash.futureyou.presentation.components.FutureYouTopBar
import com.yash.futureyou.presentation.components.LoadingState
import com.yash.futureyou.presentation.components.MetricCard
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.viewmodel.AnalysisViewModel

@Composable
fun AnalysisScreen(
    @Suppress("UNUSED_PARAMETER") recordingId: String,
    onBack: () -> Unit,
    onTryAgain: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    viewModel: AnalysisViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val palette = FutureYouThemeTokens.colors
    val recording by viewModel.recording.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()

    var showTranscript by remember { mutableStateOf(true) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm && recording != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this recording?") },
            text = { Text("This removes the reflection and its saved metrics from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    val id = recording!!.id
                    showDeleteConfirm = false
                    viewModel.deleteRecording(id) { onBack() }
                }) {
                    Text("Delete", color = palette.destructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    AnimatedBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            FutureYouTopBar(
                title = "Coaching report",
                onBack = onBack,
                modifier = Modifier.padding(horizontal = AppSpacing.screenHorizontal),
                trailing = {
                    if (recording != null) {
                        FutureYouIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete recording",
                            onClick = { showDeleteConfirm = true },
                            size = 44.dp
                        )
                    }
                }
            )

            if (recording == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingState(
                        label = "Loading reflection",
                        subtitle = "Reading saved audio details from device storage."
                    )
                }
            } else {
                val rec = recording!!
                val isCompleted = rec.syncStatus == SyncStatus.COMPLETED ||
                    (rec.overallScore != null && rec.overallScore > 0) ||
                    rec.transcript.isNotBlank()

                val mood = when {
                    isCompleted -> CompanionMood.ENCOURAGING
                    rec.syncStatus in setOf(SyncStatus.UPLOADING, SyncStatus.UPLOADED, SyncStatus.PROCESSING) -> CompanionMood.THINKING
                    rec.syncStatus in setOf(SyncStatus.FAILED, SyncStatus.UPLOAD_FAILED, SyncStatus.AUTH_REQUIRED) -> CompanionMood.ERROR
                    else -> CompanionMood.WELCOMING
                }

                val statusLabel = when (rec.syncStatus) {
                    SyncStatus.UPLOADING -> "Uploading"
                    SyncStatus.UPLOADED -> "Queued"
                    SyncStatus.PROCESSING -> "Analyzing"
                    SyncStatus.AUTH_REQUIRED -> if (sessionState.sessionExpired) "Session expired" else "Sign in needed"
                    SyncStatus.UPLOAD_FAILED -> "Upload interrupted"
                    SyncStatus.FAILED -> "Analysis failed"
                    SyncStatus.COMPLETED -> "Complete"
                    else -> if (isCompleted) "Complete" else "Saved locally"
                }

                val (chipBg, chipFg) = when (rec.syncStatus) {
                    SyncStatus.COMPLETED -> palette.successContainer to palette.onSuccessContainer
                    SyncStatus.UPLOADING, SyncStatus.UPLOADED, SyncStatus.PROCESSING -> palette.infoContainer to palette.onInfoContainer
                    SyncStatus.AUTH_REQUIRED -> palette.warningContainer to palette.onWarningContainer
                    SyncStatus.FAILED, SyncStatus.UPLOAD_FAILED -> palette.destructiveContainer to palette.destructive
                    else -> if (isCompleted) palette.successContainer to palette.onSuccessContainer
                    else MaterialTheme.colorScheme.surfaceContainer to palette.mutedText
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = AppSpacing.screenHorizontal,
                        end = AppSpacing.screenHorizontal,
                        top = AppSpacing.sm,
                        bottom = AppSpacing.xl
                    ),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                ) {
                    // Hero Summary Card
                    item {
                        AnimatedCard(shape = AppShapes.CardHero) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(AppSpacing.lg),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                            ) {
                                StatusChip(label = statusLabel, containerColor = chipBg, contentColor = chipFg)

                                if (isCompleted && rec.overallScore != null) {
                                    CircularProgressRing(
                                        progress = rec.overallScore / 100f,
                                        size = 152.dp,
                                        strokeWidth = 13.dp,
                                        progressColor = when {
                                            rec.overallScore >= 75 -> palette.success
                                            rec.overallScore >= 50 -> palette.warning
                                            else -> palette.destructive
                                        }
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = rec.overallScore.toString(),
                                                style = NumericTextStyles.HeroScore,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "overall score",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.mutedText
                                            )
                                        }
                                    }
                                } else {
                                    CompanionCharacter(mood = mood, size = 96.dp)
                                }

                                if (isSyncing) {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(AppShapes.Pill)
                                    )
                                }

                                val detailText = when (rec.syncStatus) {
                                    SyncStatus.UPLOADING -> "Uploading ${StreakCalculator.formatDurationCompact(rec.durationSeconds.toLong())} audio clip to the backend."
                                    SyncStatus.UPLOADED -> "Upload complete. Waiting for the AI worker to claim and transcribe this take."
                                    SyncStatus.PROCESSING -> "Running speech transcription, filler detection, and vocal delivery analysis."
                                    SyncStatus.AUTH_REQUIRED -> {
                                        if (sessionState.sessionExpired) {
                                            "Your session expired. Sign in again from Profile, then tap Retry Sync."
                                        } else {
                                            "Your audio is saved safely on this device. Sign in from Profile to run AI speech analysis."
                                        }
                                    }
                                    SyncStatus.UPLOAD_FAILED -> rec.lastError ?: "Upload interrupted. Your local audio file is preserved on this device."
                                    SyncStatus.FAILED -> rec.lastError ?: "The AI processor could not analyze this recording."
                                    else -> if (isCompleted) {
                                        "Recorded ${StreakCalculator.formatDurationCompact(rec.durationSeconds.toLong())} • ${rec.promptCategory.replaceFirstChar { it.uppercase() }}"
                                    } else {
                                        "Duration: ${StreakCalculator.formatDurationCompact(rec.durationSeconds.toLong())}. Upload when ready for AI scoring."
                                    }
                                }

                                Text(
                                    text = detailText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.mutedText,
                                    textAlign = TextAlign.Center
                                )

                                if (!isCompleted) {
                                    when (rec.syncStatus) {
                                        SyncStatus.LOCAL_CAPTURED,
                                        SyncStatus.UPLOAD_FAILED,
                                        SyncStatus.AUTH_REQUIRED,
                                        SyncStatus.FAILED -> {
                                            FutureYouPrimaryButton(
                                                text = if (rec.syncStatus == SyncStatus.LOCAL_CAPTURED) "Upload & analyze" else "Retry sync",
                                                leadingIcon = Icons.Rounded.Refresh,
                                                onClick = { viewModel.retrySync(rec.id) }
                                            )
                                            if (rec.syncStatus == SyncStatus.AUTH_REQUIRED) {
                                                FutureYouSecondaryButton(
                                                    text = "Sign in from Profile",
                                                    onClick = onOpenProfile
                                                )
                                            }
                                        }
                                        SyncStatus.UPLOADED, SyncStatus.PROCESSING -> {
                                            FutureYouSecondaryButton(
                                                text = "Check status now",
                                                leadingIcon = Icons.Rounded.Refresh,
                                                onClick = { viewModel.refreshStatus(rec.id) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Prompt Card
                    item {
                        AnimatedCard {
                            Column(
                                modifier = Modifier.padding(AppSpacing.cardPadding),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("Prompt", style = MaterialTheme.typography.labelMedium, color = palette.mutedText)
                                Text(rec.prompt, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }

                    // Metric Grid (only real scores returned by backend!)
                    if (isCompleted) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
                                Text("Measured breakdown", style = MaterialTheme.typography.headlineSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                                    MetricCard(
                                        label = "Clarity",
                                        value = rec.clarityScore?.toString() ?: "—",
                                        subtitle = if (rec.clarityScore == null) "Not measured" else "Out of 100",
                                        progress = rec.clarityScore?.div(100f),
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricCard(
                                        label = "Pacing",
                                        value = rec.pacingScore?.toString() ?: "—",
                                        subtitle = if (rec.pacingScore == null) "Not measured" else "Out of 100",
                                        progress = rec.pacingScore?.div(100f),
                                        accentColor = palette.info,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                                    MetricCard(
                                        label = "Confidence",
                                        value = rec.confidenceScore?.toString() ?: "—",
                                        subtitle = if (rec.confidenceScore == null) "Not measured" else "Out of 100",
                                        progress = rec.confidenceScore?.div(100f),
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricCard(
                                        label = "Energy",
                                        value = rec.energyScore?.toString() ?: "—",
                                        subtitle = if (rec.energyScore == null) "Not measured" else "Out of 100",
                                        progress = rec.energyScore?.div(100f),
                                        accentColor = palette.warning,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                                    MetricCard(
                                        label = "Tone",
                                        value = rec.toneScore?.toString() ?: "—",
                                        subtitle = if (rec.toneScore == null) "Not measured" else "Out of 100",
                                        progress = rec.toneScore?.div(100f),
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricCard(
                                        label = "Structure",
                                        value = rec.structureScore?.toString() ?: "—",
                                        subtitle = if (rec.structureScore == null) "Not measured" else "Out of 100",
                                        progress = rec.structureScore?.div(100f),
                                        accentColor = palette.info,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Speaking Pace & Fillers card
                        item {
                            AnimatedCard {
                                Column(
                                    modifier = Modifier.padding(AppSpacing.cardPadding),
                                    verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Speed,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text("Delivery metrics", style = MaterialTheme.typography.titleLarge)
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text("Speaking rate", style = MaterialTheme.typography.bodySmall, color = palette.mutedText)
                                            Text(
                                                text = if (rec.wordsPerMinute > 0f) "${rec.wordsPerMinute.toInt()} WPM" else "Unavailable",
                                                style = NumericTextStyles.StatMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text("Target: 130–160 WPM", style = MaterialTheme.typography.bodySmall, color = palette.mutedText)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("Filler words", style = MaterialTheme.typography.bodySmall, color = palette.mutedText)
                                            Text(
                                                text = rec.fillerWordsCount.toString(),
                                                style = NumericTextStyles.StatMedium,
                                                color = if (rec.fillerWordsCount > 5) palette.warning else palette.success
                                            )
                                            Text("detected in speech", style = MaterialTheme.typography.bodySmall, color = palette.mutedText)
                                        }
                                    }
                                }
                            }
                        }

                        // Strengths & Areas to improve
                        if (rec.strengths.isNotEmpty() || rec.improvements.isNotEmpty()) {
                            item {
                                AnimatedCard {
                                    Column(
                                        modifier = Modifier.padding(AppSpacing.cardPadding),
                                        verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                                    ) {
                                        Text("Coaching takeaways", style = MaterialTheme.typography.titleLarge)
                                        rec.strengths.forEach { s ->
                                            TakeawayRow(
                                                icon = Icons.Rounded.CheckCircle,
                                                tint = palette.success,
                                                label = "Strength",
                                                body = s
                                            )
                                        }
                                        rec.improvements.forEach { imp ->
                                            TakeawayRow(
                                                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                                                tint = palette.info,
                                                label = "Next focus",
                                                body = imp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Collapsible transcript
                        if (rec.transcript.isNotBlank()) {
                            item {
                                AnimatedCard {
                                    Column(modifier = Modifier.padding(AppSpacing.cardPadding)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { showTranscript = !showTranscript },
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Transcript", style = MaterialTheme.typography.titleLarge)
                                            Icon(
                                                imageVector = if (showTranscript) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                contentDescription = if (showTranscript) "Collapse transcript" else "Expand transcript",
                                                tint = palette.mutedText
                                            )
                                        }
                                        AnimatedVisibility(visible = showTranscript) {
                                            Text(
                                                text = rec.transcript,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(top = AppSpacing.smPlus)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Honest note about audio-only unavailable metrics
                        item {
                            val noteList = (rec.unavailableMetrics + listOf("posture (requires video capture)")).distinct()
                            Text(
                                text = "Not measured on this audio-only capture: ${noteList.joinToString(", ")}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedText,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }

                    // Bottom actions
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                            FutureYouPrimaryButton(
                                text = "Share analysis",
                                leadingIcon = Icons.Rounded.Share,
                                onClick = {
                                    val summary = buildString {
                                        append("The Future You Reflection (")
                                        append(StreakCalculator.formatDurationCompact(rec.durationSeconds.toLong()))
                                        append(")\nPrompt: ")
                                        append(rec.prompt)
                                        if (isCompleted) {
                                            append("\nOverall Score: ")
                                            append(rec.overallScore?.let { "$it/100" } ?: "Unavailable")
                                        }
                                    }
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, summary)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share Reflection Summary"))
                                }
                            )
                            FutureYouSecondaryButton(
                                text = "Practice again",
                                leadingIcon = Icons.Rounded.Mic,
                                onClick = onTryAgain
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TakeawayRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    label: String,
    body: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(26.dp)
                .background(tint.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = tint)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
