package com.thefutureyou.app.ui.screens.progress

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
import com.thefutureyou.app.ui.components.StreakIndicator
import com.thefutureyou.app.ui.components.StreakSize
import com.thefutureyou.app.ui.theme.brandPrimary
import com.thefutureyou.app.ui.theme.brandSecondary

@Composable
fun ProgressScreen(
    modifier: Modifier = Modifier
) {
    val viewModel = rememberCharacterViewModel()
    
    // Mock progress data
    val progressData = ProgressData(
        currentLevel = 3,
        currentXp = 1250,
        xpForNextLevel = 2000,
        totalXp = 5200,
        streakDays = 12,
        longestStreak = 21,
        weeklyGoalProgress = 0.65f,
        monthlySessions = 18,
        totalPracticeTime = 320, // minutes
        averageScore = 78,
        badges = listOf(
            Badge("First Steps", "Completed your first practice", "🎯", true),
            Badge("Week Warrior", "7-day streak", "🔥", true),
            Badge("Fluent Speaker", "Average score 80+", "🗣️", false),
            Badge("Consistency King", "30-day streak", "👑", false),
            Badge("Vocabulary Master", "Learn 500 words", "📚", false),
            Badge("Confidence Champion", "Score 90+ on any topic", "🏆", false)
        ),
        recentSessions = listOf(
            SessionSummary("Daily Reflection", 85, "2h ago"),
            SessionSummary("Impromptu Speaking", 78, "Yesterday"),
            SessionSummary("Storytelling", 82, "2 days ago"),
            SessionSummary("Daily Reflection", 90, "3 days ago"),
            SessionSummary("Free Form", 75, "5 days ago")
        )
    )
    
    // Character encourages progress
    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.transitionTo(CharacterState.HAPPY)
        androidx.compose.runtime.delay(3000)
        viewModel.transitionTo(CharacterState.IDLE)
    }
    
    Surface(
        modifier = modifier.fillMaxWidth().fillMaxHeight(),
        color = MaterialTheme.colorScheme.background
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 16.dp)
        ) {
            // Level & XP header
            item {
                LevelXpHeader(
                    viewModel = viewModel,
                    progressData = progressData
                )
            }
            
            // Streak & Stats
            item {
                StreakStatsCard(progressData = progressData)
            }
            
            // Weekly goal
            item {
                WeeklyGoalCard(progress = progressData.weeklyGoalProgress)
            }
            
            // Badges
            item {
                BadgesCard(badges = progressData.badges)
            }
            
            // Recent sessions
            item {
                RecentSessionsCard(sessions = progressData.recentSessions)
            }
        }
        
        // Bottom navigation
        BottomNavigationBar(navController = androidx.navigation.NavHostController(androidx.lifecycle.LifecycleOwner::getLifecycle))
    }
}

data class ProgressData(
    val currentLevel: Int,
    val currentXp: Int,
    val xpForNextLevel: Int,
    val totalXp: Int,
    val streakDays: Int,
    val longestStreak: Int,
    val weeklyGoalProgress: Float,
    val monthlySessions: Int,
    val totalPracticeTime: Int,
    val averageScore: Int,
    val badges: List<Badge>,
    val recentSessions: List<SessionSummary>
)

data class Badge(
    val name: String,
    val description: String,
    val emoji: String,
    val earned: Boolean
)

data class SessionSummary(
    val topic: String,
    val score: Int,
    val timeAgo: String
)

