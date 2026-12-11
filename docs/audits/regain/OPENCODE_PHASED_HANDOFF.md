# OpenCode Evidence-Linked, Phase-by-Phase Handoff

> **MANDATORY OPERATING RULES FOR OPENCODE**
> 1. **Start in READ-ONLY mode.** Verify every claim below against live files before planning edits.
> 2. **PROHIBIT destructive changes** until the user formally approves the canonical architecture and Android project selection. Do **NOT** delete `android/`, delete `future-you-android/`, rewrite Git history, reset branches, or drop Supabase tables/migrations without explicit sign-off.
> 3. **Do NOT confuse file presence with verified runtime behavior.** Every phase has explicit runtime verification gates.
> 4. **Do NOT print or commit secrets.** Note that `supabase-organized/supabase/functions/.env` is currently tracked in Git (`GEMINI_API_KEY`).

---

## 0. Current Verified Baseline (Truth Table)

| Subsystem | Verified Implementation | Incomplete Implementation | Genuine Defects | Historical Work Needing Confirmation |
|---|---|---|---|---|
| **Secrets & Git** | `Regain` pushed to `origin/Regain` (`3bb31d0`); `.gitignore` now excludes Android build artifacts & `.apks`. | `main` does not yet have `Regain` changes. | `supabase-organized/supabase/functions/.env` (`GEMINI_API_KEY`) is **tracked in Git** (`tracked=True`). | Whether `GEMINI_API_KEY` has been rotated or restricted in Google Cloud / AI Studio. |
| **Web Frontend (`frontend/`)** | Substantial React/Vite app (auth, onboarding, record, gallery, dashboard, analysis, companion, play, learn, profile, settings); 3 test files (26 test matches); anti-slop `DESIGN.md` + Cycle 1–3 docs. | Authenticated routes and E2E flows lack automated tests. | `AnalysisResults.tsx` uses 8 fixed `mockSentimentData` points & hardcoded `Eye Contact: 'Good'` / `Pace: 'Steady'`; `ConfidenceGauge.tsx` fabricates `"Top 5%"` / `"Top 15%"`; `VideoRecorder.tsx` computes confidence via `audioLevel * 2`; `Waitlist.tsx` hardcodes `35`; `Analysis.tsx` & `useRecordings.ts` call `getPublicUrl()` on a private bucket. | Fresh local `npm run build`, `npm run test`, and `npm run lint` (reported as 46 errors / 19 warnings in `FINAL_SUMMARY.md`). |
| **Node Backend (`backend/local-processor/`)** | 1,181-line `server.js` with `requireAuth` Bearer check on `/api`, habits/memories/profile/companion endpoints, `spawnPython()` without `shell: true`; 13 tests in `tests/auth.test.js`. | `ENABLE_QUEUE=false` by default; queue lacks atomic job claiming, leases, heartbeats, and stale-job recovery. | `package.json` `"test"` echoes a `curl` hint instead of running `auth.test.js`; energy dB calculation uses unnormalized integer PCM RMS; `structure_score` fallback returns `95` on dummy embeddings; Phase 2 runs *after* overall score is computed. | Whether `auth.test.js` passes today; whether Termux on phone runs the current authenticated `server.js`. |
| **Python AI (`worker_whisper.py` & `ai_engine/`)** | Phase 1 Whisper + filler + posture script exists; Phase 2 modules (`audio_analysis.py`, `video_analysis.py`, `text_analysis.py`, `fusion.py`, `main.py`) exist. | Phase 2 outputs (`advanced_metrics`) are not integrated into overall score or main `AnalysisResults` UI. | `worker_whisper.py`: `chunk_size = 4000` @ 16 kHz represents 0.25s, not 0.125s (half-length timeline); `word_timestamps` collected in `all_words` then discarded; `posture_score = 0.5` fallback masquerades as real measurement. | Reproducing Phase 1 + Phase 2 end-to-end on a real video (`audit/opencode_runtime_worker_stdout.json` lacks source video). |
| **Supabase (`supabase-organized/`)** | Schema, RLS, storage, and Edge Functions exist. | Privacy video retention cleanup job (24–48h / 7d policy promise) is missing; only user delete exists. | Split migrations (`supabase/migrations/` vs `migrations/`); `energy_score` missing from **all** SQL migrations; `advanced_metrics`/`stutter_count`/`structure_score` missing from `supabase/migrations/`; legacy `process-recordings` (`pending`, `/analyze`) conflicts with current status (`uploaded`) and Node API. | Actual live Supabase table columns, bucket privacy setting, and whether legacy cron job is active. |
| **Deployment** | `vercel.json`, `render.yaml`, `Dockerfile.worker`, `backend/docker-compose.yml`, `scripts/termux-smoke-test.sh`. | Phone ARM64 AI stack (`faster-whisper`, `mediapipe`, `parselmouth`, `sentence-transformers`) unverified. | `vercel.json` deletes lockfiles; `Dockerfile.worker` uses `npm ci` against `pnpm-lock.yaml` and `\|\| true` on Python deps; `render.yaml` omits `ENABLE_QUEUE`; `backend/docker-compose.yml` points to missing `./worker`. | Live Vercel/Render deployment status and env var parity. |
| **Android (`android/` & `future-you-android/`)** | `future-you-android/` has Room entities/DAOs/repositories, Hilt modules, 5 ViewModels, and `DESIGN.md` colors/type tokens; `android/` has 9 screen drafts & `CharacterViewModel` / `SoundSystem` concepts. | Zero audio/video recording (`MediaRecorder`/`AudioRecord`/`CameraX`), zero runtime permission flows, zero backend/Supabase calls, zero tests (`src/test`, `src/androidTest` absent). | Both fail `assembleDebug` (`android/` at `kaptGenerateStubsDebugKotlin` + Swift `nil`/broken Compose/missing `R.raw.*`; `future-you-android/` at `processDebugResources` missing `@array/com_google_android_gms_fonts_certs` + missing `MediaPlaybackService` + `Theme.kt`/`MainActivity.kt` compile errors + dummy `google-services.json`). | Formal decision on Hybrid vs On-Device architecture and canonical Android project (`future-you-android/` vs `android/`). |

