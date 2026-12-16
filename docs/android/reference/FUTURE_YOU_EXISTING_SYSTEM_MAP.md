# Future You — Existing System Map (Android + Backend + Supabase)

**Document ID:** `FY-SYS-001`  
**Captured:** 2026-12-14T14:57Z (UTC)  
**Source:** Direct static code inspection of `future-you-android/`, `backend/local-processor/`, `backend/ai_engine/`, and `supabase-organized/supabase/`. No `.env` files read.

---

## 1. Existing Android Architecture (`future-you-android/`)

All 38 `.kt` files under `future-you-android/app/src/main/java/com/yash/futureyou/` were inventoried.

### 1.1 Reusable vs. Replaceable Matrix

| Area | Key Files | Status / Reuse Verdict | Critical Issues Found (DIRECT) |
|---|---|---|---|
| App & DI | `FutureYouApplication.kt`, `di/DatabaseModule.kt`, `di/NetworkModule.kt`, `di/RepositoryModule.kt` | **Reusable** | `DatabaseModule` uses `.fallbackToDestructiveMigration()`; debug `dynamicHostInterceptor` reads `cachedEndpointMode` only refreshed if `endpointMode` Flow is collected or set (`AuthSessionManager.kt:107,134`). |
| Domain | `domain/model/Recording.kt`, `domain/model/UserProfile.kt`, `domain/repository/*` | **Reusable** | Clean separation; `SyncStatus` covers `LOCAL_CAPTURED`, `UPLOADING`, `UPLOADED`, `PROCESSING`, `COMPLETED`, `FAILED`, `UPLOAD_FAILED`, `AUTH_REQUIRED`. |
| Local DB | `FutureYouDatabase.kt` (v2, `exportSchema=false`), DAOs, Entities, Converters | **Reusable** (add `exportSchema=true` later) | Keeps unused legacy `getInstance()` singleton alongside Hilt. |
| Auth | `data/remote/AuthSessionManager.kt` | **Reusable logic, harden storage** | Stores `access_token` and `refresh_token` in **unencrypted** Preferences DataStore (`future_you_auth`) while `AndroidManifest.xml` has `allowBackup="true"`. No sign-up, password reset, or OAuth. |
| Audio Capture | `data/remote/AudioRecorderManager.kt` | **Reusable base, extend** | Singleton `MediaRecorder` (`MPEG_4`, AAC, 128 kbps, 44.1 kHz, `filesDir/recordings/rec_<uuid>.m4a`). Missing amplitude callback, `OnErrorListener`, and playback. |
| Networking | `data/remote/FutureYouApiService.kt` | **Reusable base, fix mismatch** | Calls `POST /api/recordings/upload`, `GET /api/recordings/{id}`. Declares unused `GET /`, `GET /api/recordings`, `POST /api/chat`. **`ChatRequest` omits `stream=false`**, while backend defaults to SSE `stream=true`. Does not declare `/api/habits`, `/api/insights`, `/api/profile/context`, `/api/memories`, or any Edge Function. |
| Sync & Upload | `data/repository/RecordingSyncRepository.kt` | **Reuse contract, fix bugs & move to WorkManager** | Uses in-memory `CoroutineScope(SupervisorJob() + Dispatchers.IO)` instead of `WorkManager` (jobs die on process kill). `retryPendingRecordings()` (`:187-199`) is never called. **Bug at `:295`**: copies `analysis.clarityScore` into `fillerWordsScore`. Reads `remote.error` (`:310`) which backend never emits. No upload idempotency on `client_recording_id`. |
| Theme | `presentation/theme/{Color,Shape,Type,Theme}.kt` | **Replace tokens / align to DESIGN.md** | `Color.kt:17` uses `#2E7D32` instead of `DESIGN.md` `167 76% 28%`. `DarkColors` unused. `InterFontFamily` aliases `FontFamily.SansSerif`. |
| Navigation | `presentation/MainActivity.kt` | **Refactor startup gate** | Routes: `onboarding`, `home`, `recording`, `analysis/{recordingId}`, `profile`. `startDestination` reads `hasCompletedOnboarding` initialized to `false` before Room emits, flashing onboarding for returning users. |
| Screens & VMs | `Onboarding*`, `Home*`, `Recording*`, `Analysis*`, `Profile*` | **Replace UI; reuse VM contracts** | Onboarding saves locally only (never calls `/onboard` or `/api/profile/context`); `strings.xml:52` says "on camera" vs audio-only copy (`OnboardingScreen.kt:273`); emoji mic icon (`:130`). Home stats are one-shot queries, no pull-to-refresh or remote list sync. `RecordingScreen.kt:149-168` violates `DESIGN.md` no-pulse rule; `saveRecording()` never updates streak; `onCleared()` stops singleton recorder unconditionally. `AnalysisViewModel.loadRecording()` leaks Room collectors on repeated calls; no audio playback. |
| Tests | `FutureYouViewModelTest.kt`, `RecordingUploadAndSyncTest.kt` | **Reusable baseline** | 5 JVM unit tests total; 0 instrumentation/Compose UI tests. |

