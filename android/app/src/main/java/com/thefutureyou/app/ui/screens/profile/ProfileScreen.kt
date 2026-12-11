package com.thefutureyou.app.ui.screens.profile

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
fun ProfileScreen(
    modifier: Modifier = Modifier
) {
    val viewModel = rememberCharacterViewModel()
    
    // Mock user data
    val user = UserProfile(
        name = "Alex Morgan",
        email = "alex@example.com",
        avatarUrl = null,
        joinDate = "January 2024",
        currentLevel = 3,
        totalXp = 5200,
        streakDays = 12,
        longestStreak = 21,
        totalSessions = 47,
        totalPracticeTime = 320, // minutes
        averageScore = 78,
        favoriteTopic = "Daily Reflection"
    )
    
    // Character waves hello
    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.transitionTo(CharacterState.HAPPY)
        androidx.compose.runtime.delay(2000)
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
            // Profile header
            item {
                ProfileHeader(
                    viewModel = viewModel,
                    user = user
                )
            }
            
            // Stats overview
            item {
                ProfileStatsCard(user = user)
            }
            
            // Achievements
            item {
                ProfileAchievementsCard()
            }
            
            // Settings shortcuts
            item {
                ProfileSettingsShortcuts()
            }
            
            // Account actions
            item {
                AccountActionsCard()
            }
        }
        
        // Bottom navigation
        BottomNavigationBar(navController = androidx.navigation.NavHostController(androidx.lifecycle.LifecycleOwner::getLifecycle))
    }
}

data class UserProfile(
    val name: String,
    val email: String,
    val avatarUrl: String?,
    val joinDate: String,
    val currentLevel: Int,
    val totalXp: Int,
    val streakDays: Int,
    val longestStreak: Int,
    val totalSessions: Int,
    val totalPracticeTime: Int,
    val averageScore: Int,
    val favoriteTopic: String
)

