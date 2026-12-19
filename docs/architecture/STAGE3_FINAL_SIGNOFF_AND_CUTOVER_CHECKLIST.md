# Stage 3 — Final Sign-Off & Post-Migration Verification Checklist (`The Future You`)

> **Stage 3.7 Decision:** **STAGE 3 DATABASE VERIFIED — BACKEND DEPLOYMENT PENDING**  
> **Working Branch:** `android` (`main` untouched)  
> **Verified Git Baseline:** `8c88a17869bfdab8517c4808713d8d048a483d5d` (`fix(android): remove destructive Room fallback, verify v3->v4 SQLite migration, and finalize Stage 3 sign-off checklist`)  
> **Linked Production Supabase Project:** `lgfrnuzuyammbqxcqgyo` (*The Future You*, `ap-south-1`, PostgreSQL `17.6.1.166`, `ACTIVE_HEALTHY`)  
> **Migration Applied:** `2026-12-19` (user executed `npx --yes supabase@2.118.0 --workdir supabase-organized db push --linked`; independently verified `23/23` matched)

---

## 1. Verified Git Baseline

- **Current local branch:** `android` (`HEAD` = `origin/android` = `8c88a17869bfdab8517c4808713d8d048a483d5d`).
- **`origin/main`:** `8f540f0f01038e3beab8ab5986dbd12d42068fa6` (untouched; zero merges or history rewrites).
- **All 4 Stage 3 migration files committed on `android`:**
  1. `supabase-organized/supabase/migrations/20261218000001_add_learn_play_progress.sql`
  2. `supabase-organized/supabase/migrations/20261218000002_harden_play_scores_integrity.sql`
  3. `supabase-organized/supabase/migrations/20261218000003_atomic_play_score_rpc.sql`
  4. `supabase-organized/supabase/migrations/20261218000004_tighten_grants_and_cross_level_rpc.sql`
- **Local untracked artifact preserved outside Git:** `supabase-organized/supabase/.branches/`.

---

## 2. Independent Live Production Database Verification (2026-12-19)

Verified read-only against `lgfrnuzuyammbqxcqgyo` using `supabase migration list --linked`, `supabase inspect db table-stats --linked`, and `supabase db dump --linked --schema public` (dumped to `%TEMP%`, inspected schema-only with zero user data, then deleted immediately afterward):

- **Migration history (`migration list --linked`):** **PASS** — `23/23` local and remote migrations match (`001` through `20261218000004`).
- **Tables & Telemetry (`table-stats --linked`):** **PASS** — All 6 Stage 3 tables exist (`0` estimated rows each):
  - `public.learn_progress` (`24 kB`)
  - `public.play_level_progress` (`24 kB`)
  - `public.play_user_state` (`32 kB`)
  - `public.play_score_sessions` (`24 kB`)
  - `public.server_reward_ledger` (`24 kB`)
  - `public.play_scores` (`64 kB`, includes `display_name`, `score_verified`, `xp_verified`, `last_session_id`)
- **Integrity Constraints (confirmed in prod DDL):**
  - `play_score_sessions`: `CHECK (reward_xp >= 0)`, `CHECK (score >= 0 AND score <= 100)`.
  - `server_reward_ledger`: `CHECK (reward_xp >= 0)`.
- **Row Level Security (`ENABLE ROW LEVEL SECURITY`):** **PASS** — Enabled on all 6 Stage 3 tables.
- **Policies (confirmed in prod DDL — 15 total):** **PASS** — All enforce `auth.uid() = user_id`:
  - `learn_progress`, `play_level_progress`, `play_user_state`: `SELECT`, `INSERT`, `UPDATE`, `DELETE`.
  - `play_scores`, `play_score_sessions`, `server_reward_ledger`: **`SELECT` only** (legacy `"Users can insert own play scores"` policy confirmed removed).
