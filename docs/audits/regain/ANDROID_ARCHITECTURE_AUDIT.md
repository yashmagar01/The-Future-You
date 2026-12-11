# Android Architecture Audit

This audit covers **both** Android codebases present on the `Regain` branch:
1. **`android/`** (`com.thefutureyou.app`, created 2026-12-04)
2. **`future-you-android/`** (`com.yash.futureyou`, created 2026-12-10 to 2026-12-11)

---

## 1. Technology Stack Comparison

| Attribute | `android/` (`com.thefutureyou.app`) | `future-you-android/` (`com.yash.futureyou`) |
|---|---|---|
| Gradle Wrapper | `8.7` (`gradle-8.7-bin.zip`) | `8.7` (`gradle-8.7-bin.zip`; leftover `gradle-8.5-bin.zip` & `gradle-8.5/` present) |
| AGP Version | `8.5.2` (dual `buildscript` + `plugins` block) | `8.5.2` (`plugins` block) |
| Kotlin Version | `1.9.24` | `1.9.23` |
| Compose Compiler Ext | `1.5.14` | `1.5.11` |
| Compose BOM | `2024.02.00` | `2024.06.00` |
| JDK Requirement | `JavaVersion.VERSION_17`, `jvmTarget = "17"` | `JavaVersion.VERSION_17`, `jvmTarget = "17"` |
| `compileSdk` / `targetSdk` / `minSdk` | `34` / `34` / `24` | `34` / `34` / `24` |
| Version Catalog (`libs.versions.toml`) | Not present (properties in `gradle.properties` + hardcoded in `app/build.gradle.kts`) | Not present (local `val`s in `app/build.gradle.kts`) |
| DI Framework | Hilt `2.52` (broken `AppModule.kt` imports `com.google.dagger.*`) | Hilt `2.50` (`DatabaseModule`, `RepositoryModule`, `@HiltViewModel`s) |
| Local Persistence | DataStore Preferences `1.1.1` (broken `PreferencesRepository.kt`); Room `2.6.1` declared in Gradle, **0 Room classes** | Room `2.6.1` (`FutureYouDatabase`, `RecordingDao`, `UserProfileDao`, converters) + DataStore `1.1.1` declared in Gradle (unused) |
| Networking | Retrofit `2.11.0`, OkHttp `4.12.0`, Moshi `1.15.1` declared in Gradle, **0 network classes** | None declared, **0 network classes** |
| Media / Camera / ML | CameraX `1.4.0`, Media3 `1.4.1`, Lottie `6.3.0` declared, **0 CameraX/Media3 usage** | Media3 `1.4.0` declared + missing `.data.remote.MediaPlaybackService` in manifest, **0 usage** |
| Firebase / Billing | None | Firebase BOM `32.8.0` + `google-services` `4.4.2` + RevenueCat `7.+` declared, **0 Kotlin usage**, dummy `google-services.json` |
| `buildFeatures` | `compose = true`, `viewBinding = true`, `dataBinding = true` | `compose = true`, `viewBinding = true` |
| Release Config | `isMinifyEnabled = false`, no signing config | `isMinifyEnabled = true`, `isShrinkResources = true`, env-var `signingConfigs.release`, `debug` adds `.debug` suffix |

---

## 2. Detailed Inspection of `android/` (`com.thefutureyou.app`)