### 1.2 Manifest & Network Security (`future-you-android/`)
- Permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `RECORD_AUDIO`, `WAKE_LOCK`.
- Required hardware feature: `android.hardware.microphone`.
- Single exported launcher activity: `.presentation.MainActivity` (`singleTop`, `adjustResize`).
- Debug network security config: `cleartextTrafficPermitted="false"` base, allows cleartext only to `10.0.2.2`, `127.0.0.1`, `localhost`.
- Release network security config: HTTPS-only (`cleartextTrafficPermitted="false"`).

---

## 2. Backend & AI Pipeline Contracts

### 2.1 Primary API & Queue Worker (`backend/local-processor/server.js`)

- Framework: Express `4.21.2`, `@supabase/supabase-js`, `@google/generative-ai`, `@xenova/transformers`, `multer`, `fluent-ffmpeg`, `sharp`.
- **Auth (`server.js:103-146`)**: Public `GET /` only. All `/api/*` endpoints require `Authorization: Bearer <supabase_jwt>`, verified via `supabase.auth.getUser(token)` with 60s in-memory cache (`max 500` entries). Client `userId` mismatch returns `403`.
- **Worker lifecycle (`server.js:201-845`)**: Starts **only** when `ENABLE_QUEUE=true`. Polls every `5s` when idle. Atomic lease-based claim (`processing_lease_until`, default 15 min lease, heartbeat every `lease/3 >= 5s`, `SIGTERM` on lost lease). Graceful shutdown resets active job back to `uploaded`. Retention sweep runs every 30 min (48h default / 7d for `beta_consent=true`).

| Method & Path | Auth | Request | Response | Notes / Known Bugs |
|---|---|---|---|---|
| `GET /` | Public | — | Health response | Unused by Android |
| `POST /api/recordings/upload` | Bearer JWT | Multipart field `audio` (max 100 MB; `.m4a,.mp4,.aac,.wav,.3gp,.ogg,.webm,.mov`), metadata fields (`prompt`, `prompt_category`, `client_recording_id`, `durationSeconds`, etc.) | `201 { recording: { id, status, title, storagePath, durationSeconds, createdAt } }` | Stores in private bucket `recordings` at `<userId>/<ts>-<basename><ext>`. Sets `status='uploaded'`. **No deduplication** on `client_recording_id`. Errors: `400`, `401`, `403`, `502`, `500`. |
| `GET /api/recordings` | Bearer JWT | — | `{ recordings: [{ id, title, status, durationSeconds, createdAt, updatedAt, analysis }] }` | Latest 30 for user. Unused by Android. |
| `GET /api/recordings/:id` | Bearer JWT | Path param `id` | `{ id, title, status, durationSeconds, createdAt, updatedAt, analysis }` | Owner-scoped (`404` if missing/other user). **Omits `error` field** for failed rows. |
| `POST /api/chat` | Bearer JWT | `{ message, conversationHistory=[], userId, sessionId='default', stream=true, task }` | SSE `data: {"chunk":...}` / `data: [DONE]` when `stream=true`; JSON `{ response }` when `stream=false` | Uses `gemini-2.0-flash` (15s timeout, 10m circuit breaker). Persists `companion_messages`. Bug: Android omits `stream=false`. |
| `GET/POST /api/habits`, `PUT /api/habits/:id`, `POST /api/habits/log` | Bearer JWT | Habit payloads | Habit records | Unused by Android |
| `GET /api/insights` | Bearer JWT | — | Insights payload | Unused by Android |
| `GET/POST /api/profile/context` | Bearer JWT | Profile context | Context row | Unused by Android |
| `GET/POST /api/memories`, `DELETE /api/memories/:id` | Bearer JWT | Memory items | Memory rows | Unused by Android |
| `POST /api/play/score`, `GET /api/leaderboard/:levelId` | Bearer JWT | Play mode scores | Top 20 leaderboard | Play mode (separate web feature) |