- **Triggers:** **PASS** — Only the 3 expected `handle_updated_at()` `BEFORE UPDATE` triggers (`set_updated_at_learn_progress`, `set_updated_at_play_level_progress`, `set_updated_at_play_user_state`). Zero unexpected triggers on Stage 3 tables.
- **Table Grants:** **PASS**
  - `service_role`: `ALL` on all 6 tables.
  - `authenticated`: `SELECT, INSERT, UPDATE, DELETE` on `learn_progress`, `play_level_progress`, `play_user_state`; **`SELECT` only** on `play_scores`, `play_score_sessions`, `server_reward_ledger`.
  - `anon` / `PUBLIC`: **None** on all 6 tables.
- **RPC `public.submit_play_score(...)`:** **PASS**
  - `OWNER TO postgres`, `SECURITY DEFINER`, `SET search_path TO 'public', 'pg_temp'`.
  - Cross-level session reuse guard present (`RAISE EXCEPTION ... USING ERRCODE = '23505'`).
  - `REVOKE ALL ... FROM PUBLIC`, `GRANT ALL ... TO service_role` only (no execute grant to `anon` or `authenticated`).

---

## 3. Physical Android Device Verification (`5TLZSGVKIVQC5DSK`, `CPH2751`, Android 17 / API 37)

Executed on real hardware after installing `app-debug.apk` and running `connectedDebugAndroidTest`:

- **`connectedDebugAndroidTest`:** **3/4 passed, 1 OS/OEM permission failure:**
  - **PASS:** `RoomMigration3To4Test.v3DatabaseUpgradesToV4PreservingPendingAndBackfillingSynced` (`0.1s`) — Real Android SQLite v3 fixture upgraded through `FutureYouDatabase.MIGRATION_3_4`, passed Room's generated `TableInfo` schema check, backfilled `SYNCED`, preserved `PENDING`, and isolated `CONFLICT_FAILED` per user scope.
  - **PASS:** `PhaseARuntimeAcceptanceTest.androidKeyStorePersistsKeyMigratesPlaintextAndHandlesInvalidatedKey` (`0.3s`).
  - **PASS:** `PhaseARuntimeAcceptanceTest.workManagerSchedulesUniqueWorkWithConnectedConstraintAndDeduplicates` (`0.0s`).
  - **FAIL (OEM permission restriction):** `PhaseARuntimeAcceptanceTest.audioRecorderManagerEnforcesOwnershipAndReleasesOnStopAndCancel` (`SecurityException: Error granting runtime permission android.permission.RECORD_AUDIO` via `UiAutomation.grantRuntimePermissionAsUser`).
- **Live UI Smoke Test:** Cold launch succeeded with zero app crashes/errors in `logcat`; walked Onboarding (6/6) → Home → Learn (`18` lessons, `Saved locally`) → Play (`18` levels, `35` badges, `10` ranks, full **XP Breakdown & Verification** card).
- **Android 17 Compatibility Finding (non-blocking for Stage 3 cutover, required before Google Play release):** Device flagged 16 KB ELF alignment warning on `lib/arm64-v8a/libdatastore_shared_counter.so` (`datastore-preferences:1.1.1`) and `lib/arm64-v8a/libimage_processing_util_jni.so` (`camera-*:1.3.4`).

---

## 4. Backend, Website & Android Deployment Status

- **Backend hosting (`backend/local-processor` on Render / Azure VM):** **NOT YET DEPLOYED / UNVERIFIED.** Local CLI has no access to the backend host environment (`NODE_ENV=production`, `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`).
  - Current `origin/main` backend continues operating via `service_role` direct `play_scores` writes (safe against the new schema grants).
  - Deploying Stage 3 `backend/local-processor` requires explicit user approval.
- **Vercel (`the-future-you`):** Verified 6 `VITE_*` env vars (zero `SUPABASE_SERVICE_ROLE_KEY`). Note: Vercel `android` branch Preview deployments currently show `Blocked`; production (`the-future-you.vercel.app`) deploys from `main` unless promoted separately.
- **Legacy client (`sessionId`) rollout caution:** Legacy `origin/main` web clients do not send `sessionId` on `POST /api/play/score` and will receive HTTP `400` once the Stage 3 backend is live. Promote the Stage 3 website (`frontend/`) build right alongside the backend release to avoid `400` responses from cached tabs.

