# Stage 3.6 — Production Cutover Preparation & Final Reliability Audit

> **Final Decision:** **CUTOVER PLAN READY — AWAITING EXPLICIT PRODUCTION APPROVAL**  
> **Development Branch:** `android` (`main` untouched)  
> **Verified Starting Remote HEAD:** `44cec00801825f8e69269aeee7b4acda35924ec2` (`docs(db): complete Stage 3.5 production migration readiness review`)  
> **Linked Supabase Project:** `lgfrnuzuyammbqxcqgyo` (*The Future You*, `ap-south-1`, PostgreSQL `17.6.1.166`, `ACTIVE_HEALTHY`)

---

## 1. Verified Git State (Phase 1)

Verified via `git fetch origin --no-tags`, `git rev-parse`, and `git status`:

- **Current branch:** `android`
- **Starting local `HEAD` & `origin/android`:** `44cec00801825f8e69269aeee7b4acda35924ec2` (`docs(db): complete Stage 3.5 production migration readiness review`), superseding `ea13a86`.
- **`origin/main`:** `8f540f0f01038e3beab8ab5986dbd12d42068fa6` (untouched; never merged into `android` or vice versa).
- **Stage 3.4 & 3.5 artifacts confirmed committed on `origin/android`:** `STAGE3_PRODUCTION_DB_RUNBOOK.md`, `STAGE3_PRODUCTION_READINESS_REVIEW.md`, `20261218000004_tighten_grants_and_cross_level_rpc.sql`, `inspect_stage3_schema.sql`, `stage3_real_postgres.test.mjs`, `server.js`, `auth.test.js`.
- **Untracked local Supabase artifact preserved outside Git:** `supabase-organized/supabase/.branches/`.

---

## 2. Reconciled Master Roadmap Status (Phase 2)

Both repository roadmap documents were inspected and reconciled without deleting or rewriting history:

1. [docs/ROADMAP_v2.0.md](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/docs/ROADMAP_v2.0.md) *(Created Dec 19, 2025 — "Beyond Words" AI/NLP Spec)*: Covers the **AI Speech & Memory engine upgrade track** (acoustic paralinguistics F0/HNR/jitter, entity-grid coherence, kinematic energy, geometric scoring, and `pgvector` semantic memory). Per its own status header, Phase 2 AI engine shipped in `v1.7.0`, while `pgvector` semantic memory remains unstarted and orthogonal to cross-platform Learn/Play unification.
2. [docs/architecture/INITIAL_ARCHITECTURE_AUDIT.md](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/docs/architecture/INITIAL_ARCHITECTURE_AUDIT.md) *(Stage 0, Dec 2026, Section 11)*: Remains the **authoritative cross-platform engineering roadmap** governing Website + Android + Shared Content + Supabase + Backend integration across **11 total stages (`Stage 0`–`Stage 10`)**.

| Track / Stage Group | Status | Count / Scope | Notes & Pulled-Forward Work |
|---|---|---|---|
| `Stage 0`, `Stage 1`, `Stage 2` (incl. `2.1`) | **Completed** | **3 stages** | Audit, Target Architecture, Canonical `shared-content/` & Web/Android adapters (physical Android device QA tracked separately). |
| `Stage 3` (`3.1`–`3.6`) | **Active (Cutover Gate)** | **1 stage** | Shared scoring/progression vectors, XP trust ledger/UI, real PG 17.6 tests, Android `409` quarantine, and this cutover plan. Awaiting explicit approval to run prod DB push (`STAGE3_PRODUCTION_DB_RUNBOOK.md`) + `SCORING_AND_PROGRESSION_CONTRACT.md` if required. |
| `Stage 4` (Supabase Data Contract) | **Remaining (partial pull-forward)** | Part of **7 remaining** | Migrations `20261218000001..004` already built & PG-tested; `SUPABASE_DATA_CONTRACT.md` and regenerated `frontend/src/integrations/supabase/types.ts` remain after prod cutover. |
| `Stage 5` (Sync Strategy) | **Remaining (partial pull-forward)** | Part of **7 remaining** | `cloudProgress.ts` XP-event union, `MiniGames.tsx` `LINE_SECONDS`, Android `LOCAL_SCOPE` isolation & `409` quarantine already implemented; `SYNC_STRATEGY.md` doc, `FlashLessonPage.tsx` parity check, `api.ts` cleanup, Room `exportSchema` remain. |
| `Stage 6` (Auth Contract) | **Remaining (partial pull-forward)** | Part of **7 remaining** | `PhaseARuntimeAcceptanceTest.kt` `logout` stub fixed in Stage 2.1; `AUTHENTICATION_CONTRACT.md` & `backup_rules.xml` DataStore verification remain. |
| `Stage 7`–`Stage 10` | **Remaining** | **4 stages** | `CODEOWNERS` / team workflow (`Stage 7`), path-aware GitHub CI + Vercel branch trigger fix (`Stage 8`), root `AGENTS.md` (`Stage 9`), final QA + `IMPLEMENTATION_REPORT.md` + controlled `main` integration (`Stage 10`). |
| `ROADMAP_v2.0.md` (`pgvector` memory) | **Separate AI Track** | Orthogonal | Does not block or supersede `Stages 0–10`; executes independently when prioritized. |

