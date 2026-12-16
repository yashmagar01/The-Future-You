# Gate 2 Executive Report

**Document ID:** `G2-DOC-001`  
**Target:** `ai.regainapp` `78.4.2204` (`versionCode=2204`), SHA-256 `9457959594a2668c5339483aec03b0d23514cd201eb336bf95d44025b81d79a3` (merged & re-signed by `Universal Anti-Split`, NOT Play Store developer-signed)  
**Primary Runtime Device:** Physical `vivo V2140` (`<REAL_DEVICE_SERIAL_REDACTED>`, Android 12 / API 31, `arm64-v8a`, `720x1600 @ 288 dpi` = `1.8 px/dp`)  
**Repository State:** Branch `regain-1`, HEAD `5d705db23b604a2a63f995cc41efda3a9e0e7c33`; **zero tracked files modified**, **zero commits**, **zero APKs altered**, **zero intrusive permissions granted**.

---

## 1. Gate 2 Completion Assessment

| Acceptance Criterion | Status | Required Proof |
|---|---|---|
| Compatible test environment | **PASS** | `vivo V2140` native `arm64-v8a`, Android 12 / API 31 (`ev_cdbf9657...`, `ev_7abf7310...`) |
| APK provenance recorded | **PASS** | SHA-256 verified unchanged; `apksigner` v2/v3 `Universal Anti-Split` (`G2-DOC-003`) |
| Application launches | **PASS** | Cold start rendered cleanly (`G2_REAL_ONBOARDING_003`), 0 crashes, 0 ANRs (`G2-LOG-003`) |
| Main user flows explored | **PASS (post-permissions update added)** | Pre-auth onboarding (`SCR-01..36`, 63 captures) **plus** post-permission `Home`, `Progress (Day/Week/Month)`, `Schedule`, `Groups`, `Blocks`, `Profile`, `Account Settings` (`Widgets`, `Sounds`, `Language`, `Privacy Corner`), `Start focus timer` picker, and `FTOverlayActivity` (`Music`, `Themes`, `Stop?`, session save/delete) (`56` new captures — see [GATE2_POST_PERMISSION_HOME_TABS_AND_FOCUS.md](GATE2_POST_PERMISSION_HOME_TABS_AND_FOCUS.md)). Only signed-in views (`Achievements`, live group room, `AICoach.db` intercept) remain blocked. |
| Navigation mapped | **PASS (accessible scope)** | Evidence-backed Mermaid graph across `SCR-01..36` inside single Activity (`G2-DOC-005`) |
| Mascot interactions inspected | **PASS (accessible scope)** | Verified `regabubbleonright` & `Uc.j` live tap tests (`no-op`), screen-context pose swaps, `regaFloat` bounds drift (`G2-DOC-006`) |
| Animation behaviour inspected | **PASS (accessible scope)** | 4 live MP4s (`VID01..04`) + `Od.O` `case 2`/`case 5` decompilation + `gfxinfo` telemetry (`G2-DOC-006`, `G2-DOC-008`) |
| Visual system calibrated | **PASS** | Exact pixel-sampled hexes + `1.8 px/dp` unclipped CTA/card/margin measurements (`G2-DOC-007`) |
| Gate 1 corrections completed | **PASS** | 15 Gate 1 claims audited + 11 live Future You codebase bugs verified (`G2-DOC-002`) |
| Future You adaptation documented | **PASS** | Clean-room pattern matrix, 6-state companion spec, P0/P1/P2 scope (`G2-DOC-009`) |
| No project source modifications | **PASS** | `git diff --stat` empty; only untracked `docs/android/` (`G2-TEST-001`) |
| No sensitive credentials exposed | **PASS** | `0` unredacted `AIza`, `$RCAnonymousID`, or `analytics-android-` tokens in Gate 2 logs/docs (`G2-LOG-003`) |

---

## 2. What Was Actually Tested vs Not Tested

- **Tested live on `vivo V2140`:** Fresh install, cold start under DNS/RevenueCat failures, `short_onboarding` ExoPlayer hero, entire `exam_story` flow (8 diagnostic questions, 12 particle narrative beats, social-proof review wall, study goal dot-ring), 3-gift teaser + 80% OFF reveal, passive paywall view, exit-intent retention sheet, first study schedule setup, `Uc.j` (`regaftbubble_no_ripple_clickable_4`) prompt, dismissible Google sign-in sheet, Usage Permission screen, `"Why these permissions?"` sheet, Back navigation, Background/Foreground resume, frame perf (`gfxinfo`), memory (`meminfo`), redacted logcat.
- **Not tested (`BLOCKED` / `NOT_TESTABLE`):** Home dashboard, main tabs, Focus timer, Focus Groups (`clap/salute/wow`), Open Peeps avatar runtime, `AICoach.db` runtime nudges, `loading_rega` runtime trigger, Google Sign-In, purchases, OS permission grants, device rotation, `am kill` process death, airplane mode toggle, exam-prep `"Yes"` branch.

---

## 3. Corrected Gate 1 Claims (Major Wins of Gate 2)

