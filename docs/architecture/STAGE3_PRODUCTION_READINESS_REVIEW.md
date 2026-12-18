# Stage 3.5 — Production Migration Readiness Review (`The Future You`)

> **Review Decision:** **READY FOR CONTROLLED PRODUCTION MIGRATION** *(with documented non-blocking operational, telemetry, and device-QA limitations noted in Section 8)*  
> **Target Branch:** `android` (`main` untouched)  
> **Reviewed Commit Baseline:** `ea13a86676e70a104d9c7722a989b03adf6397dd` (`fix(db): tighten Stage 3 table grants, reject cross-level session reuse, and verify real PostgreSQL RPC`)  
> **Reviewed Supabase Project (Read-Only Preflight):** `lgfrnuzuyammbqxcqgyo` (*The Future You*, `ap-south-1`, PostgreSQL `17.6.1.166`, `ACTIVE_HEALTHY`)

---

## 1. Pushed Git State Verification (Phase 1)

Verified via live `git` commands before creating this report:

- **Current local branch:** `android` (`git branch --show-current`)
- **Local `HEAD`:** `ea13a86676e70a104d9c7722a989b03adf6397dd`
- **Remote `origin/android`:** `ea13a86676e70a104d9c7722a989b03adf6397dd` (exact match with local `HEAD`)
- **Remote `origin/main`:** `8f540f0f01038e3beab8ab5986dbd12d42068fa6` (untouched; no merge attempted)
- **Staged / unstaged working-tree diff prior to this report:** Empty (`git diff --stat` and `git diff --cached --stat` returned nothing)
- **All 6 Stage 3.4 deliverables confirmed committed & pushed in `ea13a86`:**
  1. `backend/local-processor/server.js`
  2. `backend/local-processor/tests/auth.test.js`
  3. `docs/architecture/STAGE3_PRODUCTION_DB_RUNBOOK.md`
  4. `supabase-organized/supabase/migrations/20261218000004_tighten_grants_and_cross_level_rpc.sql`
  5. `supabase-organized/tests/inspect_stage3_schema.sql`
  6. `supabase-organized/tests/stage3_real_postgres.test.mjs`
- **Local Supabase generated artifacts:** `supabase-organized/supabase/.branches/` exists only as an untracked local directory (`git ls-files supabase-organized/supabase/.branches/` returned empty).

---

## 2. End-to-End Stage 3 Score & Reward Lifecycle Review (Phase 2)

End-to-end trace across source code and local PostgreSQL runtime:

1. **Client identity & submission:**
   - Web (`frontend/src/components/play/MiniGameModal.tsx`, `frontend/src/pages/Analysis.tsx`, `frontend/src/contexts/PlayContext.tsx`) and Android (`future-you-android/.../ProgressSyncRepository.kt`, `PlayViewModel.kt`) attach a stable per-play `sessionId` and send `POST /api/play/score` via authenticated Bearer JWT.
   - Zero references to `SERVICE_ROLE` / `service_role` exist anywhere in `frontend/src` or `future-you-android/app/src`.
   - Repository-wide search confirms zero frontend or Android callers write directly to `public.play_scores`; `types.ts` contains generated schema definitions only.
2. **Backend authentication & ownership (`backend/local-processor/server.js`):**
   - `app.use('/api', requireAuth)` verifies the Supabase JWT via `supabase.auth.getUser(token)` and sets `req.user`.
   - `resolveUserId(req, res, suppliedUserId)` rejects any `userId` mismatch with HTTP `403` (`userId does not match the authenticated user`) and always binds database writes to `req.user.id`.
3. **Canonical level validation & scoring (`backend/local-processor/playValidation.js`):**
   - `validatePlayScorePayload(req.body)` looks up `levelId` strictly from `shared-content/play/levels.json` (`18` levels, level numbers `1..18`, `xpReward` `40..160`), clamps and rounds `score` to `0..100`, recomputes `stars = computeStars(safeScore, level)` from `shared-content/scoring/play-scoring.json`, and requires a non-empty `sessionId` (`<= 128` chars).
   - Client-submitted `xp` is bounded (`0..MAX_LEADERBOARD_XP`, currently `240` = `160 * 1.5`) as a payload sanity check and **ignored** (`clientXpIgnored: true`); client `stars`, `levelNumber`, multipliers, `scoreVerified`, and `xpVerified` cannot override canonical server values.
