package com.yash.futureyou.presentation

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.yash.futureyou.BuildConfig
import com.yash.futureyou.data.notifications.ReflectionNotificationManager
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SportsEsports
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
import com.yash.futureyou.data.permissions.AppPermissionId
import com.yash.futureyou.data.permissions.PermissionRegistry
import com.yash.futureyou.data.preferences.AppPreferences
import com.yash.futureyou.presentation.analysis.AnalysisScreen
import com.yash.futureyou.presentation.auth.AuthScreen
import com.yash.futureyou.presentation.components.AnimatedBackground
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.FloatingPillBottomNav
import com.yash.futureyou.presentation.components.FutureYouBrandMark
import com.yash.futureyou.presentation.components.FutureYouWordmark
import com.yash.futureyou.presentation.components.NavTabItem
import com.yash.futureyou.presentation.designsystem.FutureYouTheme
import com.yash.futureyou.presentation.designsystem.MotionTokens
import com.yash.futureyou.presentation.designsystem.ThemeMode
import com.yash.futureyou.presentation.home.HomeScreen
import com.yash.futureyou.presentation.learn.LearnScreen
import com.yash.futureyou.presentation.learn.LessonPlayerScreen
import com.yash.futureyou.presentation.onboarding.OnboardingScreen
import com.yash.futureyou.presentation.permissions.PermissionOnboardingScreen
import com.yash.futureyou.presentation.play.PlayScreen
import com.yash.futureyou.presentation.play.PlaySessionScreen
import com.yash.futureyou.presentation.profile.ProfileScreen
import com.yash.futureyou.presentation.progress.ProgressScreen
import com.yash.futureyou.presentation.recording.RecordingScreen
import com.yash.futureyou.presentation.viewmodel.AnalysisViewModel
import com.yash.futureyou.presentation.viewmodel.OnboardingViewModel
import com.yash.futureyou.presentation.viewmodel.ProfileViewModel
import com.yash.futureyou.presentation.viewmodel.RecordingViewModel
import dagger.hilt.android.AndroidEntryPoint
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import javax.inject.Inject

private object Routes {
    const val ONBOARDING = "onboarding"
    const val PERMISSION_ONBOARDING = "permission_onboarding"
    const val HOME = "home"
    const val LEARN = "learn"
    const val LEARN_LESSON = "learn/lesson/{lessonId}"
    const val PLAY = "play"
    const val PLAY_SESSION = "play/session/{levelId}"
    const val RECORDING = "recording"
    const val PROGRESS = "progress"
    const val PROFILE = "profile"
    const val AUTH = "auth"
    const val ANALYSIS = "analysis/{recordingId}"

    fun analysis(recordingId: String): String = "analysis/$recordingId"
}

private val SAFE_DEEP_LINK_ID_REGEX = Regex("^[a-zA-Z0-9._-]{1,128}$")

internal fun validateDeepLinkRecordingId(raw: String?): String? {
    val trimmed = raw?.trim() ?: return null
    if (trimmed.isEmpty() || trimmed == "." || trimmed == ".." || trimmed.contains("..")) {
        return null
    }
    return trimmed.takeIf { SAFE_DEEP_LINK_ID_REGEX.matches(it) }
}

internal fun extractDeepLinkRecordingId(
    uriScheme: String?,
    uriHost: String?,
    pathSegments: List<String>?,
    extraRecordingId: String?
): String? {
    val fromUri = if (
        uriScheme.equals("futureyou", ignoreCase = true) &&
        uriHost.equals("analysis", ignoreCase = true) &&
        pathSegments != null &&
        pathSegments.size == 1
    ) {
        validateDeepLinkRecordingId(pathSegments.firstOrNull())
    } else {
        null
    }
    return fromUri ?: validateDeepLinkRecordingId(extraRecordingId)
}

