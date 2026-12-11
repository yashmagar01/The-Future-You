package com.thefutureyou.app.ui.navigation

import androidx.navigation.compose.NavGraphBuilder
import com.thefutureyou.app.ui.screens.dashboard.DashboardScreen
import com.thefutureyou.app.ui.screens.practice.PracticeScreen
import com.thefutureyou.app.ui.screens.recording.RecordingScreen
import com.thefutureyou.app.ui.screens.analysis.AnalysisScreen
import com.thefutureyou.app.ui.screens.companion.CompanionScreen
import com.thefutureyou.app.ui.screens.progress.ProgressScreen
import com.thefutureyou.app.ui.screens.onboarding.OnboardingScreen
import com.thefutureyou.app.ui.screens.profile.ProfileScreen
import com.thefutureyou.app.ui.screens.settings.SettingsScreen

// Navigation routes
object AppRoutes {
    const val ONBOARDING = "onboarding"
    const val DASHBOARD = "dashboard"
    const val PRACTICE = "practice"
    const val RECORDING = "recording"
    const val ANALYSIS = "analysis"
    const val COMPANION = "companion"
    const val PROGRESS = "progress"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    
    // Deep link patterns with arguments
    const val RECORDING_WITH_TOPIC = "recording/$TOPIC_ARG"
    const val ANALYSIS_WITH_SESSION = "analysis/$SESSION_ID_ARG"
    
    const val TOPIC_ARG = "topicId"
    const val SESSION_ID_ARG = "sessionId"
}

// Bottom navigation items
data class NavItem(
    val route: String,
    val label: String,
    val icon: androidx.compose.material.icons.filled.Icon,
    val contentDescription: String
)

val BottomNavItems = listOf(
    NavItem(
        route = AppRoutes.DASHBOARD,
        label = "Dashboard",
        icon = androidx.compose.material.icons.filled.Home,
        contentDescription = "Dashboard"
    ),
    NavItem(
        route = AppRoutes.PRACTICE,
        label = "Practice",
        icon = androidx.compose.material.icons.filled.Mic,
        contentDescription = "Practice"
    ),
    NavItem(
        route = AppRoutes.COMPANION,
        label = "Companion",
        icon = androidx.compose.material.icons.filled.Psychology,
        contentDescription = "AI Companion"
    ),
    NavItem(
        route = AppRoutes.PROGRESS,
        label = "Progress",
        icon = androidx.compose.material.icons.filled.TrendingUp,
        contentDescription = "Progress"
    ),
    NavItem(
        route = AppRoutes.PROFILE,
        label = "Profile",
        icon = androidx.compose.material.icons.filled.Person,
        contentDescription = "Profile"
    )
)

@Composable
fun AppNavHost(navController: androidx.navigation.NavHostController) {
    androidx.navigation.compose.NavHost(
        navController,
        startDestination = AppRoutes.ONBOARDING
    ) {
        composable(AppRoutes.ONBOARDING) {
            OnboardingScreen(onComplete = {
                navController.navigate(AppRoutes.DASHBOARD) {
                    popUpTo(AppRoutes.ONBOARDING) { inclusive = true }
                    launchSingleTop = true
                }
            })
        }
        
        // Main app navigation with bottom bar
        navigation(
            startDestination = AppRoutes.DASHBOARD,
            route = "main_app"
        ) {
            composable(AppRoutes.DASHBOARD) {
                DashboardScreen(onNavigateToPractice = { topicId ->
                    navController.navigate("${AppRoutes.PRACTICE}?topicId=$topicId")
                })
            }
            
            composable(
                route = "${AppRoutes.PRACTICE}?topicId={$topicId}",
                arguments = listOf(androidx.navigation.navArgument("topicId") { type = androidx.navigation.NavType.StringType })
            ) { backStackEntry ->
                val topicId = backStackEntry.getString()?.getString("topicId") ?: ""
                PracticeScreen(
                    topicId = topicId,
                    onStartRecording = { topic ->
                        navController.navigate("${AppRoutes.RECORDING}/$topic")
                    }
                )
            }
            
            composable(
                route = "${AppRoutes.RECORDING}/${AppRoutes.TOPIC_ARG}",
                arguments = listOf(androidx.navigation.navArgument(AppRoutes.TOPIC_ARG) { type = androidx.navigation.NavType.StringType })
            ) { backStackEntry ->
                val topic = backStackEntry.getString()?.getString(AppRoutes.TOPIC_ARG) ?: ""
                RecordingScreen(
                    topic = topic,
                    onComplete = { sessionId ->
                        navController.navigate("${AppRoutes.ANALYSIS}/$sessionId")
                    }
                )
            }
            
            composable(
                route = "${AppRoutes.ANALYSIS}/${AppRoutes.SESSION_ID_ARG}",
                arguments = listOf(androidx.navigation.navArgument(AppRoutes.SESSION_ID_ARG) { type = androidx.navigation.NavType.StringType })
            ) { backStackEntry ->
                val sessionId = backStackEntry.getString()?.getString(AppRoutes.SESSION_ID_ARG) ?: ""
                AnalysisScreen(sessionId = sessionId)
            }
            
            composable(AppRoutes.COMPANION) {
                CompanionScreen()
            }
            
            composable(AppRoutes.PROGRESS) {
                ProgressScreen()
            }
            
            composable(AppRoutes.PROFILE) {
                ProfileScreen()
            }
            
            composable(AppRoutes.SETTINGS) {
                SettingsScreen()
            }
        }
    }
}