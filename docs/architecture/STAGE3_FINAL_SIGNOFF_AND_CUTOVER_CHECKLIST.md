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
