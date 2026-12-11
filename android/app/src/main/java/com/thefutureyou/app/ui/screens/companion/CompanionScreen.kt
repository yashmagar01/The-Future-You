package com.thefutureyou.app.ui.screens.companion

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
import androidx.compose.material3.TextFieldDefaults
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

@Composable
fun CompanionScreen(
    modifier: Modifier = Modifier
) {
    val viewModel = rememberCharacterViewModel()
    var messages by remember { mutableStateOf<List<ChatMessage>>(initialMessages) }
    var newMessage by remember { mutableStateOf("") }
    var isTyping by remember { mutableStateOf(false) }
    
    // Character is in companion mode
    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.transitionTo(CharacterState.IDLE)
    }
    
    Surface(
        modifier = modifier.fillMaxWidth().fillMaxHeight(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // Header with character
            CompanionHeader(viewModel = viewModel)
            
            // Chat messages
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                reverseLayout = true,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)
            ) {
                items(messages.reversed()) { message ->
                    ChatBubble(message = message)
                }
                
                // Typing indicator
                if (isTyping) {
                    item {
                        TypingIndicator()
                    }
                }
            }
            
            // Input area
            ChatInputArea(
                message = newMessage,
                onMessageChange = { newMessage = it },
                onSend = { sendMessage(it) }
            )
        }
        
        // Bottom navigation
        BottomNavigationBar(navController = androidx.navigation.NavHostController(androidx.lifecycle.LifecycleOwner::getLifecycle))
    }
    
    fun sendMessage(text: String) {
        if (text.trim().isEmpty()) return
        
        val userMessage = ChatMessage(
            id = "user_${System.currentTimeMillis()}",
            text = text,
            isUser = true,
            timestamp = System.currentTimeMillis()
        )
        
        messages = messages + userMessage
        newMessage = ""
        isTyping = true
        viewModel.transitionTo(CharacterState.THINKING)
        
        // Simulate AI response
        androidx.compose.runtime.LaunchedEffect(Unit) {
            androidx.compose.runtime.delay(1500 + kotlin.random.Random.nextInt(1000))
            
            val responses = listOf(
                "That's a great insight! Tell me more about how that made you feel.",
                "I hear you. What would you like to focus on next?",
                "Thanks for sharing that. Your self-awareness is impressive.",
                "Interesting perspective. Have you noticed any patterns with this?",
                "I'm here to listen. What's on your mind today?"
            )
            
            val aiMessage = ChatMessage(
                id = "ai_${System.currentTimeMillis()}",
                text = responses.random(),
                isUser = false,
                timestamp = System.currentTimeMillis()
            )
            
            messages = messages + aiMessage
            isTyping = false
            viewModel.transitionTo(CharacterState.ENCOURAGING)
            androidx.compose.runtime.delay(2000)
            viewModel.transitionTo(CharacterState.IDLE)
        }
    }
}

data class ChatMessage(
    val id: String,
    val text: String,
    val isUser: Boolean,
    val timestamp: Long
)

val initialMessages = listOf(
    ChatMessage(
        id = "welcome",
        text = "Hi! I'm your AI companion. I'm here to listen, support you, and help you grow. What's on your mind today?",
        isUser = false,
        timestamp = System.currentTimeMillis() - 10000
    )
)

@Composable
fun CompanionHeader(viewModel: CharacterViewModel) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .height(100.dp),
        color = MaterialTheme.colorScheme.surface,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CharacterComposable(
                    size = CharacterSize.SMALL,
                    viewModel = viewModel
                )
                
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "AI Companion",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Always here for you",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            // Status indicator
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(MaterialTheme.colorScheme.success, androidx.compose.foundation.shape.CircleShape)
            )
        }
    }
}

@Composable
fun ChatBubble(message: ChatMessage) {
    val alignStart = !message.isUser
    
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (alignStart) Arrangement.Start else Arrangement.End
    ) {
        if (alignStart) {
            // Avatar for AI
            Box(
                modifier = Modifier.size(32.dp),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.Text(
                    text = "🤖",
                    fontSize = 16.sp
                )
            }
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(8.dp))
        }
        
        Column(
            crossAxisAlignment = if (alignStart) Alignment.Start else Alignment.End
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .background(
                        if (message.isUser) brandPrimary else MaterialTheme.colorScheme.surfaceVariant,
                        androidx.compose.foundation.shape.RoundedCornerShape(
                            topStart = 20.dp,
                            topEnd = 20.dp,
                            bottomStart = if (alignStart) 4.dp else 20.dp,
                            bottomEnd = if (alignStart) 20.dp else 4.dp
                        )
                    )
            ) {
                Text(
                    text = message.text,
                    fontSize = 15.sp,
                    color = if (message.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            Text(
                text = formatTime(message.timestamp),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = 4.dp, start = if (alignStart) 40.dp else 0.dp, end = if (alignStart) 0.dp else 40.dp)
            )
        }
        
        if (!alignStart) {
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier.size(32.dp),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.Text(
                    text = "👤",
                    fontSize = 16.sp
                )
            }
        }
    }
}

@Composable
fun TypingIndicator() {
    val scale1 by animateFloatAsState(
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(600, delayMillis = 0, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        )
    )
    val scale2 by animateFloatAsState(
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(600, delayMillis = 200, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        )
    )
    val scale3 by animateFloatAsState(
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(600, delayMillis = 400, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        )
    )
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 40.dp, top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(scale1, scale2, scale3).forEach { scale ->
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), androidx.compose.foundation.shape.CircleShape)
            )
        }
    }
}

@Composable
fun ChatInputArea(
    message: String,
    onMessageChange: (String) -> Unit,
    onSend: (String) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        color = MaterialTheme.colorScheme.surface,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.material3.TextField(
                value = message,
                onValueChange = onMessageChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text(text = "Type a message...", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)) },
                singleLine = true,
                colors = TextFieldDefaults.textFieldColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
            )
            
            IconButton(
                onClick = { if (message.isNotBlank()) onSend(message) },
                enabled = message.isNotBlank(),
                modifier = Modifier.size(48.dp),
                colors = androidx.compose.material3.IconButtonDefaults.iconButtonColors(
                    containerColor = if (message.isNotBlank()) brandPrimary else MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Icon(
                    imageVector = androidx.compose.material.icons.filled.Send,
                    contentDescription = "Send",
                    tint = if (message.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

fun formatTime(timestamp: Long): String {
    val diff = System.currentTimeMillis() - timestamp
    val minutes = diff / (1000 * 60)
    val hours = minutes / 60
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> "${hours}h ago"
        else -> "${hours / 24}d ago"
    }
}