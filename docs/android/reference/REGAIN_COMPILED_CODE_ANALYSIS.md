# ReGain Compiled Code Analysis (`ai.regainapp` v78.4.2204)

**Document ID:** `DEX-CODE-001`  
**Analyzed:** 2026-12-14 (UTC)  
**Tools:** REA CLI `7.1.0` (`jadx-headless-mcp 0.8.0`), standalone `jadx 1.5.6 --no-res --single-class`, and custom Python DEX parser for class/string/int-constant indexing.

---

## 1. Obfuscation & Package Partitioning

Out of **33,574** raw DEX `class_defs` (`classes.dex`: 13,442, `classes2.dex`: 153, `classes3.dex`: 11,421, `classes4.dex`: 8,558; REA `class_count`: 30,581), **R8 shrunk and renamed** the majority of Jetpack Compose UI, ViewModel, and navigation classes into short obfuscated packages (`c.*`, `U.*`, `Uc.*`, `Fa.*`, `Nv.*`, `Sv.*`, `Lh.*`, `ak.*`, `k0.*`, etc.).

Only **845** classes retained `ai.blox100.*` or `ai.regainapp.*` names (typically `@Keep`, Activities/Services/Receivers, Gson/Kotlinx-Serialization models, Room entities/DAOs, WorkManager workers, and domain DTOs).

### 1.1 Major App-Owned Subpackages (Retained Names)

| Package | Class Count | Responsibility |
|---|---:|---|
| `ai.blox100.feature_focus_timer` | 394 | Focus timer, groups, live reactions, reflections, tags, schedules |
| `ai.blox100.workers` | 36 | Sync workers (`SyncCategoriesThemesAndMetaWorker`, `SyncUserDisplayProfileWorker`, etc.) |
| `ai.blox100.feature_user_signin` | 28 | Google/user sign-in, `UserProfile`, backup restore |
| `ai.blox100.widget` | 28 | Glance home-screen widgets (Pro Pass, Study Streak, Phone Unlock) |
| `ai.blox100.feature_onboarding` | 26 | Exam search models, review deserializer |
| `ai.blox100.feature_productive_mode` | 24 | YouTube/browser productive mode |
| `ai.blox100.broadcastReceivers` | 20 | Alarms, notifications, device admin, navigation receiver |
| `ai.blox100.feature_subscription` | 20 | Pricing/experiment DTOs, paywall variant info |
| `ai.blox100.core` | 19 | Preferences (`UserPrefBoolean`), Room converters |
| `ai.blox100.feature_block_shorts` | 18 | Shorts/reels blocking + post-nav actions |
| `ai.blox100.feature_notification_batching` | 18 | Notification inbox/batching |
| `ai.regainapp.payments` | 17 | Razorpay/checkout/invoices |
| `ai.blox100.feature_app_usage_stats` / `feature_app_limit` / `feature_block_website` | 15 / 14 / 10 | App usage/limit/blocking |
| `ai.blox100.feature_invite_flow` | 15 | Group invites & referrals |
| `ai.blox100.services` | 11 | Monitoring, accessibility, FCM, media playback |
| `ai.blox100.feature_mcp` | 10 | MCP profile/screen-time DTOs |
| `ai.blox100.feature_study_goal_home` | 7 | Daily study goals, stamps, streak reminder/home receiver |
| `ai.blox100.feature_ai_coach` | 3 | `AICoachDataBase`, `AICoachDataBase_Impl`, `AICoachResponseData` |
| `ai.blox100.feature_user_theme` | 3 | User selectable themes (`UserAvailableTheme`, `UserThemesResponse`) |
| `ai.blox100.core_analytics` | 6 | Analytics + screenshot upload worker |

### 1.2 Major Third-Party Packages (Top DEX Def Counts)
`com.revenuecat` (3,601), `com.google` (961), `ch.qos` Logback (460), `com.razorpay` (219), `j$.time` desugar (146), `androidx.camera` (103), `androidx.datastore` (82), `androidx.glance` (74), `androidx.fragment` (72), `androidx.lifecycle` (70), `androidx.media3` (60), `org.slf4j` (57), `com.posthog` (49), `com.segment` (33), `androidx.credentials` (30), `com.facebook` (27), `retrofit2.http` (25), `androidx.work` (21), `kotlinx.serialization` (20), `com.canhub` (10), plus `com.airbnb.android.showkase` (manifest + strings), AndroidSVG (`p694y3.c`), Compose Lottie (`Uf.c` / `Ug.g`), OpenPanel, and Jitsu.

---

## 2. Inspected Classes & Evidence Trace

