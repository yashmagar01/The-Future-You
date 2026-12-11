# Project-Wide Audit Correction & Verification Addendum

**Date:** 2026-12-11  
**Purpose:** Reconciles the Android-focused `docs/audits/regain/` audit against the full cross-stack repository (`frontend/`, `backend/`, `supabase-organized/`, `docs/`, `audit/`) after inspecting the cross-stack ZIP review findings directly against the live workspace.

---

## 1. Immediate Security Finding Confirmed in Live Git

- **File:** `supabase-organized/supabase/functions/.env`
- **Status in Git:** **`tracked=True`** (54 bytes, contains `GEMINI_API_KEY`). Because it is committed to Git, it exists in `origin/main` and `origin/Regain`.
- **Action Required:** Immediately revoke/rotate the exposed Google API key in Google AI Studio / Google Cloud, restrict replacement keys, and remove `supabase-organized/supabase/functions/.env` from Git tracking and history before redistributing any archive or repository mirror.

---

## 2. Scope Clarification & Verified Corrections

The earlier `docs/audits/regain/` deliverables accurately audited the two Android projects (`android/` and `future-you-android/`) and Gradle build logs, **but should NOT be read as a project-wide dismissal of the web, Node backend, or Python AI work**. Direct verification against live repository files confirms:

| Area | Verified Live Repository Evidence | Qualification / Defect |
|---|---|---|
| **Backend Auth (`server.js`)** | `backend/local-processor/server.js` (1,181 lines) implements `requireAuth` Bearer token verification (`L95`) mounted on `/api` (`L125`) with per-user filtering. | `backend/local-processor/tests/auth.test.js` contains 13 `it(...)` cases, but `backend/local-processor/package.json` `"test"` still prints a `curl` echo instead of executing them. |
| **Phone Portability** | `docs/deployment/phone-and-laptop-setup.md`, `node-backend-portability-audit.md`, and `scripts/termux-smoke-test.sh` exist. | `termux-smoke-test.sh` explicitly runs with `ENABLE_QUEUE=false`; authenticated revision on phone and ARM64 Python AI execution (`faster-whisper`, `mediapipe`, `parselmouth`, `sentence-transformers`) remain unverified. |
| **Frontend Tests & Anti-Slop** | 3 test files exist (`ExportReport.test.tsx`: 2, `VideoEmbed.test.tsx`: 11, `waitlist.test.ts`: 13 test matches). Anti-slop Cycle 1–3 reports & gate docs exist. | Fresh test/build execution was not re-run here. Credibility defects remain in live code: `AnalysisResults.tsx` (`mockSentimentData`, hardcoded `Eye Contact: 'Good'`, `Pace: 'Steady'`), `ConfidenceGauge.tsx` (`Top 5%` / `Top 15%`), `VideoRecorder.tsx` (`audioLevel * 2`), `Waitlist.tsx` (`setWaitlistCount(35)`), and `getPublicUrl()` on a private bucket (`Analysis.tsx`, `useRecordings.ts`). |
| **AI Phase 1 & Phase 2** | `worker_whisper.py`, `server.js`, and `backend/ai_engine/*` exist; archived Phase 1 output exists in `audit/opencode_runtime_worker_stdout.json`. | Verified defects in `worker_whisper.py`: `chunk_size = 4000` frames @ 16 kHz (0.25s, not 0.125s), `word_timestamps=True` collected in `all_words` but omitted from output, `posture_score = 0.5` fallback default; `server.js` writes `energy_score`, `advanced_metrics`, `stutter_count` before Phase 2 fusion. |
| **Supabase Migrations** | Two separate migration folders exist: `supabase-organized/supabase/migrations/` (CLI path) and `supabase-organized/migrations/`. | `stutter_count`, `structure_score`, and `advanced_metrics` exist only in the outer `migrations/` folder; `energy_score` is missing from **all** `.sql` migrations. Legacy `process-recordings` Edge Function & cron job conflict with `20251204_update_status_constraint.sql` (`uploaded`, not `pending`). |
| **Deployment Configs** | `vercel.json`, `render.yaml`, `Dockerfile.worker`, `backend/docker-compose.yml` exist. | `vercel.json` deletes lockfiles on install; `Dockerfile.worker` runs `npm ci` while backend has `pnpm-lock.yaml`; `Dockerfile.worker` uses `\|\| true` on Python AI installs; `backend/docker-compose.yml` references `./worker` context absent from repo. |
| **`.gitignore` Hygiene** | Updated in commit `834c35e` on `Regain` to exclude `.gradle/`, `.kotlin/`, `**/build/`, `local.properties`, `*.apk`, `*.apks`, `gradle-*.zip`, and `com.javiersantos.mlmanager/`. | Only relevant on `Regain` (`main` at `d95adcb` still lacks these ignores). |
| **Native Android (`android/` & `future-you-android/`)** | Both projects exist on `Regain` (commits `29e00b1` & `57b8a11`). Controlled verification confirmed both fail `assembleDebug`, `testDebugUnitTest`, and `lintDebug` (exit `1`), with 0 test files, 0 AVDs, and 0 connected devices. | Both should remain **frozen** until a formal architecture & canonical Android root decision is made. |
