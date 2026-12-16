# Gate 2 Future You Adaptation Specification

**Document ID:** `G2-DOC-009`  
**Product:** The Future You (native Android, Kotlin + Jetpack Compose)  
**Core Journey:** `Record -> Analyze -> Review feedback -> Track progress -> Practice again`  
**IP Discipline:** Clean-room design translation only. Zero copying of ReGain mascot art, bowl-head/owl designs, audio (`ob_story_*.ogg`), reviews (`user_reviews.json`), messages (`AICoach.db`), source code, or proprietary fonts (`optimistic_vf.ttf`).

---

## 1. ReGain-to-Future-You Pattern Mapping

| ReGain Behavior | Gate 2 Evidence | Underlying Pattern | Future You Relevance | Proposed Clean-Room Adaptation | Priority |
|---|---|---|---|---|---|
| 3D green Rega + speech bubble + `regaFloat` GPU bob | `G2-IMG-047/050`, `G2-VID-002/004`, `G2-DEX-002` | Static high-res poses swapped by screen context + lightweight `graphicsLayer.translationY` + `AnimatedVisibility` bubble | High — makes coach feel alive without Rive/Lottie complexity | Create **6 original static Vector/WebP poses** for Future You's coach + optional `±2dp` `2400ms` float (disabled on reduced-motion) + semantic fix (`contentDescription = null` on floating layer) | **P1** |
| Single-Activity Compose onboarding with progress bar & 1-question-per-screen | `G2-IMG-007..023`, `G2-IMG-039` | Top rounded progress bar, `54–77dp` single-select cards, `#161F12`-style tinted selection + checkmark, bottom CTA disabled until valid | High — matches speaking-goal / language / focus onboarding | Adapt 3–4 concise steps (Welcome, Speaking Goal, Practice Cadence, Language/Focus) with clear progress bar and `navigationBarsPadding()` fix | **P0** |
| Dynamic answer interpolation (`"6 hours"` -> `"3 months"`) | `G2-IMG-020..023`, `027`, `035`, `036` | Carry user onboarding answers forward into later copy for relevance | Medium — boosts motivation cleanly | Reuse selected speaking goal & daily target in Home greeting and first-practice card (no manipulative fear copy) | **P1** |
| Permission rationale bottom sheet (`"Why these permissions?"`) | `G2-IMG-051`, `G2_REAL_PERM_INFO_001` | Plain-language pre-permission card + dismissible transparency sheet explaining why permission is needed and how to revoke | High — directly builds trust for **`RECORD_AUDIO`** | Add clean microphone rationale sheet before OS prompt: what is recorded, where it uploads, how to delete recordings | **P0** |
| Dismissible sign-in bottom sheet | `G2-IMG-051`, `G2_REAL_AUTH_DISMISS_001` | Progressive disclosure of auth | Low/Medium — Future You backend requires JWT for upload/analysis | Keep auth required before upload/analysis, or clearly explain local draft vs cloud analysis; do not fake guest analysis | **P2** |
| `exam_story` 12-beat canvas particle narrative + `47` SFX | `G2-IMG-024..038`, `G2-LOG-003` | Long fear-based storytelling arc | **Exclude** — caused **`33.31%` jank**, adds massive art/audio scope, off-tone for coaching, delays first recording | Keep onboarding <= 4 crisp screens so users reach **Record** in < 30 seconds | **EXCLUDE** |
| Gift-box 80% discount + countdown + exit-intent worried sheet + notification spam | `G2-IMG-042..047` | Dark-pattern monetization funnel | **Exclude** — irrelevant to MVP submission and erodes user trust | Do not build paywall/timer/retention sheets in MVP | **EXCLUDE** |
| `AICoach.db` contextual nudge table | `G2-RES-002` | Category + time-of-day + usage-bucket tagged short copy with like/dislike counts | Medium — pattern works for post-session tips | Store small original tip bank (`encouragement`, `pacing`, `fillers`, `structure`) keyed by lowest-scoring metric after real AI analysis | **P2** |
| `loading_rega` Lottie inside `Uc.j` | `G2-DEX-001` | Dedicated processing visual while async task runs | High — recording upload + Gemini analysis takes several seconds | Show calm Future You `PROCESSING` pose + determinate upload % + indeterminate step label (`Uploading -> Transcribing -> Analyzing`) | **P0** |
| Rotating trust footer + `network_security_config` user certs | `G2-IMG-003`, `G2-RES-001` | Rotating social claims; trusting user CAs | **Exclude** — Future You has no `5M+` claims; user CA trust weakens TLS | Never copy trust claims or user-CA trust config | **EXCLUDE** |
| Dark-mode 8dp-grid spacing & pill CTAs | `G2-DOC-007` | `#0D0D0D` / `#171817` / `#323332` / `#FCFFFA`, `16/24dp` margin, `8dp` gap, `56–58dp` CTA height | Medium — use spacing/contrast rules with **Future You's own brand palette** (fix `Color.kt` `#2E7D32` vs `#117D66` teal-green first!) | Adopt `16/24dp` gutters, `56dp` full-pill CTAs, `8dp` card spacing, clear disabled vs enabled contrast, `navigationBarsPadding()` | **P0** |
| `assets/peeps/` Open Peeps avatar composer | Gate 1 `REGAIN_AVATAR_SYSTEM_ANALYSIS.md` | Layered SVG avatar builder | **Exclude** — unrelated to speaking coaching | Use simple monogram or optional photo avatar in Profile | **EXCLUDE** |

