package com.thefutureyou.app.ui.screens.practice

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
import com.thefutureyou.app.ui.components.AnimatedCard
import com.thefutureyou.app.ui.components.BottomNavigationBar
import com.thefutureyou.app.ui.components.CommonComponents
import com.thefutureyou.app.ui.components.RecordingFab
import com.thefutureyou.app.ui.navigation.AppRoutes
import com.thefutureyou.app.ui.theme.brandPrimary
import com.thefutureyou.app.ui.theme.brandSecondary

@Composable
fun PracticeScreen(
    topicId: String,
    modifier: Modifier = Modifier,
    onStartRecording: (String) -> Unit
) {
    val viewModel = rememberCharacterViewModel()
    
    // Practice topics data
    val topics = listOf(
        PracticeTopic(
            id = "daily_reflection",
            title = "Daily Reflection",
            description = "Reflect on your day, share thoughts and feelings",
            icon = androidx.compose.material.icons.filled.EditNote,
            color = brandPrimary,
            estimatedTime = "3 min",
            difficulty = "Easy",
            unlocked = true
        ),
        PracticeTopic(
            id = "impromptu_speaking",
            title = "Impromptu Speaking",
            description = "Speak spontaneously on a random topic",
            icon = androidx.compose.material.icons.filled.FlashOn,
            color = brandSecondary,
            estimatedTime = "2 min",
            difficulty = "Medium",
            unlocked = true
        ),
        PracticeTopic(
            id = "storytelling",
            title = "Storytelling",
            description = "Tell a compelling story with structure",
            icon = androidx.compose.material.icons.filled.MenuBook,
            color = androidx.compose.ui.graphics.Color(0xFF7C3AED),
            estimatedTime = "5 min",
            difficulty = "Medium",
            unlocked = true
        ),
        PracticeTopic(
            id = "presentation_practice",
            title = "Presentation Practice",
            description = "Practice a structured presentation",
            icon = androidx.compose.material.icons.filled.PresentToAll,
            color = androidx.compose.ui.graphics.Color(0xFF059669),
            estimatedTime = "10 min",
            difficulty = "Hard",
            unlocked = false
        ),
        PracticeTopic(
            id = "interview_prep",
            title = "Interview Preparation",
            description = "Practice common interview questions",
            icon = androidx.compose.material.icons.filled.Badge,
            color = androidx.compose.ui.graphics.Color(0xFFDC2626),
            estimatedTime = "8 min",
            difficulty = "Hard",
            unlocked = false
        ),
        PracticeTopic(
            id = "free_form",
            title = "Free Form",
            description = "Record anything without constraints",
            icon = androidx.compose.material.icons.filled.Mic,
            color = MaterialTheme.colorScheme.primary,
            estimatedTime = "∞",
            difficulty = "Any",
            unlocked = true
        )
    )
    
    // Character encourages practice
    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.transitionTo(CharacterState.ENCOURAGING)
        androidx.compose.runtime.delay(3000)
        viewModel.transitionTo(CharacterState.IDLE)
    }
    
    Surface(
        modifier = modifier.fillMaxWidth().fillMaxHeight(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header with character
            PracticeHeader(
                viewModel = viewModel,
                selectedTopic = topics.find { it.id == topicId } ?: topics[0]
            )
            
            // Topic list
            TopicList(
                topics = topics,
                selectedTopicId = topicId,
                onTopicClick = { topic ->
                    onStartRecording(topic.id)
                }
            )
            
            // Bottom spacing
            androidx.compose.foundation.layout.Box(modifier = Modifier.height(100.dp))
        }
        
        // Bottom navigation
        BottomNavigationBar(navController = androidx.navigation.NavHostController(androidx.lifecycle.LifecycleOwner::getLifecycle))
    }
}

@Composable
fun PracticeHeader(
    viewModel: CharacterViewModel,
    selectedTopic: PracticeTopic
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
                size = CharacterSize.MEDIUM,
                viewModel = viewModel
            )
            
            // Topic info
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Choose Your Practice",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = androidx.compose.ui.text.TextAlign.Center
                )
                
                Text(
                    text = selectedTopic.description,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.TextAlign.Center
                )
                
                // Topic meta
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TopicMetaItem(
                        icon = androidx.compose.material.icons.filled.Schedule,
                        text = selectedTopic.estimatedTime
                    )
                    TopicMetaItem(
                        icon = androidx.compose.material.icons.filled.TrendingUp,
                        text = selectedTopic.difficulty
                    )
                }
            }
        }
    }
}

@Composable
fun TopicMetaItem(
    icon: androidx.compose.material.icons.filled.Icon,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = "",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun TopicList(
    topics: List<PracticeTopic>,
    selectedTopicId: String,
    onTopicClick: (PracticeTopic) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(topics) { topic ->
            TopicCard(
                topic = topic,
                isSelected = topic.id == selectedTopicId,
                onClick = { onTopicClick(topic) }
            )
        }
    }
}

data class PracticeTopic(
    val id: String,
    val title: String,
    val description: String,
    val icon: androidx.compose.material.icons.filled.Icon,
    val color: Color,
    val estimatedTime: String,
    val difficulty: String,
    val unlocked: Boolean
)

@Composable
fun TopicCard(
    topic: PracticeTopic,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (isSelected) topic.color else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = androidx.compose.animation.core.tween(200)
    )
    
    val backgroundColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (isSelected) topic.color.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
        animationSpec = androidx.compose.animation.core.tween(200)
    )
    
    AnimatedCard(
        onClick = if (topic.unlocked) onClick else null,
        enabled = topic.unlocked,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Icon container
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(topic.color.copy(alpha = 0.15f), androidx.compose.foundation.shape.RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = topic.icon,
                        contentDescription = "",
                        tint = topic.color,
                        modifier = Modifier.size(28.dp)
                    )
                }
                
                // Topic info
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = topic.title,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!topic.unlocked) {
                            androidx.compose.material3.Badge(
                                badgeContent = {
                                    Text(
                                        text = "Locked",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                },
                                colors = androidx.compose.material3.BadgeDefaults.badgeColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer
                                )
                            ) {}
                        }
                    }
                    
                    Text(
                        text = topic.description,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        TopicMetaItem(
                            icon = androidx.compose.material.icons.filled.Schedule,
                            text = topic.estimatedTime
                        )
                        TopicMetaItem(
                            icon = androidx.compose.material.icons.filled.TrendingUp,
                            text = topic.difficulty
                        )
                    }
                }
            }
            
            // Chevron
            Icon(
                imageVector = androidx.compose.material.icons.filled.ChevronRight,
                contentDescription = "",
                tint = if (isSelected) topic.color else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}