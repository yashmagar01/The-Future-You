# Remaining Work Roadmap (`Regain` Branch -> Installable Android MVP)

---

## P0 — Critical Blockers (Preventing Build, Launch, or Basic Execution)

1. **Consolidate onto a Single Canonical Android Codebase & Clean Git State**
   - **Reason:** Two incompatible Android projects (`android/` and `future-you-android/`) coexist untracked alongside 46 modified `frontend/` files and 158 MB of `.zip`/`.apks` binaries.
   - **Related Files:** `android/`, `future-you-android/`, `.gitignore`, `com.javiersantos.mlmanager/`, `frontend/`.
   - **Dependencies:** Decision to adopt `future-you-android/` (`DESIGN.md`-aligned Room/Hilt foundation) as canonical and archive/remove `android/` (keeping any useful ideas such as `network_security_config.xml` or `PreferencesRepository` schema).
   - **Acceptance Criteria:** One Android root directory exists; `frontend/` Nov 23 anti-slop changes are committed or separated cleanly; `.gradle/`, `build/`, `local.properties`, and `.zip`/`.apks` are excluded from Git.
   - **Verification:** `git status` shows clean separation; `.\gradlew.bat projects` succeeds in the canonical directory only.

2. **Fix Resource Linking (`inter_*.xml`) and Missing Manifest Service**
   - **Reason:** `:app:processDebugResources` fails on `@array/com_google_android_gms_fonts_certs`, and `AndroidManifest.xml` declares missing `.data.remote.MediaPlaybackService`.
   - **Related Files:** `future-you-android/app/src/main/res/font/inter_*.xml`, `future-you-android/app/src/main/AndroidManifest.xml`.
   - **Dependencies:** P0-1.
   - **Acceptance Criteria:** Bundle static `Inter` `.ttf` files (or valid certs array) in `res/font/`, and remove or stub `MediaPlaybackService`.
   - **Verification:** `.\gradlew.bat processDebugResources` exits `0`.

3. **Resolve All Kotlin Compilation Errors & Remove Dummy/Unused Plugins**
   - **Reason:** `Theme.kt`, `MainActivity.kt`, and all 5 screens in `future-you-android/` contain non-compiling M3/Compose/Hilt calls; Firebase/RevenueCat use dummy configs and `7.+`.
   - **Related Files:** `future-you-android/app/build.gradle.kts`, `future-you-android/app/google-services.json`, `Theme.kt`, `MainActivity.kt`, `OnboardingScreen.kt`, `HomeScreen.kt`, `RecordingScreen.kt`, `AnalysisScreen.kt`, `ProfileScreen.kt`.
   - **Dependencies:** P0-2.
   - **Acceptance Criteria:** Remove unused Firebase/RevenueCat dependencies (or configure real credentials), replace invalid `MaterialTheme` extensions and missing imports, fix `hiltViewModel()` and `backStackEntry.arguments?.getString()`.
   - **Verification:** `.\gradlew.bat assembleDebug` and `.\gradlew.bat lintDebug` exit `0` and produce `app-debug.apk`.

4. **Verify Installation & Launch on Emulator / Physical Device**
   - **Reason:** Zero APKs have ever been installed or launched.
   - **Related Files:** Built `app-debug.apk`.
   - **Dependencies:** P0-3, plus configuring an Android Emulator AVD or connecting a physical device via `adb`.
   - **Acceptance Criteria:** `adb install` succeeds; app launches to `OnboardingScreen` without crash (`logcat` clean of fatal exceptions).
   - **Verification:** `adb devices -l`, `.\gradlew.bat installDebug`, and manual/UI-automator launch screenshot.

---

## P1 — Essential Completion (Required for a Reliable Android MVP)

1. **Wire Onboarding State, Validation, and Room Persistence**
   - **Reason:** `OnboardingScreen` currently ignores `OnboardingViewModel` and has `TODO: state` stubs.
   - **Related Files:** `OnboardingScreen.kt`, `OnboardingViewModel.kt`, `MainActivity.kt`.
   - **Dependencies:** P0-3.
   - **Acceptance Criteria:** All 6 onboarding steps track selections, enforce `isStepValid()` (e.g., 2–4 topics), support `Skip`/`Back` (including system `BackHandler`), and persist `UserProfile` to Room so subsequent app launches start on `HomeScreen`.
   - **Verification:** Unit tests on `OnboardingViewModel` + instrumented restart test verifying persistence.

2. **Implement Real Audio Recording, Permissions, Timer, and File Storage**
   - **Reason:** `RecordingScreen` has `// TODO: Start audio recording + timer` and saves nothing.
   - **Related Files:** `RecordingScreen.kt`, `RecordingViewModel.kt`, `AndroidManifest.xml`, new `AudioRecorderManager`.
   - **Dependencies:** P0-3.
   - **Acceptance Criteria:** Requests `RECORD_AUDIO` runtime permission (with denial/settings rationale); records real `.m4a`/`.wav` file to app-private storage; updates elapsed timer and real amplitude; supports pause/resume/retake/save to `RecordingDao`; handles backgrounding/cancellation cleanly.
   - **Verification:** Unit tests on `RecordingViewModel` + device test confirming playable audio file created and saved in Room.

