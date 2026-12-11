# Design & ReGain Replication Audit

## 0. Reference Baseline Verification

- **Available ReGain Artifact:** `com.javiersantos.mlmanager/Regain_76.3.2159.apks` (`base.apk` + `arm64_v8a` + `xxhdpi` splits, dated `2026-12-01`).
- **Missing Written Research:** No written ReGain research document, screen teardown, color/typography spec, or UX flow specification exists in `docs/`, `audit/`, `android/`, or `future-you-android/`.
- **Web Design Spec Present:** `DESIGN.md` (`2026-11-23`) defines the editorial design system for `The Future You` web app ("warm paper `#FAF8F5`, ink `#1E1E1E`, single green accent `#2E7D32`, `Inter` 400/500/600/700, tabular numerals, 10px base radius, no pills except status dots, no gradients/glow, MOTION 1").
- **Critical Finding:** The two Android codebases follow **two completely contradictory design directions**:
  - `android/` (`2026-12-04`) claims in `android/README.md` to be "inspired by the ReGain reference app" using a 3-color teal/orange/violet palette (`#0D9488`, `#F97316`, `#7C3AED`), rounded 24–32dp pill-like containers, emoji badges, and an animated mascot (`Lumina`).
  - `future-you-android/` (`2026-12-10`) explicitly follows `DESIGN.md` (`#FAF8F5` paper, `#1E1E1E` ink, `#2E7D32` green, `Inter` font, flat 1px-bordered cards, no mascot character).

---

## A. Onboarding Audit

| Criterion | `android/` (`OnboardingScreen.kt`) | `future-you-android/` (`OnboardingScreen.kt`) |
|---|---|---|
| Steps implemented | 5 steps: `Welcome`, `Name`, `Goals`, `Notifications`, `Ready!` | 6 steps: `WELCOME`, `ROLE_GOAL`, `TOPICS`, `STYLE`, `LANGUAGES`, `COMPLETION` |
| Sequence vs Web (`OnboardingWizard.tsx`) | Diverges from web (web has `intro`, `name`, `fork` Standard vs Beta, `context`/`audience`/`pain_point` or `consent`/`deep_struggle`/`accent`/`timeline`, `confidence`). | Diverges from web (copies earlier 6-step survey labels in `strings.xml`, no `name` step, no Standard/Beta fork). |
| Layouts & typography | Centered column + character; uses `TextField` and `AnimatedCard`; missing `verticalScroll` (overflows on small screens). | `Column` with non-scrolling `SingleSelectCardGroup`/`MultiSelectCardGroup` (11 topics + 8 roles + 8 goals will clip off-screen without scroll!). |
| Transitions | `animateColorAsState` / `animateFloatAsState` on step dots only; instant `when` swap for step body. | None (`when` swap without `AnimatedContent`). |
| Buttons & choices functional? | Local `mutableStateOf` updates UI selections (`userName`, `selectedGoals`, `notificationPermission`), **except** `FilledButton(onClick = if (canProceed) onNext else null)` fails to compile (`onClick` is non-null). | **Non-functional:** `RoleGoalStep`, `TopicsStep`, `StyleStep`, `LanguagesStep` all hardcode `selectedIndex = -1 // TODO: state`, `selectedIndices = emptySet()`, and `onSelect = { }`! |
| State persistence | **Missing.** `PreferencesRepository` is never injected or called; `userName` & `selectedGoals` are lost on completion. | **Missing in UI.** `OnboardingViewModel` has Room persistence (`markOnboardingComplete()`), but `OnboardingScreen` does not take/use `OnboardingViewModel` at all! |
| Validation & error states | `canProceed` checks `userName.isNotBlank()` / `selectedGoals.isNotEmpty()`; no inline error text. | `OnboardingViewModel.isStepValid()` exists (e.g., 2–4 topics), but `OnboardingScreen` ignores it and lets "Continue" advance unconditionally. |
| Skip & back navigation | `Back` button shown when `currentStep > 0`; `onboarding_skip` string exists in `strings.xml` but no Skip UI exists. | `Back` button shown when `currentStep > 0`; `skip` string exists in `strings.xml` but no Skip UI exists; system back press not handled between steps. |
| Destination reached | Calls `onComplete` -> navigates to `dashboard` (never sets `hasCompletedOnboarding`). | Calls `onComplete` -> `MainActivity` marks onboarding complete with empty `OnboardingViewModel` fields and navigates to `home`. |