---

## 3. Android Permanent-409 & Retry Classification Fix (Phase 3)

Fixed the permanent `409` retry loop in the Android pending score queue:

### Implemented Behavior
- **Room Schema (`version = 3 -> 4`)** in [ProgressEntities.kt](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/future-you-android/app/src/main/java/com/yash/futureyou/data/local/entity/ProgressEntities.kt), [FutureYouDatabase.kt](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/future-you-android/app/src/main/java/com/yash/futureyou/data/local/FutureYouDatabase.kt), [ProgressDao.kt](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/future-you-android/app/src/main/java/com/yash/futureyou/data/local/dao/ProgressDao.kt):
  - Added `syncState` (`PENDING` | `CONFLICT_FAILED` | `SYNCED`) to `PendingPlayScoreEntity` with explicit `MIGRATION_3_4` (`ALTER TABLE pending_play_score_sync ADD COLUMN syncState TEXT NOT NULL DEFAULT 'PENDING'` + backfilling `'SYNCED'` where `synced = 1`).
  - Retry queries (`getPendingScores`, `observePendingScoreCount`) select strictly `synced = 0 AND syncState = 'PENDING'`.
  - Quarantined conflict queries (`getConflictScores`, `observeConflictScores`, `observeConflictScoreCount`) isolate `synced = 0 AND syncState = 'CONFLICT_FAILED'` per `userScope`.
- **Error Classification Policy** in [ProgressSyncRepository.kt](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/future-you-android/app/src/main/java/com/yash/futureyou/data/repository/ProgressSyncRepository.kt):
  - **2xx (`SUCCESS`):** Marks `synced = 1`, `syncState = SYNCED`, `lastError = null`.
  - **408 / 429 / 5xx / `IOException` (`TRANSIENT_RETRY`):** Keeps `syncState = PENDING`, increments `attempts`, stores diagnostic `lastError`, transitions status to `OFFLINE_RETRY`/`PENDING_SYNC`, and lets WorkManager retry with bounded exponential backoff (`30s` base, `MAX_AUTO_RETRY_ATTEMPTS = 5` in [ProgressSyncWorker.kt](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/future-you-android/app/src/main/java/com/yash/futureyou/data/repository/ProgressSyncWorker.kt)).
  - **401 (`AUTH_EXPIRED`) after forced refresh:** Throws `AuthExpiredException` safely (including during immediate upload inside `recordPlayLevelResult`), preserves row in `PENDING`, sets `ProgressSyncStatus.AUTH_REQUIRED`, and `ProgressSyncWorker.classifyWorkerResult` returns `Result.failure()` instead of retrying forever with an expired token.
  - **409 & permanent 4xx (`CONFLICT_PERMANENT`):** Preserves the full `PendingPlayScoreEntity` (exact original `sessionId`, `levelId`, `score`, `stars`, `xp`, `userScope`), sets `synced = false`, `syncState = CONFLICT_FAILED`, records sanitized server error `"Conflict (409): ..."`, never deletes the record, never regenerates `sessionId`, never re-claims XP, stops automatic WorkManager retries (`Result.success()` for settled quarantine), and surfaces `ProgressSyncStatus.CONFLICT_FAILED`.