---

## 2. Proposed Future You Companion Model (MVP)

Keep the **domain state** completely decoupled from visuals and UI strings:

```kotlin
enum class CompanionState {
    IDLE,            // Home / empty state, calm welcome
    LISTENING,       // Active MediaRecorder capture (no pulsing gimmick; steady waveform / timer)
    PROCESSING,      // Uploading audio & waiting on backend AI analysis
    FEEDBACK_READY,  // Analysis retrieved; highlight top insight
    ENCOURAGEMENT,   // After completing practice / streak milestone
    ERROR            // Upload, auth, or analysis failure with explicit retry CTA
}
```

- **State ownership:** Derived directly from existing `HomeUiState`, `RecordingUiState`, and `AnalysisUiState` (no duplicate state machine class, no separate reducer library).
- **Presentation mapping:** `CompanionHost(state, message, onAction)` swaps **1 of 6 original static illustrations** via `Crossfade(200ms)` + optional `±2dp` `2400ms` float (`graphicsLayer.translationY` only, paused when `ValueAnimator.areAnimatorsEnabled() == false` or screen is stopped).
- **Accessibility:** Companion artwork uses `contentDescription = null` when paired with visible message text (prevents TalkBack focus box jitter observed on ReGain `desc='mascot'`).

---

## 3. Prerequisite Bug Fixes Before Visual Rebuild (from Gate 2 Audit)

Address these **directly verified defects** in the current `regain-1` codebase before or alongside UI polish:

1. **P0 — `RecordingSyncRepository.kt:295`:** Stop copying `analysis.clarityScore` into `fillerWordsScore`; bind actual filler-words metric.
2. **P0 — `backend/local-processor/server.js:536-540` / `scoring.js:178-181`:** Align `phase1StructureScore` vs `options.validatedStructureScore` so `structure_score` is computed instead of `null`.
3. **P0 — `RecordingSyncRepository.kt:310`:** Match error field actually emitted by backend (or emit `error` consistently).
4. **P0 — `RecordingViewModel.kt:113-116`:** Stop aborting singleton `audioRecorderManager` unconditionally in `onCleared()`.
5. **P0 — `AnalysisViewModel.kt:41-52`:** Cancel prior Room collector job before starting a new `loadRecording()` collector.
6. **P0 — `MainActivity.kt:46-50`:** Gate initial route on Room emission (splash/loading state) so returning users don't flash `"onboarding"`.
7. **P0 — `FutureYouApiService.kt:14-17`:** Pass `stream = false` in `ChatRequest` to match non-streaming Retrofit response (or implement SSE reader).
8. **P1 — `RecordingSyncRepository.kt`:** Replace in-memory `CoroutineScope` upload retry with WorkManager so pending uploads survive process death.
9. **P1 — `AuthSessionManager.kt:107,134` & `AndroidManifest.xml:16`:** Move tokens to encrypted storage (`EncryptedSharedPreferences`/Keystore-backed DataStore), disable `allowBackup="true"` (or exclude auth prefs), and keep `cachedEndpointMode` updated reliably.
10. **P1 — `RecordingScreen.kt:149-168`:** Replace broken `animateFloatAsState(...infiniteRepeatable...)` with steady recorder indicator respecting `DESIGN.md:104`.
11. **P1 — `Color.kt:16-17`:** Resolve comment/hex drift (`#2E7D32` vs `#117D66` teal-green).

---

## 4. Feature-by-Feature Adaptation Acceptance Criteria

| Area | Dependencies | Risks | Acceptance Criteria | Phase |
|---|---|---|---|---|
| **Onboarding (3–4 screens)** | DataStore/Room `hasCompletedOnboarding` | Delaying cold launch | Reaching Home takes <= 4 taps, zero flicker on relaunch, bottom CTA respects `navigationBarsPadding()` | P0 |
| **Mic Consent Rationale Sheet** | `RECORD_AUDIO` permission check | Users denying permanently | Pre-prompt explains audio upload & deletion; denied state shows Settings recovery path | P0 |
| **Upload / Processing State** | WorkManager + `RecordingSyncRepository` | Lost uploads on kill | Shows upload %, handles DNS/offline error cleanly with Retry, no stuck spinner | P0 |
| **Analysis & Progress Feedback** | Real backend scores (after `FY-BUG-01..04`) | Null `structure_score` / swapped filler score | All 4 metrics match backend JSON exactly; TalkBack reads labels cleanly | P0 |
| **Original Companion Host** | 6 original poses | Copying ReGain IP | Original character art verified; 0% jank overhead; pauses on `areAnimatorsEnabled()==false` | P1 |
| **Contextual Tip Bank** | Lowest-scoring metric | Generic repetitive tips | Small original curated list mapped by metric (e.g., fillers, pace, structure) | P2 |

---

## 5. Privacy & IP Guardrails for The Future You

- **Microphone & Audio Privacy:** Only record when user explicitly presses Record; show persistent recording indicator; stop cleanly on background/interrupt or expose foreground service notification; provide one-tap recording deletion.
- **Transport & Storage Security:** Production builds enforce HTTPS only (never trust `user` CAs like ReGain's `network_security_config.xml`), exclude auth tokens from Android backup, and never commit `.env` or secret keys.
- **Font Licensing:** If using `Instrument Sans`, include its SIL OFL 1.1 license text. Do **not** ship `optimistic_vf.ttf` (proprietary Meta) or `Clash Display` without verifying exact ITF FFL redistribution terms.
