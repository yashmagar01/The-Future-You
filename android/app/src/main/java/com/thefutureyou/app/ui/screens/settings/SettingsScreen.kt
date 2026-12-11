package com.thefutureyou.app.ui.screens.settings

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
import androidx.compose.material3.Switch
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
import com.thefutureyou.app.ui.components.BottomNavigationBar
import com.thefutureyou.app.ui.theme.brandPrimary

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier
) {
    var soundEnabled by remember { mutableStateOf(true) }
    var soundVolume by remember { mutableStateOf(0.7f) }
    var hapticsEnabled by remember { mutableStateOf(true) }
    var themeMode by remember { mutableStateOf(0) } // 0=system, 1=light, 2=dark
    var practiceReminders by remember { mutableStateOf(true) }
    var reminderTime by remember { mutableStateOf("19:00") }
    var dataUsage by remember { mutableStateOf(false) }
    var analyticsEnabled by remember { mutableStateOf(true) }
    var autoBackup by remember { mutableStateOf(true) }
    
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
            // App Preferences
            item {
                SettingsSection(
                    title = "App Preferences",
                    icon = androidx.compose.material.icons.filled.Tune,
                    items = listOf(
                        SettingsItem.Toggle(
                            title = "Sound Effects",
                            subtitle = "Play sounds for interactions and feedback",
                            icon = androidx.compose.material.icons.filled.VolumeUp,
                            value = soundEnabled,
                            onChange = { soundEnabled = it }
                        ),
                        SettingsItem.Slider(
                            title = "Sound Volume",
                            subtitle = "Adjust master volume",
                            icon = androidx.compose.material.icons.filled.VolumeDown,
                            value = soundVolume,
                            onChange = { soundVolume = it },
                            enabled = soundEnabled
                        ),
                        SettingsItem.Toggle(
                            title = "Haptic Feedback",
                            subtitle = "Vibration for button presses and events",
                            icon = androidx.compose.material.icons.filled.Vibration,
                            value = hapticsEnabled,
                            onChange = { hapticsEnabled = it }
                        ),
                        SettingsItem.Select(
                            title = "Theme",
                            subtitle = "Choose light, dark, or system default",
                            icon = androidx.compose.material.icons.filled.DarkMode,
                            options = listOf("System Default", "Light", "Dark"),
                            selectedIndex = themeMode,
                            onChange = { themeMode = it }
                        )
                    )
                )
            }
            
            // Practice Settings
            item {
                SettingsSection(
                    title = "Practice",
                    icon = androidx.compose.material.icons.filled.Schedule,
                    items = listOf(
                        SettingsItem.Toggle(
                            title = "Daily Reminders",
                            subtitle = "Get notified to practice each day",
                            icon = androidx.compose.material.icons.filled.NotificationsActive,
                            value = practiceReminders,
                            onChange = { practiceReminders = it }
                        ),
                        SettingsItem.TimePicker(
                            title = "Reminder Time",
                            subtitle = "When to send daily reminder",
                            icon = androidx.compose.material.icons.filled.AccessTime,
                            value = reminderTime,
                            onChange = { reminderTime = it },
                            enabled = practiceReminders
                        ),
                        SettingsItem.Toggle(
                            title = "Auto-save Recordings",
                            subtitle = "Automatically save practice recordings",
                            icon = androidx.compose.material.icons.filled.Save,
                            value = true,
                            onChange = { }
                        ),
                        SettingsItem.Toggle(
                            title = "Show Tips",
                            subtitle = "Display helpful tips during practice",
                            icon = androidx.compose.material.icons.filled.Lightbulb,
                            value = true,
                            onChange = { }
                        )
                    )
                )
            }
            
            // Privacy & Data
            item {
                SettingsSection(
                    title = "Privacy & Data",
                    icon = androidx.compose.material.icons.filled.Shield,
                    items = listOf(
                        SettingsItem.Toggle(
                            title = "Analytics",
                            subtitle = "Help improve the app with anonymous usage data",
                            icon = androidx.compose.material.icons.filed.Analytics,
                            value = analyticsEnabled,
                            onChange = { analyticsEnabled = it }
                        ),
                        SettingsItem.Toggle(
                            title = "Auto Backup",
                            subtitle = "Automatically backup progress to cloud",
                            icon = androidx.compose.material.icons.filed.CloudUpload,
                            value = autoBackup,
                            onChange = { autoBackup = it }
                        ),
                        SettingsItem.Action(
                            title = "Export My Data",
                            subtitle = "Download a copy of all your data",
                            icon = androidx.compose.material.icons.filed.Download,
                            isDestructive = false,
                            onClick = { /* Export data */ }
                        ),
                        SettingsItem.Action(
                            title = "Delete Account",
                            subtitle = "Permanently delete your account and data",
                            icon = androidx.compose.material.icons.filled.DeleteForever,
                            isDestructive = true,
                            onClick = { /* Show delete confirmation */ }
                        )
                    )
                )
            )
            
            // About
            item {
                SettingsSection(
                    title = "About",
                    icon = androidx.compose.material.icons.filled.Info,
                    items = listOf(
                        SettingsItem.Info(
                            title = "Version",
                            subtitle = "1.0.0",
                            icon = androidx.compose.material.icons.filled.Build
                        ),
                        SettingsItem.Action(
                            title = "Terms of Service",
                            subtitle = "Read our terms and conditions",
                            icon = androidx.compose.material.icons.filed.Description,
                            isDestructive = false,
                            onClick = { /* Open ToS */ }
                        ),
                        SettingsItem.Action(
                            title = "Privacy Policy",
                            subtitle = "How we protect your data",
                            icon = androidx.compose.material.icons.filed.PrivacyTip,
                            isDestructive = false,
                            onClick = { /* Open Privacy Policy */ }
                        ),
                        SettingsItem.Action(
                            title = "Open Source Licenses",
                            subtitle = "Third-party licenses used in this app",
                            icon = androidx.compose.material.icons.filed.Code,
                            isDestructive = false,
                            onClick = { /* Open licenses */ }
                        ),
                        SettingsItem.Action(
                            title = "Contact Support",
                            subtitle = "Get help or send feedback",
                            icon = androidx.compose.material.icons.filed.Help,
                            isDestructive = false,
                            onClick = { /* Open support */ }
                        )
                    )
                )
            }
        }
        
        // Bottom navigation
        BottomNavigationBar(navController = androidx.navigation.NavHostController(androidx.lifecycle.LifecycleOwner::getLifecycle))
    }
}