---

## 1. Execution Sequence (Strict Read-Only -> Decision Gates -> Fixes)

### Phase 0 — Security Containment & Read-Only Verification (START HERE)
- **Mode:** Read-only verification + coordinate with user on key rotation.
- **Tasks:**
  1. Confirm with user that `GEMINI_API_KEY` in `supabase-organized/supabase/functions/.env` has been rotated/revoked in Google Cloud / AI Studio.
  2. Plan removal of `supabase-organized/supabase/functions/.env` from Git tracking (do not run destructive history rewrite without explicit user approval).
  3. Confirm live repository checks (run without modifying files):
     - `frontend/`: `npm run build`, `npm run test`, `npx tsc --noEmit`, `npm run lint`
     - `backend/local-processor/`: run `npx vitest run tests/auth.test.js` (read-only verification of the 13 auth tests)
     - Check live Supabase schema & deployed Edge Functions (requires user-supplied CLI/dashboard inspection).

### Phase 1 — Formal Product & Architecture Decision Gate (STOP & CONFIRM BEFORE ANDROID WORK)
OpenCode must **present options and wait for explicit decision** on:
1. **Approved AI Execution Architecture:**
   - *Option A (Hybrid):* Web & Android clients upload recordings to Supabase Storage -> Node/Python worker processes & scores -> Supabase DB.
   - *Option B (On-Device):* Native Android runs local speech/vision inference without cloud upload.
2. **Approved Scoring Formula:** Reconcile CPP 5-metric model vs README 4-metric weighted model (`clarity`, `confidence`, `tone`, `energy`).
3. **Canonical Android Codebase:**
   - Recommend freezing `android/` (`com.thefutureyou.app`) and selecting `future-you-android/` (`com.yash.futureyou`) as canonical, while deciding whether Lumina character/sound or CameraX are desired post-MVP.
   - **Prohibited until decided:** Deleting either `android/` or `future-you-android/`.