---

## 5. Pending Post-Deploy Production Smoke Test Plan (Requires User Approval)

Do **not** mark these passed until executed against the live deployed Stage 3 backend using a dedicated smoke-test account (clean up test rows afterward):

1. `GET /api/play/rewards/summary` (authenticated) → HTTP `200`, `verifiedXp: 0`, `trustModel: "server_ledger_canonical_unverified_scores"`.
2. `POST /api/play/score` (new `sessionId`) → HTTP `200`, `atomicMode: "rpc"`, `scoreVerified: false`, `xpVerified: false`.
3. Replay identical `(user, sessionId)` on same `levelId` → HTTP `200`, `alreadyClaimed: true`, `rewardXp: 0`.
4. Reuse same `sessionId` on different `levelId` → HTTP `409`.
5. Direct authenticated client `POST /rest/v1/play_scores` → rejected (`401`/`403` / `42501`).
6. Direct unauthorized `POST /rest/v1/rpc/submit_play_score` → rejected (`401`/`403` / `42501`).
7. Verify `serverDerivedXp` and `verifiedXp` match ledger state in UI.
8. Confirm zero `service_role` key present in client network bundles/responses.

---

## 6. Reconciled Roadmap Status

- **Stage 0, Stage 1, Stage 2 (incl. `2.1`):** **Complete**
- **Stage 3.1–3.6 implementation & local/PG tests:** **Complete**
- **Stage 3 production database migration & schema/RLS/RPC verification:** **Complete** (`23/23` matched, verified via `db dump`)
- **Stage 3 backend deployment & live smoke tests:** **Pending** (requires explicit approval & backend host access)
- **Stage 3 website & Android release:** **Pending** (requires explicit approval; 16 KB `.so` alignment & `RECORD_AUDIO` grant test tracked for Android release)
- **Stages 4–10 (`INITIAL_ARCHITECTURE_AUDIT.md` Section 11):** **Not complete** (`Stage 4` Supabase Data Contract starts after Stage 3 backend deployment + smoke tests close)

---

## 7. Stage 3.8 — Backend Deployment Preflight, Compatibility Audit & Cutover Readiness

> **Stage 3.8 Decision:** **PARTIALLY VERIFIED — HOST ACCESS OR EVIDENCE MISSING**  
> **Baseline Commit:** `35baa2261a637c93d4c2886c63121482d289d769` (`android` = `origin/android`; `origin/main` untouched at `8f540f0f01038e3beab8ab5986dbd12d42068fa6`)

### 7.1 Backend Code & Container Audit
- `server.js` & `playValidation.js` request paths (`POST /api/play/score`, `GET /api/play/rewards/summary`): **VERIFIED**
  - `requireAuth` validates Bearer JWT via `supabase.auth.getUser(token)`; `resolveUserId` rejects mismatched `userId` with HTTP `403`.
  - `validatePlayScorePayload` requires non-empty `sessionId` (`<= 128` chars), validates `levelId` against `shared-content/play/levels.json`, clamps/rounds `score` (`0..100`), recomputes `stars`, and ignores client-supplied `xp` (`clientXpIgnored: true`).
  - `submit_play_score` RPC receives exclusively canonical catalog values, maps `23505` / `'already belongs to level'` to HTTP `409`, fails closed in `NODE_ENV=production` with HTTP `503` if RPC or `server_reward_ledger` is missing, and returns safe error messages without stack traces or secrets.
  - `GET /api/play/rewards/summary` scopes strictly by `req.user.id`, sums `server_reward_ledger.reward_xp` & `verified`, and returns `clientStateAuthoritative: false, trustModel: "server_ledger_canonical_unverified_scores"`.