- **UI & ViewModel State** in [PlayViewModel.kt](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/future-you-android/app/src/main/java/com/yash/futureyou/presentation/viewmodel/PlayViewModel.kt), [PlayScreen.kt](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/future-you-android/app/src/main/java/com/yash/futureyou/presentation/play/PlayScreen.kt), [LearnScreen.kt](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/future-you-android/app/src/main/java/com/yash/futureyou/presentation/learn/LearnScreen.kt):
  - Exposes `conflictScores`, `conflictScoreCount`, and `lastSyncMessage`; Play banner distinguishes `Sign in` / `Auth expired`, `Pending retries`, and `CONFLICT_FAILED` diagnostic state; Learn status chip handles `CONFLICT_FAILED` (`"Sync issue"`).

### New / Updated Android Tests ([PlayScoreSyncTest.kt](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/future-you-android/app/src/test/java/com/yash/futureyou/PlayScoreSyncTest.kt))
Verified all 7 required behaviors in `PlayScoreSyncTest` (`6/6` tests passing):
1. Transient `503` failures retry and succeed (`40` XP preserved with zero double-award).
2. Permanent `409` quarantines to `CONFLICT_FAILED`, excludes row from `getPendingScores`, returns non-spinning WorkManager result, and skips subsequent `syncAllPending()` uploads.
3. Conflicting row retains original `sessionId`, `synced = false`, and `"409"` diagnostic text.
4. Account switch (`user-a` -> `user-b`) isolates `conflictScoreCount` (`0` for `user-b`).
5. Sign-out (`LOCAL_SCOPE`) -> sign-in (`user-a`) hides `user-a` conflicts while signed out and restores them for `user-a`.
6. Repeated `401` expiry stops worker retry (`Result.failure()`) while preserving `PENDING` submission and bounded backoff cap (`MAX_AUTO_RETRY_ATTEMPTS = 5`).
7. `PlayViewModel` + repository flows distinguish `AUTH_REQUIRED`, `OFFLINE_RETRY`, `SYNCED`, and `CONFLICT_FAILED`.

---

## 4. Production Preflight, Dry-Run & Hosting Findings (Phase 4)

### Linked Supabase CLI Preflight (`lgfrnuzuyammbqxcqgyo`)
- **Latest migration check:** `19` migrations applied remotely (`001`..`20261211000005`); **4 Stage 3 migrations pending**:
  1. `20261218000001_add_learn_play_progress.sql`
  2. `20261218000002_harden_play_scores_integrity.sql`
  3. `20261218000003_atomic_play_score_rpc.sql`
  4. `20261218000004_tighten_grants_and_cross_level_rpc.sql`
- **Database engine & telemetry:** PostgreSQL `17.6.1.166`, `ACTIVE_HEALTHY`; `public.play_scores` = `16 kB` table / `48 kB` indexes / **`0` estimated rows**; `public.handle_updated_at()` present via `001`; none of the 5 new Stage 3 tables exist on production yet.
- **Exact `supabase db push --linked --dry-run` output (exit `0`, non-mutating):**
  ```text
  DRY RUN: migrations will *not* be pushed to the database.
  Would push these migrations:
   • 20261218000001_add_learn_play_progress.sql
   • 20261218000002_harden_play_scores_integrity.sql
   • 20261218000003_atomic_play_score_rpc.sql
   • 20261218000004_tighten_grants_and_cross_level_rpc.sql
  {"upToDate":false,"dryRun":true,"migrations":["20261218000001_add_learn_play_progress.sql","20261218000002_harden_play_scores_integrity.sql","20261218000003_atomic_play_score_rpc.sql","20261218000004_tighten_grants_and_cross_level_rpc.sql"],"seeds":[],"roles":[],"message":"Finished supabase db push."}
  ```

