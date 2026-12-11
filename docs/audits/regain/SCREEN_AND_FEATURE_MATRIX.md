# Screen & Feature Matrix (Both Android Projects)

Because the `Regain` branch contains **two separate Android applications**, both are inventoried below. **Zero screens in either project compile or have been executed at runtime.**

---

## 1. Project A: `android/` (`com.thefutureyou.app`)

| Screen | Implementation | UI | Navigation | State | Interactions | Backend | Tests | Evidence |
|---|---|---|---|---|---|---|---|---|
| **Onboarding** | Partial (non-compiling) | Partial (5 steps, no scroll) | Broken (`FilledButton(onClick = nullable)`) | Partial (local `mutableStateOf` only; never saved to DataStore) | Partial (Skip missing; step choices don't persist) | Not connected | Not tested (`0` tests) | `android/app/src/main/java/com/thefutureyou/app/ui/screens/onboarding/OnboardingScreen.kt` |
| **Dashboard** | Partial (non-compiling) | Partial (no `LazyColumn` wrapper around `scrollState`!) | Broken (`AppNavHost` invalid args) | Missing (hardcoded `streakDays = 7`, `"Alex"`, `0.65f`) | Partial (hardcoded cards; `See all ->` is non-clickable `Text`) | Mocked | Not tested | `android/app/src/main/java/com/thefutureyou/app/ui/screens/dashboard/DashboardScreen.kt` |
| **Practice** | Partial (non-compiling) | Partial (6 topics, 2 locked) | Broken (`NavHostController(LifecycleOwner::getLifecycle)`) | Missing (static hardcoded list) | Partial (locked badge uses invalid `Badge` signature; clicking calls `onStartRecording`) | Mocked | Not tested | `android/app/src/main/java/com/thefutureyou/app/ui/screens/practice/PracticeScreen.kt` |
| **Recording** | Partial (non-compiling) | Partial (no CameraX preview despite manifest camera permissions) | Broken (`AppRoutes.RECORDING` route missing `{topicId}`) | Broken (`startRecordingTimer()` calls `LaunchedEffect` inside regular `fun`!) | Missing (simulates audio with `Random.nextFloat()`; `CompleteView` `onContinue = {}`; `PausedView` resume bug) | Mocked (`delay(2000)`) | Not tested | `android/app/src/main/java/com/thefutureyou/app/ui/screens/recording/RecordingScreen.kt` |
| **Analysis** | Partial (non-compiling) | Partial (nested `LazyColumn` inside `LazyColumn` crashes at runtime) | Broken (`NavHostController(LifecycleOwner::getLifecycle)`) | Missing (hardcoded `overallScore = 82`, ignores `sessionId`) | Broken (`Share` and `Practice Again` have empty `{ /* ... */ }` lambdas; `Tap to expand` is static text) | Mocked | Not tested | `android/app/src/main/java/com/thefutureyou/app/ui/screens/analysis/AnalysisScreen.kt` |
| **Companion** | Partial (non-compiling) | Partial (chat layout) | Broken (invalid `NavHostController`) | Partial (ephemeral in-memory `messages`; `sendMessage` calls `LaunchedEffect` inside regular `fun`!) | Partial (canned `responses.random()` replies) | Mocked | Not tested | `android/app/src/main/java/com/thefutureyou/app/ui/screens/companion/CompanionScreen.kt` |
| **Progress** | Partial (non-compiling) | Partial (nested `LazyColumn` inside `LazyColumn`) | Broken (invalid `NavHostController`) | Missing (hardcoded `ProgressData`, 6 static badges, 5 static sessions) | Missing (display-only) | Mocked | Not tested | `android/app/src/main/java/com/thefutureyou/app/ui/screens/progress/ProgressScreen.kt` |
| **Profile** | Partial (non-compiling) | Partial (nested `LazyColumn` inside `LazyColumn`) | Broken (invalid `NavHostController`) | Missing (hardcoded `"Alex Morgan"`, `"alex@example.com"`) | Missing (`SettingsShortcutRow` and `AccountActionRow` have no `clickable` or `onClick`!) | Mocked | Not tested | `android/app/src/main/java/com/thefutureyou/app/ui/screens/profile/ProfileScreen.kt` |
| **Settings** | Partial (non-compiling) | Partial (nested `LazyColumn` inside `LazyColumn`, `Icons.filed.*` typos) | Broken (invalid `NavHostController`) | Partial (local `remember` only; never writes to `PreferencesRepository` or `SoundManager`) | Broken (`Auto-save`, `Show Tips`, `TimePicker`, `Export`, `Delete`, `ToS`, `Privacy`, `Licenses`, `Support` are all empty no-ops) | Not connected | Not tested | `android/app/src/main/java/com/thefutureyou/app/ui/screens/settings/SettingsScreen.kt` |

---

## 2. Project B: `future-you-android/` (`com.yash.futureyou`)

| Screen | Implementation | UI | Navigation | State | Interactions | Backend | Tests | Evidence |
|---|---|---|---|---|---|---|---|---|
| **Onboarding** | Partial (non-compiling) | Partial (6 steps, no scroll, `ProgressIndicator` invalid name) | Partial (`MainActivity` routes to `"home"`, but uses invalid `hiltViewModel()` delegate) | Broken (`OnboardingScreen` never uses `OnboardingViewModel`; hardcodes `selectedIndex = -1 // TODO: state` & `emptySet()`) | Broken (`onSelect = { }` empty on Steps 1–4; Continue never validates) | Not required (Room local) | Not tested | `future-you-android/app/src/main/java/com/yash/futureyou/presentation/onboarding/OnboardingScreen.kt`, `.../viewmodel/OnboardingViewModel.kt` |
| **Dashboard / Home** | Partial (non-compiling) | Partial (clean `DESIGN.md` layout, missing `Spacer`/`height`/`weight` imports) | Broken (`MainActivity` fails compilation; no route to `"profile"`!) | Partial (`HomeViewModel` collects Room `recordings` & `profile` Flows) | Partial (`Record New Reflection` & `RecordingCard` wired; `View all` is empty `{ /* View all */ }`) | Local Room only (no Supabase sync) | Not tested | `future-you-android/app/src/main/java/com/yash/futureyou/presentation/home/HomeScreen.kt`, `.../viewmodel/HomeViewModel.kt` |
| **Practice** | Missing | Missing | Missing | Missing | Missing | N/A | N/A | Absent in `future-you-android/` (`RecordingViewModel` cycles 8 hardcoded prompts instead) |
| **Recording** | Partial (non-compiling) | Partial (`Icons.Filled.Pause(...)` called as composable; missing `Box`/`Row`/`GhostButton`/`background`/`border` imports) | Broken (`onCancel` param unused! No cancel/back button in UI) | Partial (`RecordingState` local only; timer never increments `elapsedSeconds`!) | Broken (`// TODO: Start audio recording + timer`, `// TODO: Stop recording, save`, `// TODO: Save recording`; never calls `viewModel.saveRecording()`) | Not connected | Not tested | `future-you-android/app/src/main/java/com/yash/futureyou/presentation/recording/RecordingScreen.kt`, `.../viewmodel/RecordingViewModel.kt` |
| **Analysis** | Partial (non-compiling) | Partial (displays scores, transcript, feedback; missing scroll & imports) | Broken (`MainActivity` uses `backStackEntry.getString()!!`) | Partial (`AnalysisViewModel.loadRecording()` queries Room, **never** called safely because `loadRecording` runs inside `@Composable` body on every recomposition) | Broken (`Share Analysis` & `Try Again` are empty `{ /* ... */ }` lambdas; `FeedbackItem` list is hardcoded even when `recording` loads!) | Not connected (no AI analysis) | Not tested | `future-you-android/app/src/main/java/com/yash/futureyou/presentation/analysis/AnalysisScreen.kt`, `.../viewmodel/AnalysisViewModel.kt` |
| **Companion** | Missing | Missing | Missing | Missing | Missing | N/A | N/A | Absent in `future-you-android/` |
| **Progress** | Missing | Missing | Missing | Missing | Missing | N/A | N/A | Absent in `future-you-android/` (summary stats folded into `Home` & `Profile`) |
| **Profile** | Partial (non-compiling) | Partial (missing `Box`/`background`/`wrapContentSize`/`Icons.Filled.Close(...)` errors) | **Unreachable** (`MainActivity` defines `"profile"` route, but `HomeScreen` has zero navigation trigger to it!) | Partial (`ProfileViewModel` loads Room `UserProfile`, `Avg Score` hardcoded `"84" // TODO: calculate`) | Broken (`SettingsRow` items are non-clickable; `Log Out` is empty `{ /* Logout */ }`) | Not connected (Firebase Auth unused) | Not tested | `future-you-android/app/src/main/java/com/yash/futureyou/presentation/profile/ProfileScreen.kt`, `.../viewmodel/ProfileViewModel.kt` |
| **Settings** | Missing (folded into static rows on `ProfileScreen`) | Partial (4 static `SettingsRow` items) | Missing | Missing | Broken (no click handlers) | Not connected | Not tested | `future-you-android/app/src/main/java/com/yash/futureyou/presentation/profile/ProfileScreen.kt#L116-L132` |

---

## 3. Android Device Integration Matrix (Phase 6)

| Integration | `android/` Status | `future-you-android/` Status | Emulator Tested | Physical Device Tested |
|---|---|---|---|---|
| **Camera Permission & CameraX** | Declared in Manifest (`CAMERA`, `required="true"`); **0 Kotlin usage** | Not in Manifest; **0 Kotlin usage** | Not tested | Not tested |
| **Microphone Permission** | Declared in Manifest (`RECORD_AUDIO`, `required="true"`); **0 runtime request** | Declared in Manifest (`RECORD_AUDIO`, `required="true"`); **0 runtime request** | Not tested | Not tested |
| **Audio/Video Recording & Lifecycle** | **Not implemented** (simulated with `Random`) | **Not implemented** (`// TODO: Start audio recording + timer`) | Not tested | Not tested |
| **Recording File Storage & Cleanup** | `file_paths.xml` exists; **0 Kotlin usage** | `Recording.audioPath` field exists in Room entity; **0 file I/O** | Not tested | Not tested |
| **Android Back Button / Lifecycle / Rotation** | `enableOnBackInvokedCallback="true"` in manifest; step back only via UI button | No `BackHandler` for onboarding/recording; configuration changes untested | Not tested | Not tested |
| **Edge-to-Edge Layout** | `enableEdgeToEdge()` in `MainActivity.kt` (broken `SideEffect` in `Theme.kt`) | `themes.xml` transparent bars only; no `enableEdgeToEdge()` or `WindowInsets` padding | Not tested | Not tested |
| **Haptics** | `VIBRATE` permission + `HapticFeedbackType` enum; **unimplemented comment** | Not implemented | Not tested | Not tested |
| **Sound Effects** | `SoundManager` (`SoundPool`) drafted; **missing `R.raw.*` assets**, `PLACEHOLDER_ID = 0` | Not implemented | Not tested | Not tested |
| **Media3 Playback Service** | Media3 declared in Gradle; unused | Declares non-existent `.data.remote.MediaPlaybackService` in Manifest | Not tested | Not tested |
| **Notifications / Reminders** | `POST_NOTIFICATIONS` in Manifest; WorkManager unused | `POST_NOTIFICATIONS` in Manifest; WorkManager unused | Not tested | Not tested |
| **Local Persistence** | DataStore interface drafted (non-compiling, unused by screens) | Room DB + DAOs + Repositories implemented (uncompiled due to UI/res failures) | Not tested | Not tested |
| **Network Connectivity / Backend** | `network_security_config.xml` configured for `api.thefutureyou.app` & Supabase URL; **0 Retrofit/OkHttp calls** | `INTERNET` + `ACCESS_NETWORK_STATE` in Manifest; **0 network calls** | Not tested | Not tested |
