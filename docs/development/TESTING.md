# Testing and CI

GitHub Actions (`.github/workflows/ci.yml`) classifies changed paths and runs only affected jobs. Every pull request into `main` must pass the aggregate **`CI required gate`** check, which fails if any triggered job fails.

## Commands by Area

### Shared content

```bash
node shared-content/scripts/validate.mjs
node --test shared-content/scripts/validate.test.mjs
node shared-content/scripts/sync-android-assets.mjs --check
```

`validate.mjs` checks schemas, catalog cross-references, and rich course-block referential integrity. `validate.test.mjs` covers positive/negative validation and Android asset parity. The `--check` command fails on any drift between `shared-content/` and `future-you-android/app/src/main/assets/shared-content/`.

### Frontend

```bash
cd frontend
npx tsc --noEmit
npm test -- --run
npm run build
```

Vitest lives under `frontend/src/**` (`*.test.ts`, `*.test.tsx`), including Learn course/persistence and Play sync/XP accounting tests.

### Backend

```bash
cd backend/local-processor
pnpm test
# Python worker + AI v3.0 tests (from repo root):
python -m pytest backend/local-processor/tests/worker_test.py backend/ai_engine/tests/ -v
```

Vitest covers server routes, auth/JWT handling, streaming/idempotent uploads, magic-byte validation, scoring v3.0, and Play payload/XP validation against canonical test vectors. Pytest covers `worker_whisper.py` and `backend/ai_engine/` (skipping live `sentence_transformers` embeddings when not installed).

### Android

```bash
cd future-you-android
./gradlew testDebugUnitTest assembleDebug compileDebugAndroidTestKotlin --console=plain
# Windows: .\gradlew.bat testDebugUnitTest assembleDebug compileDebugAndroidTestKotlin --console=plain
```

Unit tests cover shared-content loading, room migrations (`v1→v5`), MediaStore export & lifecycle, recording capture/preview/save state machine, upload/sync/retry/notification dedup, analysis v3.0 parsing & 10 display states, deep-link validation, progress merging/sync, auth nonce/session, and Play scoring. `compileDebugAndroidTestKotlin` compiles instrumentation tests (including `RoomMigration3To4Test` and `RoomMigration4To5Test`); it does not run them on a device.

On a physical device, target an explicit serial:

```powershell
adb devices -l
$env:ANDROID_SERIAL='<serial>'
cd future-you-android
.\gradlew.bat connectedDebugAndroidTest --console=plain
```

### Database, RLS, and RPC

```bash
node --test supabase-organized/tests/stage3_real_postgres.test.mjs
```

Requires Docker and the Supabase CLI (`supabase start` stack). It applies the canonical migrations and verifies RLS, grants, `submit_play_score` atomicity/idempotency, cross-level `409` behavior, and the backend Express/GoTrue/PostgREST path against local PostgreSQL 17. CI runs it in the `supabase-postgres` job.

## CI Jobs

CI runs on pull requests targeting `main` and on pushes to `main`. Path classification is defined in `.github/workflows/ci.yml`; changes to `.github/workflows/ci.yml` itself trigger every area.

| Job | Triggers on changes to | What it runs |
|---|---|---|
| `root` | root `package*.json`, `.github/workflows/ci.yml` | `npm ci --ignore-scripts` lockfile check |
| `shared-content` | `shared-content/`, `.github/workflows/ci.yml`, `Dockerfile.worker`, or any of `frontend/`, `backend/`, `future-you-android/` | validate, unit tests, Android asset parity |
| `frontend` | `frontend/`, `shared-content/`, `.github/workflows/ci.yml` | `tsc --noEmit`, Vitest, production build |
| `backend` | `backend/`, `shared-content/`, `Dockerfile.worker`, `.github/workflows/ci.yml` | `pnpm install --frozen-lockfile`, `pnpm test` |
| `android` | `future-you-android/`, `shared-content/`, `.github/workflows/ci.yml` | unit tests, debug APK, instrumentation compile |
| `supabase-migrations` | `supabase-organized/`, `.github/workflows/ci.yml` | canonical migration directory, count (`>= 23`), non-empty SQL, unique prefixes |
| `supabase-postgres` | `supabase-organized/`, `backend/`, `shared-content/`, `Dockerfile.worker`, `.github/workflows/ci.yml` | local PostgreSQL 17 + RPC/RLS E2E |
| `ci-required-gate` | always | aggregate required status check |

## Environment Limits

- Local Docker is not always available; when unavailable, rely on the CI `supabase-postgres` job and do not claim local PostgreSQL verification.
- A green Android CI job proves unit tests, debug assembly, and instrumentation compilation only; physical-device behavior (Keystore, camera/mic, WorkManager) needs a device smoke test.