@Composable
fun ProfileHeader(
    viewModel: CharacterViewModel,
    user: UserProfile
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
            // Character + Avatar
            Box(
                modifier = Modifier.size(140.dp),
                contentAlignment = Alignment.Center
            ) {
                CharacterComposable(
                    size = CharacterSize.XLARGE,
                    viewModel = viewModel
                )
                
                // Level badge overlay
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = -16.dp, y = -16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(40.dp)
                            .background(brandPrimary, androidx.compose.foundation.shape.CircleShape)
                            .border(4.dp, MaterialTheme.colorScheme.background, androidx.compose.foundation.shape.CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${user.currentLevel}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
            
            // User info
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = user.name,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                
                Text(
                    text = user.email,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                Text(
                    text = "Member since ${user.joinDate}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
fun ProfileStatsCard(user: UserProfile) {
    val stats = listOf(
        ProfileStat("Total XP", user.totalXp.toString(), androidx.compose.material.icons.filled.Star, brandSecondary),
        ProfileStat("Sessions", user.totalSessions.toString(), androidx.compose.material.icons.filled.Videocam, brandPrimary),
        ProfileStat("Practice Time", "${user.totalPracticeTime} min", androidx.compose.material.icons.filled.Timer, androidx.compose.ui.graphics.Color(0xFF7C3AED)),
        ProfileStat("Avg Score", "${user.averageScore}%", androidx.compose.material.icons.filled.TrendingUp, MaterialTheme.colorScheme.success)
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
                text = "Overview",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                stats.forEach { stat ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(stat.color.copy(alpha = 0.15f), androidx.compose.foundation.shape.CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = stat.icon,
                                contentDescription = "",
                                tint = stat.color,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        
                        Text(
                            text = stat.value,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        
                        Text(
                            text = stat.label,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

data class ProfileStat(
    val label: String,
    val value: String,
    val icon: androidx.compose.material.icons.filled.Icon,
    val color: Color
)

@Composable
fun ProfileAchievementsCard() {
    val achievements = listOf(
        Achievement("First Steps", "Completed first session", "🎯", true, "Jan 15"),
        Achievement("Week Warrior", "7-day streak", "🔥", true, "Jan 22"),
        Achievement("Early Bird", "5 AM practice", "🌅", false, null),
        Achievement("Night Owl", "11 PM practice", "🦉", false, null),
        Achievement("Consistency King", "30-day streak", "👑", false, null)
    )
    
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
                    text = "Achievements",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${achievements.count { it.earned }}/${achievements.size}",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            androidx.compose.foundation.lazy.LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(achievements) { achievement ->
                    AchievementRow(achievement = achievement)
                }
            }
        }
    }
}

data class Achievement(
    val name: String,
    val description: String,
    val emoji: String,
    val earned: Boolean,
    val dateEarned: String?
)

@Composable
fun AchievementRow(achievement: Achievement) {
    val opacity = if (achievement.earned) 1f else 0.4f
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .graphicsLayer { alpha = opacity },
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(
                    if (achievement.earned) brandPrimary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant,
                    androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
                )
                .border(
                    if (achievement.earned) 2.dp else 1.dp,
                    if (achievement.earned) brandPrimary else MaterialTheme.colorScheme.outlineVariant,
                    androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.material3.Text(
                text = achievement.emoji,
                fontSize = 24.sp
            )
        }
        
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = achievement.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = opacity)
            )
            Text(
                text = achievement.description,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = opacity)
            )
        }
        
        if (achievement.earned) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = androidx.compose.material.icons.filled.CheckCircle,
                    contentDescription = "Earned",
                    tint = MaterialTheme.colorScheme.success,
                    modifier = Modifier.size(20.dp)
                )
                achievement.dateEarned?.let {
                    Text(
                        text = it,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        } else {
            Icon(
                imageVector = androidx.compose.material.icons.filled.Lock,
                contentDescription = "Locked",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun ProfileSettingsShortcuts() {
    val shortcuts = listOf(
        SettingsShortcut("Notifications", "Manage reminders", androidx.compose.material.icons.filled.Notifications, "notifications"),
        SettingsShortcut("Sound & Haptics", "Audio feedback", androidx.compose.material.icons.filled.VolumeUp, "sound"),
        SettingsShortcut("Appearance", "Theme & display", androidx.compose.material.icons.filled.Palette, "appearance"),
        SettingsShortcut("Privacy", "Data & security", androidx.compose.material.icons.filled.Shield, "privacy"),
        SettingsShortcut("Help & Support", "Get help", androidx.compose.material.icons.filled.Help, "help")
    )
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Settings",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(shortcuts) { shortcut ->
                    SettingsShortcutRow(shortcut = shortcut)
                }
            }
        }
    }
}

data class SettingsShortcut(
    val title: String,
    val subtitle: String,
    val icon: androidx.compose.material.icons.filled.Icon,
    val route: String
)

@Composable
fun SettingsShortcutRow(shortcut: SettingsShortcut) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(brandPrimary.copy(alpha = 0.1f), androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = shortcut.icon,
                    contentDescription = "",
                    tint = brandPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = shortcut.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = shortcut.subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        
        Icon(
            imageVector = androidx.compose.material.icons.filled.ChevronRight,
            contentDescription = "",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
fun AccountActionsCard() {
    val actions = listOf(
        AccountAction("Edit Profile", "Update your information", androidx.compose.material.icons.filled.Edit, false),
        AccountAction("Export Data", "Download your data", androidx.compose.material.icons.filed.Download, false),
        AccountAction("Delete Account", "Permanently delete", androidx.compose.material.icons.filled.Delete, true)
    )
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Account",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(actions) { action ->
                    AccountActionRow(action = action)
                }
            }
        }
    }
}

data class AccountAction(
    val title: String,
    val subtitle: String,
    val icon: androidx.compose.material.icons.filled.Icon,
    val isDestructive: Boolean
)

@Composable
fun AccountActionRow(action: AccountAction) {
    val textColor = if (action.isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val iconColor = if (action.isDestructive) MaterialTheme.colorScheme.error else brandPrimary
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(iconColor.copy(alpha = 0.1f), androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = "",
                    tint = iconColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = action.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = textColor
                )
                Text(
                    text = action.subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        
        Icon(
            imageVector = androidx.compose.material.icons.filled.ChevronRight,
            contentDescription = "",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
    }
}