package com.yash.futureyou.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.yash.futureyou.presentation.analysis.AnalysisScreen
import com.yash.futureyou.presentation.home.HomeScreen
import com.yash.futureyou.presentation.onboarding.OnboardingScreen
import com.yash.futureyou.presentation.profile.ProfileScreen
import com.yash.futureyou.presentation.recording.RecordingScreen
import com.yash.futureyou.presentation.theme.FutureYouTheme
import com.yash.futureyou.presentation.viewmodel.AnalysisViewModel
import com.yash.futureyou.presentation.viewmodel.OnboardingViewModel
import com.yash.futureyou.presentation.viewmodel.ProfileViewModel
import com.yash.futureyou.presentation.viewmodel.RecordingViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val onboardingViewModel: OnboardingViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FutureYouTheme {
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
                            CircularProgressIndicator()
                        }
                    } else {
                        NavHost(
                            navController = navController,
                            startDestination = if (resolvedOnboarding) "home" else "onboarding"
                        ) {
                        composable("onboarding") {
                            OnboardingScreen(
                                viewModel = onboardingViewModel,
                                onComplete = {
                                    onboardingViewModel.markOnboardingComplete()
                                    navController.navigate("home") {
                                        popUpTo("onboarding") { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable("home") {
                            HomeScreen(
                                onRecordClick = { navController.navigate("recording") },
                                onRecordingClick = { recordingId -> navController.navigate("analysis/$recordingId") },
                                onProfileClick = { navController.navigate("profile") }
                            )
                        }
                        composable("recording") {
                            val recordingViewModel: RecordingViewModel = hiltViewModel()
                            RecordingScreen(
                                onComplete = { recordingId ->
                                    navController.navigate("analysis/$recordingId") {
                                        popUpTo("recording") { inclusive = true }
                                    }
                                },
                                onCancel = { navController.popBackStack() },
                                viewModel = recordingViewModel
                            )
                        }
                        composable(
                            route = "analysis/{recordingId}",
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
                                    navController.navigate("recording") {
                                        popUpTo("analysis/$recordingId") { inclusive = true }
                                    }
                                },
                                onOpenProfile = {
                                    navController.navigate("profile")
                                },
                                viewModel = analysisViewModel
                            )
                        }
                        composable("profile") {
                            val profileViewModel: ProfileViewModel = hiltViewModel()
                            ProfileScreen(
                                onClose = { navController.popBackStack() },
                                onResetOnboarding = {
                                    profileViewModel.resetOnboarding()
                                    navController.navigate("onboarding") {
                                        popUpTo("home") { inclusive = true }
                                    }
                                },
                                viewModel = profileViewModel
                            )
                        }
                        }
                    }
                }
            }
        }
    }
}
