# Stage 3 Production Database Migration & Verification Runbook

This runbook covers production rollout of the Stage 3 Learn/Play database contracts in [supabase-organized/supabase/migrations/](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/supabase-organized/supabase/migrations).

> [!CAUTION]
> Never run `supabase db reset` against production or a linked remote project. Apply forward additive migrations only after taking a verified database backup.

---

## 1. Required Migration Order

Apply migrations in strict timestamp order:

1. `20261218000001_add_learn_play_progress.sql`
   - Adds `public.learn_progress`, `public.play_level_progress`, `public.play_user_state`, owner-only RLS policies, `handle_updated_at()` triggers, and initial grants.
2. `20261218000002_harden_play_scores_integrity.sql`
   - Adds `score_verified boolean NOT NULL DEFAULT false`, `xp_verified boolean NOT NULL DEFAULT false`, and `last_session_id text` to `public.play_scores`.
   - Creates `public.play_score_sessions` (`PRIMARY KEY (user_id, session_id)`).
3. `20261218000003_atomic_play_score_rpc.sql`
   - Creates `public.server_reward_ledger` (`PRIMARY KEY (user_id, session_id)`).
   - Creates initial `public.submit_play_score(...)` (`SECURITY DEFINER`, advisory locks, transactional score/session/ledger commit).
4. `20261218000004_tighten_grants_and_cross_level_rpc.sql`
   - Revokes inherited Supabase default grants (`PUBLIC`, `anon`, and excess privileges on `authenticated`) across all 6 Stage 3 tables.
   - Removes direct client `INSERT` policy on `public.play_scores` (only `service_role` writes via `submit_play_score`).
   - Hardens `public.submit_play_score(...)` with explicit SQLSTATE `23505` rejection on cross-level `session_id` reuse and canonical upper bounds (`p_level_number 1..1000`, `p_base_reward 0..500`, `p_star_mult/p_score_mult 0..2.0`).

---

## 2. Pre-Deployment Backup & Compatibility Checks

Before applying any migration to production:

1. **Snapshot / Backup:** Verify a point-in-time recovery (PITR) checkpoint or take a logical backup (`pg_dump --schema=public --data-only` for affected tables) before running `supabase db push`.
2. **Read-Only Pre-Flight Checks (do not expose PII in logs):**
   - Check currently applied versions in `supabase_migrations.schema_migrations`.
   - Check whether any existing rows in `public.play_scores` contain out-of-range values before relying on constraints or RPC normalization (`score < 0 OR score > 100`, `stars < 0 OR stars > 3`, `xp < 0`).
   - Verify `public.handle_updated_at()` exists (`001_initial_schema.sql`).
3. **Lock & Latency Impact:**
   - Migrations `001`–`004` create new tables, add nullable/constant-default boolean columns (`PostgreSQL >= 11` metadata-only operation without table rewrite), create a function, and adjust grants (`ACCESS EXCLUSIVE` metadata lock for DDL; brief on low/moderate `play_scores` volume, schedule during low traffic if active writes are high).

---

## 3. Backend Deployment Coordination

- **Critical compatibility order:** Deploy migrations `001`–`004` **before** promoting `NODE_ENV=production` backend builds of [server.js](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/backend/local-processor/server.js).
- In `NODE_ENV=production`, `POST /api/play/score` **fails closed (`503`)** if `public.submit_play_score` is missing (`PGRST202`), rather than issuing non-transactional rewards.
- `GET /api/play/rewards/summary` returns `503` if `public.server_reward_ledger` is missing.
- Ensure backend holds **only** `SUPABASE_SERVICE_ROLE_KEY` on trusted server hosts and never bundles it into `frontend/` or `future-you-android/`.

---

## 4. Post-Deployment Smoke Tests

Run immediately after migration rollout against a staging/smoke test user (clean up test rows afterward):

1. Execute [inspect_stage3_schema.sql](file:///c:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/supabase-organized/tests/inspect_stage3_schema.sql) and verify:
   - `anon` has **zero** privileges on all 6 Stage 3 tables and `can_execute_rpc = f`.
   - `authenticated` has `SELECT` only on `play_scores`, `play_score_sessions`, and `server_reward_ledger`, and `can_execute_rpc = f`.
   - `service_role` has `can_execute_rpc = t` on `submit_play_score` (`security_definer = t`, `search_path = public, pg_temp`).
2. Call `POST /api/play/score` with an authenticated user token and unique `sessionId`; confirm `200`, `atomicMode: "rpc"`, `scoreVerified: false`, `xpVerified: false`.
3. Replay the exact same `(user, sessionId)`; confirm `200`, `alreadyClaimed: true`, `rewardXp: 0`.
4. Attempt reusing that `sessionId` on a different `levelId`; confirm `409`.
5. Call `GET /api/play/rewards/summary`; confirm `200` and matching `serverDerivedXp`, `verifiedXp: 0`, `entriesCount`.

---

## 5. Rollback Limitations & Recovery Strategy

- **Safe backward recovery:** Do **not** blindly `DROP TABLE` `learn_progress`, `play_level_progress`, `play_user_state`, `play_score_sessions`, or `server_reward_ledger` after live user traffic has written data, or user progress/audit history will be lost.
- If a defect in `submit_play_score(...)` or table grants requires emergency mitigation:
  1. `REVOKE EXECUTE` from `service_role` (causing controlled `503` on `/api/play/score` without corrupting data), OR deploy a forward `CREATE OR REPLACE FUNCTION public.submit_play_score(...)` patch migration.
  2. Restore client `INSERT` policy on `play_scores` only if an explicit emergency downgrade requires it (prefer fixing the RPC forward).
  3. Restore from the pre-deployment PITR checkpoint / logical backup if data corruption occurred.