| Class / Method | Provider | Evidence ID / Output | Key Findings (DIRECT) |
|---|---|---|---|
| `ai.blox100.HomePageActivity` (66 methods, 23 fields) | REA `inspect_android_class` + `jadx 1.5.6 --single-class` | `ev_f11a23a8...`, `src_targeted/ai_blox100_HomePageActivity.java` | Hilt-injected `AppCompatActivity` (`@Keep`) implementing RevenueCat `UpdatedCustomerInfoListener`. Uses `androidx.core.splashscreen` (`viewModel.f84559U.getValue() instanceof y7.w`), edge-to-edge light icons on dark bars, hardcoded `setNavigationBarColor("#0D0D0D")`, Play In-App Updates (`appUpdateManager`), deep links (`join.regainapp.ai`, `gift.regainapp.ai`), `initRazorpay()`, and Compose root `p103di.f.a(this, ... c.Z(...))`. |
| `ai.blox100.MyApplication.onCreate()` | REA `inspect_android_method` | `ev_56c22670...` | Configures Logback (`BasicLogcatConfigurator`), initializes `c68Experience`, `appInstanceIdHelper`, OpenPanel meta identifiers, Jitsu dual-write (`IS_JITSU_USER_IDENTIFIED_DUAL_WRITE_V1`), and logs init durations (`time_taken_ms`). |
| `U.k.e(...)` (`LottieAnimationWrapper`) | `jadx 1.5.6 --single-class` | `src_targeted/U_k.java:992-1330` | Shared Compose Lottie wrapper (`testTag`/semantic `"lottieanimationwrapper_clickable_1"`). Parameters: `isPlaying`, `Modifier`, `rawResId`, `lottieSpec`, `loop` (`Integer.MAX_VALUE` vs `1`), `ContentScale`, `onClick`, `onComplete`. Wraps `Uf.c.m` + `Ug.g.p` and triggers completion side effects via `C4629x`. |
| `Uc.j` (Rega Focus Bubble) | `jadx 1.5.6 --single-class` | `src_targeted/Uc_j.java:10465-10502` | `regaftbubble_no_ripple_clickable_4`: renders `R.raw.loading_rega` via `U.k.e(...)` when `z16` (loading) is true, `U.c.s(...)` when `z17` is true, or static `Image(..., "mascot")` otherwise. |
| `Ct.b.m(...)` (Group Live Focus) | REA `inspect_android_method` | `ev_e40dceb6...` | Compose composable displaying `GroupLiveFocusData` and `GroupReactionEntity`. Uses `R.raw.fg_focusing_lottie` (defaulting icon/text sizing `24dp`/`18dp`, typography `U5.f41914k`, `Lh.b.f18468E`) and dispatches emoji reaction Lotties (`clap`, `salute`, `wow`). |
| `Fa.c0.invoke(...)` (Intro Screen Hero) | `jadx 1.5.6 --single-class` | `src_targeted/Fa_c0.java:111-200` | `AnimatedVisibility` host that layers two translucent concentric white circles (`0.1f` alpha, `299dp` & `170dp` scaled by `f10`) behind `R.raw.intro_screen` Lottie (`U.k.e(..., loop=true)`). Falls back to auto-advancing `HorizontalPager` when a list of slides is supplied. |
| `Nv.g` (`SvgAssetManager`) & `Sv.i` (`PeepsConfig`) | `jadx 1.5.6 --single-class` | `src_targeted/Nv_g.java`, `Sv_i.java`, `Sv_e.java`, `Pv_i.java` | Dynamic Open Peeps SVG avatar composer using AndroidSVG, template color substitution, per-asset transform offsets, and `LinkedHashMap` caching. |
| `Lh.b` (Compose Colors) | `jadx 1.5.6 --single-class` | `src_targeted/Lh_b.java` | Complete dark-first Compose palette (`#0D0D0D`, `#111412`, `#FCFFFA`, `#83D65C`, `#FF8000`, `#113601`, `#00382A`, semantic category colors + 20% tints, pastel onboarding hues). |

---

## 3. Navigation & Screen Route Signals (`classes.dex`, 327 Tokens)

327 `NavigateTo*` and `*Screen` symbols were extracted to `.reverse-engineering/regain-78.4.2204/meta/nav_tokens_classes1.txt`. High-level architecture uses a **sealed-class / typed-event navigation model** dispatched inside Compose (e.g., `NavigateToAppHomeScreen`, `NavigateToAppHomeScreenClearBackStack(clearBackStack=true)`, `NavigateToOBUsageScreen(initialPage=0, onboardingFlowVariant=...)`, `NavigateToOBRegaPromptScreen(regaText=...)`, `NavigateToRegainCommitmentScreen(source=...)`, `NavigateToSetDailyStudyGoalScreen(source=...)`, `NavigateToAvatarGeneratorDestination(peepsConfig=...)`, `NavigateToSettingsScreen`, `NavigateToProfileStatsScreenDestination`, `NavigateToSubscriptionPaywallScreen(source=...)`, `NavigateToUserThemeSelectScreen`, plus dozens of `*BS` bottom-sheet destinations).

---

## 4. Decompilation Limitations

1. **R8 obfuscation:** Original Kotlin names for screens, ViewModels, and Compose theme tokens (`Lh.b`, `ak.U5`, `ak.V5`, `U.k`) are lost; inferred roles come from string literals, resource IDs, and Compose parameter signatures.
2. **Failed / skipped method bodies:** `Nv.g.a()` (3,648 instruction units) was skipped by JADX; `Uc.j` (5.1 MB), `U.k` (650 KB), `Ue.c` (322 KB), and `HomePageActivity` reported minor JADX warnings/duplicate-block notices (`exit 1` with partial output written).
3. **JVM memory pressure:** Parallel standalone JADX invocations triggered Windows paging-file exhaustion (`error=1455`); serialized `-j 2` runs avoided crashes. Three failed classes (`Dj.L0`, `U5.h`, `F3.m`) remain un-decompiled for Gate 2 if needed.
4. **Static references ≠ runtime execution:** Presence of Showkase, CameraX, `mascot_*.lottie`, or `optimistic_vf.ttf` does not establish live runtime usage.