### Backend & Hosting Compatibility Findings
- **`origin/main` currently deployed backend (`git show origin/main:backend/local-processor/server.js`):**
  - Uses `SUPABASE_SERVICE_ROLE_KEY` to write `.from('play_scores').insert(...)` / `.update(...)` directly; does **not** call `submit_play_score` and does **not** expose `/api/play/rewards/summary`.
  - Because `20261218000004` grants `ALL` on `public.play_scores` to `service_role` while revoking direct `authenticated`/`anon` `INSERT`, **applying migrations `001`–`004` FIRST keeps a `service_role` `origin/main` backend working during the brief cutover window**, whereas **deploying the new Stage 3 backend BEFORE migrations would immediately cause HTTP `503` on `/api/play/score` and `/api/play/rewards/summary`** (`NODE_ENV=production` fail-closed guard).
- **Client compatibility warning:** Once the updated Stage 3 backend is deployed, `POST /api/play/score` strictly requires non-empty `sessionId` (`validatePlayScorePayload`), so legacy `origin/main` frontend/Android clients without `sessionId` would receive HTTP `400` until updated Stage 3 Web/Android builds roll out. Both new clients already handle `503` `/api/play/rewards/summary` (`Unavailable`) safely.
- **Vercel (`the-future-you`, `https://the-future-you.vercel.app`) env check (`vercel env ls`):** Verified presence of `VITE_LOCAL_PROCESSOR_URL` (Production), `VITE_SUPABASE_URL`, `VITE_SUPABASE_PUBLISHABLE_KEY`, `VITE_SUPABASE_PROJECT_ID`, `VITE_APP_BASE_URL`, `VITE_GEMINI_API_KEY` (Preview, Production). Zero `SUPABASE_SERVICE_ROLE_KEY` configured in Vercel.
- **Backend hosting (Render / Azure VM per `render.yaml` & `PRODUCTION_URL_CONFIGURATION.md`):** Not CLI-connected in this workspace; verifying live `NODE_ENV=production`, `SUPABASE_URL`, and `SUPABASE_SERVICE_ROLE_KEY` requires operator access. Same for manual Supabase Dashboard policies/triggers not tracked in `supabase_migrations`.

---

## 5. Authoritative 12-Step Production Cutover Sequence (Phase 5)

*(Refines [STAGE3_PRODUCTION_DB_RUNBOOK.md](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/docs/architecture/STAGE3_PRODUCTION_DB_RUNBOOK.md) with explicit compatibility & approval gates)*

1. **Backup / PITR confirmation:** Operator verifies Supabase PITR checkpoint or creates a manual snapshot/logical backup before any DDL. *(Requires operator approval/action)*
2. **Migration dry-run:** Re-run `npx --yes supabase@2.118.0 --workdir supabase-organized db push --linked --dry-run` immediately prior to cutover to confirm the exact 4 pending files.
3. **Existing backend compatibility confirmation:** Confirm production `backend/local-processor` host env has `NODE_ENV=production`, `SUPABASE_URL` (`lgfrnuzuyammbqxcqgyo`), and `SUPABASE_SERVICE_ROLE_KEY` (read presence only, never print values) AND confirm migration-first ordering so `NODE_ENV=production` fail-closed `503` is never triggered ahead of DDL. *(Requires operator access)*
4. **Controlled migration application:** Apply `20261218000001`–`004` via `npx --yes supabase@2.118.0 --workdir supabase-organized db push --linked` and verify `migration list --linked` shows `23/23` matched. *(Requires explicit operator approval — DO NOT run unapproved)*
5. **Backend deployment:** Deploy updated Stage 3 `backend/local-processor` (`server.js`, `playValidation.js`, `shared-content/`). *(Requires operator approval/trigger)*
6. **Authenticated reward-summary smoke test:** Call `GET /api/play/rewards/summary` with an authenticated test user Bearer JWT; expect HTTP `200`, `verifiedXp: 0`, `trustModel: "server_ledger_canonical_unverified_scores"`.
7. **Score-submission smoke test:** Call `POST /api/play/score` with valid `levelId`, `score`, `sessionId`; expect HTTP `200`, `atomicMode: "rpc"`, `scoreVerified: false`, `xpVerified: false`.
8. **Duplicate-session smoke test:** Replay the exact same `(user, sessionId)` on the same `levelId`; expect HTTP `200`, `alreadyClaimed: true`, `rewardXp: 0`.
9. **Cross-level conflict smoke test:** Submit the same `sessionId` on a different `levelId`; expect HTTP `409` (`ERRCODE 23505`).
10. **Direct client score-write denial test:** Using `anon` key + authenticated user JWT against `POST /rest/v1/play_scores` (and `POST /rest/v1/rpc/submit_play_score`), confirm PostgreSQL/PostgREST rejects with HTTP `401`/`403` / SQLSTATE `42501` (`permission denied`). Clean up test user rows afterward.
11. **Frontend & Android compatibility confirmation:** Confirm updated Vercel production frontend (`the-future-you.vercel.app`) and Stage 3 Android build serve `sessionId`-enabled score submissions cleanly so old un-versioned clients do not hit `400`.
12. **Monitoring & rollback/recovery:** Monitor backend `503`/`500`/`409` logs and Supabase API error rates. If an urgent RPC defect appears after live traffic, **do not drop populated tables** (`learn_progress`, `play_level_progress`, `play_user_state`, `play_score_sessions`, `server_reward_ledger`); instead revoke `EXECUTE` on `submit_play_score` (controlled `503`), deploy a forward `CREATE OR REPLACE FUNCTION` migration, or restore from Step 1 backup/PITR if corruption occurred.