---

## B. Character Audit (`Lumina`)

- **`future-you-android/`:** **Not implemented.** Contains no character classes, animations, or mascot UI (consistent with `DESIGN.md`: *"A coach who respects you, not a mascot"* — though `WelcomeStep` leaves a `120.dp` circle with `"🎤"` labeled `"Placeholder for future coach illustration"`).
- **`android/` (`character/` package):**
  - `CharacterState.kt`: Defines 12 states (`IDLE`, `LISTENING`, `THINKING`, `SPEAKING`, `ENCOURAGING`, `CELEBRATING`, `HAPPY`, `CONCERNED`, `SLEEPING`, `REACTING_POSITIVE`, `REACTING_NEUTRAL`, `TRANSITIONING`) and 20 `CharacterAnimation` enum entries.
  - `CharacterViewModel.kt`: Implements coroutine timers for `speak()`, `react()`, `celebrate()`, `encourage()`, `startIdleBehavior()`. However, `triggerMicroAnimation()` is an empty stub (`// This would be handled by the Compose layer`), and `startListeningBehavior()`/`startThinkingBehavior()` only call that empty stub.
  - `CharacterComposable.kt`:
    - **Static/Missing Lottie:** `getLottieResourceId()` returns `0` for all 20 animations; `res/raw/` does not exist.
    - **Broken Canvas Fallback (`SimpleCharacter`):** Renders a rounded rectangle (`0.85f` size) with `CharacterEyes`, `CharacterMouth`, and emoji `StateIndicator`. Does **not** compile (`progress.animateTo` on `Float`, `androidx.compose.ui.graphics.Canvas`, `Paint.Style.Fill`, `Triple` destructuring via `a to b to c`, `autoBlink` declared with `val` instead of `var`, `animateFloatAsState` called inside `graphicsLayer` draw scope!).
    - **Interaction & positioning:** `CharacterContainer` in `CommonComponents.kt` calls `viewModel.transitionTo(state)` directly during composition on every recomposition, and `onClick` uses `detectTapGestures` without visual press feedback.

---

## C. Theme and Color Palette Audit

| Token / Element | `DESIGN.md` (Web Reference) | `android/` (`Color.kt` / `colors.xml`) | `future-you-android/` (`Color.kt` / `colors.xml`) |
|---|---|---|---|
| Background | `#FAF8F5` (`40 20% 98%` warm paper) | `#FAFAF9` (Stone 50) / Dark `#0C0A09` | `#FAF8F5` (Exact `DESIGN.md` match) |
| Primary | Deep green (`167 76% 28%`) | `#0D9488` (Teal 600) | `#2E7D32` (Deep Green) |
| Secondary | Muted foreground (`#6B6B6B`) | `#F97316` (Orange 500) | `#6B6B6B` (Muted warm grey) |
| Tertiary / Accent | Slate blue (data only) | `#7C3AED` (Violet 600) | `#2E7D32` (reuses primary) |
| Surface / Card | `#FFFFFF` | `#FFFFFF` | `#FFFFFF` |
| Ink / OnBackground | `#1E1E1E` (`220 20% 12%`) | `#1C1917` | `#1E1E1E` |
| Border / Outline | `#DBD8D5` (`220 14% 88%`) | `#D6D3D1` / `#E7E5E4` | `#DBD8D5` |
| Warning / Error | `#E8A81A` / `#BA1A1A` | `#F59E0B` / `#DC2626` | `#E8A81A` / `#BA1A1A` |
| Dark theme support | Token set defined; light-only active | `DarkColorScheme` + `isSystemInDarkTheme()` (non-compiling) | `DarkColors` defined; `FutureYouTheme(darkTheme = false)` light-only |
| Consistency | Coherent | **Broken:** `TheFutureYouTheme` defined twice (`Color.kt` & `Theme.kt`); `themes.xml` uses `AppCompat` + `MaterialComponents`; `ic_splash_logo.xml` uses `#0D9488` | **Mostly coherent**, except `ic_launcher.xml` uses unbranded indigo `#6366F1`! |