4. **Atomic PostgreSQL transaction (`public.submit_play_score`):**
   - `server.js` invokes `supabase.rpc('submit_play_score', ...)` using the `service_role` client with canonical parameters derived from `shared-content/play/levels.json` and `shared-content/scoring/play-scoring.json`.
   - `submit_play_score` acquires deterministic dual transaction advisory locks (`session` lock then `level` lock), validates inputs, checks `public.play_score_sessions`, inserts/updates `public.play_scores` (monotonic best score/stars, accumulating canonical XP), claims `(user_id, session_id)` in `public.play_score_sessions`, and writes `public.server_reward_ledger` in the same PL/pgSQL transaction.
   - `score_verified` / `xp_verified` on `play_scores` and `verified` on `server_reward_ledger` remain `false` (no fabricated verification).
5. **Authoritative reward summary & client reconciliation:**
   - `GET /api/play/rewards/summary` reads `public.server_reward_ledger` filtered by `req.user.id`, returning `{ userId, serverDerivedXp, verifiedXp, entriesCount, clientStateAuthoritative: false, trustModel: 'server_ledger_canonical_unverified_scores' }`, failing closed with HTTP `503` if `server_reward_ledger` is missing.
   - Web (`frontend/src/lib/playScoring.ts` `computeXpTrustBreakdown`, `PlayContext.tsx`, `Play.tsx`) and Android (`PlayScoring.kt`, `ProgressSyncRepository.kt`, `PlayScreen.kt`) strictly scope summaries by `userId` (clearing on sign-out or account switch), render `Historical XP`, `Local & Streak XP`, `Pending Offline XP`, `Server-derived XP`, and `Verified XP` separately, keep `Unavailable`/`Sync error` distinct from `0 XP`, and surface queue persistence failures explicitly in `pendingPlayScores.ts`.

---

## 3. Migration 004 Security & Correctness Audit (Phase 3)

Verified directly against `20261218000001`–`20261218000004` and live local PostgreSQL `17.6` (`supabase_db_lgfrnuzuyammbqxcqgyo`):

### A. Reward and Level Bounds
- **Observed SQL bounds (`20261218000004` lines 87–110):**
  - `p_level_number`: `1..1000`
  - `p_score`: `0..100`
  - `p_stars`: `0..3`
  - `p_unlock_threshold`: `0..100`
  - `p_base_reward`: `0..500`
  - `p_star_mult` and `p_score_mult`: `0..2.0`
  - `v_clean_session`: non-blank, `<= 128` chars
- **Exact canonical catalog values (`shared-content/play/levels.json` & `play-scoring.json`):** `18` levels (`level` `1..18`), `xpReward` `40..160`, `replayStarImprovementMultiplier = 0.2`, `replayScoreImprovementMultiplier = 0.1`.
- **Assessment & recommendation:** The SQL checks are **defense-in-depth safety ceilings**, not exact catalog validation (which lives in `playValidation.js`). Hardcoding `1..18` or `40..160` in SQL would require a database migration for every catalog content expansion, whereas keeping generic ceilings inside a `service_role`-only RPC alongside strict backend catalog validation gives both catalog agility and blast-radius protection. **No SQL change recommended.**
- **Minor schema note on `public.play_scores`:** Historical migration `20260406000002` created `play_scores` with `score numeric` and without table-level `CHECK` constraints (`score 0..100`, `stars 0..3`, `xp >= 0`) and with unique index `(user_id, level_id, created_at)`. Because `20261218000004` revokes client `INSERT`/`UPDATE`/`DELETE` on `play_scores` and channels all writes through `submit_play_score`, future writes satisfy the function checks; existing rows in prod = `0` estimated rows.

### B. `SECURITY DEFINER` Audit (`public.submit_play_score`)
Verified via `pg_proc`, `pg_namespace`, `has_schema_privilege`, `has_function_privilege`, and `has_database_privilege` on PostgreSQL `17.6`:

