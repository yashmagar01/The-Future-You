# Code Quality & Technical Debt Audit

Issues are classified by severity based on actual observed code and build evidence.

---

## Critical Severity

| ID | Description | File Path | Evidence | Impact | Recommended Action |
|---|---|---|---|---|---|
| **CRIT-01** | **Missing downloadable font cert array breaks `processDebugResources`** | `future-you-android/app/src/main/res/font/inter_*.xml` | References `@array/com_google_android_gms_fonts_certs`, absent from `res/values/` (`assembleDebug` exit `1`) | Blocks all builds, tests, and lint in `future-you-android/` | Bundle `Inter-*.ttf` fonts directly in `res/font/` (eliminating GMS runtime dependency) or add `font_certs.xml`. |
| **CRIT-02** | **Recursive `MaterialTheme` extensions & invalid M3 APIs in `Theme.kt`** | `future-you-android/app/src/main/java/com/yash/futureyou/presentation/theme/Theme.kt` | `val MaterialTheme.colorScheme ... get() = LocalColorScheme.current` (missing `LocalColorScheme`), `ButtonDefaults.primaryButtonColors`, `ChipDefaults`, `Surface(onClick = nullable)` | Fails Kotlin compilation across all `future-you-android/` UI files | Remove bogus `MaterialTheme` extensions (use `androidx.compose.material3.MaterialTheme`), fix imports and M3 button/card APIs. |
| **CRIT-03** | **Invalid `hiltViewModel()` property delegate & wrong package import in `MainActivity`** | `future-you-android/app/src/main/java/com/yash/futureyou/presentation/MainActivity.kt#L19,L29,L69` | `by hiltViewModel()` on Activity property; imports `...onboarding.OnboardingViewModel` instead of `...viewmodel.OnboardingViewModel`; `backStackEntry.getString()` | Fails compilation; navigation crashes/blocked | Move `hiltViewModel()` inside `@Composable` or use `by viewModels()`; fix import and `arguments?.getString("recordingId")`. |
| **CRIT-04** | **Manifest declares non-existent `MediaPlaybackService`** | `future-you-android/app/src/main/AndroidManifest.xml#L47-L54` | `<service android:name=".data.remote.MediaPlaybackService" .../>` — class does not exist | Runtime `ClassNotFoundException` if media service is bound/started | Implement `MediaPlaybackService` or remove manifest declaration until playback is built. |
| **CRIT-05** | **`kaptGenerateStubsDebugKotlin` & ubiquitous Kotlin/Compose compile errors in `android/`** | `android/app/src/main/java/com/thefutureyou/app/**` | Swift `nil` (`CommonComponents.kt#L396`), `com.google.dagger.*` (`AppModule.kt`), `Icons.filed.*` (`SettingsScreen.kt`), duplicate `TheFutureYouTheme` (`Color.kt` & `Theme.kt`), `NavHostController(LifecycleOwner::getLifecycle)`, `R.raw.*` missing (`SoundSystem.kt`) | `android/` cannot compile (`assembleDebug` exit `1`) | Archive/retire `android/` in favor of `future-you-android/` (or perform full file-by-file rewrite). |
| **CRIT-06** | **Two competing Android projects & uncommitted `frontend/` changes on `Regain`** | `android/`, `future-you-android/`, `frontend/` | Two separate Gradle roots with contradictory designs; 46 modified/deleted `frontend/` files uncommitted | Severe repo confusion, wasted builds, risk of losing/overwriting work | Decide canonical Android root, commit `frontend/` changes to proper branch/PR, clean `.gitignore`. |

---

## High Severity

| ID | Description | File Path | Evidence | Impact | Recommended Action |
|---|---|---|---|---|---|
| **HIGH-01** | **Zero real audio/video recording implementation** | `android/.../RecordingScreen.kt`, `future-you-android/.../RecordingScreen.kt#L133,L155,L193` | Zero `CameraX`/`MediaRecorder`/`AudioRecord` calls; `// TODO: Start audio recording + timer` | Core product functionality does not exist | Implement `AudioRecorder` (and/or `CameraX`) service + runtime permission flow + timer coroutine. |
| **HIGH-02** | **Zero backend / AI analysis / auth connectivity** | Both Android projects | Zero Retrofit/OkHttp/Supabase/Firebase calls in Kotlin; `AnalysisScreen` uses hardcoded feedback | App cannot transcribe, analyze, or sync user reflections | Build Retrofit/OkHttp or Supabase client targeting `backend/local-processor` / Supabase Edge Functions. |
| **HIGH-03** | **Onboarding UI does not collect or persist state** | `future-you-android/.../OnboardingScreen.kt#L154`, `android/.../OnboardingScreen.kt` | `selectedIndex = -1 // TODO: state`, `onSelect = { }`; `OnboardingViewModel` unused by screen | User preferences are discarded; `markOnboardingComplete()` saves empty profile | Bind `OnboardingScreen` to `OnboardingViewModel` state and enforce `isStepValid()`. |
| **HIGH-04** | **Unbounded nested `LazyColumn`s & compose-scope `LaunchedEffect` calls** | `android/.../AnalysisScreen.kt#L221,L387`, `ProfileScreen.kt#L318,L441,L535`, `SettingsScreen.kt#L317`, `RecordingScreen.kt#L106`, `CompanionScreen.kt#L117` | `LazyColumn` inside `LazyColumn` without fixed height; `LaunchedEffect` called inside regular local `fun`s | Immediate runtime crash (`IllegalStateException`) & compile failure | Replace inner `LazyColumn` with `Column`/`forEach`; use `rememberCoroutineScope()`. |
| **HIGH-05** | **Zero automated tests in either Android project** | `android/app/src/`, `future-you-android/app/src/` | `src/test` and `src/androidTest` do not exist | Zero regression safety net | Add JUnit + Turbine + Compose UI tests for ViewModels, Room DAOs, and navigation. |
| **HIGH-06** | **Dummy Firebase config & RevenueCat placeholder with dynamic `7.+` dependency** | `future-you-android/app/google-services.json`, `future-you-android/app/build.gradle.kts#L25,L137` | `"project_number": "123456789"`, `"current_key": "dummy-api-key"`, `"dummy_revenuecat_key"`, `7.+` | Non-deterministic builds; Firebase/RevenueCat crashes or dead SDK overhead at runtime | Remove unused Firebase/RevenueCat plugins until real keys exist, or pin versions and supply real config. |

