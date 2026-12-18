package com.yash.futureyou.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.yash.futureyou.data.preferences.AppPreferences
import com.yash.futureyou.presentation.analysis.AnalysisScreen
import com.yash.futureyou.presentation.companion.CompanionScreen
import com.yash.futureyou.presentation.components.FloatingPillBottomNav
import com.yash.futureyou.presentation.components.LoadingState
import com.yash.futureyou.presentation.components.NavTabItem
import com.yash.futureyou.presentation.designsystem.FutureYouTheme
import com.yash.futureyou.presentation.designsystem.MotionTokens
import com.yash.futureyou.presentation.designsystem.ThemeMode
import com.yash.futureyou.presentation.home.HomeScreen
import com.yash.futureyou.presentation.onboarding.OnboardingScreen
import com.yash.futureyou.presentation.profile.ProfileScreen
import com.yash.futureyou.presentation.progress.ProgressScreen
import com.yash.futureyou.presentation.recording.RecordingScreen
import com.yash.futureyou.presentation.viewmodel.AnalysisViewModel
import com.yash.futureyou.presentation.viewmodel.OnboardingViewModel
import com.yash.futureyou.presentation.viewmodel.ProfileViewModel
import com.yash.futureyou.presentation.viewmodel.RecordingViewModel
import dagger.hilt.android.AndroidEntryPoint
import androidx.compose.runtime.LaunchedEffect
import javax.inject.Inject

