# The Future You — Cross-Platform Engineering Programme Implementation Report (Stages 0–10)

> **Programme Status:** **ENGINEERING BASELINE COMPLETE — INTEGRATION, BACKEND CUTOVER & RELEASE WORK PENDING**  
> **Working Branch:** `android` (`main` untouched at `8f540f0f01038e3beab8ab5986dbd12d42068fa6`)  
> **Latest Verified Code Baseline:** `48500f1a16d7e6c1265a5791af5ca881ab5e18ab` (full `7/7` CI run `50438452946` passed; superseded by subsequent `CI required gate` commit recorded in [POST_IMPLEMENTATION_INDEPENDENT_AUDIT.md](./POST_IMPLEMENTATION_INDEPENDENT_AUDIT.md))  
> **Linked Production Supabase Project:** `lgfrnuzuyammbqxcqgyo` (`ap-south-1`, PostgreSQL `17.6.1.166`, `23/23` migrations verified read-only in Stage 3.7)  
> **Physical Test Device:** `5TLZSGVKIVQC5DSK` (`CPH2751`, Android `17` / API `37`, ColorOS `V17.0.0`, `720x1604`, `arm64-v8a`)

---

## A. Roadmap Reconciliation & Stage Status

Authoritative roadmap source: [INITIAL_ARCHITECTURE_AUDIT.md](./INITIAL_ARCHITECTURE_AUDIT.md) Section 11 (**11 formal stages: Stage 0–Stage 10**). Separate AI engine roadmap: [ROADMAP_v2.0.md](../ROADMAP_v2.0.md) (`pgvector` semantic memory track, orthogonal to Stages 0–10).