internal fun extractDeepLinkRecordingId(intent: Intent?): String? {
    if (intent == null) return null
    val data = intent.data
    return extractDeepLinkRecordingId(
        uriScheme = data?.scheme,
        uriHost = data?.host,
        pathSegments = data?.pathSegments,
        extraRecordingId = intent.getStringExtra(ReflectionNotificationManager.EXTRA_RECORDING_ID)
    )
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val onboardingViewModel: OnboardingViewModel by viewModels()
    private val pendingDeepLinkRecordingId = MutableStateFlow<String?>(null)

    @Inject
    lateinit var appPreferences: AppPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            handleDeepLinkIntent(intent)
        }

        setContent {
            val themeMode by appPreferences.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)

            FutureYouTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    val hasCompletedOnboarding by onboardingViewModel.hasCompletedOnboarding.collectAsStateWithLifecycle()
                    val resolvedOnboarding = hasCompletedOnboarding
                    // Debug builds open Play directly so Play levels can be tested without Google sign-in.
                    val directPlayStart = BuildConfig.DEBUG

                    if (resolvedOnboarding == null && !directPlayStart) {
                        AnimatedBackground {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 32.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                FutureYouBrandMark(size = 76.dp)
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    text = androidx.compose.ui.text.buildAnnotatedString {
                                        withStyle(
                                            androidx.compose.ui.text.SpanStyle(
                                                color = MaterialTheme.colorScheme.onBackground,
                                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                            )
                                        ) { append("The Future ") }
                                        withStyle(
                                            androidx.compose.ui.text.SpanStyle(
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                            )
                                        ) { append("You") }
                                    },
                                    style = MaterialTheme.typography.headlineLarge
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Your journey towards the better you begins here.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(28.dp))
                                CompanionCharacter(mood = CompanionMood.WELCOMING, size = 96.dp)
                            }
                        }
                    } else {
                        val navBackStackEntry by navController.currentBackStackEntryAsState()
                        val currentRoute = navBackStackEntry?.destination?.route
                        var pendingPlayLevelId by remember { mutableStateOf<String?>(null) }
                        val pendingDeepLinkId by pendingDeepLinkRecordingId.collectAsStateWithLifecycle()

                        val onboardingCompleted = resolvedOnboarding == true
                        val permissionOnboardingVersion by appPreferences.permissionOnboardingVersion.collectAsStateWithLifecycle(initialValue = PermissionRegistry.CURRENT_PERMISSION_ONBOARDING_VERSION)
                        val needsPermOnboarding = remember(onboardingCompleted, permissionOnboardingVersion) {
                            if (!onboardingCompleted) {
                                false
                            } else {
                                val snapshot = PermissionRegistry.buildSnapshot(
                                    sdkInt = android.os.Build.VERSION.SDK_INT,
                                    grantedMap = AppPermissionId.entries.associateWith {
                                        PermissionRegistry.isGranted(this@MainActivity, it)
                                    }
                                )
                                PermissionRegistry.needsOnboarding(
                                    snapshot = snapshot,
                                    completedVersion = permissionOnboardingVersion
                                )
                            }
                        }

                        LaunchedEffect(pendingDeepLinkId, navBackStackEntry != null) {
                            val id = pendingDeepLinkId ?: return@LaunchedEffect
                            if (navBackStackEntry == null) return@LaunchedEffect
                            pendingDeepLinkRecordingId.value = null
                            navController.navigate(Routes.analysis(id)) {
                                launchSingleTop = true
                            }
                        }

                        LaunchedEffect(needsPermOnboarding, currentRoute) {
                            if (needsPermOnboarding && currentRoute == Routes.HOME && pendingDeepLinkId == null) {
                                navController.navigate(Routes.PERMISSION_ONBOARDING) {
                                    launchSingleTop = true
                                }
                            }
                        }

                        val tabItems = listOf(
                            NavTabItem(Routes.HOME, "Home", Icons.Outlined.Home, Icons.Rounded.Home),
                            NavTabItem(Routes.LEARN, "Learn", Icons.Outlined.MenuBook, Icons.Rounded.MenuBook),
                            NavTabItem(Routes.PLAY, "Play", Icons.Outlined.SportsEsports, Icons.Rounded.SportsEsports),
                            NavTabItem(Routes.RECORDING, "Record", Icons.Outlined.Mic, Icons.Rounded.Mic),
                            NavTabItem(Routes.PROFILE, "Profile", Icons.Outlined.Person, Icons.Rounded.Person)
                        )

                        val density = LocalDensity.current
                        val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0
                        val showBottomNav = !isKeyboardOpen && currentRoute in setOf(
                            Routes.HOME,
                            Routes.LEARN,
                            Routes.PLAY,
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

                        val openPlayLevel: (String) -> Unit = { levelId ->
                            pendingPlayLevelId = levelId
                            navigateToTab(Routes.PLAY)
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            NavHost(
                                navController = navController,
                                startDestination = when {
                                    directPlayStart -> Routes.PLAY
                                    onboardingCompleted -> Routes.HOME
                                    else -> Routes.ONBOARDING
                                },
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
                                            navController.navigate(Routes.PERMISSION_ONBOARDING) {
                                                popUpTo(Routes.ONBOARDING) { inclusive = true }
                                            }
                                        }
                                    )
                                }

                                composable(Routes.PERMISSION_ONBOARDING) {
                                    PermissionOnboardingScreen(
                                        onComplete = {
                                            navController.navigate(Routes.HOME) {
                                                popUpTo(Routes.PERMISSION_ONBOARDING) { inclusive = true }
                                            }
                                        }
                                    )
                                }

                                composable(Routes.HOME) {
                                    HomeScreen(
                                        onRecordClick = { navigateToTab(Routes.RECORDING) },
                                        onRecordingClick = { id -> navController.navigate(Routes.analysis(id)) },
                                        onProfileClick = { navigateToTab(Routes.PROFILE) },
                                        onProgressClick = { navController.navigate(Routes.PROGRESS) },
                                        onLearnClick = { navigateToTab(Routes.LEARN) },
                                        onPlayClick = { navigateToTab(Routes.PLAY) }
                                    )
                                }

                                composable(Routes.LEARN) {
                                    LearnScreen(
                                        onOpenLesson = { lessonId ->
                                            navController.navigate("learn/lesson/$lessonId")
                                        },
                                        onPracticePlayLevel = openPlayLevel,
                                        onGoToPlay = { navigateToTab(Routes.PLAY) }
                                    )
                                }

                                composable(
                                    route = Routes.LEARN_LESSON,
                                    arguments = listOf(navArgument("lessonId") { type = NavType.StringType })
                                ) { backStackEntry ->
                                    val lessonId = backStackEntry.arguments?.getString("lessonId").orEmpty()
                                    LessonPlayerScreen(
                                        lessonId = lessonId,
                                        onBack = { navController.popBackStack() },
                                        onPracticeInPlay = { playLevelId ->
                                            navController.popBackStack()
                                            openPlayLevel(playLevelId)
                                        }
                                    )
                                }

                                composable(Routes.PLAY) {
                                    PlayScreen(
                                        initialLevelId = pendingPlayLevelId,
                                        onConsumeInitialLevel = { pendingPlayLevelId = null },
                                        onStartLevel = { levelId ->
                                            navController.navigate("play/session/$levelId")
                                        },
                                        onOpenAuth = { navController.navigate(Routes.AUTH) }
                                    )
                                }

                                composable(
                                    route = Routes.PLAY_SESSION,
                                    arguments = listOf(navArgument("levelId") { type = NavType.StringType })
                                ) { backStackEntry ->
                                    val levelId = backStackEntry.arguments?.getString("levelId").orEmpty()
                                    PlaySessionScreen(
                                        levelId = levelId,
                                        onBack = { navController.popBackStack() },
                                        onOpenNextLevel = { nextId ->
                                            navController.navigate("play/session/$nextId") {
                                                popUpTo("play/session/$levelId") { inclusive = true }
                                            }
                                        }
                                    )
                                }

                                composable(Routes.PROGRESS) {
                                    ProgressScreen(
                                        onRecordingClick = { id -> navController.navigate(Routes.analysis(id)) },
                                        onRecordClick = { navigateToTab(Routes.RECORDING) }
                                    )
                                }

                                composable(Routes.AUTH) {
                                    AuthScreen(
                                        onBack = { navController.popBackStack() },
                                        onAuthenticated = { navController.popBackStack() }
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
                                            navController.navigate(Routes.analysis(recordingId)) {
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
                                                popUpTo(Routes.analysis(recordingId)) { inclusive = true }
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
                                        onOpenProgress = { navController.navigate(Routes.PROGRESS) },
                                        onOpenAuth = { navController.navigate(Routes.AUTH) },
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val recordingId = extractDeepLinkRecordingId(intent) ?: return
        pendingDeepLinkRecordingId.value = recordingId
        // Clear URI/extra once captured so activity recreation does not replay navigation.
        intent?.removeExtra(ReflectionNotificationManager.EXTRA_RECORDING_ID)
        if (intent?.data?.scheme.equals("futureyou", ignoreCase = true) &&
            intent?.data?.host.equals("analysis", ignoreCase = true)
        ) {
            intent?.data = null
        }
    }
}