---

## 6. Verification Suite Results (Phase 6)

*(Android Gradle suite executed after the final Kotlin edit; shared-content, backend, real PG 17.6, and frontend suites executed cleanly against the unchanged non-Android trees on this Stage 3.6 branch)*

| Check | Command | Exit / Result |
|---|---|---|
| **Shared Content Validation** | `node shared-content/scripts/validate.mjs` | Exit `0` — `PASS` (`1.0.0`, `18` lessons, `18` levels, `35` badges, `10` ranks) |
| **Shared Content Schema Tests** | `node --test shared-content/scripts/validate.test.mjs` | Exit `0` — `4/4` passed |
| **Android Asset Parity** | `node shared-content/scripts/sync-android-assets.mjs --check` | Exit `0` — `5` files verified in sync |
| **Backend Tests (Mocked DB)** | `cd backend/local-processor; npm test` | Exit `0` — `3` files, `42/42` tests passed |
| **Real PostgreSQL `17.6` + Local Supabase Suite** | `node --test supabase-organized/tests/stage3_real_postgres.test.mjs` | Exit `0` — `6/6` subtests passed (real PG transactions, `23505` cross-level `409`, rollback, concurrent locks, bounds, RLS/grants, Express + GoTrue/PostgREST E2E) |
| **Frontend Typecheck** | `cd frontend; npx tsc --noEmit` | Exit `0` — passed |
| **Frontend Vitest Suite** | `cd frontend; npm test -- --run` | Exit `0` — `15` files, `111/111` tests passed |
| **Frontend Production Build** | `cd frontend; npm run build` | Exit `0` — `vite build` succeeded (`7.51s`) |
| **Android Unit Tests, APK & Instrumentation Compile** | `cd future-you-android; .\gradlew.bat testDebugUnitTest assembleDebug compileDebugAndroidTestKotlin --console=plain` | Exit `0` — `10` JUnit suites (`48/48` tests passed, `0` failures/skipped), `app-debug.apk` built, `compileDebugAndroidTestKotlin` succeeded |
| **Physical Android Device / Emulator QA** | — | **Not executed** (unavailable; tracked separately) |

---

## 7. Remaining Blockers & Exact Operator Approval Needed (Phases 7–8)

**Final Decision:** **`CUTOVER PLAN READY — AWAITING EXPLICIT PRODUCTION APPROVAL`**

- **Blocked on operator access (outside CLI session):**
  1. Hosted backend environment verification (`NODE_ENV=production`, `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`, Render/VM deploy pipeline).
  2. Manual verification of any out-of-band Supabase Dashboard policies/triggers and pre-cutover PITR/backup creation.
  3. Physical Android device QA (tracked separately; offline Room v3->v4 migration + end-to-end device run).
- **Explicit operator approval required before execution:**
  - Executing Step 4 (`supabase db push --linked` on project `lgfrnuzuyammbqxcqgyo`) and Step 5 (deploying updated Stage 3 backend + client builds).