**Analysis Payload Shape (`buildRecordingAnalysisPayload`, `server.js:1395-1426`):**
`{ overallScore, clarityScore, paceScore, toneScore, confidenceScore, energyScore, structureScore, experimentalCoherenceScore, fillerWordsCount, stutterCount, wordsPerMinute, transcript, strengths, improvements, unavailableMetrics, recordingId }`

**Known Worker Bug (`server.js:536-540` vs `scoring.js:178-181`):** `server.js` passes `phase1StructureScore`, while `scoring.js` reads `options.validatedStructureScore`. Result: **`structure_score` is always `null`** in current worker writes. Also `server.js:1029,1071,1084,1131` call `.catch(...)` directly on Supabase insert builders.

### 2.2 Processing Pipeline (`worker_whisper.py` + `ai_engine/main.py` + `scoring.js`)
- `worker_whisper.py`: `faster-whisper` (default `tiny.en`, CPU `int8`), 16 kHz mono WAV via `ffmpeg`, 5s RMS energy buckets (`dBFS`), context-aware filler & regex stutter detection, optional MediaPipe posture (audio-only `.m4a` emits `posture_available: false, posture_score: null`).
- `ai_engine/main.py`: Extracts 16 kHz mono WAV, runs `audio_analysis.py` (`librosa` + `parselmouth`), `video_analysis.py` (MediaPipe Pose; errors on audio-only `.m4a`), `text_analysis.py` (`all-MiniLM-L6-v2` coherence), `fusion.py` (runs only when all 4 modalities succeed).
- `scoring.js`: Weighted average `clarity: 0.35`, `confidence: 0.25`, `tone: 0.20`, `energy: 0.20`, dynamically re-normalized across non-null metrics (no fabricated zeros).

### 2.3 Supabase Edge Functions (`supabase-organized/supabase/functions/`)

| Function | Method | Auth | Contract / Status |
|---|---|---|---|
| `record-prepare` | `POST` | Bearer JWT | `{ filename, fileType?, fileSize?, title? }` -> `200 { recordingId, uploadUrl, path, token }` (inserts row with `status='processing'`) |
| `record-complete` | `POST` | Bearer JWT | `{ recordingId }` -> sets `status='uploaded'`, fire-and-forget POST to `WORKER_URL` if set (note: no `/process` route exists in `local-processor/server.js`) |
| `process-recordings` | Any | None | Deprecated -> `410 Deprecated endpoint` |
| `onboard` | `GET`/`POST` | Bearer JWT | Self-only read or update `profiles.onboarding_data` and `full_name` |
| `generate-prompt` | `GET` | Bearer JWT | Returns random active row from `prompts` (or fallback) |
| `prompt-generator` | `POST` | Bearer JWT | Calls `gemini-2.5-flash` -> `{ variations: { short, medium, long } }` |
| `track-event` | `POST` | Bearer JWT | Inserts `events_analytics` |
| `send-notifications` | Cron/HTTP | `CRON_SECRET` if set | Sends completion emails for up to 20 unnotified completed rows |
| `list-users` | `GET` | Admin JWT | Lists users (`profiles.role === 'admin'`) |

### 2.4 Core Database Schema (Canonical `supabase/migrations/`)
- `profiles`: `id` (PK -> `auth.users`), `full_name`, `email`, `avatar_url`, `role`, `onboarding_data` JSONB, `beta_consent`, `goals[]`, `anchors[]`, `bio`.
- `recordings`: `id`, `user_id`, `title`, `video_url` (Storage path), `duration_seconds`, `status` CHECK `('uploaded','processing','completed','failed')`, `metadata` JSONB, `processing_worker_id`, `processing_started_at`, `processing_lease_until`, `source_deleted_at`. **No `error_message` column.**
- `feedback`: `recording_id` (UNIQUE `idx_feedback_unique_recording_id`), `overall_score`, `clarity_score`, `pace_score`, `tone_score`, `confidence_score`, `energy_score`, `structure_score` (nullable), `stutter_count`, `filler_words_count`, `advanced_metrics` JSONB, `key_insights` JSONB, `strengths[]`, `improvements[]`.
- Storage: private bucket `recordings` (RLS scoped by folder prefix `auth.uid()`); public-read bucket `thumbnails`.

### 2.5 Unknowns
- Live deployment status of Render worker, Edge Function secrets, and remote migration state.
- Current pass/fail status of `future-you-android` Gradle build/tests and backend test suites.