| Stage | Objective | Status | Key Evidence / Artifacts |
|---|---|---|---|
| **Stage 0** | Initial architecture audit | **VERIFIED COMPLETE** | [INITIAL_ARCHITECTURE_AUDIT.md](./INITIAL_ARCHITECTURE_AUDIT.md) |
| **Stage 1** | Target architecture & ADRs | **VERIFIED COMPLETE** | [ARCHITECTURE.md](./ARCHITECTURE.md) |
| **Stage 2 (+2.1)** | Canonical `shared-content/` & adapters | **VERIFIED COMPLETE** | [CONTENT_CONTRACTS.md](./CONTENT_CONTRACTS.md), [STAGE2_1_FINAL_ACCEPTANCE_REPORT.md](./STAGE2_1_FINAL_ACCEPTANCE_REPORT.md), `validate.mjs`, `4/4` tests, `5` Android assets synced |
| **Stage 3 (+3.1–3.8)** | Scoring/progression contracts, ledger, RPC, Docker fixes, device QA | **PARTIALLY COMPLETE — EXTERNAL APPROVAL REQUIRED** | [SCORING_AND_PROGRESSION_CONTRACT.md](./SCORING_AND_PROGRESSION_CONTRACT.md), [STAGE3_FINAL_SIGNOFF_AND_CUTOVER_CHECKLIST.md](./STAGE3_FINAL_SIGNOFF_AND_CUTOVER_CHECKLIST.md), `23/23` prod migrations verified read-only (Stage 3.7), `6/6` local PG `17.6` tests, `45/45` backend tests (incl. hardened `authCache`), CameraX `1.4.2` 16 KB verified (`12/12` `.so` in APK & AAB); backend deploy + 8 prod smoke tests awaiting approval |
| **Stage 4** | Supabase Data Contract & Web types | **IMPLEMENTED (PULLED FORWARD AHEAD OF STAGE 3 CUTOVER)** | [SUPABASE_DATA_CONTRACT.md](./SUPABASE_DATA_CONTRACT.md), `frontend/src/integrations/supabase/types.ts` aligned with all 6 Stage 3 tables + `submit_play_score` RPC |
| **Stage 5** | Cross-platform sync strategy & fixes | **PARTIALLY COMPLETE — LEARN UI WIRING DEFERRED** | [SYNC_STRATEGY.md](./SYNC_STRATEGY.md), `api.ts` single Supabase client, `cloudProgress.ts` fully typed (zero untyped client casts) preserving `current_card_index` & earliest `completed_at`, `Play.tsx` leaderboard contract fixed, Android `LOCAL_SCOPE` cleared after merge (`114/114` frontend tests, `51/51` Android unit tests). `FlashLessonPage.tsx` wiring planned in [LEARN_PR_AND_PERSISTENCE_PLAN.md](./LEARN_PR_AND_PERSISTENCE_PLAN.md) pending PR `#33`/`#25` reconciliation. |
| **Stage 6** | Authentication & security contract | **IMPLEMENTED (RELEASE OAUTH SHA-1 EXTERNAL)** | [AUTHENTICATION_CONTRACT.md](./AUTHENTICATION_CONTRACT.md), `authCache` SHA-256 / `15s` / JWT `exp` clamp / sensitive-route bypass (`server.js`), `backup_rules.xml` & `data_extraction_rules.xml` exclude `datastore/future_you_auth.preferences_pb`, `PhaseARuntimeAcceptanceTest` `4/4` on `USER_SET` grant (`3/4` clean-install ColorOS restriction) |
| **Stage 7** | Team workflow & GitHub governance | **IMPLEMENTED (`Protect-main` ACTIVE, CHECK SELECTION MANUAL)** | [TEAM_WORKFLOW.md](../team/TEAM_WORKFLOW.md), `.github/CODEOWNERS`, `.github/PULL_REQUEST_TEMPLATE.md`; owner enables `CI required gate` inside `Protect-main` ruleset |
| **Stage 8** | Path-aware CI/CD workflow | **VERIFIED — `7/7` GREEN (RUN `50438452946`)** | `.github/workflows/ci.yml` passed all `7/7` jobs on `48500f1` (`0` skipped), including isolated PostgreSQL `17` (`supabase-postgres`, `1m40s`); aggregate `CI required gate` added in integration readiness pass |
| **Stage 9** | Cross-platform root `AGENTS.md` | **VERIFIED COMPLETE** | [AGENTS.md](../../AGENTS.md) updated from stale `learn-mode` fragment |
| **Stage 10** | Final QA, physical device, ELF audit & report | **PARTIAL — RELEASE & INTEGRATION GATES OPEN** | [POST_IMPLEMENTATION_INDEPENDENT_AUDIT.md](./POST_IMPLEMENTATION_INDEPENDENT_AUDIT.md) — CameraX `1.4.2` 16 KB alignment resolved (`12/12` `.so` in APK & AAB = `16384`). Backend prod cutover, 8 prod smoke tests, Learn UI persistence, and release signing/OAuth remain open. |

---

## B. Final Architecture Summary

- **Website (`frontend/`):** React + Vite + TypeScript consuming canonical `@shared-content/*`, single shared Supabase GoTrue client (`@/integrations/supabase/client`, re-exported by `@/lib/api`), aligned `Database` types in `types.ts`, strictly typed monotonic cloud progress sync preserving Android fields (`current_card_index`, earliest `completed_at`), and leaderboard UI matching backend contract.
- **Native Android (`future-you-android/`):** Kotlin + Jetpack Compose + Hilt + Room (`v4`, zero destructive fallback) + WorkManager + Keystore AES-GCM token cipher + Credential Manager nonce auth + CameraX `1.4.2` (16 KB aligned across all 4 ABIs), loading synced `assets/shared-content/` offline, quarantining `409` conflicts, and clearing migrated `LOCAL_SCOPE` rows on sign-in.
- **Canonical Shared Content (`shared-content/`):** `18` Learn lessons, `18` Play levels, `35` badges, `10` ranks, scoring config, JSON Schemas, and golden test vectors.
- **Backend (`backend/local-processor/` + `backend/ai_engine/`):** Node.js `22` API/worker with hardened `authCache` (`SHA-256`, `15s` default TTL clamped to JWT `exp`, immediate bypass on `/api/play/score`, `/api/play/rewards/summary`, and `DELETE`), Python speech/NLP engine; supported repo-root Dockerfiles (`Dockerfile.worker`, `backend/Dockerfile`) use Node `22`, `pnpm --frozen-lockfile`, and copy `shared-content/`; legacy `backend/Dockerfile.hf` and `backend/local-processor/Dockerfile` retired fail-fast (`FROM scratch`).
- **Supabase (`supabase-organized/supabase/migrations/`):** `23` canonical migrations (`001`–`20261218000004`); legacy `supabase-organized/migrations/` documented as obsolete/do-not-use.