- **Function owner:** `postgres` (`prosecdef = true`, `proconfig = {"search_path=public, pg_temp"}`).
- **Schema `CREATE` privileges:**
  - `public`: `CREATE = false` for `PUBLIC`, `anon`, `authenticated`, `service_role` (`USAGE = true`).
  - `auth`, `extensions`, `pg_catalog`: `CREATE = false` for `PUBLIC`, `anon`, `authenticated`, `service_role`.
  - Database `TEMP` privilege is `true` (PostgreSQL default), which allows `pg_temp` objects, **but** explicitly placing `pg_temp` **last** (`SET search_path = public, pg_temp`) disables PostgreSQL's implicit-first `pg_temp` lookup rule, and all referenced tables (`public.play_scores`, `public.play_score_sessions`, `public.server_reward_ledger`) are schema-qualified. Built-ins (`now()`, `btrim()`, `coalesce()`, `char_length()`, `greatest()`, `round()`, `pg_advisory_xact_lock()`, `hashtextextended()`) resolve safely in `pg_catalog`.
- **Function `EXECUTE` grants on `submit_play_score(uuid,text,integer,integer,integer,integer,integer,numeric,numeric,text,text)`:**
  - `PUBLIC`: **`false`**
  - `anon`: **`false`**
  - `authenticated`: **`false`**
  - `service_role`: **`true`**
  - `postgres`: **`true`**
- **Note on `public.handle_updated_at()`:** Exists from `001_initial_schema.sql` (`owner = postgres`, `prosecdef = false` `SECURITY INVOKER`). Reused cleanly by `20261218000001`.

### C. Effective Table Privileges & RLS Policies (All 6 Stage 3 Tables)

Verified via `has_table_privilege(...)`, `pg_class.relrowsecurity`, and `pg_policy`:

| Table | RLS | `PUBLIC` | `anon` | `authenticated` | `service_role` | Policy Scope |
|---|---|---|---|---|---|---|
| `learn_progress` | `ON` | None | None | `SELECT, INSERT, UPDATE, DELETE` | `ALL` | `auth.uid() = user_id` |
| `play_level_progress` | `ON` | None | None | `SELECT, INSERT, UPDATE, DELETE` | `ALL` | `auth.uid() = user_id` |
| `play_user_state` | `ON` | None | None | `SELECT, INSERT, UPDATE, DELETE` | `ALL` | `auth.uid() = user_id` |
| `play_scores` | `ON` | None | None | **`SELECT` only** | `ALL` | `auth.uid() = user_id` (read) |
| `play_score_sessions` | `ON` | None | None | **`SELECT` only** | `ALL` | `auth.uid() = user_id` (read) |
| `server_reward_ledger` | `ON` | None | None | **`SELECT` only** | `ALL` | `auth.uid() = user_id` (read) |

No unintended privileges survive via `PUBLIC` or `anon`.

### D. Session & Reward Accounting Consistency
- **Same-session same-level retry:** `submit_play_score` returns `already_claimed = true`, `reward_xp = 0`, original `play_scores` snapshot, and adds zero duplicate rows to `play_score_sessions` or `server_reward_ledger`.
- **Cross-level session reuse:** Rejected via PostgreSQL `ERRCODE = '23505'` (`Session ID % already belongs to level %`); backend maps this to HTTP `409`.
- **Concurrent submissions:** Dual 64-bit `pg_advisory_xact_lock` (`:session:` then `:level:`) serializes both same-session and distinct-session races on the same level without deadlocks.
- **Replay improvement math:** Backend `playValidation.js` (`Math.round`) and SQL (`ROUND(numeric)::int`) both round half-up for non-negative values (`starMult = 0.2`, `scoreMult = 0.1`), awarding `0` XP on equal/lower scores and `0` XP when score is below `unlockAfterScore`.
- **Discrepancy / trust-model note (by design):** `server_reward_ledger` records `play_score_canonical` rewards **without** daily streak multipliers (`1.0x`/`1.2x`/`1.5x`), reflection XP, or migrated legacy XP, and keeps `verified = false`. Client local progression (`play_user_state`) retains streak/reflection/historical XP for offline UX, and both UIs explicitly explain the difference rather than presenting client XP or `serverDerivedXp` as verified XP.
- **Minor Android `409` retry edge:** In `ProgressSyncRepository.kt`, non-2xx HTTP responses (including a theoretical permanent `409` cross-level reuse bug) stay in Room `pending_play_scores` for retry rather than dead-lettering; normal distinct session UUIDs (`Session-<timestamp>-...`) never hit `409` and retries are non-destructive.

---

## 4. Production Database Preflight (Phase 4 — Read-Only CLI Only)

Executed read-only Supabase CLI inspection against linked project `lgfrnuzuyammbqxcqgyo` (`supabase db reset` and `supabase db push` were **NOT** run):

