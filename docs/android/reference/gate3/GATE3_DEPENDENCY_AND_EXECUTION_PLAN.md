# Gate 3 Dependency and Execution Plan

**Document ID:** `G3-DOC-004`  
**Target Codebase:** `future-you-android/` (`com.yash.futureyou`) + `backend/local-processor/` (additive non-breaking contract fixes only)  
**Baseline:** `main` / `regain-1` @ `5d705db23b604a2a63f995cc41efda3a9e0e7c33`  
**Excluded:** `frontend/` (separate web product), `android/` (stale `com.thefutureyou.app` prototype — do not delete or edit), Supabase migrations, new third-party dependencies.

---

## 1. Execution Sequence (Dependency-Ordered)

### Phase A — Correctness & Security Foundation (Zero UI Redesign, Zero New Deps)
1. **Shared backend contract alignment (`backend/local-processor/server.js`, `scoring.js`)**
   - `FY-BUG-02`: Emit additive `error` string on failed `GET /api/recordings/:id` responses (verify metadata column first).
   - `FY-BUG-04`: Decide Option A (keep `structure_score = null`, clean dead `phase1StructureScore` plumbing) vs Option B (calibrate structure rubric first). Default recommended: **Option A**.
   - *Gate:* `cd backend/local-processor; npm test` (`vitest run`) must stay green (protects `frontend/` too!).
2. **Android API, Sync & Auth hardening (`future-you-android/`)**
   - `FY-BUG-01`: Set `fillerWordsScore = null` in `RecordingSyncRepository.kt:295`.
   - `FY-BUG-05`: Add `val stream: Boolean = false` to `ChatRequest` in `FutureYouApiService.kt`.
   - `FY-BUG-06`: Exclude `datastore/future_you_auth.preferences_pb` in `data_extraction_rules.xml` & `backup_rules.xml` (or set `allowBackup="false"`), wrap tokens with Android Keystore AES-GCM (zero new deps — or seek approval for `security-crypto`), and eagerly initialize `cachedEndpointMode`.
   - `FY-BUG-03`: Wire `RecordingSyncWorker` using **already-installed `androidx.work:work-runtime-ktx:2.9.0`** (unique work per `recordingId`, `NetworkType.CONNECTED`, exponential backoff, startup retry hook calling `retryPendingRecordings()`).
3. **Android ViewModel & Lifecycle fixes**
   - `FY-BUG-09`: Add session ownership guard inside `AudioRecorderManager` so `RecordingViewModel.onCleared()` never stops another owner's recording; add active-recording `Back` interception confirmation.
   - `FY-BUG-10`: Cancel previous collector `Job` (or switch to `flatMapLatest`) in `AnalysisViewModel.loadRecording()`.
   - `FY-BUG-07`: Make `OnboardingViewModel.hasCompletedOnboarding` nullable `StateFlow<Boolean?>` (`null` until Room emits) so `MainActivity` shows a calm splash surface instead of flashing `"onboarding"`.
   - *Gate:* `./gradlew testDebugUnitTest lintDebug assembleDebug` green.

### Phase B — `DESIGN.md` Alignment & Clean-Room UX Patterns (No New Deps)
1. **Design token reconciliation**
   - `FY-BUG-11`: Apply approved primary hex (`#117E66` teal-green per `DESIGN.md` OR keep `#2E7D32`), ensuring WCAG AA >= 4.5:1 contrast.
   - Resolve `DESIGN.md` vs ReGain style decision (paper light mode + `10px` radius + no infinite motion **vs** dark mode + pills).
2. **Core P0 flow polish (strictly single-Activity, `navigationBarsPadding()`)**
   - `FY-BUG-08`: Replace broken `animateFloatAsState(...infiniteRepeatable...)` in `RecordingScreen.kt:149-168` with calm static ring or real `MediaRecorder.maxAmplitude` level bar.
   - Short 3–4 screen onboarding (top progress bar, single-select cards, explicit selection before enabling CTA, `navigationBarsPadding()`).
   - Plain-language **`RECORD_AUDIO` rationale bottom sheet** before OS permission prompt (adapted cleanly from ReGain `SCR-36`, using Future You privacy facts: what is recorded, where it uploads, how to delete).
   - **Calm `PROCESSING` / error / retry state** on `AnalysisScreen.kt` (real upload/queued/processing status text, never fake `%`, matches `DESIGN.md:91,95-96`).
   - **Post-recording review polish** (hero score/duration, 2x2 metric grid with explicit `N/A` for unavailable metrics, editable title/notes, muted-CTA `"Discard recording?"` confirmation, delete confirm dialog).
   - **Home dashboard hierarchy** (compact goal ring, recent recording card, clear primary `"Start speaking practice"` action, non-bleeding opaque bottom/top chrome).

### Phase C — High-Value P1 Polish (Only After Phase A + B Pass Acceptance)
- `Day | Week | Month` segmented Progress view (using real Room/backend history only).
- Grouped Settings cards + `Privacy Corner` (`Delete local recordings` / `Delete account data` flow — check backend deletion endpoint before exposing!).
- Optional original 6-state **Future You Companion** (`IDLE`, `LISTENING`, `PROCESSING`, `FEEDBACK_READY`, `ENCOURAGEMENT`, `ERROR`) using original static Vector/WebP assets (NO ReGain artwork, NO infinite float unless `DESIGN.md` rule is explicitly amended, reduced-motion aware).

---

## 2. Explicit Scope Cuts (Do Not Build in Gate 3)
- ReGain dark-pattern paywalls, countdown timers, gift boxes, exit-intent retention sheets.
- Full-screen particle Canvas storytelling or `47` SFX audio bundles.
- Focus Groups social tabs, app-blocking tabs, Accessibility/UsageStats/Overlay services.
- Open Peeps avatar builder or any ReGain asset/copy/proprietary font (`optimistic_vf.ttf`, unverified ITF `Clash Display`).
- Multi-Activity overlay architecture (keep strictly single-Activity).
- Rewriting `frontend/` React/Vite or touching `android/` legacy prototype.

---

## 3. Dependency Policy & Effort Order
- **New libraries required:** **None** for Phase A and Phase B (`WorkManager 2.9.0`, `Room 2.6.1`, `DataStore 1.1.1`, `Compose BOM 2024.06.00`, `Hilt 2.50`, `Retrofit 2.11.0`, `JUnit 4`, `coroutines-test` are all already installed).
- **Critical path:** Decision on `DESIGN.md` + `FY-BUG-04` + branch baseline -> Phase A backend/sync/lifecycle fixes + unit tests -> Phase B P0 UI & `RECORD_AUDIO` rationale sheet -> Emulator & physical-device E2E acceptance test.
- **Estimated effort bands (engineering days, excluding external review):**
  - Phase A (bugs + tests): **2–4 days**
  - Phase B (design alignment + P0 UI polish): **4–7 days**
  - Phase C (Progress / Settings / original Companion): **4–6 days**
  - End-to-end QA + bugfix buffer: **2–3 days**