- **CRITICAL DOCKER DEFECT CAUGHT & FIXED:**
  - `Dockerfile.worker` (`WORKDIR /app`, `COPY backend/local-processor/ ./`) and `backend/Dockerfile` (`WORKDIR /app/backend/local-processor`) were both **missing `COPY shared-content/`**, which would have crashed `node server.js` immediately on startup (`../../shared-content/scoring/play-scoring.json`).
  - Fixed cleanly by adding `COPY shared-content/ /shared-content/` to `Dockerfile.worker` and `COPY shared-content ./shared-content` to `backend/Dockerfile`.
  - Note: `backend/Dockerfile.hf` uses `backend/` as Docker build context (cannot reach `../shared-content` without changing context to repo root), and `backend/local-processor/Dockerfile` has a stale `COPY ../ai_engine` path.

### 7.2 Backend Host & Environment Preflight (Read-Only)
| Item | Status | Notes |
|---|---|---|
| Repo/hosting declaration (`render.yaml`, `PRODUCTION_URL_CONFIGURATION.md`) | **VERIFIED** | `render.yaml` declares Render `type: worker` (`Dockerfile.worker`, `dockerContext: .`, `NODE_ENV=production`, `PORT=3001`, `ENABLE_QUEUE=true`, `SUPABASE_URL`/`SUPABASE_SERVICE_ROLE_KEY`/`HUGGING_FACE_API_KEY` marked `sync: false`). Note: Render `type: worker` does not expose public HTTP ingress; HTTP API traffic may be hosted on a separate Render web service, Azure VM, or HF Space. |
| Live backend host accessibility, connected branch, health check & restart policy | **BLOCKED** | Neither Render nor Azure VM CLI is connected in this environment; requires operator access. |
| Live backend env vars (`NODE_ENV`, `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`) | **BLOCKED** | Cannot verify presence on live host from local CLI; requires operator check (never print values). |
| Exact match between live backend URL and Vercel `VITE_LOCAL_PROCESSOR_URL` | **BLOCKED** | Vercel `VITE_LOCAL_PROCESSOR_URL` is encrypted (`Production`); operator must confirm URL matches live Stage 3 backend. |
| Runtime access to `shared-content/` in Docker builds (`Dockerfile.worker`, `backend/Dockerfile`) | **VERIFIED (source fix)** | Added `COPY shared-content/` to both repo-root Dockerfiles. Container image build not executed against remote registry. |

### 7.3 Website / Backend Compatibility Audit
- **Stage 3 `android` website:** **VERIFIED** — `MiniGameModal.tsx` (`minigame-${level.id}-${Date.now()}`), `Analysis.tsx` (`recording?.id ?? analysis-...`), and `PlayContext.tsx` send `sessionId` on every `savePlayScore` call, preserve the original `sessionId` across retries in `pendingPlayScores.ts`, and isolate pending queues per `userId` across account switches.
- **Legacy `origin/main` website compatibility risk:** **REQUIRES APPROVAL / ROLLOUT COORDINATION** — `origin/main:frontend/src/lib/api.ts` does **not** send `sessionId`. Once the Stage 3 backend deploys, un-updated cached tabs calling `POST /api/play/score` without `sessionId` will receive HTTP `400`. Mitigation: promote the Stage 3 `frontend/` build to Vercel production (`the-future-you.vercel.app`) immediately alongside the backend release (relying on `sw.js` `max-age=0, must-revalidate`) during a low-traffic window.
- **Vercel `android` branch Preview deployments:** Currently `Blocked` in `vercel ls` (production deploys from `main` unless promoted separately).