1. **Migration history (`npx --yes supabase@2.118.0 --workdir supabase-organized migration list --linked`):**
   - **Applied on production (`19`):** `001` through `20261211000005` (complete match with local baseline prior to `20261218*`).
   - **Pending on production (`4`):**
     - `20261218000001` (`add_learn_play_progress`)
     - `20261218000002` (`harden_play_scores_integrity`)
     - `20261218000003` (`atomic_play_score_rpc`)
     - `20261218000004` (`tighten_grants_and_cross_level_rpc`)
2. **Database engine & version:** Production reports PostgreSQL `17.6.1.166`, matching local test container `17.6.1.166` (`postgres:17.6`).
3. **Production table telemetry (`inspect db table-stats --linked`):**
   - `public.play_scores`: `table_size = 16 kB`, `index_size = 48 kB`, `total_size = 64 kB`, **`estimated_row_count = 0`** (`idx_play_scores_user_level`, `idx_play_scores_level_score`, `play_scores_pkey`). Lock risk during `20261218000002` `ALTER TABLE` and `20261218000004` `REVOKE`/`DROP POLICY` is negligible.
   - `learn_progress`, `play_level_progress`, `play_user_state`, `play_score_sessions`, and `server_reward_ledger` do **not** exist in production yet.
4. **`public.handle_updated_at()` dependency:** Created by `001_initial_schema.sql`, which is confirmed applied (`"remote": "001"`).
5. **Production unknowns remaining without direct SQL / host-env inspection:** Exact manual dashboard policies/triggers on production (outside tracked `supabase_migrations`), whether any out-of-band/old client deployment attempts direct client `play_scores` inserts, and runtime hosting environment variables (`NODE_ENV`, `SUPABASE_SERVICE_ROLE_KEY`, Vercel branch deployment filters). Operator should run `npx supabase@2.118.0 --workdir supabase-organized db push --linked --dry-run` immediately before applying.

---

## 5. Backend Deployment Compatibility & Safe Cutover Sequence (Phase 5)

Verified in `backend/local-processor/server.js`:
- **Missing RPC in production:** Returns HTTP `503` (`{ error: 'Atomic play score RPC is unavailable', atomicMode: 'unavailable' }`) when `process.env.NODE_ENV === 'production'`. Refuses non-transactional fallback.
- **Missing ledger in production:** `GET /api/play/rewards/summary` returns HTTP `503` (`trustModel: 'unavailable'`). Clients handle `503` safely by rendering `Unavailable` instead of `0 XP`.
- **Cross-level session reuse:** Returns HTTP `409`.
- **Privilege boundaries:** Only `backend/local-processor` holds `SUPABASE_SERVICE_ROLE_KEY` and executes `submit_play_score`; `req.user.id` from verified JWT always scopes writes.

**Required production deployment order:**
1. Create a Supabase database backup / PITR snapshot checkpoint.
2. Confirm `NODE_ENV=production` and matching `SUPABASE_URL` / `SUPABASE_SERVICE_ROLE_KEY` are set on the hosted backend (never commit or expose secrets).
3. Run dry-run preview: `npx --yes supabase@2.118.0 --workdir supabase-organized db push --linked --dry-run`.
4. Apply the 4 pending additive/hardening migrations in order (`20261218000001` -> `002` -> `003` -> `004`) via `npx --yes supabase@2.118.0 --workdir supabase-organized db push --linked`.
5. Deploy updated `backend/local-processor` (which calls `submit_play_score` and exposes `/api/play/rewards/summary`; once `20261218000001..004` are live, any older backend fallback paths are superseded by the atomic RPC).
6. Run post-deploy smoke checks (verify `migration list --linked` shows all 23 synced, authenticated `GET /api/play/rewards/summary` returns `200`, `POST /api/play/score` returns `atomicMode: 'rpc'`, replay returns `alreadyClaimed: true`, direct client `POST /rest/v1/play_scores` fails with `401`/`403`/`42501`).
7. Release updated website and Android builds (safe before or after Step 4–5 because both gracefully handle `503` `Unavailable` summary state).

---

## 6. Re-Executed Verification Evidence (Phase 6)

All checks below were freshly executed on `ea13a86676e70a104d9c7722a989b03adf6397dd` and strictly separated by verification type:

