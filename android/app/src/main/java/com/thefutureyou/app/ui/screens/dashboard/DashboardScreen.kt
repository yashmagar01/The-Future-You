package com.thefutureyou.app.ui.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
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
import com.thefutureyou.app.R
import com.thefutureyou.app.character.CharacterComposable
import com.thefutureyou.app.character.CharacterSize
import com.thefutureyou.app.character.CharacterState
import com.thefutureyou.app.character.CharacterViewModel
import com.thefutureyou.app.character.rememberCharacterViewModel
import com.thefutureyou.app.ui.components.AnimatedCard
import com.thefutureyou.app.ui.components.BottomNavigationBar
import com.thefutureyou.app.ui.components.ProgressRing
import com.thefutureyou.app.ui.components.RecordingFab
import com.thefutureyou.app.ui.components.StreakIndicator
import com.thefutureyou.app.ui.components.StreakSize
import com.thefutureyou.app.ui.navigation.AppRoutes
import com.thefutureyou.app.ui.theme.brandPrimary
import com.thefutureyou.app.ui.theme.brandSecondary

@Composable
fun DashboardScreen(
    navController: androidx.navigation.NavHostController,
    modifier: Modifier = Modifier,
    onNavigateToPractice: (String) -> Unit
) {
    val viewModel = rememberCharacterViewModel()
    val scrollState = rememberLazyListState()
    
    // Mock data - replace with actual ViewModel data
    val streakDays = 7
    val todayProgress = 0.65f
    val weeklyGoal = 0.8f
    val currentLevel = 3
    val totalXp = 1250
    val xpForNextLevel = 2000
    
    // Character responds to scroll
    androidx.compose.runtime.LaunchedEffect(scrollState.firstVisibleItemIndex) {
        val index = scrollState.firstVisibleItemIndex
        if (index == 0) {
            viewModel.transitionTo(CharacterState.IDLE)
        } else if (index < 3) {
            viewModel.transitionTo(CharacterState.ENCOURAGING)
        }
    }
    
    Surface(
        modifier = modifier.fillMaxWidth().fillMaxHeight(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top section with character and greeting
            DashboardHeader(
                viewModel = viewModel,
                streakDays = streakDays,
                userName = "Alex"
            )
            
            // Today's progress ring
            TodayProgressCard(
                progress = todayProgress,
                label = "Today's Practice",
                onClick = { onNavigateToPractice("daily_reflection") }
            )
            
            // Quick stats row
            QuickStatsRow(
                currentLevel = currentLevel,
                totalXp = totalXp,
                xpForNextLevel = xpForNextLevel,
                streakDays = streakDays
            )
            
            // Practice suggestions
            PracticeSuggestionsSection(onNavigateToPractice = onNavigateToPractice)
            
            // Recent activity
            RecentActivitySection()
            
            // Bottom spacing for FAB
            androidx.compose.foundation.layout.Box(modifier = Modifier.height(100.dp))
        }
        
        // Floating recording button
        RecordingFab(
            onClick = { onNavigateToPractice("free_form") },
            modifier = Modifier.align(Alignment.BottomEnd)
        )
        
        // Bottom navigation
        BottomNavigationBar(navController = navController)
    }
}

@Composable
fun DashboardHeader(
    viewModel: CharacterViewModel,
    streakDays: Int,
    userName: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Character
            CharacterComposable(
                size = CharacterSize.LARGE,
                viewModel = viewModel
            )
            
            // Greeting and streak
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Good morning, $userName! 👋",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = androidx.compose.ui.text.TextAlign.Center
                )
                
                Text(
                    text = "Ready to grow your voice today?",
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.TextAlign.Center
                )
                
                // Streak indicator
                StreakIndicator(
                    streakDays = streakDays,
                    size = StreakSize.LARGE
                )
            }
        }
    }
}