### 7.4 Non-Production Test Results (Stage 3.8 Run)
| Check | Status | Result |
|---|---|---|
| `node shared-content/scripts/validate.mjs` | **VERIFIED** | Exit `0` (`18` lessons, `18` levels, `35` badges, `10` ranks) |
| `node --test shared-content/scripts/validate.test.mjs` | **VERIFIED** | Exit `0` (`4/4` passed) |
| `node shared-content/scripts/sync-android-assets.mjs --check` | **VERIFIED** | Exit `0` (`5` files verified in sync) |
| `cd backend/local-processor; npm test` | **VERIFIED** | Exit `0` (`3` files, `42/42` passed, mocked DB) |
| `node --test supabase-organized/tests/stage3_real_postgres.test.mjs` | **VERIFIED** | Exit `0` (`6/6` passed on local PG `17.6`) |
| `cd frontend; npx tsc --noEmit; npm test -- --run; npm run build` | **VERIFIED** | Exit `0` (`15` files, `111/111` passed; `vite build` `3.58s`) |
| Production smoke tests (8 scenarios in Section 5) | **NOT TESTED** | Prohibited until backend deployment + explicit approval |

### 7.5 Planned Post-Deploy Production Smoke Commands (Do NOT Run Until Approved)
Using a dedicated smoke-test account (`$API_URL`, `$USER_JWT`, `$SUPABASE_URL`, `$SUPABASE_ANON_KEY`):
1. `GET $API_URL/api/play/rewards/summary` (`Authorization: Bearer $USER_JWT`) → expect `200`, `verifiedXp: 0`.
2. `POST $API_URL/api/play/score` (`{ levelId: "level-calm-grounded", score: 82, sessionId: "smoke-<uuid>" }`) → expect `200`, `atomicMode: "rpc"`, `scoreVerified: false`, `xpVerified: false`.
3. Replay exact same body → expect `200`, `alreadyClaimed: true`, `rewardXp: 0`.
4. Submit same `sessionId` with `levelId: "level-build-confidence"` → expect `409`.
5. `POST $SUPABASE_URL/rest/v1/play_scores` (`apikey: $SUPABASE_ANON_KEY`, `Authorization: Bearer $USER_JWT`) → expect `401`/`403` (`42501`).
6. `POST $SUPABASE_URL/rest/v1/rpc/submit_play_score` (`apikey: $SUPABASE_ANON_KEY`, `Authorization: Bearer $USER_JWT`) → expect `401`/`403` (`42501`).
7. Confirm `serverDerivedXp` matches ledger rows and `verifiedXp: 0` in UI.
8. Grep built client bundles for `service_role` / `SUPABASE_SERVICE_ROLE_KEY` → expect zero matches.

### 7.6 Android Follow-Up (Separate From Backend Cutover)
- **Physical device `CPH2751` / Android 17 results:** `RoomMigration3To4Test` **PASS**, Keystore test **PASS**, WorkManager test **PASS**, `audioRecorderManagerEnforcesOwnershipAndReleasesOnStopAndCancel` **FAILED** (`UiAutomation.grantRuntimePermissionAsUser` `RECORD_AUDIO` restriction on ColorOS/Android 17 — remains **NOT PASSED** until manually granted & re-run).
- **16 KB page-size ELF alignment remediation plan (before Google Play release):**
  - Upgrade `androidx.datastore:datastore-preferences` from `1.1.1` → latest 16 KB-aligned `1.1.x` release (`>= 1.1.2` / `1.1.7+`).
  - Upgrade `androidx.camera:camera-*` from `1.3.4` → latest 16 KB-aligned `1.4.x` release (`>= 1.4.0` / `1.4.2+`).
  - Rebuild APK/AAB and verify ELF `LOAD` alignment (`>= 16384`) on `libdatastore_shared_counter.so` and `libimage_processing_util_jni.so` using `readelf -l` / Android Studio APK Analyzer before marking resolved.

### 7.7 Explicit Actions Requiring User Approval
1. Verify live backend hosting provider/branch/env (`NODE_ENV=production`, `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`, matching `VITE_LOCAL_PROCESSOR_URL`).
2. Approve deploying updated Stage 3 `backend/local-processor` (with fixed `Dockerfile.worker` / `backend/Dockerfile`).
3. Approve promoting updated Stage 3 website (`the-future-you.vercel.app`) immediately alongside backend cutover to avoid legacy `sessionId`-less `400` errors.
4. Approve running the 8 production smoke tests with a dedicated test account.