sealed interface SettingsItem {
    data class Toggle(
        val title: String,
        val subtitle: String,
        val icon: androidx.compose.material.icons.filled.Icon,
        val value: Boolean,
        val onChange: (Boolean) -> Unit
    ) : SettingsItem
    
    data class Slider(
        val title: String,
        val subtitle: String,
        val icon: androidx.compose.material.icons.filled.Icon,
        val value: Float,
        val onChange: (Float) -> Unit,
        val enabled: Boolean = true
    ) : SettingsItem
    
    data class Select(
        val title: String,
        val subtitle: String,
        val icon: androidx.compose.material.icons.filled.Icon,
        val options: List<String>,
        val selectedIndex: Int,
        val onChange: (Int) -> Unit
    ) : SettingsItem
    
    data class TimePicker(
        val title: String,
        val subtitle: String,
        val icon: androidx.compose.material.icons.filled.Icon,
        val value: String,
        val onChange: (String) -> Unit,
        val enabled: Boolean = true
    ) : SettingsItem
    
    data class Action(
        val title: String,
        val subtitle: String,
        val icon: androidx.compose.material.icons.filled.Icon,
        val isDestructive: Boolean,
        val onClick: () -> Unit
    ) : SettingsItem
    
    data class Info(
        val title: String,
        val subtitle: String,
        val icon: androidx.compose.material.icons.filled.Icon
    ) : SettingsItem
}