@Composable
fun TodayProgressCard(
    progress: Float,
    label: String,
    onClick: () -> Unit
) {
    AnimatedCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        Box(
            modifier = Modifier.padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProgressRing(
                        progress = progress,
                        size = 100.dp,
                        strokeWidth = 8.dp,
                        label = "${(progress * 100).roundToInt()}%"
                    )
                    
                    Text(
                        text = label,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    
                    Text(
                        text = "Tap to continue",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun QuickStatsRow(
    currentLevel: Int,
    totalXp: Long,
    xpForNextLevel: Long,
    streakDays: Int
) {
    val stats = listOf(
        StatData("Level", "$currentLevel", androidx.compose.material.icons.filled.Star, brandSecondary),
        StatData("XP", totalXp.toString(), androidx.compose.material.icons.filled.TrendingUp, brandPrimary),
        StatData("Progress", "${((totalXp.toFloat() / xpForNextLevel) * 100).roundToInt()}%", androidx.compose.material.icons.filled.ProgressActivity, androidx.compose.ui.graphics.Color(0xFF7C3AED)),
        StatData("Streak", "${streakDays}d", androidx.compose.material.icons.filled.LocalFireDepartment, MaterialTheme.colorScheme.warning)
    )
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        stats.forEach { stat ->
            AnimatedCard(
                modifier = Modifier
                    .weight(1f)
                    .height(80.dp)
                    .padding(horizontal = 4.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = stat.icon,
                        contentDescription = "",
                        tint = stat.color,
                        modifier = Modifier.size(24.dp)
                    )
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stat.value,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stat.label,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

data class StatData(
    val label: String,
    val value: String,
    val icon: androidx.compose.material.icons.filled.Icon,
    val color: Color
)

@Composable
fun PracticeSuggestionsSection(onNavigateToPractice: (String) -> Unit) {
    val suggestions = listOf(
        PracticeSuggestion(
            id = "daily_reflection",
            title = "Daily Reflection",
            description = "Share your thoughts on today",
            icon = androidx.compose.material.icons.filled.EditNote,
            color = brandPrimary,
            duration = "3 min"
        ),
        PracticeSuggestion(
            id = "impromptu_speaking",
            title = "Impromptu Speaking",
            description = "Think on your feet",
            icon = androidx.compose.material.icons.filled.FlashOn,
            color = brandSecondary,
            duration = "2 min"
        ),
        PracticeSuggestion(
            id = "storytelling",
            title = "Storytelling",
            description = "Craft a compelling narrative",
            icon = androidx.compose.material.icons.filled.MenuBook,
            color = androidx.compose.ui.graphics.Color(0xFF7C3AED),
            duration = "5 min"
        ),
        PracticeSuggestion(
            id = "free_form",
            title = "Free Form",
            description = "Practice anything you want",
            icon = androidx.compose.material.icons.filled.Mic,
            color = MaterialTheme.colorScheme.primary,
            duration = "∞"
        )
    )
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Suggested for you",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "See all →",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = brandPrimary
            )
        }
        
        androidx.compose.foundation.lazy.LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp)
        ) {
            items(suggestions) { suggestion ->
                PracticeSuggestionCard(
                    suggestion = suggestion,
                    onClick = { onNavigateToPractice(suggestion.id) }
                )
            }
        }
    }
}

data class PracticeSuggestion(
    val id: String,
    val title: String,
    val description: String,
    val icon: androidx.compose.material.icons.filled.Icon,
    val color: Color,
    val duration: String
)

@Composable
fun PracticeSuggestionCard(
    suggestion: PracticeSuggestion,
    onClick: () -> Unit
) {
    AnimatedCard(
        onClick = onClick,
        modifier = Modifier
            .width(160.dp)
            .height(140.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(suggestion.color.copy(alpha = 0.15f), androidx.compose.foundation.shape.CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = suggestion.icon,
                        contentDescription = "",
                        tint = suggestion.color,
                        modifier = Modifier.size(24.dp)
                    )
                }
                
                Text(
                    text = suggestion.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = androidx.compose.ui.text.TextAlign.Center,
                    maxLines = 1
                )
                
                Text(
                    text = suggestion.description,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.TextAlign.Center,
                    maxLines = 2
                )
                
                Text(
                    text = suggestion.duration,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = suggestion.color
                )
            }
        }
    }
}

@Composable
fun RecentActivitySection() {
    val activities = listOf(
        ActivityItem("Daily Reflection", "Completed · 85% score", "2h ago", true),
        ActivityItem("Impromptu Speaking", "Completed · 78% score", "Yesterday", true),
        ActivityItem("Storytelling", "In progress", "3 days ago", false),
        ActivityItem("Weekly Review", "Not started", "This week", false)
    )
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent Activity",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(activities) { activity ->
                ActivityCard(activity = activity)
            }
        }
    }
}

data class ActivityItem(
    val title: String,
    val subtitle: String,
    val time: String,
    val completed: Boolean
)

@Composable
fun ActivityCard(activity: ActivityItem) {
    AnimatedCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = activity.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = activity.subtitle,
                    fontSize = 13.sp,
                    color = if (activity.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = activity.time,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (activity.completed) {
                    Icon(
                        imageVector = androidx.compose.material.icons.filled.CheckCircle,
                        contentDescription = "Completed",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}