### Real PostgreSQL 17.6 & Local Supabase Stack (Non-Mocked)
| Check | Command | Observed Result |
|---|---|---|
| **Local PG Migration List** | `npx --yes supabase@2.118.0 --workdir supabase-organized migration list --local` | **PASS** — `23/23` migrations applied (`001`..`20261218000004`) |
| **Schema, RLS, Grants & RPC SQL Inspection** | `Get-Content supabase-organized/tests/inspect_stage3_schema.sql -Raw \| docker exec -i supabase_db_lgfrnuzuyammbqxcqgyo psql -U postgres -d postgres -v ON_ERROR_STOP=1` | **PASS** — PG `17.6`, `6` tables RLS enabled, `26` constraints, `15` policies, `submit_play_score` `SECURITY DEFINER`, `search_path=public, pg_temp`, `service_role`-only exec |
| **Real PostgreSQL + GoTrue + PostgREST + Express Suite** | `node --test supabase-organized/tests/stage3_real_postgres.test.mjs` | **PASS** — `6/6` subtests passed (first clear, duplicate retry, `23505` cross-level reuse -> `409`, replay progression, PG rollback, concurrent connections, input bounds, RLS/grants, Express HTTP E2E) |

### Read-Only Linked Production Preflight (Live Supabase Management API / CLI)
| Check | Command | Observed Result |
|---|---|---|
| **Production Migration State** | `npx --yes supabase@2.118.0 --workdir supabase-organized migration list --linked` | **PASS** — `19` prior migrations applied remotely; `4` Stage 3 migrations pending (`remote: ""`) |
| **Production Table & Role Telemetry** | `npx --yes supabase@2.118.0 --workdir supabase-organized inspect db table-stats --linked` & `role-stats --linked` | **PASS** — `play_scores` = `16 kB` (`0` est. rows); no `learn_progress`/`play_level_progress`/`play_user_state`/`play_score_sessions`/`server_reward_ledger` yet |

### Static Validation, Unit Suites & Builds (Local / Mocked Client Harnesses)
| Check | Command | Observed Result |
|---|---|---|
| **Shared Content Catalog Validation** | `node shared-content/scripts/validate.mjs` | **PASS** — `1.0.0`, `18` lessons, `18` levels, `35` badges, `10` ranks |
| **Shared Content Negative/Schema Suite** | `node --test shared-content/scripts/validate.test.mjs` | **PASS** — `4/4` tests passed |
| **Android Asset Parity Check** | `node shared-content/scripts/sync-android-assets.mjs --check` | **PASS** — `5` files verified in sync |
| **Backend Node Tests (Mocked DB)** | `cd backend/local-processor; npm test` | **PASS** — `3` files, `42/42` tests passed |
| **Frontend Typecheck** | `cd frontend; npx tsc --noEmit` | **PASS** — Exit `0` |
| **Frontend Vitest Suite (jsdom/mocked)** | `cd frontend; npm test -- --run` | **PASS** — `15` files, `111/111` tests passed |
| **Frontend Production Build** | `cd frontend; npm run build` | **PASS** — `vite build` succeeded (`4.27s`) |
| **Android Unit Tests + Debug APK + Instrumentation Compile** | `cd future-you-android; .\gradlew.bat testDebugUnitTest assembleDebug compileDebugAndroidTestKotlin --console=plain` | **PASS** — `10` JUnit suites (`45/45` tests passed, `0` failures/errors/skipped), `assembleDebug` OK, `compileDebugAndroidTestKotlin` OK |

### Explicitly Not Executed Here
- **Physical Android Device / Emulator QA:** Not run (no device attached; tracked separately).
- **Direct Raw SQL / Password-Authenticated `psql` Against Live Production:** Not run (CLI Management API / `inspect db` used read-only instead; no DB password or live data accessed).
- **Production Migrations (`db push`) / Hosted Env Var Inspection:** Not run by rule.

---

## 7. Master Cross-Platform Roadmap Status (Phase 7)

Authoritative repository roadmap: `docs/architecture/INITIAL_ARCHITECTURE_AUDIT.md` (Section 11, Stages `0`–`10`):

