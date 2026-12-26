# Supabase Data Contract

> Authoritative schema, migration, RLS, grant, and RPC contract for *The Future You* (`supabase-organized/supabase/migrations/`), shared by Website (`frontend/`), Native Android (`future-you-android/`), and Backend (`backend/local-processor/`).
>
> Linked production project: `lgfrnuzuyammbqxcqgyo` (`ap-south-1`).
>
> Related docs: [ARCHITECTURE.md](./ARCHITECTURE.md), [SCORING_AND_PROGRESSION_CONTRACT.md](./SCORING_AND_PROGRESSION_CONTRACT.md), [SYNC_STRATEGY.md](./SYNC_STRATEGY.md).

---

## 1. Canonical Migration Directory

- **Canonical path (Supabase CLI `config.toml`):** `supabase-organized/supabase/migrations/` — **24 migrations** (`001_initial_schema.sql` through `20261226000001_reflections_video_hardening.sql`).
- **Legacy / DO NOT USE path:** `supabase-organized/migrations/` contains 5 obsolete files (`005_add_onboarding_data.sql`, `20251124_legal_updates.sql`, `20251201_add_missing_columns.sql`, `20251220_add_advanced_metrics.sql`, `20260405000001_add_companion_and_habits.sql`) referencing outdated/non-existent tables (`videos`, `insights`). Do not execute files from `supabase-organized/migrations/` against Supabase.
- **No production migrations may run autonomously.** Every future migration must include:
  1. Reason and backward-compatibility impact on existing rows.
  2. Rollback/recovery plan (forward fix or backup/PITR — never drop populated user tables).
  3. Local PostgreSQL verification (`supabase-organized/tests/`).
  4. Explicit operator approval.

---

## 2. Cross-Platform Progress & Reward Tables

| Table | Primary Key | RLS | `authenticated` Grants | `anon` / `PUBLIC` | `service_role` | Purpose |
|---|---|---|---|---|---|---|
| `public.learn_progress` | `(user_id, lesson_id)` | Enabled (`auth.uid() = user_id`) | `SELECT, INSERT, UPDATE, DELETE` | None | `ALL` | Cross-device Learn completion, `stars` (`0..3`), `xp` (`>=0`), `current_card_index` (`>=0`), `completed_at` |
| `public.play_level_progress` | `(user_id, level_id)` | Enabled (`auth.uid() = user_id`) | `SELECT, INSERT, UPDATE, DELETE` | None | `ALL` | Cross-device Play `best_score` (`0..100`), `stars` (`0..3`), `attempts`, `status`, `completed_at` |
| `public.play_user_state` | `(user_id)` | Enabled (`auth.uid() = user_id`) | `SELECT, INSERT, UPDATE, DELETE` | None | `ALL` | Client-synced offline state: `xp`, `legacy_base_xp`, `xp_events`, `badges`, `badge_dates`, `streak`, `longest_streak`, `last_active_date`, `claimed_sessions` |
| `public.play_scores` | `id` (unique per best-score updates via RPC) | Enabled (`auth.uid() = user_id`) | **`SELECT` only** | None | `ALL` | Backend-validated leaderboard best scores (`display_name`, `score_verified`, `xp_verified`, `last_session_id`) |
| `public.play_score_sessions` | `(user_id, session_id)` | Enabled (`auth.uid() = user_id`) | **`SELECT` only** | None | `ALL` | Atomic server-side idempotency registry preventing duplicate XP and cross-level `sessionId` reuse |
| `public.server_reward_ledger` | `(user_id, session_id)` | Enabled (`auth.uid() = user_id`) | **`SELECT` only** | None | `ALL` | Tamper-resistant append ledger of server-derived rewards (`verified = false` until independent telemetry verification exists) |

### Triggers on Progress Tables
- `set_updated_at_learn_progress` (`BEFORE UPDATE` → `public.handle_updated_at()`)
- `set_updated_at_play_level_progress` (`BEFORE UPDATE` → `public.handle_updated_at()`)
- `set_updated_at_play_user_state` (`BEFORE UPDATE` → `public.handle_updated_at()`)

---

## 3. Atomic RPC Contract — `public.submit_play_score`

Defined in `20261218000004_tighten_grants_and_cross_level_rpc.sql`:

- **Security:** `SECURITY DEFINER`, `OWNER TO postgres`, `SET search_path = public, pg_temp`.
- **Execution Grants:** `REVOKE ALL ... FROM PUBLIC, anon, authenticated; GRANT EXECUTE ... TO service_role;`.
- **Concurrency:** Deterministic transaction advisory locks in fixed order:
  1. `pg_advisory_xact_lock(hashtextextended(p_user_id::text || ':session:' || v_clean_session, 0))`
  2. `pg_advisory_xact_lock(hashtextextended(p_user_id::text || ':level:' || p_level_id, 0))`
