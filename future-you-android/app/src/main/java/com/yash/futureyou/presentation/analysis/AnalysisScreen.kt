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
    viewModel: AnalysisViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val recording by viewModel.recording.collectAsStateWithLifecycle()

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
            val isAnalyzed = rec.overallScore > 0 || rec.transcript.isNotBlank()

            StandardCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(Spacing.md)) {
                    Text(
                        text = if (isAnalyzed) "Overall Score (${rec.overallScore})" else "Local Reflection Saved",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(Spacing.sm))
                    if (isAnalyzed) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ScorePill(label = "Confidence", score = rec.confidenceScore)
                            ScorePill(label = "Clarity", score = rec.clarityScore)
                            ScorePill(label = "Pacing", score = rec.pacingScore)
                            ScorePill(label = "Fluency", score = rec.fillerWordsScore)
                        }
                    } else {
                        Text(
                            text = "Duration: ${rec.durationSeconds}s. AI scoring and transcript will appear once synced with the backend processor.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                    if (isAnalyzed) {
                        FeedbackItem(
                            icon = "✓",
                            title = "Clarity & Fillers",
                            description = "${rec.fillerWordsCount} filler words detected."
                        )
                        FeedbackItem(
                            icon = "⏱",
                            title = "Speaking Pace",
                            description = "${rec.wordsPerMinute.toInt()} WPM (target 130–160 WPM)."
                        )
                    } else {
                        FeedbackItem(
                            icon = "•",
                            title = "Capture Ready",
                            description = rec.feedback.ifBlank { "Saved locally to device storage." }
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
                        if (isAnalyzed) "Score: ${rec.overallScore}/100" else rec.feedback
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
fun RowScope.ScorePill(label: String, score: Int) {
    Column(
        modifier = Modifier
            .weight(1f)
            .padding(Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "$score",
            style = MaterialTheme.dataTextStyles.TabularHeadline,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = label,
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
