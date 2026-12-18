# Stage 3 — Final Sign-Off & Controlled Production Cutover Checklist (`The Future You`)

> **Final Decision:** **READY FOR EXPLICIT PRODUCTION CUTOVER APPROVAL**  
> **Working Branch:** `android` (`main` untouched)  
> **Verified Commit Baseline Before This Gate:** `d693f77f3f6b9630441e62ee92671c4de6c530ad` (`fix(android): quarantine permanent 409 score conflicts and finalize Stage 3.6 cutover plan`)  
> **Linked Production Supabase Project:** `lgfrnuzuyammbqxcqgyo` (*The Future You*, `ap-south-1`, PostgreSQL `17.6.1.166`, `ACTIVE_HEALTHY`)

---

## 1. Verified Git Baseline (Step 1)

- **Current local branch:** `android` (`git branch --show-current`)
- **Verified pushed baseline HEAD (`d693f77`):** `d693f77f3f6b9630441e62ee92671c4de6c530ad` (`HEAD` = `origin/android` prior to adding this gate's Room safety fix, migration tests, and sign-off checklist).
- **`origin/main`:** `8f540f0f01038e3beab8ab5986dbd12d42068fa6` (untouched; zero merges or history rewrites).
- **Stage 3.6 diff (`git show --stat d693f77`):** Confirmed all `11` files (`727` insertions, `67` deletions), covering Android `409` conflict quarantine, Room v3 -> v4 schema, UI distinction, tests, and `STAGE3_6_PRODUCTION_CUTOVER_PREPARATION.md`.
- **Uncommitted local workspace artifacts preserved outside Git:** `supabase-organized/supabase/.branches/`.

---

## 2. Implementation & Room Upgrade Reliability Findings (Step 2)

Reviewed [STAGE3_6_PRODUCTION_CUTOVER_PREPARATION.md](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/docs/architecture/STAGE3_6_PRODUCTION_CUTOVER_PREPARATION.md), [STAGE3_PRODUCTION_DB_RUNBOOK.md](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/docs/architecture/STAGE3_PRODUCTION_DB_RUNBOOK.md), [STAGE3_PRODUCTION_READINESS_REVIEW.md](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/docs/architecture/STAGE3_PRODUCTION_READINESS_REVIEW.md), migrations `20261218000001`–`004`, backend score/reward endpoints, and Android Room/sync code:

### Defect Closed During Final Verification
- **Removed silent destructive Room upgrade fallback in [FutureYouDatabase.kt](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/future-you-android/app/src/main/java/com/yash/futureyou/data/local/FutureYouDatabase.kt):** Previously `FutureYouDatabase.getInstance()` called `.fallbackToDestructiveMigration()` alongside `.addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)`. Removing `.fallbackToDestructiveMigration()` ensures Room never silently wipes user recordings, profiles, Learn progress, Play progress, or pending/conflicting score rows on an upgrade path, while explicit `MIGRATION_1_2`, `MIGRATION_2_3`, and `MIGRATION_3_4` remain registered via `FutureYouDatabase.buildDatabase(...)`.

### Real Room / SQLite Migration Test Results
1. **Real SQLite `3.50.4` Execution Test ([RoomMigrationUnitTest.kt](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/future-you-android/app/src/test/java/com/yash/futureyou/RoomMigrationUnitTest.kt)) — Executed & Passed (`2/2` tests):**
   - Captures the exact DDL statements emitted by `FutureYouDatabase.MIGRATION_1_2`, `MIGRATION_2_3`, and `MIGRATION_3_4` and runs them against a real SQLite `3.50.4` fixture seeded with v1/v3 `recordings`, `user_profiles`, `learn_progress`, `play_level_progress`, `play_user_state`, and `pending_play_score_sync` rows (`synced = 0` & `synced = 1` across `user-a` and `user-b`).
   - Proves: zero row loss across all tables, `synced = 1` backfills to `syncState = 'SYNCED'`, `synced = 0` retains `syncState = 'PENDING'`, `PRAGMA table_info(pending_play_score_sync)` contains `syncState`, DAO SQL predicates isolate `CONFLICT_FAILED` vs `PENDING` strictly by `userScope`, and `FutureYouDatabase.kt` contains zero `.fallbackToDestructiveMigration()`.
2. **Android Instrumentation Room Migration Test ([RoomMigration3To4Test.kt](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/future-you-android/app/src/androidTest/java/com/yash/futureyou/RoomMigration3To4Test.kt)) — Compiled (`compileDebugAndroidTestKotlin` Exit `0`):**
   - Constructs a version-3 SQLite DB via `FrameworkSQLiteOpenHelperFactory`, seeds v3 tables and pending/synced rows across user scopes, opens with `FutureYouDatabase.buildDatabase(...)` at version 4 (validating Room's generated `TableInfo` schema verifier), and asserts `ProgressDao` queries cleanly. *(Runtime execution on physical device/emulator remains pending device QA).*
3. **Sync, Ownership & Recovery ([PlayScoreSyncTest.kt](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/future-you-android/app/src/test/java/com/yash/futureyou/PlayScoreSyncTest.kt)) — Executed & Passed (`6/6` tests):**
   - Confirms transient `503` retries recover without duplicate XP, permanent `409` quarantines without auto-resubmission or `sessionId` regeneration, `401` stops WorkManager spin (`Result.failure()`) while preserving pending rows, account switch & logout/login isolate queues, and `PlayViewModel` distinguishes `AUTH_REQUIRED`, `OFFLINE_RETRY`, `SYNCED`, and `CONFLICT_FAILED`.

---

## 3. Read-Only Production Preflight Evidence (Step 3)

Executed read-only against linked Supabase project `lgfrnuzuyammbqxcqgyo` (`db push` was **NOT** run):

- **Migration state (`npx --yes supabase@2.118.0 --workdir supabase-organized migration list --linked`):**
  - `19` prior migrations applied (`001` through `20261211000005`; `public.handle_updated_at()` exists via `001`).
  - Exactly `4` Stage 3 migrations pending (`remote: ""`):
    1. `20261218000001_add_learn_play_progress.sql`
    2. `20261218000002_harden_play_scores_integrity.sql`
    3. `20261218000003_atomic_play_score_rpc.sql`
    4. `20261218000004_tighten_grants_and_cross_level_rpc.sql`
- **Dry-run push (`npx --yes supabase@2.118.0 --workdir supabase-organized db push --linked --dry-run`):**
  - Exited `0`, `dryRun: true`, `upToDate: false`, proposing **only** the 4 migrations above with empty `seeds` and `roles`.
- **Database telemetry (`inspect db` read-only):**
  - PostgreSQL `17.6.1.166`, `ACTIVE_HEALTHY`, zero blocking exclusive locks (`locks --linked`), zero long-running queries (`long-running-queries --linked`).
  - `public.play_scores`: `16 kB` table / `48 kB` indexes / **`0` estimated rows**; minimal lock impact during `20261218000002`/`004`.
  - None of `learn_progress`, `play_level_progress`, `play_user_state`, `play_score_sessions`, or `server_reward_ledger` exist on production yet.
- **Hosting configuration:**
  - **Vercel (`the-future-you`):** Verified presence of 6 `VITE_*` variables (`VITE_LOCAL_PROCESSOR_URL` Production, plus Preview/Production Supabase/App/Gemini config) and confirmed **zero `SUPABASE_SERVICE_ROLE_KEY`** in Vercel.
  - **Backend host (`backend/local-processor` on Render / Azure VM) & manual Supabase Dashboard overrides:** Not accessible from local CLI; requires operator verification prior to cutover (`NODE_ENV=production`, `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`, PITR/backup status).

---

## 4. Compatibility Findings & Legacy Client Impact (Step 4)

- **Why migrations must run BEFORE the new backend:**
  - `origin/main:backend/local-processor/server.js` performs `service_role` direct `.from('play_scores').insert/.update`. Because `20261218000004` preserves `GRANT ALL ON TABLE public.play_scores TO service_role`, applying `001`–`004` while the old `origin/main` backend is still serving **does not break `service_role` score writes**, while closing direct client `authenticated`/`anon` `INSERT`s immediately.
  - Conversely, deploying the Stage 3 `android` backend before migrations causes `NODE_ENV=production` to return **HTTP `503`** on `POST /api/play/score` and `GET /api/play/rewards/summary` (`submit_play_score` / `server_reward_ledger` missing).
- **Legacy client (`sessionId`) compatibility impact & rollout strategy:**
  - Inspected `origin/main:frontend/src/lib/api.ts`: legacy `savePlayScore` does **not** send `sessionId` (`origin/main` also had no Android Play integration).
  - Updated Stage 3 `backend/local-processor/playValidation.js` strictly requires non-empty `sessionId`, returning **HTTP `400`** to un-updated legacy web tabs calling `POST /api/play/score` without `sessionId`.
  - **Rollout strategy:** Deploy Stage 3 Web (`frontend/` -> Vercel, whose `sw.js` header is `max-age=0, must-revalidate`) immediately alongside Step 4/5 backend cutover during a low-traffic window, then distribute the updated Android release.

---

## 5. Approved Production Cutover Sequence & Operator Commands (Step 4–5)

**Do NOT execute Steps 1, 2, 4, or 8 without explicit user/operator approval:**

1. **Confirm backup / PITR checkpoint (Operator):** Verify Supabase PITR recovery point or take a manual backup in dashboard for `lgfrnuzuyammbqxcqgyo`.
2. **Verify backend host environment (Operator):** Confirm hosted `backend/local-processor` has `NODE_ENV=production`, `SUPABASE_URL`, and `SUPABASE_SERVICE_ROLE_KEY` set (do not print secrets).
3. **Final dry-run pre-check:**
   ```powershell
   npx --yes supabase@2.118.0 --workdir supabase-organized db push --linked --dry-run
   ```
4. **Apply Stage 3 migrations (`001`–`004`) & verify (Operator approval required):**
   ```powershell
   npx --yes supabase@2.118.0 --workdir supabase-organized db push --linked
   npx --yes supabase@2.118.0 --workdir supabase-organized migration list --linked
   ```
   Confirm `23/23` migrations match remotely.
5. **Deploy updated Stage 3 backend (`backend/local-processor`):** Trigger backend release with Stage 3 `server.js`, `playValidation.js`, and `shared-content/`.
6. **Run authenticated post-deploy smoke checks (use a dedicated smoke-test user; clean up afterward):**
   - `GET /api/play/rewards/summary` -> HTTP `200`, `verifiedXp: 0`, `trustModel: "server_ledger_canonical_unverified_scores"`.
   - `POST /api/play/score` with unique `sessionId` -> HTTP `200`, `atomicMode: "rpc"`, `scoreVerified: false`, `xpVerified: false`.
   - Replay exact same `(user, sessionId)` on same `levelId` -> HTTP `200`, `alreadyClaimed: true`, `rewardXp: 0`.
   - Reuse that `sessionId` on a different `levelId` -> HTTP `409`.
   - Direct PostgREST client write `POST /rest/v1/play_scores` and `POST /rest/v1/rpc/submit_play_score` with authenticated user JWT + anon key -> denied (`401`/`403` / SQLSTATE `42501`).
7. **Deploy updated Website & Android clients:** Promote Stage 3 Web build to Vercel production (`the-future-you.vercel.app`) and publish Stage 3 Android build (`versionCode` bump as appropriate).
8. **Monitor:** Watch backend `503`/`500`/`409`/`400` rates and Supabase PostgreSQL logs for `30`–`60` minutes post-cutover.

### Rollback & Recovery Procedure
- Never drop `learn_progress`, `play_level_progress`, `play_user_state`, `play_score_sessions`, or `server_reward_ledger` after user writes occur.
- If a defect is found in `submit_play_score(...)`:
  1. **Immediate circuit-breaker:** `REVOKE EXECUTE ON FUNCTION public.submit_play_score(uuid,text,int,int,int,int,int,numeric,numeric,text,text) FROM service_role;` (moves `/api/play/score` cleanly to controlled `503` without data loss while preserving pending queues on clients).
  2. **Forward patch:** Deploy a corrective `CREATE OR REPLACE FUNCTION` migration + re-grant `EXECUTE` to `service_role`.
  3. **Worst-case data recovery:** Restore from Step 1 PITR/backup checkpoint.

---

## 6. Current Automated Verification Summary (Local & Local PG Only)

All automated suites passed freshly on the current workspace (`RoomMigrationUnitTest` & `FutureYouDatabase` edit included):

| Check | Command | Exit / Result |
|---|---|---|
| **Shared Content Validation & Tests** | `node shared-content/scripts/validate.mjs`, `node --test shared-content/scripts/validate.test.mjs`, `sync-android-assets.mjs --check` | Exit `0` (`18` lessons, `18` levels, `35` badges, `10` ranks; `4/4` tests; `5` assets synced) |
| **Backend Tests (Mocked DB)** | `cd backend/local-processor; npm test` | Exit `0` (`3` files, `42/42` tests) |
| **Real PostgreSQL `17.6` + Local Supabase** | `node --test supabase-organized/tests/stage3_real_postgres.test.mjs` | Exit `0` (`6/6` subtests) |
| **Frontend Check, Tests & Build** | `npx tsc --noEmit`, `npm test -- --run`, `npm run build` | Exit `0` (`15` files, `111/111` tests; `vite build` `5.00s`) |
| **Android Unit Tests, APK & androidTest Compile** | `.\gradlew.bat testDebugUnitTest assembleDebug compileDebugAndroidTestKotlin --console=plain` | Exit `0` (**`11` suites, `50/50` tests passed**, including `RoomMigrationUnitTest` `2/2` & `PlayScoreSyncTest` `6/6`; `app-debug.apk` built; `RoomMigration3To4Test` compiled) |

---

## 7. Honest Reconciled Roadmap & Remaining Blockers (Step 6–7)

- **Stage 0, Stage 1, Stage 2 (incl. `2.1`):** **Complete** (physical Android device QA remains a separate manual gate).
- **Stage 3.1–3.6 implementation & local/PG tests:** **Complete** (`d693f77` + Room non-destructive upgrade fix & real SQLite migration tests added here).
- **Stage 3 production cutover:** **Pending** explicit operator approval (`20261218000001`–`004` + backend deploy).
- **Stage 3 final sign-off:** **Pending** post-cutover production smoke tests (`Step 6` above).
- **Physical Android device QA:** **Separate outstanding manual gate** (no physical device/emulator attached).
- **Stages 4–10 (`INITIAL_ARCHITECTURE_AUDIT.md` Section 11):** **Not complete** (partial items pulled forward into Stage 2.1/3.x; `Stage 4` formal Supabase Data Contract & TS types regeneration starts cleanly once Stage 3 cutover closes).
- **`ROADMAP_v2.0.md`:** Orthogonal AI Speech & `pgvector` track; `pgvector` remains unstarted and independent.
