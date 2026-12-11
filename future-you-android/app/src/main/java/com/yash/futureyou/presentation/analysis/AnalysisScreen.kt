package com.yash.futureyou.presentation.analysis

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.presentation.theme.GhostButton
import com.yash.futureyou.presentation.theme.PrimaryButton
import com.yash.futureyou.presentation.theme.Spacing
import com.yash.futureyou.presentation.theme.StandardCard
import com.yash.futureyou.presentation.theme.dataTextStyles
import com.yash.futureyou.presentation.viewmodel.AnalysisViewModel

@Composable
fun AnalysisScreen(
    recordingId: String,
    onBack: () -> Unit,
    onTryAgain: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    viewModel: AnalysisViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val recording by viewModel.recording.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GhostButton(onClick = onBack) {
                Text("← Back", style = MaterialTheme.typography.labelMedium)
            }
            Text("Analysis", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.width(48.dp))
        }

        if (recording == null) {
            StandardCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(Spacing.md)) {
                    Text(
                        text = "Loading recording ($recordingId)...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val rec = recording!!
            val isCompleted = rec.syncStatus == SyncStatus.COMPLETED ||
                (rec.overallScore != null && rec.overallScore > 0) ||
                rec.transcript.isNotBlank()

            StandardCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(Spacing.md)) {
                    val statusHeading = when (rec.syncStatus) {
                        SyncStatus.UPLOADING -> "Uploading Reflection..."
                        SyncStatus.UPLOADED -> "Queued for AI Processing"
                        SyncStatus.PROCESSING -> "Analyzing Speech & Transcript..."
                        SyncStatus.AUTH_REQUIRED -> "Sign In Required to Analyze"
                        SyncStatus.UPLOAD_FAILED -> "Upload Interrupted"
                        SyncStatus.FAILED -> "Analysis Failed"
                        SyncStatus.COMPLETED -> rec.overallScore?.let { "Overall Score ($it)" } ?: "Analysis Complete"
                        else -> if (isCompleted) {
                            rec.overallScore?.let { "Overall Score ($it)" } ?: "Analysis Complete"
                        } else {
                            "Local Reflection Saved"
                        }
                    }

                    Text(
                        text = statusHeading,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (rec.syncStatus in setOf(SyncStatus.FAILED, SyncStatus.UPLOAD_FAILED, SyncStatus.AUTH_REQUIRED)) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Spacer(Modifier.height(Spacing.sm))

                    if (isSyncing) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(Spacing.sm))
                    }

                    if (isCompleted) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ScorePill(label = "Clarity", score = rec.clarityScore)
                            ScorePill(label = "Pacing", score = rec.pacingScore)
                            ScorePill(label = "Energy", score = rec.energyScore)
                            ScorePill(label = "Confidence", score = rec.confidenceScore)
                        }
                        if (rec.toneScore != null || rec.structureScore != null) {
                            Spacer(Modifier.height(Spacing.sm))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                ScorePill(label = "Tone", score = rec.toneScore)
                                ScorePill(label = "Structure", score = rec.structureScore)
                            }
                        }
                        if (rec.unavailableMetrics.isNotEmpty()) {
                            Spacer(Modifier.height(Spacing.sm))
                            Text(
                                text = "Unavailable metrics (not measured): ${rec.unavailableMetrics.joinToString(", ")}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val statusDetail = when (rec.syncStatus) {
                            SyncStatus.UPLOADING -> "Uploading ${rec.durationSeconds}s audio clip securely to the backend..."
                            SyncStatus.UPLOADED -> "Upload complete. Waiting for the AI worker to claim and transcribe this recording."
                            SyncStatus.PROCESSING -> "Running speech transcription, filler detection, and vocal analysis."
                            SyncStatus.AUTH_REQUIRED -> rec.lastError ?: "Your session expired or you are signed out. Sign in from Profile, then tap Retry Sync."
                            SyncStatus.UPLOAD_FAILED -> rec.lastError ?: "Upload interrupted. Your local audio file is preserved on this device."
                            SyncStatus.FAILED -> rec.lastError ?: "The AI processor could not analyze this recording."
                            else -> "Duration: ${rec.durationSeconds}s. Tap Sync & Analyze to upload and score this reflection."
                        }
                        Text(
                            text = statusDetail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (rec.syncStatus in setOf(
                                SyncStatus.LOCAL_CAPTURED,
                                SyncStatus.UPLOAD_FAILED,
                                SyncStatus.AUTH_REQUIRED,
                                SyncStatus.FAILED
                            )
                        ) {
                            Spacer(Modifier.height(Spacing.sm))
                            PrimaryButton(onClick = { viewModel.retrySync(rec.id) }) {
                                Text(
                                    text = if (rec.syncStatus == SyncStatus.LOCAL_CAPTURED) "Upload & Analyze" else "Retry Sync",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            if (rec.syncStatus == SyncStatus.AUTH_REQUIRED) {
                                Spacer(Modifier.height(Spacing.xs))
                                GhostButton(onClick = onOpenProfile, modifier = Modifier.fillMaxWidth()) {
                                    Text("Sign In in Profile", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        } else if (rec.syncStatus in setOf(SyncStatus.UPLOADED, SyncStatus.PROCESSING)) {
                            Spacer(Modifier.height(Spacing.sm))
                            GhostButton(onClick = { viewModel.refreshStatus(rec.id) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Check Status Now", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            StandardCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(Spacing.md)) {
                    Text("Prompt", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(Spacing.xs))
                    Text(text = rec.prompt, style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (rec.transcript.isNotBlank()) {
                StandardCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(Spacing.md)) {
                        Text("Transcript", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(Spacing.sm))
                        Text(
                            text = rec.transcript,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            StandardCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(Spacing.md)) {
                    Text("Feedback", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(Spacing.sm))
                    if (isCompleted) {
                        FeedbackItem(
                            icon = "✓",
                            title = "Clarity & Fillers",
                            description = "${rec.fillerWordsCount} filler words detected."
                        )
                        FeedbackItem(
                            icon = "⏱",
                            title = "Speaking Pace",
                            description = if (rec.wordsPerMinute > 0f) {
                                "${rec.wordsPerMinute.toInt()} WPM (target 130–160 WPM)."
                            } else {
                                "Speaking rate unavailable (no words detected)."
                            }
                        )
                        rec.strengths.forEach { strength ->
                            FeedbackItem(icon = "+", title = "Strength", description = strength)
                        }
                        rec.improvements.forEach { improvement ->
                            FeedbackItem(icon = "→", title = "Next Focus", description = improvement)
                        }
                    } else {
                        FeedbackItem(
                            icon = "•",
                            title = "Sync State: ${rec.syncStatus}",
                            description = rec.lastError ?: rec.feedback.ifBlank { "Saved locally to device storage." }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                PrimaryButton(onClick = {
                    val summary = "The Future You Reflection (${rec.durationSeconds}s)\nPrompt: ${rec.prompt}\n" +
                        if (isCompleted) {
                            "Score: ${rec.overallScore?.let { "$it/100" } ?: "Unavailable"}"
                        } else {
                            rec.feedback
                        }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, summary)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Reflection Summary"))
                }) {
                    Text("Share Analysis", style = MaterialTheme.typography.labelLarge)
                }
                GhostButton(onClick = onTryAgain, modifier = Modifier.fillMaxWidth()) {
                    Text("Try Again", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun RowScope.ScorePill(label: String, score: Int?) {
    Column(
        modifier = Modifier
            .weight(1f)
            .padding(Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = score?.toString() ?: "—",
            style = MaterialTheme.dataTextStyles.TabularHeadline,
            color = if (score != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = if (score != null) label else "$label\n(N/A)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun FeedbackItem(icon: String, title: String, description: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = icon, fontSize = 20.sp)
        Spacer(Modifier.width(Spacing.sm))
        Column {
            Text(text = title, style = MaterialTheme.typography.labelMedium)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