### Phase 2 — Supabase Schema, Edge Functions & Backend Contract Alignment
- **Prerequisites:** Phase 0 complete; live DB column check confirmed.
- **Tasks:**
  1. Reconcile `supabase-organized/migrations/` and `supabase-organized/supabase/migrations/` into one canonical migration chain under `supabase-organized/supabase/migrations/`, adding `energy_score`, `stutter_count`, `structure_score`, and `advanced_metrics`.
  2. Deprecate/disable or update legacy `process-recordings` Edge Function and `20241116000003_setup_cron_job.sql` if Node queue is canonical.
  3. Fix private bucket playback: replace `getPublicUrl()` in `frontend/src/pages/Analysis.tsx` and `frontend/src/hooks/useRecordings.ts` with `createSignedUrl()`.
  4. Implement atomic job claiming/lease/heartbeat before ever setting `ENABLE_QUEUE=true`, and implement storage retention deletion matching the Privacy Policy.
  5. Wire `backend/local-processor/package.json` `"test"` script to run `tests/auth.test.js` and `tests/server.test.js`.
  6. Fix deployment configs (`Dockerfile.worker` pnpm vs npm lockfile, remove `|| true` on critical Python installs, `vercel.json` lockfile deletion, `backend/docker-compose.yml`).

### Phase 3 — AI Pipeline & Scoring Integrity
- **Prerequisites:** Approved scoring specification (Phase 1) + reconciled schema (Phase 2).
- **Tasks:**
  1. Fix chunk duration math in `backend/local-processor/worker_whisper.py` (`4000 / 16000 = 0.25s`, not `0.125s`).
  2. Export Whisper `all_words` timestamps in worker JSON output so frontend/mobile can do genuine transcript synchronization.
  3. Replace misleading `posture_score = 0.5` and `structure_score = 95` fallbacks with explicit `null`/unavailable status when models or frames fail.
  4. Fix PCM RMS dB normalization in `backend/local-processor/server.js`.
  5. Integrate `backend/ai_engine/main.py` (Phase 2) into scoring and UI before computing final `overall_score`.
  6. Add repeatable Python + Node scoring regression tests using deterministic fixtures.

### Phase 4 — Web Frontend Data Integrity & QA
- **Prerequisites:** Phase 2 & Phase 3 API contracts stable.
- **Tasks:**
  1. Remove fake/hardcoded output in `AnalysisResults.tsx` (`mockSentimentData`, fixed `Eye Contact: 'Good'`, `Pace: 'Steady'`, fixed action items/achievements), `ConfidenceGauge.tsx` (unbacked percentiles), `VideoRecorder.tsx` (`audioLevel * 2`), and `Waitlist.tsx` (`35`).
  2. Resolve remaining anti-slop items (`Play.tsx` gradient text, `ExportReport.tsx` inline styles, 46 ESLint `no-explicit-any` errors).
  3. Add Playwright E2E coverage for authenticated flows (`/login` -> `/onboarding` -> `/record` -> `/analysis/:id` -> `/dashboard`).

### Phase 5 — Phone / Termux Backend Verification (If Phone Hosting Remains in Scope)
- **Tasks:**
  1. Re-verify current authenticated `server.js` + `scripts/termux-smoke-test.sh` on target phone.
  2. Benchmark or explicitly mark ARM64 Python AI engine (`faster-whisper`, `mediapipe`, `parselmouth`, `sentence-transformers`) as unsupported on phone if moving worker to Render/cloud.

### Phase 6 — Canonical Android Build Recovery, MVP Loop & QA
- **Prerequisites:** Phase 1 decision + Phase 2 API contracts locked.
- **Tasks (assuming `future-you-android/` is chosen):**
  1. Replace `res/font/inter_*.xml` downloadable font references with bundled `Inter` `.ttf` files; remove missing `MediaPlaybackService` manifest entry and dummy Firebase/RevenueCat plugins/placeholders.
  2. Fix `Theme.kt`, `MainActivity.kt`, and all 5 screen Kotlin compile errors; verify `assembleDebug` & `lintDebug` exit `0` and launch on an emulator/device.
  3. Bind `OnboardingScreen` state/validation to `OnboardingViewModel` + Room.
  4. Implement real `AudioRecorder` + `RECORD_AUDIO` runtime permission + timer + file persistence in `RecordingScreen`.
  5. Build Retrofit/OkHttp/Supabase client connecting Android to the verified Phase 2/3 backend & signed playback URLs.
  6. Add unit tests (`src/test/`) and Compose UI tests (`src/androidTest/`), then execute device QA.