- **Total Planned Stages:** **11** (`Stage 0` through `Stage 10`)
- **Completed Stages (`3`):**
  - `Stage 0` — Complete Repository & Git Audit (`INITIAL_ARCHITECTURE_AUDIT.md`)
  - `Stage 1` — Target Cross-Platform Architecture (`ARCHITECTURE.md`)
  - `Stage 2` (including `Stage 2.1`) — Canonical Shared Content Foundation, Validation, Web/Android Adapters & Automated Acceptance (`CONTENT_CONTRACTS.md`, `STAGE2_IMPLEMENTATION_REPORT.md`, `STAGE2_1_FINAL_ACCEPTANCE_REPORT.md`; physical Android device QA tracked as separate pending manual check)
- **Active Stage (`1`):**
  - **`Stage 3`** (including `3.1`, `3.2`, `3.3`, `3.4`, and this `3.5` readiness gate) — Shared Scoring & Progression, Reward Integrity RPC, Client Trust UI & Real PG Acceptance. *Code & local DB gates complete; awaiting operator approval to run `Stage 3` controlled production DB push (`STAGE3_PRODUCTION_DB_RUNBOOK.md`) + `SCORING_AND_PROGRESSION_CONTRACT.md` sign-off if required.*
- **Remaining Stages (`7` planned after Stage 3):**
  1. `Stage 4` — `docs/architecture/SUPABASE_DATA_CONTRACT.md`, regenerate `frontend/src/integrations/supabase/types.ts` (note: migrations `20261218000001..004` were already pulled forward and verified in Stage 3; formal data-contract doc & TS type regeneration remain).
  2. `Stage 5` — `docs/architecture/SYNC_STRATEGY.md` & sync unification (many items pulled forward in Stage 3: `cloudProgress.ts` XP-event union, `MiniGames.tsx` `LINE_SECONDS`, `Play.tsx` leaderboard mapping, Android session scope isolation; formal sync doc, `FlashLessonPage.tsx` full parity check, `api.ts` cleanup, Room `exportSchema` check remain).
  3. `Stage 6` — `docs/architecture/AUTHENTICATION_CONTRACT.md`, Android `backup_rules.xml` DataStore exclusion verification (`PhaseARuntimeAcceptanceTest.kt` `logout` stub already fixed in Stage 2.1).
  4. `Stage 7` — Team governance: `.github/CODEOWNERS`, `.github/PULL_REQUEST_TEMPLATE.md`, `docs/team/TEAM_WORKFLOW.md`.
  5. `Stage 8` — Path-aware `.github/workflows/` CI automation (also resolve Vercel deployment trigger behavior on non-`main` / `android` branch).
  6. `Stage 9` — Replace stale root `AGENTS.md` with accurate cross-platform guidelines.
  7. `Stage 10` — Final end-to-end repository verification + physical device QA sign-off + `docs/architecture/IMPLEMENTATION_REPORT.md` before controlled integration into `main`.

**Stage Dependencies:**
- `Stage 4` (`SUPABASE_DATA_CONTRACT.md` + regenerated `types.ts`) depends on `Stage 3` production migration application (`20261218000001..004`).
- `Stage 5` & `Stage 6` depend on `Stage 4` settled schema contracts.
- `Stage 7` & `Stage 8` CI/CODEOWNERS can run cleanly once shared-content + scoring + DB tests are stabilized (already verified cleanly locally).
- `Stage 9` & `Stage 10` depend on `Stages 4–8` completing so documentation and final verification match repository reality prior to integrating `android` with `origin/main`.

---

## 8. Decision & Non-Blocking Limitations

**Final Decision:** **`READY FOR CONTROLLED PRODUCTION MIGRATION`**

**Non-Blocking Limitations & Operator Follow-ups Before Next Stage:**
1. **Run `db push --dry-run` before applying:** Verify zero manual dashboard triggers/policies conflict with `20261218000001..004` on `lgfrnuzuyammbqxcqgyo` right before running `db push --linked`.
2. **Confirm production backend env:** Ensure Render/hosted `backend/local-processor` runs with `NODE_ENV=production` and valid `SUPABASE_SERVICE_ROLE_KEY`.
3. **Verify Vercel `android` branch status:** Earlier Stage 2.1 notes flagged Vercel checks running/failing on non-`main` branch pushes; verify project branch settings before Stage 8 CI setup.
4. **Physical Android device QA:** Still pending until an Android device/emulator is connected (tracked separately; does not block DB migration readiness).
5. **Telemetry verification flag (`verifiedXp = 0`):** Canonical Play scores remain flagged `score_verified = false` / `xp_verified = false` / `verified = false` until server-side audio/video/quiz telemetry verification is built in a later stage.
