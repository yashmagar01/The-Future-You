# Gate 3 Test and Acceptance Plan

**Document ID:** `G3-DOC-005`  
**Scope:** Automated + manual verification criteria for `future-you-android/` and `backend/local-processor/` before merging Gate 3 changes.  
**Status:** Planned (not executed in read-only Gate 2 closure).

---

## 1. Automated Backend Tests (`backend/local-processor`)
Command: `cd backend/local-processor; npm test` (`vitest run`)
- **`scoring.test.js`:**
  - `FY-BUG-04`: Confirm `structureScore` remains `null` when only unvalidated inputs / `phase1StructureScore` are passed; verify `overallScore` re-normalizes across measured components only (`clarity`, `confidence`, `tone`, `energy`).
- **`server.test.js`:**
  - `FY-BUG-02`: Failed recording row returns additive `error` string from `GET /api/recordings/:id`; non-failed row returns `null` or omits `error`.
  - Regression: `/api/chat` still defaults to SSE (`stream=true`) for `frontend/`, and returns JSON `{ response: ... }` when `stream: false` is sent (`FY-BUG-05`).
- **`auth.test.js`:** Existing JWT validation / `userId` mismatch tests remain green.

---

## 2. Automated Android Unit Tests (`future-you-android`)
Command: `cd future-you-android; .\gradlew.bat testDebugUnitTest lintDebug assembleDebug`
- **`RecordingUploadAndSyncTest.kt`:**
  - `FY-BUG-01`: Completing sync with `clarityScore=82` and no filler score stores `fillerWordsScore == null` and preserves `fillerWordsCount`.
  - `FY-BUG-02`: Polling `status="failed"` with `error="No speech detected"` persists exact string in `Recording.lastError`.
  - `FY-BUG-05`: Outgoing `/api/chat` Retrofit request body contains `"stream":false` and parses `{ "response": "ok" }`.
  - `FY-BUG-06`: Persisting `EndpointMode.PHYSICAL_DEVICE` and constructing a new `DataStoreAuthSessionManager` returns device URL without collecting `endpointMode` Flow first.
  - `FY-BUG-03`: Enqueueing duplicate sync work for the same `recordingId` deduplicates; transient `IOException` triggers retry without losing local audio file.
- **`FutureYouViewModelTest.kt`:**
  - `FY-BUG-07`: `OnboardingViewModel.hasCompletedOnboarding` emits `null` before Room emits, then `true` when profile completed.
  - `FY-BUG-09`: Clearing `VM-A` after `VM-B` acquires recording session does NOT stop singleton `AudioRecorderManager`; explicit `cancelCapture()` stops it.
  - `FY-BUG-10`: `loadRecording("A")` -> `loadRecording("B")` -> emit update for `"A"` does NOT overwrite `_recording` (`id` remains `"B"`).
- **Lint & Manifest:** Zero new errors in `lintDebug`; confirm `data_extraction_rules.xml` and `backup_rules.xml` exclude `future_you_auth.preferences_pb` (or `allowBackup="false"`), and `network_security_config.xml` keeps `cleartextTrafficPermitted="false"`.

---

## 3. Manual / Emulator / Physical-Device Acceptance Matrix

Test on **both** an Android emulator (`API 34+`, gesture nav) and an ARM64 physical device (`API 31`, 3-button nav — matching the inset issue found on ReGain!):

| Test ID | Scenario | Pass Criteria |
|---|---|---|
| `ACC-01` | Fresh install -> Onboarding | <= 4 crisp screens, bottom CTAs clear 3-button nav bar (`navigationBarsPadding()`), CTA disabled until selection valid |
| `ACC-02` | Force-stop -> Relaunch (completed onboarding) | Zero `"onboarding"` flash on cold start (`FY-BUG-07`); lands directly on Home |
| `ACC-03` | `RECORD_AUDIO` rationale & denial | Rationale sheet appears before OS prompt; permanent denial shows clear recovery guidance without crashing |
| `ACC-04` | Active recording + Back / rotation | Hardware `Back` shows muted `"Discard recording?"` confirmation; screen rotation does not kill active capture (`FY-BUG-09`); calm recorder UI with no broken pulse (`FY-BUG-08`) |
| `ACC-05` | Offline capture -> reconnect | Recording saves locally (`LOCAL_CAPTURED`), `WorkManager` uploads automatically upon reconnect (`FY-BUG-03`), survives app kill |
| `ACC-06` | Analysis & failed processing | Completed recording matches real backend JSON (`clarity`, `pacing`, `energy`, `confidence`, `tone`, `structure` or `N/A`); failed job surfaces exact backend `error` + Retry button (`FY-BUG-02`) |
| `ACC-07` | AI Companion `/api/chat` | Non-streaming reply parses cleanly (`FY-BUG-05`) with authenticated JWT and clear error state when offline |
| `ACC-08` | Accessibility & Contrast | `>= 4.5:1` contrast on primary text/CTAs (`FY-BUG-11`), unique parameterized `contentDescription` on every icon button, `>= 48dp` touch targets, reduced-motion honored |
| `ACC-09` | Controlled Performance Baseline | Run **`dumpsys gfxinfo com.yash.futureyou reset`** per screen *without* `screenrecord` running concurrently; record p50/p90/jank + `meminfo` PSS across Home, Recording, Analysis |
| `ACC-10` | Security & Backup Sanity | Verify `adb shell` cannot read cleartext tokens if Keystore-encrypted; verify `network_security_config.xml` disallows cleartext/user CAs; confirm no `.env`/keys committed |