@Composable
fun SettingsSection(
    title: String,
    icon: androidx.compose.material.icons.filled.Icon,
    items: List<SettingsItem>
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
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
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items) { item ->
                    SettingsItemRow(item = item)
                }
            }
        }
    }
}

@Composable
fun SettingsItemRow(item: SettingsItem) {
    when (item) {
        is SettingsItem.Toggle -> {
            val enabled by animateFloatAsState(
                targetValue = if (item.value) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 300f)
            )
            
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
                            imageVector = item.icon,
                            contentDescription = "",
                            tint = brandPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = item.subtitle,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                
                Switch(
                    checked = item.value,
                    onCheckedChange = item.onChange,
                    colors = androidx.compose.material3.SwitchDefaults.colors(
                        checkedThumbColor = brandPrimary,
                        checkedTrackColor = brandPrimary.copy(alpha = 0.5f)
                    )
                )
            }
        }
        
        is SettingsItem.Slider -> {
            val alpha = if (item.enabled) 1f else 0.5f
            
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .graphicsLayer { alpha = alpha },
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                                imageVector = item.icon,
                                contentDescription = "",
                                tint = brandPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = item.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
                            )
                            Text(
                                text = item.subtitle,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)
                            )
                        }
                    }
                    
                    Text(
                        text = "${(item.value * 100).roundToInt()}%",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = brandPrimary.copy(alpha = alpha)
                    )
                }
                
                androidx.compose.material3.Slider(
                    value = item.value,
                    onValueChange = if (item.enabled) item.onChange else null,
                    valueRange = 0f..1f,
                    steps = 10,
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = brandPrimary,
                        activeTrackColor = brandPrimary,
                        inactiveTrackColor = brandPrimary.copy(alpha = 0.2f)
                    ),
                    enabled = item.enabled
                )
            }
        }
        
        is SettingsItem.Select -> {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                                imageVector = item.icon,
                                contentDescription = "",
                                tint = brandPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = item.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.subtitle,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    
                    Text(
                        text = item.options[item.selectedIndex],
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = brandPrimary
                    )
                }
                
                // Dropdown options
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item.options.forEachIndexed { index, option ->
                        val isSelected = index == item.selectedIndex
                        val backgroundColor by androidx.compose.animation.animateColorAsState(
                            targetValue = if (isSelected) brandPrimary else MaterialTheme.colorScheme.surfaceVariant,
                            animationSpec = tween(200)
                        )
                        val contentColor by androidx.compose.animation.animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(200)
                        )
                        
                        androidx.compose.material3.TextButton(
                            onClick = { item.onChange(index) },
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            colors = androidx.compose.material3.TextButtonDefaults.textButtonColors(
                                containerColor = backgroundColor
                            ),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
                        ) {
                            Text(
                                text = option,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = contentColor
                            )
                        }
                    }
                }
            }
        }
        
        is SettingsItem.TimePicker -> {
            val alpha = if (item.enabled) 1f else 0.5f
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .graphicsLayer { alpha = alpha },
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
                            imageVector = item.icon,
                            contentDescription = "",
                            tint = brandPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
                        )
                        Text(
                            text = item.subtitle,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)
                        )
                    }
                }
                
                androidx.compose.material3.OutlinedButton(
                    onClick = { /* Show time picker */ },
                    enabled = item.enabled,
                    modifier = Modifier.width(100.dp).height(40.dp),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
                ) {
                    Text(
                        text = item.value,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = brandPrimary.copy(alpha = alpha)
                    )
                }
            }
        }
        
        is SettingsItem.Action -> {
            val textColor = if (item.isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            val iconColor = if (item.isDestructive) MaterialTheme.colorScheme.error else brandPrimary
            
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
                            imageVector = item.icon,
                            contentDescription = "",
                            tint = iconColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = textColor
                        )
                        Text(
                            text = item.subtitle,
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
        
        is SettingsItem.Info -> {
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
                            imageVector = item.icon,
                            contentDescription = "",
                            tint = brandPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = item.subtitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = brandPrimary
                        )
                    }
                }
            }
        }
    }
}