---

## C. Defects Found & Remediated Across Programme Passes

1. **Android `LOCAL_SCOPE` account-switch leakage (`ProgressSyncRepository.kt`, `ProgressDao.kt`):** Cleared migrated `LOCAL_SCOPE` Learn, Play level, and Play user state rows after upsert to prevent cross-account inheritance on sign-out/sign-in.
2. **Android Auto Backup / Device Transfer token exposure (`backup_rules.xml`, `data_extraction_rules.xml`):** Excluded `file/datastore/future_you_auth.preferences_pb` from both legacy Auto Backup and Android 12+ `<cloud-backup>` / `<device-transfer>`.
3. **Android 16 KB ELF alignment (`future-you-android/app/build.gradle.kts`):** Upgraded CameraX `1.3.4` → `1.4.2`; verified `12/12` `.so` files in both `app-debug.apk` and `app-debug.aab` have `PT_LOAD = 16384`.
4. **Android `RECORD_AUDIO` instrumentation guard (`PhaseARuntimeAcceptanceTest.kt`):** Guarded `uiAutomation.grantRuntimePermission` with `ContextCompat.checkSelfPermission` check without weakening app permissions (`4/4` pass when `USER_SET` grant preserved).
5. **Android unit-test coroutine isolation (`AuthSessionManagerTest.kt`, `PlayScoreSyncTest.kt`):** Awaited `runBlocking { ioJob.cancelAndJoin() }` and created fresh `UnconfinedTestDispatcher()` per test, resolving `UncaughtExceptionsBeforeTest` seen on Linux CI run `50437442173`.
6. **Web `learn_progress` sync clobbering & typing (`cloudProgress.ts`):** Preserved remote `current_card_index` (`max`) and earliest `completed_at`; removed all untyped `supabase as unknown as ...` casts across both sync functions.
7. **Duplicate Web Supabase GoTrue client (`frontend/src/lib/api.ts`) & Leaderboard mismatch (`Play.tsx`):** Reused single client from `@/integrations/supabase/client`; rendered actual `{ user_id, name, score, stars, xp, recorded_at }` fields.
8. **Stale Web Supabase types (`frontend/src/integrations/supabase/types.ts`):** Added `play_scores.{score_verified, xp_verified, last_session_id}`, `learn_progress`, `play_level_progress`, `play_user_state`, `play_score_sessions`, `server_reward_ledger`, and `Functions.submit_play_score`.
9. **Repo hygiene (`.gitignore`):** Untracked `supabase-organized/supabase/.branches/_current_branch` (local copy preserved on disk) and ignored `supabase-organized/supabase/.branches/`.
10. **Backend `authCache` hardening (`server.js`):** SHA-256 hashed keys, `15s` default TTL clamped to JWT `exp`, immediate cache bypass on `/api/play/score`, `/api/play/rewards/summary`, and `DELETE` routes.
11. **Docker & CI alignment (`Dockerfile.worker`, `backend/Dockerfile`, `backend/Dockerfile.hf`, `backend/local-processor/Dockerfile`, `ci.yml`, `frontend/package.json`):** Upgraded supported Dockerfiles to Node `22` + `pnpm --frozen-lockfile`, retired broken legacy Dockerfiles fail-fast, added `@testing-library/dom@^10.4.2`, set `gradlew` `+x`, added isolated PostgreSQL `17` CI job (`supabase-postgres`), and added aggregate `CI required gate`.