- **Bounds checks:** `p_level_number` in `1..1000`, `p_score` in `0..100`, `p_stars` in `0..3`, `p_unlock_threshold` in `0..100`, `p_base_reward` in `0..500`, `p_star_mult` / `p_score_mult` in `0..2.0`, `p_session_id` non-empty `<= 128` chars.
- **Cross-level reuse guard:** Reusing an existing `(user_id, session_id)` for a different `level_id` raises SQLSTATE `23505` (mapped to HTTP `409` by the backend).
- **Same-level idempotency:** Replaying an existing `(user_id, session_id)` for the same `level_id` returns `already_claimed = true`, `reward_xp = 0`, and unchanged best-score row.
- **Atomicity:** Best-score insert/update in `play_scores`, claim insert in `play_score_sessions`, and ledger insert in `server_reward_ledger` commit or roll back together in one PostgreSQL transaction.

---

## 4. Client Type Definitions

- **Website (`frontend/src/integrations/supabase/types.ts`):** Aligned to all 6 progress/reward tables (including `play_scores.score_verified`, `xp_verified`, `last_session_id`) plus `submit_play_score` RPC signature.
- **Android (`future-you-android/.../SupabaseProgressApi.kt`):** Kotlin DTOs map directly to `learn_progress`, `play_level_progress`, and `play_user_state` via PostgREST with owner JWT.
- **Backend (`backend/local-processor/server.js`):** Uses `SUPABASE_SERVICE_ROLE_KEY` exclusively server-side; never shipped to Website or Android bundles.

---

## 5. Known Legacy Migration Caveats

Do not rewrite already-applied historical migrations on production; track remediation as future additive migrations requiring explicit operator approval:

1. `20241116000003_setup_cron_job.sql` and `20241116000004_add_email_notifications.sql` reference hardcoded project URL and literal fallback strings (`'default-secret'` / `'default-key'`). Verify production Vault/app settings override these in Supabase Dashboard.
2. `20241116000002_add_user_roles_and_uploads.sql` defines `recordings_queue` view joining `profiles` and `recordings`. Confirm view privileges (`security_invoker`) in production before exposing additional query paths.

---

## 6. Local Verification Test Suite

- `node --test supabase-organized/tests/stage3_real_postgres.test.mjs` — verifies migrations, RLS policies, grants, `submit_play_score` atomicity, cross-level `23505` conflict, rollback on failure, concurrent advisory lock safety, and Express/GoTrue/PostgREST E2E against local PostgreSQL `17.6`.

---

## 7. Reflections Video Hardening Migration (`20261226000001_reflections_video_hardening.sql`)

Authored in repo (**not applied to production**; requires operator approval and backup/PITR per `DEPLOYMENT.md`):

- **`public.recordings` additive columns:** `client_recording_id` (partial unique index `(user_id, client_recording_id) WHERE client_recording_id IS NOT NULL`), `media_mime_type`, `processing_attempts` (`>= 0`), `max_processing_attempts` (default `3`), `failure_code`, `analysis_version`.
- **Status check:** allows `('pending_upload', 'uploaded', 'processing', 'completed', 'failed')`.
- **RLS & trigger hardening:**
  - `INSERT` policy keeps direct `frontend/src/pages/Record.tsx` uploads working while requiring `status IN ('uploaded', 'pending_upload')`, `video_url` prefixed by `auth.uid()::text || '/'`, and blocking `..`, `\`, `%2e`, `%5c`; `enforce_recordings_authenticated_insert()` forces server-managed columns to safe defaults/NULL for `authenticated`.
  - `enforce_recordings_authenticated_update()` restricts `authenticated` updates to `title`, `description`, and `notified` (`service_role`, `postgres`, and `SECURITY DEFINER` RPCs bypass cleanly).
- **`public.recordings_queue` view:** recreated with `WITH (security_invoker = true)`, priority-first ordering, `SELECT` restricted to `service_role`.
- **`public.transcripts`:** client `INSERT`/`UPDATE`/`DELETE` revoked; only `service_role` writes verified AI transcripts.
- **Atomic RPC `public.complete_recording_analysis(uuid, text, jsonb, text)`:** `SECURITY DEFINER`, `SET search_path = public, pg_temp`, `EXECUTE` granted strictly to `service_role`. Locks the recording row checking `status = 'processing' AND processing_worker_id = p_worker_id`, upserts `public.feedback`, marks `recordings` completed with `analysis_version`, and clears lease fields in one transaction.
- **Storage bucket limits:** sets `recordings` bucket `file_size_limit = 52428800` (50 MiB) and allowed audio/video MIME types (guarded inside `DO $$`).

Rollback plan: revert triggers/policies/RPC with a forward additive migration; never drop populated `recordings` or `feedback` columns.