1. **Three mascot generations, not one:** Runtime v78 renders a **3D glossy lime-green bowl-head Rega** (`short_onboarding_rega_*.webp`, `rega_v1_*.webp`), NOT the legacy flat orange owl (`mascot_*.lottie`) highlighted in Gate 1. A third 3D hourglass-body green Rega (`rega_think.webp`) also sits in `drawable-nodpi/`.
2. **`U.c.s(...)` is NOT an animated drawable helper:** Decompiling `U_c.java:7810-7865` + `Od/O.java:58-63` proved it is a `rememberInfiniteTransition("regaFloat")` GPU `translationY` (`density * sizeDp * val * 0.025f`, `2400ms` reverse) on a **static** WebP. Matched live on `VID04` (`5.62dp` measured vs `5.80dp` theoretical at `116dp`).
3. **No proven mascot state machine:** `Uc.j` is simple conditional Compose branching (`if (z16)` Lottie, `else if (z17)` floating static WebP, `else` static WebP) + `AnimatedVisibility` speech bubble.
4. **`AICoach.db` is NOT verified LLM output:** All `732/732` rows have `gpt_model=""` and `app_id=""` created inside a single 22.5h batch; it is a curated contextual nudge bank with baked-in stats.
5. **Fresh launch is NOT `intro_screen.lottie`:** It enters `short_onboarding` (ExoPlayer `short_onboarding_radar.mp4`) followed by `exam_story` (custom Compose Canvas particle engine `ia.C4878f2`/`fa.f` + `47` `ob_story_*.ogg` SFX).
6. **Legacy Lottie "unused" claim softened:** `getIdentifier` exists in DEX; absence of direct `R.raw.*` refs cannot prove non-use post-auth.
7. **APK provenance corrected:** Re-signed by `Universal Anti-Split`, not developer-signed.

---

## 4. Most Valuable Lessons for The Future You

1. **Cheap companion polish beats heavy engines:** Static high-res poses swapped per screen context + a tiny `±2dp` `graphicsLayer` float + speech bubble delivers warmth without Rive or complex state machines (fix TalkBack semantics jitter by marking the floating layer decorative).
2. **Do NOT copy ReGain's particle Canvas onboarding:** Continuous full-screen particle redraws drove jank from **`4.96%`** (`short_onboarding`) to **`33.31%`** (`p50=27ms`, `26,112` slow draw commands) on mid-range Android 12 hardware.
3. **Clear onboarding & permission UX:** 1-question-per-screen with rounded progress bar, clear disabled vs enabled pill contrast, explicit selection before enabling Continue, and a crisp `"Why these permissions?"` bottom sheet before asking for **`RECORD_AUDIO`**.
4. **Fix edge-to-edge insets:** ReGain's `exam_story` `"Continue"` pill clipped `10–14px` under the 3-button Android 12 nav bar — always apply `navigationBarsPadding()`.
5. **Defer non-critical SDK init:** Background DNS errors on RevenueCat/Crashlytics contributed to a slow cold start (`10.2s` `am start -W` wait, ~30s settle), even though the app gracefully survived offline.
6. **Real defects verified in Future You's own code (`regain-1`)** matter more than visual polish (`fillerWordsScore` bug, `structure_score` always `null`, dropped `remote.error`, SSE mismatch on `/api/chat`, `RecordingViewModel.onCleared()` killing singleton recorder, `AnalysisViewModel` leaking collectors, `MainActivity` onboarding flicker, unencrypted DataStore tokens + `allowBackup="true"`, `#2E7D32` vs `#117D66` drift).

---

## 5. Implementation Recommendations Ranked by Priority

- **P0 (Correctness & MVP Core — Do First in Gate 3):**
  1. Fix `FY-BUG-01..07` (`fillerWordsScore`, `structure_score` key mismatch, `remote.error`, `/api/chat` `stream=false`, `RecordingViewModel.onCleared()`, `AnalysisViewModel` collector leak, `MainActivity` start route flicker).
  2. Replace in-memory upload retry with WorkManager (`FY-BUG-03`); harden token storage & disable `allowBackup` (`FY-BUG-06`).
  3. Build crisp 3–4 screen onboarding (with `navigationBarsPadding()`) + **`RECORD_AUDIO` rationale bottom sheet** before OS prompt.
  4. Build clear `PROCESSING` upload/transcribe/analyze feedback and error/retry UI matching real backend responses.
- **P1 (High-Value Polish):**
  1. Add original 6-state **Future You Companion** (`IDLE`, `LISTENING`, `PROCESSING`, `FEEDBACK_READY`, `ENCOURAGEMENT`, `ERROR`) using 6 original static Vector/WebP poses + `Crossfade(200ms)` + reduced-motion-aware `±2dp` `graphicsLayer` float.
  2. Fix `RecordingScreen.kt:149-168` (`FY-BUG-08`) and align `Color.kt` (`FY-BUG-11`).
  3. Carry onboarding speaking goal & daily target forward into Home greeting.
- **P2 / Exclude:**
  - **P2:** Small original metric-keyed coaching tip bank post-analysis.
  - **EXCLUDE:** Fear-based particle storytelling arcs, paywalls/countdowns/exit-intent retention sheets, Open Peeps avatar builder, `network_security_config` user-CA trust, any ReGain artwork/audio/proprietary fonts/messages.

---

## 6. Remaining Blockers & Next-Gate Recommendation

- **Blockers:** Post-onboarding ReGain screens (`Home`, `Focus`, `Groups`, `Profile/Settings`, `AICoach.db` runtime, `loading_rega` runtime) remain `BLOCKED` pending an isolated spare device/emulator with approved intrusive permissions and a test account (`G2-DOC-011`). **However, we do NOT need them to start building The Future You MVP** — the design tokens, layout geometry, mascot mechanism, onboarding/permission UX, and performance guardrails are already verified with high confidence.
- **Recommended Next Gate (Gate 3 — Implementation Plan & Bug-Fix Authorization):** Approve starting directly on **P0 backend/Android correctness fixes (`FY-BUG-01..07`) + clean-room design tokens + 3–4 screen onboarding + mic rationale sheet + WorkManager upload**, skipping further ReGain reverse engineering unless you later supply an isolated test device to inspect post-permission Home layout.

*Awaiting explicit user approval before modifying any application source code.*