---

## D. Verified Test Results

| Category | Command / Run Evidence | Exit | Result |
|---|---|---|---|
| **Shared content validation & parity** | `validate.mjs`, `validate.test.mjs`, `sync-android-assets.mjs --check` (local & CI `50438452946`) | `0` | **PASS** (`18` lessons, `18` levels, `35` badges, `10` ranks, `4/4` tests, `5` Android assets) |
| **Frontend `tsc`, Vitest, `vite build`** | CI `50438452946` (`26s`) & local (`15/15` files, `114/114` tests) | `0` | **PASS** |
| **Frontend bundle secret scan** | `Select-String frontend/dist/*.js` (`service_role` / `SUPABASE_SERVICE_ROLE_KEY`) | `0` | **PASS** (zero matches) |
| **Backend unit & security tests** | CI `50438452946` (`10s`) & local `npm test` (`3/3` files, `45/45` tests) | `0` | **PASS** (mocked DB, incl. `authCache` hardening tests) |
| **Local PostgreSQL `17` & Express E2E** | CI `50438452946` (`1m40s`) & local (`stage3_real_postgres.test.mjs`, `6/6`) | `0` | **PASS** (isolated ephemeral PG `17`, zero prod creds) |
| **Android unit tests, APK, AAB, androidTest compile** | CI `50438452946` (`6m14s`) & local (`11` suites, `51/51` unit tests; CameraX `1.4.2`) | `0` | **PASS** |
| **Android ELF `PT_LOAD` 16 KB alignment (`APK` + `AAB`)** | Python ELF32/ELF64 parser on `app-debug.apk` & `app-debug.aab` | `0` | **PASS** (`12/12` `.so` in APK & `12/12` `.so` in AAB = `16384`) |
| **Android `CPH2751` instrumentation (`USER_SET` grant)** | `connectedDebugAndroidTest` (`task-52`) | `0` | **PASS** (`4/4` passed) |
| **Android `CPH2751` instrumentation (clean reinstall)** | `connectedDebugAndroidTest` (`task-222`) | `1` | **PARTIAL** (`3/4`; ColorOS/Android 17 denies `UiAutomation.grantRuntimePermissionAsUser`) |
| **Android `CPH2751` cold launch (CameraX `1.4.2`)** | `adb install -r` + `am start -W` + `logcat` | `0` | **PASS** (`Status: ok`, `TotalTime: 3293ms`, zero fatal / 16 KB warnings) |
| **Full multi-GB ML Docker image builds** | Not executed locally | — | **NOT TESTED** (Node `22` + `shared-content` mount layouts verified in `node:22-slim`) |
| **Production backend smoke tests (8 scenarios)** | Pending deployment approval | — | **BLOCKED / NOT RUN** |

---

## E. Release Readiness (Per Surface)

| Surface | Decision | Notes |
|---|---|---|
| **Supabase (Production `lgfrnuzuyammbqxcqgyo`)** | **VERIFIED** | `23/23` migrations, RLS, grants, `submit_play_score` RPC verified read-only in Stage 3.7. |
| **Backend (`backend/local-processor`)** | **PENDING DEPLOYMENT APPROVAL** | Node `22`, `pnpm`, `authCache` hardening, and Docker layout verified; live HTTP host, env vars, deployment, and 8 prod smoke tests remain external. |
| **Website (`frontend/`)** | **READY FOR CO-PROMOTION (LEARN WIRING DEFERRED)** | `114/114` tests, `tsc`, build, secret scan clean; co-promote alongside backend so legacy tabs don't hit `400` missing `sessionId`. `FlashLessonPage.tsx` persistence deferred behind PR `#33`/`#25`. |
| **Native Android (`future-you-android/`)** | **16 KB ALIGNED — SIGNING/OAUTH EXTERNAL** | CameraX `1.4.2` (`12/12` `.so` = `16384` in APK & AAB), `51/51` unit tests, cold launch verified. Release signing and Google Cloud OAuth SHA-1 remain external before Play Store release. |
| **AI Processing (`backend/ai_engine/`)** | **UNCHANGED / PRESERVED** | Existing pipeline untouched; `ROADMAP_v2.0.md` `pgvector` track remains separate. |

