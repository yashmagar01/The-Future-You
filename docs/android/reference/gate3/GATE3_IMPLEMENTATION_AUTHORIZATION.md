# Gate 3 Implementation Authorization Checklist

**Document ID:** `G3-DOC-006`  
**Status:** **AWAITING USER APPROVAL — NO CODE CHANGES AUTHORIZED YET**  
**Baseline:** `regain-1` = `main` @ `5d705db23b604a2a63f995cc41efda3a9e0e7c33`

Review and explicitly approve/reject each item below before Gate 3 implementation begins.

---

## 1. Required Decisions Before Writing Any Code

| # | Decision Required | Options | Default Recommendation |
|---|---|---|---|
| `D-01` | **Implementation target** | (a) `future-you-android/` + `backend/local-processor/` only; (b) also update `frontend/` React/Vite | **(a)** `future-you-android/` + shared `backend/local-processor/` contract fixes only; leave `frontend/` and stale `android/` untouched |
| `D-02` | **Git branch** | (a) Work on existing `regain-1` (`5d705db`); (b) create fresh branch `feat/android-p0-fixes` from `main` | **(b)** fresh branch from `main` (or confirm keeping `regain-1`) |
| `D-03` | **Visual identity (`DESIGN.md` vs ReGain dark pills)** | (a) Keep `DESIGN.md` (warm paper light `#FAF8F5`, `#117E66` teal-green, `10px` radius, MOTION 1 no infinite float/pulse); (b) amend `DESIGN.md` to dark mode / pills / subtle float | **(a)** keep `DESIGN.md` tokens & motion rules; adopt ReGain's layout structure, permission rationale, post-session review, and progress IA inside Future You's identity |
| `D-04` | **Primary green token (`FY-BUG-11`)** | (a) Change `Color.kt` from `#2E7D32` to exact `DESIGN.md` `#117E66`; (b) update `DESIGN.md` comment to keep `#2E7D32` | **(a)** `#117E66` (matches `HSL(167, 76%, 28%)` exactly; verify WCAG AA contrast) |
| `D-05` | **`structure_score` contract (`FY-BUG-04`)** | (a) Keep `structure_score = null` until calibrated rubric exists and clean dead `phase1StructureScore` plumbing; (b) calibrate & validate a structure rubric first | **(a)** keep honest `null` / `N/A` until calibrated |
| `D-06` | **Token encryption approach (`FY-BUG-06`)** | (a) Standard Android Keystore AES-GCM wrapper around DataStore (zero new deps) + backup XML exclusions / `allowBackup="false"`; (b) approve adding `androidx.security:security-crypto` | **(a)** zero new dependencies + explicit `data_extraction_rules.xml` & `backup_rules.xml` exclusions |
| `D-07` | **Reference device cleanup** | (a) Keep `ai.regainapp` installed on `<REAL_DEVICE_SERIAL_REDACTED>` for possible future spot checks; (b) uninstall `ai.regainapp` and revoke `GET_USAGE_STATS` / `SYSTEM_ALERT_WINDOW` / battery exemption now that evidence is preserved in `.reverse-engineering/` | **(a)** confirm your `.reverse-engineering/` evidence backup first, then uninstall if you no longer need the reference app |
| `D-08` | **Untracked `docs/android/` handling** | (a) Leave untracked for local review; (b) commit `docs/android/` only (keeping `.reverse-engineering/` ignored) | **(a)** leave uncommitted until you approve a commit |

---

## 2. Explicit List of Work Requiring User Authorization

No task below may start until you give explicit approval:

1. **Backend edits (`backend/local-processor/server.js`, `tests/server.test.js`, `tests/scoring.test.js`):**
   - Additive `error` field on `GET /api/recordings/:id` for failed jobs (`FY-BUG-02`).
   - Cleanup/gating of `phase1StructureScore` (`FY-BUG-04`, per `D-05`).
2. **Android data, sync & security edits (`future-you-android/`):**
   - `RecordingSyncRepository.kt`: fix `fillerWordsScore = null` (`FY-BUG-01`), migrate upload/retry to `WorkManager` `RecordingSyncWorker` + wire `retryPendingRecordings()` (`FY-BUG-03`).
   - `FutureYouApiService.kt`: add `stream: Boolean = false` to `ChatRequest` (`FY-BUG-05`).
   - `AuthSessionManager.kt`, `backup_rules.xml`, `data_extraction_rules.xml`, `AndroidManifest.xml`: Keystore encryption/backup exclusions + eager `cachedEndpointMode` load (`FY-BUG-06`).
3. **Android ViewModel & lifecycle edits (`future-you-android/`):**
   - `AudioRecorderManager.kt` + `RecordingViewModel.kt`: session-ownership guard on `onCleared()` + active-recording Back guard (`FY-BUG-09`).
   - `AnalysisViewModel.kt`: cancel prior Room collector `Job` / `flatMapLatest` (`FY-BUG-10`).
   - `OnboardingViewModel.kt` + `MainActivity.kt`: nullable `StateFlow<Boolean?>` start-route gating (`FY-BUG-07`).
4. **Android UI & design-system edits (`future-you-android/`):**
   - `Color.kt` (`FY-BUG-11`, per `D-04`).
   - `RecordingScreen.kt`: remove broken `animateFloatAsState(...infiniteRepeatable...)` (`FY-BUG-08`), add `Back` discard confirmation sheet.
   - Onboarding polish + `RECORD_AUDIO` rationale bottom sheet + `navigationBarsPadding()` across bottom CTAs.
   - Home / Analysis / Post-recording review / Settings polish using clean-room layout patterns.
5. **Running builds & tests** (`.\gradlew.bat testDebugUnitTest lintDebug assembleDebug`, `npm test` in `backend/local-processor`).
6. **Optional later items (separate approval):**
   - Original Future You companion artwork/state integration (Phase C).
   - Adding any new library (e.g., `security-crypto`, Lottie, Rive).
   - Any change to `frontend/`, `android/`, Supabase schemas/migrations, `.env` configs, deployments, or Git commits/merges.
   - Uninstalling `ai.regainapp` or revoking permissions on `<REAL_DEVICE_SERIAL_REDACTED>`.

---

*End of Pre-Gate 3 Package. Zero application code was modified.*