3. **Connect Backend API for Auth, Prompt Generation, Upload & Speech Analysis**
   - **Reason:** Analysis is currently empty/hardcoded; `Recording` records have no real transcription or scores.
   - **Related Files:** `future-you-android/app/build.gradle.kts`, new `data/remote/` Retrofit/OkHttp/Supabase client, `AnalysisViewModel.kt`, `AnalysisScreen.kt`.
   - **Dependencies:** P1-2, running `backend/local-processor` or Supabase Edge Functions (`onboard`, `generate-prompt`, `record-prepare`, `record-complete`).
   - **Acceptance Criteria:** Uploads recorded audio, triggers backend analysis, polls/receives real `transcript`, `confidenceScore`, `clarityScore`, `pacingScore`, `fillerWordsScore`, `wordsPerMinute`, and `feedback`, and updates Room.
   - **Verification:** Integration test against local backend/mock server + end-to-end device test.

4. **Complete Core Navigation, Home, Analysis, and Profile Functionality**
   - **Reason:** `Profile` is unreachable from `Home`; `Analysis` hardcodes feedback; `View all`, `Share`, `Try Again`, `Log Out`, and `Settings` rows are no-ops.
   - **Related Files:** `MainActivity.kt`, `HomeScreen.kt`, `AnalysisScreen.kt`, `ProfileScreen.kt`.
   - **Dependencies:** P1-1, P1-3.
   - **Acceptance Criteria:** `HomeScreen` navigates to `Profile`; `AnalysisScreen` renders real `Recording.feedback` and working `Share` (`Intent.ACTION_SEND`) / `Try Again` actions; `ProfileScreen` computes real `Avg Score` from Room.
   - **Verification:** Compose UI navigation tests + manual walkthrough.

5. **Build Automated Unit & Compose UI Test Suite**
   - **Reason:** Currently 0 tests exist.
   - **Related Files:** New `app/src/test/...` and `app/src/androidTest/...`.
   - **Dependencies:** P0-3, P1-1..P1-4.
   - **Acceptance Criteria:** Unit tests for all ViewModels & Repositories (`RecordingRepositoryImpl`, `UserProfileRepositoryImpl`, DAOs) and Compose UI tests for Onboarding -> Home -> Recording -> Analysis navigation.
   - **Verification:** `.\gradlew.bat testDebugUnitTest` and `.\gradlew.bat connectedDebugAndroidTest` exit `0`.

---

## P2 — Quality and Polish

1. **Resolve Scrolling, Edge-to-Edge Insets, and TalkBack Accessibility**
   - **Related Files:** `OnboardingScreen.kt`, `AnalysisScreen.kt`, `ProfileScreen.kt`, `MainActivity.kt`.
   - **Acceptance Criteria:** `enableEdgeToEdge()` + `Scaffold`/systemBars padding applied; all screens scroll cleanly on small viewports; all interactive icons/controls have meaningful `contentDescription` and `>= 48dp` touch targets.
2. **Design Alignment & Launcher Branding**
   - **Related Files:** `ic_launcher.xml`, `ic_launcher_round.xml`, `RecordingScreen.kt` (replace infinite pulse animation if strictly adhering to `DESIGN.md` MOTION 1).
   - **Acceptance Criteria:** Launcher icon uses `#2E7D32`/`#FAF8F5` brand palette; no unstyled emoji placeholders on `WelcomeStep`/`AnalysisScreen`.
3. **Eliminate Duplicate Code & Fix ProGuard Rules**
   - **Related Files:** `HomeScreen.kt`, `ProfileScreen.kt`, `proguard-rules.pro`.
   - **Acceptance Criteria:** Shared `formatDuration` and `StatColumn` components; accurate ProGuard rules; `lintDebug` passes with 0 errors.

---

## P3 — Future Improvements (Post-MVP)

1. **Optional CameraX Video Recording Mode** (porting clean CameraX integration if video posture/eye-contact analysis is added to mobile).
2. **AI Companion Chat Screen & Practice Mode Library** (matching web `Companion.tsx` and `Learn.tsx`/`Play.tsx` once backend endpoints are wired).
3. **Animated Coach / Character System & Subtle Audio/Haptic Feedback** (only if product direction formally adopts a companion character—resolving the current conflict between `DESIGN.md` and `android/README.md`).
4. **Release Signing, Play Store App Bundle (`bundleRelease`), and Crashlytics/RevenueCat** (with real production keys and privacy compliance).
