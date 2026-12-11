# Gradle Build Audit & Root-Cause Investigation

## 1. Executive Diagnosis: Why Are Gradle Builds Running Repeatedly?

Inspection of all 35+ December 2026 daemon logs in `C:\Users\Yash\.gradle\daemon\` (`8.5` and `8.7`) and active OS processes establishes **definitively**:

**Repeated Gradle runs are NOT automated testing or normal verification.** They are the result of **three compounding triggers**:

1. **AI Agent Retry Loops on Unresolved Build Failures (`HERMES_AGENT` on Dec 4; `OPENCODE` on Dec 11):**
   - On **2026-12-04 (09:24–10:18)**, `HERMES_AGENT` ran **15 consecutive failing CLI Gradle builds** against `android/` (`daemon-19708` through `daemon-26384`). Each edit fixed one DSL/XML error only to hit the next failure (`ext` unresolved -> `KotlinCompile` DSL error -> Kotlin 2.0 Compose compiler plugin error -> `:app:debugCompileClasspath` resolution -> unescaped `&` in `strings.xml` lines 72 & 113 -> `LinkApplicationAndroidResourcesTask` -> `kaptGenerateStubsDebugKotlin` failing with `e: Could not load module <Error module>`), ending with two aborted/hung builds (`daemon-15732`, `daemon-26384`).
   - On **2026-12-11 (00:27–00:41)**, OpenCode (`OPENCODE_SESSION_ID`) ran **9 consecutive failing CLI Gradle builds** against `future-you-android/` (`daemon-18416` through `daemon-20492`): missing `google-services.json` -> missing `.debug` package entry -> `continue` Java keyword in `strings.xml` -> Manifest merger errors -> **5 identical consecutive failures** in `:app:processDebugResources` (`LinkApplicationAndroidResourcesTask$TaskAction`) caused by missing `@array/com_google_android_gms_fonts_certs`.
2. **IDE Extension Background Sync (`vscjava.vscode-gradle` `GradleServer`):**
   - On **2026-12-04 (08:46–09:23)**, `vscjava.vscode-gradle-3.18.0-universal` (`GradleServer`) ran 4 daemons (`21968`, `5692`, `20928`, `4444`) repeatedly failing to configure `android/build.gradle.kts`.
   - On **2026-12-11 (10:36:54–present)**, `GradleServer` (PID `20800`, started by Antigravity IDE) automatically launched `GradleDaemon 8.7` (PID `2236`, `-Xmx2048m`, idle timeout 3h) and executed Tooling API model queries (`daemon-2236.out.log`). Every time the workspace opens or Gradle files are touched, `vscjava.vscode-gradle` spins up a daemon.
3. **Android Studio JDK / Wrapper Version Mismatches (2026-12-10 23:36–23:47):**
   - `daemon-7756` (Android Studio JBR / Gradle 8.5) crashed on `Unsupported class file major version 69` (Java 25 incompatible with Groovy/Gradle 8.5).
   - `daemon-22828` (Gradle 8.5) failed AGP 8.5.2's Gradle version check (`Failed to apply plugin 'com.android.internal.version-check'`).
   - `daemon-20624` (Gradle 8.7) succeeded only on Gradle **sync / configuration** (`BUILD SUCCESSFUL`), *not* APK compilation.

---

## 2. Historical Daemon Log Forensic Summary (`C:\Users\Yash\.gradle\daemon\`)

| Date / Time Window | Gradle Ver | Client / Trigger | Target Project | Count & Outcome | Primary Failure / Behavior |
|---|---|---|---|---|---|
| `2026-12-04 08:46–09:23` | `8.7` | `vscjava.vscode-gradle` (`GradleServer`) | `android/` | 4 daemons, all failed | `Unresolved reference: ext`, `compose_version`, `kotlin_version` in `android/build.gradle.kts` |
| `2026-12-04 09:24–10:03` | `8.7` | `HERMES_AGENT` CLI | `android/` | 13 daemons, all `BUILD FAILED` | Cascade: `KotlinCompile`, Kotlin 2.0 Compose, `strings.xml` `&`, `LinkApplicationAndroidResourcesTask`, `kaptGenerateStubsDebugKotlin` (`<Error module>`) |
| `2026-12-04 10:05–10:18` | `8.7` | `HERMES_AGENT` CLI | `android/` | 2 daemons (`15732`, `26384`), incomplete | Terminated mid-build without `BUILD SUCCESSFUL`/`FAILED`; `AAPT2 Idle daemon unexpectedly exit` |
| `2026-12-10 23:36–23:40` | `8.5` | Android Studio / CLI | `future-you-android/` | 2 daemons (`7756`, `22828`), failed | `Unsupported class file major version 69`; AGP 8.5.2 plugin version check requires Gradle 8.7 |
| `2026-12-10 23:47–00:26` | `8.7` | IDE / CLI | `future-you-android/` | 1 daemon (`20624`), 4 syncs ok, 2 failed | Syncs succeeded; `baselineProfiles` DSL error failed |
| `2026-12-11 00:27–00:41` | `8.7` | `OPENCODE` CLI | `future-you-android/` | 9 daemons (`18416`–`20492`), all `BUILD FAILED` | `google-services.json` -> `.debug` client -> `continue` keyword -> Manifest merger -> 5x `processDebugResources` (`com_google_android_gms_fonts_certs`) |
| `2026-12-11 10:36–present` | `8.7` | `vscjava.vscode-gradle` (PID `20800`) | Workspace IDE sync | 1 active daemon (`2236`), Tooling API `Success` | Background IDE Gradle model sync keeping daemon alive |

*(Note: Two `9.3.1` logs on Dec 4 at 09:47–10:42 in `C:\Users\Yash\.gradle\daemon\9.3.1\` belonged to unrelated projects `Getreel\App\android` and `G:\App\android`.)*

---

## 3. Controlled Build Verification Results (Executed During Audit)

**Environment Observed:**
- `JAVA_HOME`: `C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot` (`openjdk 17.0.21.1`)
- `ANDROID_HOME`: `C:\Users\Yash\AppData\Local\Android\Sdk`
- All commands invoked with `--no-daemon --console=plain` using each project's `gradlew.bat` (Gradle `8.7`). Zero project files were modified.

### A. `android/` (`com.thefutureyou.app`)

| Command | Status | Exit Code | Duration | Warnings / Notes | First Meaningful Failure | Artifact Generated |
|---|---|---:|---:|---|---|---|
| `.\gradlew.bat projects --no-daemon` | `BUILD SUCCESSFUL` | `0` | 13s | `Configuration on demand is an incubating feature.` | None | None |
| `.\gradlew.bat tasks --no-daemon --console=plain` | `BUILD SUCCESSFUL` | `0` | 12s | Standard build/verification/install tasks listed | None *(Note: earlier `--group=build --group=verification` failed with exit `1` because Gradle `--group` takes a single value)* | None |
| `.\gradlew.bat assembleDebug --no-daemon --console=plain` | `BUILD FAILED` | `1` | 1m 2s | `w: Argument -Xopt-in is deprecated.` | `:app:kaptGenerateStubsDebugKotlin` -> `e: Could not load module <Error module>` (33 tasks: 4 executed, 29 up-to-date) | **None** (no `.apk`) |
| `.\gradlew.bat testDebugUnitTest --no-daemon --console=plain` | `BUILD FAILED` | `1` | 28s | `w: Argument -Xopt-in is deprecated.` | `:app:kaptGenerateStubsDebugKotlin` -> `e: Could not load module <Error module>` (20 tasks: 3 executed, 17 up-to-date) | None |
| `.\gradlew.bat lintDebug --no-daemon --console=plain` | `BUILD FAILED` | `1` | 33s | `w: Argument -Xopt-in is deprecated.` | `:app:kaptGenerateStubsDebugKotlin` -> `e: Could not load module <Error module>` (21 tasks: 4 executed, 17 up-to-date) | None |
| `.\gradlew.bat assembleRelease --dry-run --no-daemon --console=plain` | `BUILD SUCCESSFUL` (task graph only) | `0` | 12s | Configuration graph valid; actual execution blocked by same `:app:kaptGenerateStubsReleaseKotlin` errors | N/A (`--dry-run`) | None |

### B. `future-you-android/` (`com.yash.futureyou`)

| Command | Status | Exit Code | Duration | Warnings / Notes | First Meaningful Failure | Artifact Generated |
|---|---|---:|---:|---|---|---|
| `.\gradlew.bat projects --no-daemon` | `BUILD SUCCESSFUL` | `0` | 12s | Clean configuration of `:app` | None | None |
| `.\gradlew.bat tasks --no-daemon --console=plain` | `BUILD SUCCESSFUL` | `0` | 14s | Standard tasks listed | None | None |
| `.\gradlew.bat assembleDebug --no-daemon --console=plain` | `BUILD FAILED` | `1` | 23s | 32 tasks: 2 executed, 30 up-to-date | `:app:processDebugResources` -> `font/inter_*.xml:6: error: resource array/com_google_android_gms_fonts_certs not found` | **None** (no `.apk`) |
| `.\gradlew.bat testDebugUnitTest --no-daemon --console=plain` | `BUILD FAILED` | `1` | 18s | 19 tasks: 3 executed, 16 up-to-date | `:app:processDebugResources` -> `array/com_google_android_gms_fonts_certs not found` | None |
| `.\gradlew.bat lintDebug --no-daemon --console=plain` | `BUILD FAILED` | `1` | 17s | 20 tasks: 4 executed, 16 up-to-date | `:app:processDebugResources` -> `array/com_google_android_gms_fonts_certs not found` | None |
| `.\gradlew.bat assembleRelease --dry-run --no-daemon --console=plain` | `BUILD SUCCESSFUL` (task graph only) | `0` | 16s | Configuration graph valid; actual execution blocked by missing font certs + Kotlin errors + unset `KEYSTORE_*` env vars | N/A (`--dry-run`) | None |

---

## 4. Secondary Failure Layer (Hidden Behind Current Build Stoppers)

- **In `future-you-android/`:** Fixing `processDebugResources` (`com_google_android_gms_fonts_certs`) will immediately expose **Kotlin compilation errors** in `Theme.kt`, `MainActivity.kt`, `OnboardingScreen.kt`, `HomeScreen.kt`, `RecordingScreen.kt`, `AnalysisScreen.kt`, and `ProfileScreen.kt` (missing Compose/Hilt imports, recursive `MaterialTheme.colorScheme` getter, `backStackEntry.getString()`, `Icons.Filled.*` called as functions, `ProgressIndicator` typo).
- **In `android/`:** `kaptGenerateStubsDebugKotlin` masks dozens of Kotlin/Compose errors across `AppModule.kt`, `PreferencesRepository.kt`, `AppNavHost.kt`, `Color.kt`/`Theme.kt`, `CharacterComposable.kt`, `CommonComponents.kt`, `SoundSystem.kt` (missing `R.raw.*`), and all 9 screens (including Swift `nil`).
- **Incremental / Cache Observations:** Both projects exhibit normal Gradle 8.7 incremental task caching (`UP-TO-DATE` on manifest/assets/dex tasks). There is **no** infinite build loop inside Gradle itself; repeated runs were solely external retries on broken builds plus IDE GradleServer startup.