@Composable
fun LevelXpHeader(
    viewModel: CharacterViewModel,
    progressData: ProgressData
) {
    val levelProgress = progressData.currentXp.toFloat() / progressData.xpForNextLevel
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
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
            
            // Level and XP
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Level ${progressData.currentLevel}",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.material3.Text(
                            text = getLevelTitle(progressData.currentLevel),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = brandSecondary
                        )
                    }
                }
                
                // XP Progress ring
                ProgressRing(
                    progress = levelProgress,
                    size = 120.dp,
                    strokeWidth = 8.dp,
                    label = "${progressData.currentXp}/${progressData.xpForNextLevel} XP",
                    progressColor = brandPrimary
                )
                
                Text(
                    text = "Total XP: ${progressData.totalXp}",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

fun getLevelTitle(level: Int): String = when {
    level >= 10 -> "Master Orator"
    level >= 7 -> "Confident Speaker"
    level >= 5 -> "Articulate Communicator"
    level >= 3 -> "Growing Voice"
    else -> "Beginning Journey"
}

@Composable
fun StreakStatsCard(progressData: ProgressData) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Your Streak",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                // Current streak
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StreakIndicator(
                        streakDays = progressData.streakDays,
                        size = StreakSize.LARGE
                    )
                    
                    Text(
                        text = "Current Streak",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
                    Text(
                        text = "${progressData.streakDays} days",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.warning
                    )
                }
                
                // Divider
                androidx.compose.ui.graphics.Canvas(modifier = Modifier.width(1.dp).height(60.dp)) {
                    drawLine(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        start = androidx.compose.ui.unit.Offset(0.5f.dp.toPx(), 0f),
                        end = androidx.compose.ui.unit.Offset(0.5f.dp.toPx(), 60.dp.toPx()),
                        strokeWidth = 1.dp
                    )
                }
                
                // Longest streak
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(MaterialTheme.colorScheme.warning.copy(alpha = 0.15f), androidx.compose.foundation.shape.CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = androidx.compose.material.icons.filled.EmojiEvents,
                            contentDescription = "",
                            tint = MaterialTheme.colorScheme.warning,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    
                    Text(
                        text = "Longest Streak",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
                    Text(
                        text = "${progressData.longestStreak} days",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.warning
                    )
                }
            }
        }
    }
}

@Composable
fun WeeklyGoalCard(progress: Float) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Weekly Goal",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${(progress * 100).roundToInt()}%",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = brandPrimary
                )
            }
            
            androidx.compose.material3.LinearProgressIndicator(
                progress = progress,
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = brandPrimary,
                trackColor = brandPrimary.copy(alpha = 0.2f),
                cornerRadius = 4.dp
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatItem("Sessions", "4/7", androidx.compose.material.icons.filled.Event)
                StatItem("Minutes", "45/100", androidx.compose.material.icons.filled.Timer)
                StatItem("Avg Score", "82%", androidx.compose.material.icons.filled.Star)
            }
        }
    }
}

@Composable
fun StatItem(label: String, value: String, icon: androidx.compose.material.icons.filled.Icon) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(brandPrimary.copy(alpha = 0.1f), androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "",
                tint = brandPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun BadgesCard(badges: List<Badge>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Achievements",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${badges.count { it.earned }}/${badges.size}",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp)
            ) {
                items(badges) { badge ->
                    BadgeItem(badge = badge)
                }
            }
        }
    }
}

@Composable
fun BadgeItem(badge: Badge) {
    val scale by animateFloatAsState(
        targetValue = if (badge.earned) 1f else 0.9f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 200f)
    )
    
    val opacity by animateFloatAsState(
        targetValue = if (badge.earned) 1f else 0.5f,
        animationSpec = tween(300)
    )
    
    Box(
        modifier = Modifier
            .width(100.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = opacity
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .background(
                        if (badge.earned) brandPrimary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant,
                        androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
                    )
                    .border(
                        if (badge.earned) 2.dp else 1.dp,
                        if (badge.earned) brandPrimary else MaterialTheme.colorScheme.outlineVariant,
                        androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.Text(
                    text = badge.emoji,
                    fontSize = 28.sp
                )
            }
            
            Text(
                text = badge.name,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (badge.earned) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                textAlign = androidx.compose.ui.text.TextAlign.Center,
                maxLines = 1
            )
            
            Text(
                text = badge.description,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                textAlign = androidx.compose.ui.text.TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

@Composable
fun RecentSessionsCard(sessions: List<SessionSummary>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Recent Sessions",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            androidx.compose.foundation.lazy.LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sessions) { session ->
                    SessionRow(session = session)
                }
            }
        }
    }
}

@Composable
fun SessionRow(session: SessionSummary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = session.topic,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = session.timeAgo,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        
        // Score badge
        Box(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .background(
                    when {
                        session.score >= 85 -> MaterialTheme.colorScheme.success.copy(alpha = 0.15f)
                        session.score >= 70 -> brandPrimary.copy(alpha = 0.15f)
                        session.score >= 50 -> brandSecondary.copy(alpha = 0.15f)
                        else -> MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                    },
                    androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                )
        ) {
            Text(
                text = "${session.score}%",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    session.score >= 85 -> MaterialTheme.colorScheme.success
                    session.score >= 70 -> brandPrimary
                    session.score >= 50 -> brandSecondary
                    else -> MaterialTheme.colorScheme.error
                }
            )
        }
    }
}