private object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val RECORDING = "recording"
    const val PROGRESS = "progress"
    const val COACH = "coach"
    const val PROFILE = "profile"
    const val ANALYSIS = "analysis/{recordingId}"
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val onboardingViewModel: OnboardingViewModel by viewModels()

    @Inject
    lateinit var appPreferences: AppPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val themeMode by appPreferences.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.LIGHT)

            FutureYouTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    val hasCompletedOnboarding by onboardingViewModel.hasCompletedOnboarding.collectAsStateWithLifecycle()
                    val resolvedOnboarding = hasCompletedOnboarding

                    if (resolvedOnboarding == null) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            LoadingState(
                                label = "The Future You",
                                subtitle = "Preparing your speaking workspace"
                            )
                        }
                    } else {
                        val navBackStackEntry by navController.currentBackStackEntryAsState()
                        val currentRoute = navBackStackEntry?.destination?.route

                        val tabItems = listOf(
                            NavTabItem(Routes.HOME, "Home", Icons.Outlined.Home, Icons.Rounded.Home),
                            NavTabItem(Routes.RECORDING, "Record", Icons.Outlined.Mic, Icons.Rounded.Mic),
                            NavTabItem(Routes.PROGRESS, "Progress", Icons.Outlined.Insights, Icons.Rounded.Insights),
                            NavTabItem(Routes.COACH, "Coach", Icons.Outlined.AutoAwesome, Icons.Rounded.AutoAwesome),
                            NavTabItem(Routes.PROFILE, "Profile", Icons.Outlined.Person, Icons.Rounded.Person)
                        )

                        val density = LocalDensity.current
                        val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0
                        val showBottomNav = !isKeyboardOpen && currentRoute in setOf(
                            Routes.HOME,
                            Routes.PROGRESS,
                            Routes.COACH,
                            Routes.PROFILE
                        )

                        val navigateToTab: (String) -> Unit = { route ->
                            if (route == Routes.RECORDING) {
                                navController.navigate(Routes.RECORDING) {
                                    launchSingleTop = true
                                }
                            } else {
                                navController.navigate(route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            NavHost(
                                navController = navController,
                                startDestination = if (resolvedOnboarding) Routes.HOME else Routes.ONBOARDING,
                                enterTransition = { fadeIn(tween(MotionTokens.screenTransitionMs, easing = MotionTokens.easeEmphasized)) },
                                exitTransition = { fadeOut(tween(180)) },
                                popEnterTransition = { fadeIn(tween(240, easing = MotionTokens.easeEmphasized)) },
                                popExitTransition = { fadeOut(tween(180)) }
                            ) {
                                composable(Routes.ONBOARDING) {
                                    OnboardingScreen(
                                        viewModel = onboardingViewModel,
                                        onComplete = {
                                            onboardingViewModel.markOnboardingComplete()
                                            navController.navigate(Routes.HOME) {
                                                popUpTo(Routes.ONBOARDING) { inclusive = true }
                                            }
                                        }
                                    )
                                }

                                composable(Routes.HOME) {
                                    HomeScreen(
                                        onRecordClick = { navigateToTab(Routes.RECORDING) },
                                        onRecordingClick = { id -> navController.navigate("analysis/$id") },
                                        onProfileClick = { navigateToTab(Routes.PROFILE) },
                                        onProgressClick = { navigateToTab(Routes.PROGRESS) },
                                        onCoachClick = { navigateToTab(Routes.COACH) }
                                    )
                                }

                                composable(Routes.PROGRESS) {
                                    ProgressScreen(
                                        onRecordingClick = { id -> navController.navigate("analysis/$id") },
                                        onRecordClick = { navigateToTab(Routes.RECORDING) }
                                    )
                                }

                                composable(Routes.COACH) {
                                    CompanionScreen(
                                        onOpenProfile = { navigateToTab(Routes.PROFILE) }
                                    )
                                }

                                composable(
                                    route = Routes.RECORDING,
                                    enterTransition = {
                                        slideInVertically(tween(320, easing = MotionTokens.easeEmphasized)) { it / 6 } +
                                            fadeIn(tween(220))
                                    },
                                    exitTransition = {
                                        slideOutVertically(tween(220)) { it / 6 } + fadeOut(tween(180))
                                    }
                                ) {
                                    val recordingViewModel: RecordingViewModel = hiltViewModel()
                                    RecordingScreen(
                                        onComplete = { recordingId ->
                                            navController.navigate("analysis/$recordingId") {
                                                popUpTo(Routes.RECORDING) { inclusive = true }
                                            }
                                        },
                                        onCancel = { navController.popBackStack() },
                                        viewModel = recordingViewModel
                                    )
                                }

                                composable(
                                    route = Routes.ANALYSIS,
                                    arguments = listOf(navArgument("recordingId") { type = NavType.StringType })
                                ) { backStackEntry ->
                                    val recordingId = backStackEntry.arguments?.getString("recordingId").orEmpty()
                                    val analysisViewModel: AnalysisViewModel = hiltViewModel()
                                    LaunchedEffect(recordingId) {
                                        if (recordingId.isNotBlank()) {
                                            analysisViewModel.loadRecording(recordingId)
                                        }
                                    }
                                    AnalysisScreen(
                                        recordingId = recordingId,
                                        onBack = { navController.popBackStack() },
                                        onTryAgain = {
                                            navController.navigate(Routes.RECORDING) {
                                                popUpTo("analysis/$recordingId") { inclusive = true }
                                            }
                                        },
                                        onOpenProfile = { navigateToTab(Routes.PROFILE) },
                                        viewModel = analysisViewModel
                                    )
                                }

                                composable(Routes.PROFILE) {
                                    val profileViewModel: ProfileViewModel = hiltViewModel()
                                    ProfileScreen(
                                        onClose = null,
                                        onResetOnboarding = {
                                            profileViewModel.resetOnboarding()
                                            navController.navigate(Routes.ONBOARDING) {
                                                popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                                            }
                                        },
                                        viewModel = profileViewModel
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = showBottomNav,
                                enter = slideInVertically { it } + fadeIn(tween(200)),
                                exit = slideOutVertically { it } + fadeOut(tween(150)),
                                modifier = Modifier.align(Alignment.BottomCenter)
                            ) {
                                FloatingPillBottomNav(
                                    items = tabItems,
                                    selectedRoute = currentRoute ?: Routes.HOME,
                                    onSelect = { item -> navigateToTab(item.route) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
