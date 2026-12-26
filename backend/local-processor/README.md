# Backend — Local Processor and AI Engine

`backend/local-processor/` is the Express API that authenticates Supabase users, serves Play scoring/leaderboard/reward endpoints, exposes recording, habit, companion, and memory APIs, and can run a background queue that delegates analysis to the Python engine in `backend/ai_engine/`.

## Setup and Run

Use pnpm (not npm; npm creates a competing lockfile).

```bash
cd backend/local-processor
pnpm install
cp .env.example .env     # set SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY
node server.js           # http://localhost:3001
```

`GET /` returns `Local Processor is running!`. `.env` is read from this directory regardless of the launch directory; process environment variables take precedence over `.env`.

## Environment

Relevant variables read by `server.js` (not an exhaustive statement about every key an operator may keep in `.env`):

| Variable | Required | Default | Notes |
|---|---|---|---|
| `SUPABASE_URL` | yes | — | Supabase project URL (`VITE_SUPABASE_URL` is accepted as a fallback) |
| `SUPABASE_SERVICE_ROLE_KEY` | yes | — | Server-only key; never exposed to clients |
| `GEMINI_API_KEY` | no | empty | Enables Gemini in `/api/chat`; falls back locally without it (`VITE_GEMINI_API_KEY` is accepted as a fallback) |
| `NODE_ENV` | no | `development` | Production fails closed if the ledger RPC is unavailable |
| `HOST` / `PORT` | no | `0.0.0.0` / `3001` | HTTP bind settings |
| `CORS_ORIGINS` | no | empty | Comma-separated allowlist; empty allows all |
| `TMP_DIR`, `UPLOADS_DIR`, `DATA_DIR` | no | `tmp`, `uploads`, `data` | Resolved relative to `backend/local-processor/` |
| `ENABLE_QUEUE` | no | `false` | Starts the background worker only when `true` |
| `AUTH_CACHE_TTL_MS` | no | `15000` | Auth verification cache TTL in ms, clamped to `0..60000`; sensitive routes bypass the cache |
| `WORKER_ID` | no | `${hostname}-${pid}` | Worker lease owner identifier |
| `WORKER_LEASE_MS` | no | `900000` | Processing lease duration in ms (15 minutes) |
| `VIDEO_RETENTION_HOURS` | no | `48` | Standard storage video retention before cleanup |
| `BETA_VIDEO_RETENTION_HOURS` | no | `168` | Beta-consent storage retention in hours (7 days) |
| `MAX_VIDEO_UPLOAD_BYTES` | no | `52428800` | Upload cap in bytes (50 MiB default matching Supabase bucket limit) |
| `MAX_RECORDING_DURATION_SECONDS` | no | `600` | Max accepted recording duration in seconds (10 minutes) |
| `PYTHON_BIN`, `PYTHON_TIMEOUT_MS` | no | platform default, `900000` | Used only by the queue |

`.env.example` also contains `SUPABASE_PROJECT_ID`, `HUGGING_FACE_API_KEY`, `HUGGINGFACE_TOKEN`, and `APP_BASE_URL`, which are not currently read by `server.js` (`APP_BASE_URL` is used by Supabase Edge Functions). FFmpeg and Python are only required for the background queue/AI engine, not for the Express API itself.

## API

All `/api/*` routes require `Authorization: Bearer <supabase-jwt>` and verify the token via `supabase.auth.getUser`. Any supplied `userId` must match the verified user or the request is rejected with `403`.

| Route | Purpose |
|---|---|
| `GET /` | Health check |
| `POST /api/chat` | Companion chat (Gemini or local fallback) |
| `POST /api/play/score` | Validate a Play attempt, recompute stars/reward XP, submit atomically through `public.submit_play_score` |
| `GET /api/play/rewards/summary` | Server-derived reward summary for the authenticated user |
| `GET /api/leaderboard/:levelId` | Authenticated level leaderboard |
| `POST /api/recordings/upload` | Authenticated streaming multipart (`media`, `video`, or legacy `audio`) upload with magic-byte, MIME, size (`413`), duration (`422`), and `clientRecordingId` idempotency (`200 duplicate: true`) |
| `POST /api/recordings/upload/prepare` | Prepares a direct signed Supabase Storage upload (`pending_upload` row + signed `PUT` URL), idempotent on `clientRecordingId` |
| `POST /api/recordings/:id/complete` | Verifies object size & magic bytes (`Range: bytes=0-31`) and queues `pending_upload` -> `uploaded` |
| `GET /api/recordings`, `GET /api/recordings/:id` | Recording status (`processingState`, `retryable`, `errorCode`, signed `playbackUrl`) and structured v3.0 analysis (`wordTimestamps`, `timeline`, `sentimentLabel`, `metrics`, `units`, `unavailableReasons`); invalid UUID returns `400` |
| `GET/POST /api/habits`, `PUT /api/habits/:id`, `POST /api/habits/log` | Habit tracking |
| `GET /api/insights` | Progress insights |
| `GET/POST /api/profile/context` | Companion profile context |
| `GET/POST /api/memories`, `DELETE /api/memories/:id` | Companion memories |

Scoring and validation live in `scoring.js` and `playValidation.js`, which read canonical configuration from `../shared-content/` (resolved as `../../shared-content/` in containers). Client-supplied XP is never authoritative.

## Background Queue and AI Engine

When `ENABLE_QUEUE=true`, `server.js` polls Supabase for uploaded recordings (ordered by `priority` DESC, `created_at` ASC), claims jobs with lease-based compare-and-swap updates, dead-letters expired jobs at `max_processing_attempts` (`MAX_RETRIES_EXCEEDED`), and runs single-pass audio extraction (`worker_whisper.py --keep-wav` -> `ai_engine/main.py --audio-wav`). Completion commits atomically via `public.complete_recording_analysis` RPC when available (with ownership-guarded fallback). Keep `ENABLE_QUEUE=false` for local API work and multi-instance API deployments.

## Tests

```bash
cd backend/local-processor
pnpm test
```

Vitest covers `server.test.js`, `auth.test.js`, `scoring.test.js`, `scoring_v3.test.js`, `uploadValidation.test.js`, and `playValidation.test.js` (including canonical test-vector parity). Run Python AI/worker tests from the repo root with:

```bash
python -m pytest backend/local-processor/tests/worker_test.py backend/ai_engine/tests/ -v
```

## Deployment

- `Dockerfile.worker` (repo root) builds the Render worker image (`render.yaml`), including `/ai_engine` and `/shared-content`.
- `backend/Dockerfile` builds the combined API container from the repository root.
- Retired definitions (`backend/Dockerfile.hf`, `backend/local-processor/Dockerfile`) intentionally fail fast; do not use them.

See [docs/deployment/DEPLOYMENT.md](../../docs/deployment/DEPLOYMENT.md) for environment and rollout steps.

## Related Docs

- [Root README](../../README.md)
- [Authentication contract](../../docs/architecture/AUTHENTICATION_CONTRACT.md) · [Scoring contract](../../docs/architecture/SCORING_AND_PROGRESSION_CONTRACT.md) · [Supabase data contract](../../docs/architecture/SUPABASE_DATA_CONTRACT.md)