### Configuration & Build Files
- `android/settings.gradle.kts`: `rootProject.name = "TheFutureYou"`, `include(":app")`.
- `android/build.gradle.kts`: Mixes both `buildscript {}` and `plugins {}` with `extra(...)` calls; declares `hiltVersion = "2.51.1"` at root while `android/gradle.properties` says `2.52` and `android/app/build.gradle.kts` hardcodes `2.52`.
- `android/app/build.gradle.kts`:
  - Duplicates `freeCompilerArgs` in both `kotlinOptions` and `tasks.withType<KotlinCompile>()`.
  - Declares explicit `1.5.14` versions on `androidx.compose.ui:ui-test-junit4:1.5.14`, `ui-test-manifest:1.5.14`, `ui-tooling:1.5.14`, overriding the Compose BOM (`2024.02.00` -> Compose `1.6.1`).
  - Declares `androidx.compose.runtime:runtime-rxjava3` and `androidx.datastore:datastore-preferences-rxjava3` with zero RxJava usage.
  - Declares `androidx.navigation:navigation-fragment-ktx` alongside `navigation-compose` with zero Fragments.
  - Enables `dataBinding = true` and `viewBinding = true` in a pure-Compose app, forcing `kapt` to run data-binding stub generation.

### Implementation & Structural Findings
- **DI (`AppModule.kt`):** Fails to compile: imports `com.google.dagger.Module` / `Provides` instead of `dagger.*`, omits `@ApplicationContext` import, calls `context.preferencesDataStore("tfy_preferences")` as a method instead of a top-level property delegate, and references non-existent `androidx.datastore.preferences.PreferencesDataStore`.
- **Persistence (`PreferencesRepository.kt`):** Uses removed DataStore 1.0 alpha API `preferencesKey<T>` (instead of `booleanPreferencesKey`, etc.), assigns `null` to `MutablePreferences` (`it[KEY] = null` instead of `it.remove(KEY)`), and passes a lambda returning `Unit` to `dataStore.updateData`. Never injected by any screen!
- **Navigation (`AppNavHost.kt`):** Uses non-existent `androidx.compose.material.icons.filled.Icon` (instead of `ImageVector`), omits `@Composable` import, references undefined `$topicId` in route template, calls non-existent `backStackEntry.getString()`, and defines a nested `navigation(route = "main_app")` whose `BottomNavigationBar` is manually placed inside every screen using `NavHostController(LifecycleOwner::getLifecycle)` (invalid constructor!).
- **Manifest (`AndroidManifest.xml`):** Retains deprecated `package="com.thefutureyou.app"` attribute (already set via `namespace`), requests `FOREGROUND_SERVICE_MEDIA_PROJECTION`, `FOREGROUND_SERVICE_CAMERA`, `FOREGROUND_SERVICE_MICROPHONE`, and `READ_EXTERNAL_STORAGE` despite having no foreground services or camera/audio recording code, and sets `android:required="true"` on `camera` and `microphone` hardware features.

---

## 3. Detailed Inspection of `future-you-android/` (`com.yash.futureyou`)

### Configuration & Build Files
- `future-you-android/settings.gradle.kts`: `rootProject.name = "FutureYou"`, `include(":app")`.
- `future-you-android/app/build.gradle.kts`:
  - Uses `compose-bom:2024.06.00`, Kotlin `1.9.23`, Compose compiler `1.5.11`.
  - Uses dynamic version `com.revenuecat.purchases:purchases-hybrid-common:7.+` (non-deterministic build).
  - Applies `com.google.gms.google-services` with a fabricated `app/google-services.json` (`project_number: "123456789"`, `current_key: "dummy-api-key"`).
  - Sets `manifestPlaceholders["REVENUECAT_API_KEY"] = "dummy_revenuecat_key"`.
  - Sets `debug` `applicationIdSuffix = ".debug"`.