---

## F. Remaining Actions (Grouped by Owner)

### Engineering (After PR Decisions)
1. Decide PR `#33` vs PR `#25` reconciliation per [LEARN_PR_AND_PERSISTENCE_PLAN.md](./LEARN_PR_AND_PERSISTENCE_PLAN.md).
2. Wire card-level Learn persistence (`current_card_index`, `completed_at`, offline queue, account isolation) into the surviving Learn lesson page.
3. Optional: enable Room `exportSchema = true` with `room.schemaLocation` on next schema bump (`v4 -> v5`).

### Manual GitHub / Vercel Settings
1. In `Settings -> Rules -> Protect-main -> Require status checks to pass`, select **`CI required gate`**.
2. Authorize or adjust Vercel Preview builds for contributor PRs (`#33`, `#25`) and `android` branch.

### Production / Release (Explicit Approval Required)
1. Confirm actual public HTTP backend host (`render.yaml` declares `type: worker`, not a public web service) and verify host env vars (presence only).
2. Approve Stage 3 backend deployment + simultaneous `frontend/` promotion to `the-future-you.vercel.app`.
3. Run the 8 production smoke tests in `STAGE3_FINAL_SIGNOFF_AND_CUTOVER_CHECKLIST.md` Section 5 with a dedicated test account.
4. Verify Play Signing keystore and Google Cloud Console OAuth SHA-1 fingerprints prior to Play Store publishing.

---

## G. Quality Score (Out of 10, Evidence-Based)

| Dimension | Score | Rationale |
|---|---|---|
| **Architecture** | `9.0` | Clear cross-platform boundaries, canonical `shared-content/`, ADRs, retired stale Dockerfiles. |
| **Functional correctness** | `9.0` | `114/114` Web, `45/45` backend, `6/6` PG `17`, `51/51` Android unit, `12/12` `.so` 16 KB aligned. |
| **Security** | `9.0` | Nonce-enforced Google auth, `service_role` RPC, owner-only RLS, hardened `authCache`, DataStore excluded from backups, `LOCAL_SCOPE` isolation fixed; release OAuth SHA-1 unverified. |
| **Android reliability** | `8.8` | CameraX `1.4.2` 16 KB aligned in APK & AAB, coroutine tests isolated on CI, cold launch green; clean-install ColorOS `RECORD_AUDIO` automation remains OEM-blocked. |
| **Website reliability** | `9.0` | Single GoTrue client, strictly typed `cloudProgress.ts`, fixed leaderboard contract, clean CI build. |
| **Backend reliability** | `8.5` | Hardened `authCache`, `45/45` unit + `6/6` PG `17` E2E; live prod host remains unverified. |
| **Synchronization** | `8.7` | Monotonic merges, `409` quarantine, `LOCAL_SCOPE` cleanup; Web Learn card-level UI wiring deferred behind PR `#33`/`#25`. |
| **Test & CI coverage** | `9.2` | Full `7/7` remote CI verified (`50438452946`) incl. isolated PG `17`; aggregate `CI required gate` added. |
| **Maintainability** | `9.0` | Canonical content/scoring, updated `AGENTS.md`, `CODEOWNERS`, PR template, retired broken Dockerfiles. |
| **Documentation** | `9.3` | Reports reconciled with verified CI, CameraX `1.4.2`, PR `#33`/`#25` analysis, and Learn persistence plan. |
