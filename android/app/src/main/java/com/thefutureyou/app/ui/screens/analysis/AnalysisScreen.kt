package com.thefutureyou.app.ui.screens.analysis

import androidx.compose.animation.animateFloatAsState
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.thefutureyou.app.ui.components.ProgressRing
import com.thefutureyou.app.ui.theme.brandPrimary
import com.thefutureyou.app.ui.theme.brandSecondary

@Composable
fun AnalysisScreen(
    sessionId: String,
    modifier: Modifier = Modifier
) {
    val viewModel = rememberCharacterViewModel()
    
    // Mock analysis data - replace with real data from backend
    val analysis = AnalysisData(
        overallScore = 82,
        clarityScore = 85,
        paceScore = 78,
        fillerScore = 90,
        vocabularyScore = 75,
        confidenceScore = 88,
        duration = 45000, // ms
        wordCount = 520,
        fillerWords = 3,
        wpm = 130,
        insights = listOf(
            Insight("Great pacing!", "Your speaking rate of 130 WPM is in the ideal range for clear communication.", InsightType.POSITIVE),
            Insight("Low filler usage", "Only 3 filler words detected. Excellent!", InsightType.POSITIVE),
            Insight("Expand vocabulary", "Consider using more varied vocabulary to increase engagement.", InsightType.SUGGESTION),
            Insight("Strong confidence", "Your tone projects authority and confidence.", InsightType.POSITIVE)
        ),
        transcript = "Today I wanted to share my thoughts on..."
    )
    
    // Character celebrates completion
    androidx.compose.runtime.LaunchedEffect(Unit) {
        androidx.compose.runtime.delay(500)
        viewModel.celebrate()
    }
    
    Surface(
        modifier = modifier.fillMaxWidth().fillMaxHeight(),
        color = MaterialTheme.colorScheme.background
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier.fillMaxWidth().fillMaxHeight()
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 16.dp)
            ) {
                // Header with character and score
                item {
                    AnalysisHeader(
                        viewModel = viewModel,
                        overallScore = analysis.overallScore
                    )
                }
                
                // Score breakdown
                item {
                    ScoreBreakdownCard(analysis = analysis)
                }
                
                // Key metrics
                item {
                    KeyMetricsCard(analysis = analysis)
                }
                
                // Insights
                item {
                    InsightsCard(insights = analysis.insights)
                }
                
                // Transcript preview
                item {
                    TranscriptCard(transcript = analysis.transcript)
                }
                
                // Action buttons
                item {
                    ActionButtonsCard()
                }
            }
            
            // Bottom navigation
            BottomNavigationBar(navController = androidx.navigation.NavHostController(androidx.lifecycle.LifecycleOwner::getLifecycle))
        }
    }
}

@Composable
fun AnalysisHeader(
    viewModel: CharacterViewModel,
    overallScore: Int
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Character
            CharacterComposable(
                size = CharacterSize.LARGE,
                viewModel = viewModel
            )
            
            // Overall score ring
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ProgressRing(
                    progress = overallScore / 100f,
                    size = 140.dp,
                    strokeWidth = 10.dp,
                    label = "$overallScore",
                    progressColor = when {
                        overallScore >= 90 -> MaterialTheme.colorScheme.success
                        overallScore >= 70 -> brandPrimary
                        overallScore >= 50 -> brandSecondary
                        else -> MaterialTheme.colorScheme.error
                    }
                )
                
                Text(
                    text = "Overall Score",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                
                Text(
                    text = scoreDescription(overallScore),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.TextAlign.Center
                )
            }
        }
    }
}

fun scoreDescription(score: Int): String = when {
    score >= 90 -> "Outstanding! 🌟"
    score >= 80 -> "Great job! 👏"
    score >= 70 -> "Good work! 👍"
    score >= 60 -> "Nice effort! Keep practicing."
    else -> "Keep going! Every practice counts."
}

@Composable
fun ScoreBreakdownCard(analysis: AnalysisData) {
    val categories = listOf(
        ScoreCategory("Clarity", analysis.clarityScore, androidx.compose.material.icons.filled.Healing, brandPrimary),
        ScoreCategory("Pace", analysis.paceScore, androidx.compose.material.icons.filled.Speed, brandSecondary),
        ScoreCategory("Fillers", analysis.fillerScore, androidx.compose.material.icons.filled.FilterAlt, androidx.compose.ui.graphics.Color(0xFF059669)),
        ScoreCategory("Vocabulary", analysis.vocabularyScore, androidx.compose.material.icons.filled.MenuBook, androidx.compose.ui.graphics.Color(0xFF7C3AED)),
        ScoreCategory("Confidence", analysis.confidenceScore, androidx.compose.material.icons.filled.Psychology, androidx.compose.ui.graphics.Color(0xFFDC2626))
    )
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Score Breakdown",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(categories) { category ->
                    ScoreCategoryRow(category = category)
                }
            }
        }
    }
}