---

## D. Design System Audit

- **Typography:**
  - `android/Typography.kt`: Uses `FontFamily.Default` (system Roboto), not Inter; uses M3 scale (`57sp` down to `11sp`).
  - `future-you-android/Type.kt`: Defines `InterFontFamily` and `InterTabularFontFamily` (`fontFeatureSettings = "tnum"`), plus `DataTextStyles` (`48sp`–`12sp`). However, `res/font/inter_*.xml` are **broken Google Play Services downloadable font XMLs** referencing missing `@array/com_google_android_gms_fonts_certs`.
- **Shapes & Spacing:**
  - `android/Shape.kt`: `4/8/16/24/32dp` + pill buttons (`25dp`–`50dp` radius). No centralized `Spacing` object.
  - `future-you-android/Shape.kt` & `Theme.kt`: `4/8/10/12/28dp` (`10dp` medium base per `DESIGN.md`), `Spacing` (`4/8/16/24/32/48dp`), `Elevation` (`0/1/8/16dp`).
- **Components & Duplication:**
  - `android/CommonComponents.kt`: `BottomNavigationBar`, `RecordingFab`, `RecordingPulseRing`, `CharacterContainer`, `ProgressRing`, `StreakIndicator`, `AnimatedCard`. Uses `shadowElevation = 8.dp`, `RoundedCornerShape(24.dp)` bottom bar, and Swift `nil`.
  - `future-you-android/Theme.kt`: Defines `PrimaryButton`, `OutlinedButton`, `GhostButton`, `DestructiveButton`, `StandardCard`, `ElevatedCard`, `StandardTextField`, `StandardChip`, `StandardSwitch`—none compile due to invalid M3 parameters and missing imports.
  - **Missing UI System Coverage (both projects):** No dialogs, no bottom sheets, no snackbars/toasts, no loading skeletons, no global error banners, and duplicated local `formatDuration()`/`StatColumn()` functions across `HomeScreen.kt` and `ProfileScreen.kt`.

---

## E. Motion and Interactions Audit

| Interaction / Motion | `android/` | `future-you-android/` | Runtime Status |
|---|---|---|---|
| Screen transitions | None configured in `AppNavHost` | None configured in `NavHost` | Not compiled / not running |
| Character animation | Code drafted (`animateFloatAsState`, `LottieAnimation`) | None | Not compiled; Lottie files missing |
| Recording pulse ring | `RecordingPulseRing` (`pulse.animateTo` invalid on `Float`) | `RecordingScreen` (`animateFloatAsState` with `infiniteRepeatable` — note violates `DESIGN.md` *"Forbidden: infinite pulse"*) | Not compiled |
| Button press / card states | `AnimatedCard` uses `pressed` `val` (cannot mutate!) & `onTapCancel` (non-existent) | `StandardCard` passes nullable `onClick` to non-nullable `Surface(onClick=...)` | Not compiled |
| Progress indicators | `ProgressRing` (`Canvas` API errors) & `LinearProgressIndicator(cornerRadius = 3.dp)` (invalid param) | `ProgressIndicator(...)` (invalid M3 composable name) | Not compiled |
| Gestures & scrolling | Nested `LazyColumn` inside `LazyColumn` (`AnalysisScreen`, `ProfileScreen`, `SettingsScreen`); non-scrolling `Column` on `DashboardScreen` & `OnboardingScreen` | Non-scrolling `Column` on `OnboardingScreen`, `AnalysisScreen`, `ProfileScreen` (clips on small screens) | Not compiled |
| Reduced motion (`prefers-reduced-motion`) | Not checked (`AccessibilityManager` / animator duration scale ignored) | Not checked | Not implemented |