---

## Medium Severity

| ID | Description | File Path | Evidence | Impact | Recommended Action |
|---|---|---|---|---|---|
| **MED-01** | **Unreachable `profile` route & empty action handlers** | `future-you-android/.../MainActivity.kt#L78`, `HomeScreen.kt#L96`, `AnalysisScreen.kt#L135-L140`, `ProfileScreen.kt#L136` | `"profile"` route never navigated to; `View all`, `Share Analysis`, `Try Again`, `Log Out` are empty `{ /* ... */ }` | Dead navigation paths and broken buttons | Wire navigation actions and implement share/retry/profile flows. |
| **MED-02** | **Non-scrolling screens clip content on smaller phones** | `future-you-android/.../OnboardingScreen.kt`, `AnalysisScreen.kt`, `ProfileScreen.kt` | Root `Column(modifier = Modifier.fillMaxSize())` without `verticalScroll` | Content (e.g. 11 topics, analysis cards) overflows off-screen | Add `verticalScroll(rememberScrollState())` or `LazyColumn`. |
| **MED-03** | **Side-effect `loadRecording` called directly in composition** | `future-you-android/.../MainActivity.kt#L71` | `analysisViewModel.loadRecording(recordingId)` inside `composable(...)` body | Relaunches Flow collection on every recomposition | Wrap in `LaunchedEffect(recordingId)` or read `SavedStateHandle` in `AnalysisViewModel`. |
| **MED-04** | **Inaccurate `.gitignore` allowing ~160 MB of binaries/caches/local config** | `.gitignore`, `future-you-android/gradle-*.zip`, `future-you-android/local.properties`, `com.javiersantos.mlmanager/` | Local SDK path (`local.properties`), `.gradle/`, `build/`, and 158 MB of zips/apks untracked at root | Bloated repo, machine-specific paths leaked if committed | Add standard Android `.gitignore` entries and move reference `.apks` outside repo. |
| **MED-05** | **Unused dependencies & `dataBinding`/`enableJetifier` overhead** | `android/app/build.gradle.kts`, `future-you-android/app/build.gradle.kts`, `gradle.properties` | `enableJetifier=true`, RxJava3, `navigation-fragment-ktx`, `dataBinding=true`, `mlkit-vision` unused | Slower builds, larger APK, KAPT overhead | Strip unused dependencies and disable Jetifier/DataBinding. |
| **MED-06** | **Release signing & ProGuard gaps** | `android/app/build.gradle.kts#L24-L27`, `future-you-android/app/proguard-rules.pro` | `android/` has `isMinifyEnabled = false`; `future-you-android/` uses `coil3.**` keep rule when dependency is `io.coil-kt:coil-compose:2.5.0` | Unprotected/unoptimized release APK; mismatched ProGuard rules | Fix ProGuard rules and configure release signing before distribution. |

---

## Low Severity

| ID | Description | File Path | Evidence | Impact | Recommended Action |
|---|---|---|---|---|---|
| **LOW-01** | **Unbranded launcher icon & `AllowBackup` warning risk** | `future-you-android/app/src/main/res/drawable/ic_launcher.xml`, `AndroidManifest.xml#L23` | Indigo `#6366F1` icon clashes with `#2E7D32` `DESIGN.md` green; `allowBackup="true"` on recording app | Visual mismatch; local user recordings backed up unexpectedly if enabled | Update launcher icon to `#2E7D32` palette; review `backup_rules.xml`. |
| **LOW-02** | **Duplicated UI helpers (`formatDuration`, `StatColumn`) & missing `contentDescription`** | `future-you-android/.../HomeScreen.kt`, `ProfileScreen.kt`, `OnboardingScreen.kt#L108` | Identical `formatDuration` and `StatColumn` in two files; emoji `"🎤"` / `"✓"` used instead of semantic vector icons | Maintenance duplication & suboptimal TalkBack output | Extract shared formatting/UI helpers and use `Icons.Rounded.*` with proper `contentDescription`. |
| **LOW-03** | **Deprecated Gradle/Compose usages** | `android/app/build.gradle.kts#L41`, `future-you-android/.../ProfileScreen.kt#L8,L125` | `-Xopt-in` deprecation warning; `Divider` deprecated in favor of `HorizontalDivider` | Compiler/lint warnings | Replace `-Xopt-in` with `-opt-in` and `Divider` with `HorizontalDivider`. |
| **LOW-04** | **`android/README.md` misrepresents implementation state** | `android/README.md` | Lists `domain/`, `remote/`, `res/raw/` Lottie/sound files, `jacocoTestReport`, and features that do not exist | Misleads developers/stakeholders | Replace with accurate documentation for the chosen canonical Android module. |