data class ScoreCategory(
    val name: String,
    val score: Int,
    val icon: androidx.compose.material.icons.filled.Icon,
    val color: Color
)

@Composable
fun ScoreCategoryRow(category: ScoreCategory) {
    val progress by animateFloatAsState(
        targetValue = category.score / 100f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 200f)
    )
    
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(category.color.copy(alpha = 0.15f), androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = category.icon,
                contentDescription = "",
                tint = category.color,
                modifier = Modifier.size(20.dp)
            )
        }
        
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = category.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${category.score}%",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = category.color
                )
            }
            
            androidx.compose.material3.LinearProgressIndicator(
                progress = progress,
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = category.color,
                trackColor = category.color.copy(alpha = 0.2f),
                cornerRadius = 3.dp
            )
        }
    }
}

@Composable
fun KeyMetricsCard(analysis: AnalysisData) {
    val metrics = listOf(
        MetricItem("Duration", formatDuration(analysis.duration), androidx.compose.material.icons.filled.Timer, brandPrimary),
        MetricItem("Words", analysis.wordCount.toString(), androidx.compose.material.icons.filled.FormatSize, brandSecondary),
        MetricItem("WPM", analysis.wpm.toString(), androidx.compose.material.icons.filled.Speed, androidx.compose.ui.graphics.Color(0xFF7C3AED)),
        MetricItem("Fillers", analysis.fillerWords.toString(), androidx.compose.material.icons.filled.HighlightOff, MaterialTheme.colorScheme.error)
    )
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Key Metrics",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                metrics.forEach { metric ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(metric.color.copy(alpha = 0.15f), androidx.compose.foundation.shape.CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = metric.icon,
                                contentDescription = "",
                                tint = metric.color,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        
                        Text(
                            text = metric.value,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        
                        Text(
                            text = metric.label,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

data class MetricItem(
    val label: String,
    val value: String,
    val icon: androidx.compose.material.icons.filled.Icon,
    val color: Color
)

@Composable
fun InsightsCard(insights: List<Insight>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Insights & Feedback",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(insights) { insight ->
                    InsightRow(insight = insight)
                }
            }
        }
    }
}

data class Insight(
    val title: String,
    val description: String,
    val type: InsightType
)

enum class InsightType { POSITIVE, SUGGESTION, WARNING }

@Composable
fun InsightRow(insight: Insight) {
    val (icon, color) = when (insight.type) {
        InsightType.POSITIVE -> androidx.compose.material.icons.filled.CheckCircle to MaterialTheme.colorScheme.success
        InsightType.SUGGESTION -> androidx.compose.material.icons.filled.Lightbulb to brandSecondary
        InsightType.WARNING -> androidx.compose.material.icons.filled.Warning to MaterialTheme.colorScheme.warning
    }
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(color.copy(alpha = 0.15f), androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "",
                tint = color,
                modifier = Modifier.size(18.dp)
            )
        }
        
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = insight.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = insight.description,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun TranscriptCard(transcript: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Transcript",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Tap to expand",
                    fontSize = 12.sp,
                    color = brandPrimary
                )
            }
            
            Text(
                text = transcript,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = androidx.compose.ui.text.TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ActionButtonsCard() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        androidx.compose.material3.OutlinedButton(
            onClick = { /* Share */ },
            modifier = Modifier.weight(1f).height(56.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = androidx.compose.material.icons.filled.Share,
                    contentDescription = "",
                    modifier = Modifier.size(20.dp).padding(end = 8.dp)
                )
                Text(text = "Share", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        
        androidx.compose.material3.FilledButton(
            onClick = { /* Practice again */ },
            modifier = Modifier.weight(1f).height(56.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = androidx.compose.material.icons.filled.Replay,
                    contentDescription = "",
                    modifier = Modifier.size(20.dp).padding(end = 8.dp)
                )
                Text(text = "Practice Again", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

data class AnalysisData(
    val overallScore: Int,
    val clarityScore: Int,
    val paceScore: Int,
    val fillerScore: Int,
    val vocabularyScore: Int,
    val confidenceScore: Int,
    val duration: Long,
    val wordCount: Int,
    val fillerWords: Int,
    val wpm: Int,
    val insights: List<Insight>,
    val transcript: String
)

fun formatDuration(millis: Long): String {
    val seconds = millis / 1000
    val minutes = seconds / 60
    val secs = seconds % 60
    return if (minutes > 0) "${minutes}m ${secs}s" else "${secs}s"
}