### Implementation & Structural Findings
- **Architecture:** Follows a clean 3-layer split (`data/` -> `domain/` -> `presentation/`) with Room `FutureYouDatabase` (`Recording`, `UserProfile`), `DateConverter`, `ListConverter`, DAOs, repository interfaces + implementations, and Hilt modules (`DatabaseModule`, `RepositoryModule`).
- **Critical Architectural / Compile Defects:**
  - `MainActivity.kt` attempts `private val onboardingViewModel: OnboardingViewModel by hiltViewModel()` at class-property level (invalid: `hiltViewModel()` is `@Composable`) and imports `com.yash.futureyou.presentation.onboarding.OnboardingViewModel` (actual package is `com.yash.futureyou.presentation.viewmodel.OnboardingViewModel`).
  - `MainActivity.kt` calls `backStackEntry.getString()!!` instead of `backStackEntry.arguments?.getString("recordingId")`.
  - `Theme.kt` defines recursive extension properties `val MaterialTheme.colorScheme: ColorScheme @Composable get() = LocalColorScheme.current` (where `LocalColorScheme`, `LocalTypography`, `LocalShapes` do not exist) and calls non-existent/unimported M3 APIs (`ButtonDefaults.primaryButtonColors`, `ChipDefaults.filterChipColors`, `TextFieldDefaults.textFieldColors`, `Surface(onClick = nullable)`).
  - `AndroidManifest.xml` registers `<service android:name=".data.remote.MediaPlaybackService" .../>` which **does not exist** anywhere in `future-you-android/`.
  - `res/font/inter_*.xml` reference `@array/com_google_android_gms_fonts_certs`, which does not exist in `res/values/`.

---

## 4. Answers to Phase 3 Audit Questions

1. **Is this a genuinely native Android application?** Both `android/` and `future-you-android/` are native Kotlin + Jetpack Compose Android Gradle projects (not WebView/Capacitor wrappers), though neither compiles yet.
2. **Is Jetpack Compose being used correctly?** **No.** Both codebases suffer from hallucinated/non-existent Compose APIs, missing imports, invalid `Canvas`/`Paint.Style`/`TextFieldDefaults`/`ProgressIndicator` calls, nested `LazyColumn`s in `android/`, and calling `hiltViewModel()` outside `@Composable` scope in `future-you-android/`.
3. **Is the architecture maintainable?** `android/` is **not** maintainable as written (no `domain/` or `data/repository` layer beyond a broken `PreferencesRepository`, logic coupled inside screen files). `future-you-android/` has a **sound layered structure** (`data`/`domain`/`presentation`/`di`) once its compile errors and missing implementations are fixed.
4. **Are modules organized sensibly?** Single `:app` module in each project is appropriate for an MVP, but having **two separate root Android projects** (`android/` and `future-you-android/`) is an organizational hazard.
5. **Are there unnecessary dependencies?** **Yes.** `android/` pulls RxJava3 Compose/DataStore, `navigation-fragment-ktx`, `dataBinding`, `camera-mlkit-vision`, CameraX, Lottie, Retrofit, Moshi, and Room without using them. `future-you-android/` pulls Firebase (`auth`, `analytics`, `crashlytics`), RevenueCat (`7.+`), WorkManager, DataStore, Media3, and Coil without using any of them in Kotlin code.
6. **Are there dependency conflicts / mismatches?** **Yes.** `android/gradle.properties` lists `material3Version=1.3.0-alpha11` and `hiltVersion=2.52`, root `build.gradle.kts` uses Hilt `2.51.1`, and `app/build.gradle.kts` hardcodes Compose `1.5.14` test/tooling artifacts alongside BOM `2024.02.00` (Compose `1.6.1`). `future-you-android/` mixes `purchases-hybrid-common:7.+` dynamic versioning and an older `coil-compose:2.5.0` / `coroutines:1.7.3` alongside BOM `2024.06.00`.
7. **Are any libraries deprecated or incorrectly configured?** Yes: `android.enableJetifier=true` is enabled unnecessarily in both projects; `android/` uses removed DataStore `preferencesKey<T>` and deprecated `-Xopt-in`; `future-you-android/` uses deprecated `Divider` and `TextFieldDefaults.textFieldColors` signatures.
8. **Are debug and release builds configured correctly?** **No.** `android/` has `isMinifyEnabled = false` on release and no signing config; `future-you-android/` enables R8 + resource shrinking on release (`isMinifyEnabled = true`), but relies on dummy `google-services.json`, dummy RevenueCat placeholder, and unset `KEYSTORE_*` env vars, and cannot assemble debug or release.
