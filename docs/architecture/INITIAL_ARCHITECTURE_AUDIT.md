# Initial Architecture Audit (Stage 0)

> Scope: Baseline audit of *The Future You* prior to cross-platform architectural alignment across Web (`frontend/`), Native Android (`future-you-android/`), Backend (`backend/`), and Supabase (`supabase-organized/`).
>
> Evidence discipline: Statements below distinguish **Verified Facts** (directly observed in files, git state, and command output), **Potential Problems**, **Recommendations**, and **Unknowns Requiring External Verification**.

---

## 1. Existing Architecture

### Verified Facts
- **Website (`frontend/`)**: React + TypeScript + Vite web application (`frontend/package.json`, `frontend/vite.config.ts`) hosted via Vercel (`vercel.json`). Routing in `frontend/src/App.tsx` wraps `<AuthProvider>` inside `<PlayProvider>`. Auth state lives in `frontend/src/contexts/AuthContext.tsx`, Play progression/sync in `frontend/src/contexts/PlayContext.tsx` and `frontend/src/lib/cloudProgress.ts`, and Learn content/pages across `frontend/src/pages/Learn.tsx`, `FlashLessonPage.tsx`, `PostureLesson.tsx`, `FillerWordsLesson.tsx`, `StructureLesson.tsx`, `ToneLesson.tsx`, `VoiceLesson.tsx`, and `PaceLesson.tsx`.
- **Native Android (`future-you-android/`)**: Kotlin + Jetpack Compose application (`future-you-android/app/build.gradle.kts`, `MainActivity.kt`) using Hilt DI (`di/DatabaseModule.kt`, `di/NetworkModule.kt`), Room persistence (`data/local/FutureYouDatabase.kt`, `ProgressEntities.kt`, `ProgressDao.kt`), WorkManager background sync (`ProgressSyncWorker.kt`, `ProgressSyncRepository.kt`), Retrofit (`FutureYouApiService.kt`, `SupabaseProgressApi.kt`), Credential Manager (`GoogleCredentialSignInManager.kt`), and encrypted local token storage (`AuthTokenCipher.kt`, `AuthSessionManager.kt`).
- **Backend (`backend/`)**:
  - `backend/local-processor/server.js`: Node.js service exposing processing, auth, and Play leaderboard endpoints (`backend/local-processor/scoring.js`, `tests/auth.test.js`, `tests/scoring.test.js`), configured for Render (`render.yaml`).
  - `backend/ai_engine/`: Python analysis engine (`backend/ai_engine/requirements.txt`, `tests/test_text_analysis.py`, invoked/tested alongside `backend/local-processor/tests/worker_test.py`).
- **Supabase (`supabase-organized/`)**: PostgreSQL schema + RLS migrations (`supabase-organized/supabase/migrations/`), storage setup, and Deno Edge Functions (`onboard/index.ts`, `record-prepare/index.ts`, `record-complete/index.ts`, `track-event/index.ts`).

---

## 2. Actual Source-of-Truth Locations

### Verified Facts
| Domain | Web Location | Android Location | Backend / Cloud Location | Status |
|---|---|---|---|---|
| **Learn Content** | `frontend/src/data/flashLessons.ts` (18 lessons), `frontend/src/data/learnLessons.ts` (legacy 6+2 entries), `frontend/Docs/learn-content.md`, individual `*Lesson.tsx` pages | `future-you-android/app/src/main/java/com/yash/futureyou/data/learn/FlashLessonsData.kt` | None (progress only in `learn_progress`) | Duplicated & partially misaligned |
| **Play Levels & Badges** | `frontend/src/data/playLevels.ts` (18 levels + `LEVEL_QUICK_QUIZZES` + badges) | `future-you-android/app/src/main/java/com/yash/futureyou/data/play/PlayLevelsData.kt` (18 levels + badges) | `levels_catalog` / leaderboard metadata references in `server.js` | Duplicated with badge text drift & Web-only quiz table |
| **Play Scoring & XP** | `frontend/src/lib/playScoring.ts`, `frontend/src/lib/playProgress.ts`, `frontend/src/contexts/PlayContext.tsx` | `future-you-android/app/src/main/java/com/yash/futureyou/data/play/PlayScoring.kt`, `ProgressMerger.kt` | `backend/local-processor/scoring.js` | Independent implementations; minor drift |
| **Progress Persistence** | `localStorage` + `frontend/src/lib/cloudProgress.ts` | Room (`FutureYouDatabase.kt`) + `SupabaseProgressApi.kt` + `ProgressSyncRepository.kt` | `learn_progress`, `play_level_progress`, `play_user_state`, `play_scores` | Schema shared; merge semantics diverge |
| **Supabase Client Types** | `frontend/src/integrations/supabase/types.ts` (14 tables) | Kotlin DTOs in `SupabaseProgressApi.kt` | `supabase-organized/supabase/migrations/` | Web `types.ts` is missing the 3 new progress tables |
| **Workspace Docs** | `AGENTS.md` (stale Learn-mode-only fragment), `docs/CONTENT_MASTER_LIST.md` | — | `docs/security/backend-authentication-audit.md` | Stale / fragmented |

---

## 3. Duplicate Content Definitions

### Verified Facts
1. **Stale root `AGENTS.md` vs actual Learn catalog**:
   - `AGENTS.md` and `frontend/src/data/learnTypes.ts` comments state every lesson has **7 cards** in fixed order (`hook`, `concept`, `flip`, `saythis`, `quiz`, `tryit`, `recap`).
   - Actual code in both `frontend/src/data/flashLessons.ts` and `future-you-android/app/src/main/java/com/yash/futureyou/data/learn/FlashLessonsData.kt` has **9, 8, 8, and 8 cards** in lessons 4, 5, 9, and 12 respectively (due to extra `flip` cards).
2. **Legacy `learnLessons` vs `flashLessons` on Website (`frontend/src/pages/Learn.tsx:72-109, 157`, `App.tsx:149-154`)**:
   - `Learn.tsx:157` displays the subtitle `"12 quick lessons"` while rendering both legacy `learnLessons` routes and `flashLessons` (18 lessons).
   - Five ID mismatches exist between `learnLessons.ts` and `flashLessons.ts`:
     - `posture-and-body-language` vs `eye-contact-body-language`
     - `voice-energy-and-volume` vs `voice-3p`
     - `structuring-your-thoughts` vs `prep-structure`
     - `habits-to-stop` vs `five-habits-to-stop` (`habits-to-stop` is marked `available: true` in `learnLessons.ts` with no matching route in `App.tsx`)
     - `tone-and-expression` vs `using-humor`
     - Plus `storytelling-with-car` vs `storytelling-car`.
   - `FlashLessonPage.tsx` and `LessonPlayer.tsx` do not call `syncLearnProgressWithSupabase` or persist flashcard completion, whereas legacy `*Lesson.tsx` pages write to `localStorage`.
3. **Play content drift (`frontend/src/data/playLevels.ts` vs `PlayLevelsData.kt`)**:
   - `playLevels.ts:1398-1401` contains stale badge `criteria` strings (`45+`, `50+`, `52+`, `54+`), while `PlayLevelsData.kt:974-977` matches `unlockAfterScore` (`60+`, `55+`, `58+`, `60+`).
   - `playLevels.ts:775-884` defines `LEVEL_QUICK_QUIZZES`, which is absent in `PlayLevelsData.kt` and unused by active Play UI.
4. **In-game timing bug masking content UX (`frontend/src/components/play/MiniGames.tsx:324, 341`)**:
   - `LINE_SECONDS = 6` is passed directly to `window.setTimeout(..., LINE_SECONDS)` — executing in **6 ms** instead of **6000 ms**.

### Recommendations
- Extract canonical Learn (18 lessons) and Play (18 levels + badges + scoring config) into `shared-content/`, preserving all existing canonical IDs, multi-card `flip` sequences, and explicit web-legacy route aliases (`learnLessons` alias mapping documented in `CONTENT_CONTRACTS.md`).
- Resolve `criteria` badge strings to match authoritative `unlockAfterScore` values (`60+`, `55+`, `58+`, `60+`), document `LEVEL_QUICK_QUIZZES` explicitly, and fix the `LINE_SECONDS * 1000` bug.

---

## 4. Duplicate or Conflicting Database Models

### Verified Facts
1. **Conflicting Supabase migration directories**:
   - `supabase-organized/supabase/migrations/` contains 20 timestamped/sequential migrations (canonical Supabase CLI path matching `supabase-organized/supabase/config.toml`), ending with `20261218000001_add_learn_play_progress.sql`.
   - `supabase-organized/migrations/` contains 5 legacy files (`005`, `20251124`, `20251201`, `20251220`) that reference non-existent tables (`videos`, `insights`), alongside unorganized SQL files in repo root (`APPLY_THIS_FIRST.sql`, etc.).
2. **Stale TypeScript database definitions (`frontend/src/integrations/supabase/types.ts`)**:
   - Declares 14 tables (`profiles`, `recordings`, `feedback`, `transcripts`, `habits`, `habit_logs`, `companion_messages`, `reflections_memories`, `events_analytics`, `waitlist_entries`, `promotions`, `prompts`, `worker_runs`, `play_scores`, plus views) and **omits** `learn_progress`, `play_level_progress`, and `play_user_state` introduced by `20261218000001_add_learn_play_progress.sql`.
3. **Leaderboard table (`play_scores`) vs progression tables (`play_level_progress`, `play_user_state`)**:
   - `20260406000002_add_play_scores.sql:17` creates a unique index on `(user_id, level_id, created_at)` and lacks an `UPDATE` RLS policy for `authenticated`. `20261211000005` grants DML on `play_scores` to `authenticated`, while `backend/local-processor/server.js` inserts/updates leaderboard entries using `service_role`.
   - Meanwhile `20261218000001_add_learn_play_progress.sql` adds `learn_progress`, `play_level_progress`, and `play_user_state` with owner-only RLS, `CHECK` constraints, `handle_updated_at()` triggers, and grants to `authenticated, service_role`.
4. **Leaderboard API contract mismatch (`frontend/src/pages/Play.tsx:375-391` vs `frontend/src/lib/api.ts:107-115` & `server.js:1348-1358`)**:
   - `Play.tsx` reads `entry.isYou`, `entry.levelsCompleted`, and `entry.completedAt`, whereas `api.fetchLeaderboard` and `server.js` return `{ user_id, name, score, stars, xp, recorded_at }`.
5. **Android Room model (`future-you-android/app/src/main/java/com/yash/futureyou/data/local/FutureYouDatabase.kt:32, 187`)**:
   - Uses explicit migrations (`MIGRATION_1_2`, `MIGRATION_2_3`), but sets `exportSchema = false` and calls `.fallbackToDestructiveMigration()`.

### Potential Problems
- Without `types.ts` covering `learn_progress`, `play_level_progress`, and `play_user_state`, frontend Supabase queries require untyped casts and miss compile-time schema drift detection.
- Developers running SQL from `supabase-organized/migrations/` or root `.sql` scripts risk schema corruption against the canonical `supabase-organized/supabase/migrations/` chain.
- `.fallbackToDestructiveMigration()` in Room can silently wipe offline user progress if a version bump omits a migration.

---

## 5. Current Synchronization Implementation

### Verified Facts
- **Android (`ProgressMerger.kt`, `ProgressSyncRepository.kt`, `ProgressSyncWorker.kt`)**:
  - Offline-first Room entities queue pending sync (`SyncStatus`) and execute via `WorkManager`.
  - `ProgressMerger.kt` merges remote and local progress monotonically (`bestScore` max, `stars` max, `xpEvents` union, `completedAt` preservation).
  - **Account-switch leak risk (`ProgressSyncRepository.kt:312-340`)**: `mergeLocalScopeIntoUser` copies `LOCAL_SCOPE` rows to the signed-in `userId` while leaving `LOCAL_SCOPE` rows intact in Room. Signing out and signing into a *second* Google account on the same device can copy the same `LOCAL_SCOPE` progress into the second account.
- **Website (`frontend/src/lib/cloudProgress.ts`)**:
  - `syncPlayStateWithSupabase` (`cloudProgress.ts:159-165`) sets `xp_events: remoteState?.xp_events ?? {}` (discarding locally generated XP event entries on push) and computes `xp: Math.max(opts.xp, remoteState?.xp ?? 0)`.
  - `syncLearnProgressWithSupabase` (`cloudProgress.ts:227-228`) hardcodes `current_card_index: 0` and overwrites `completed_at` with `v.done ? new Date().toISOString() : null`, clobbering Android's stored `current_card_index` and original `completed_at`.
  - Web awards general daily reflection XP via `awardReflectionXp` (`PlayContext.tsx`), which has no corresponding client event path yet in Android `AnalysisViewModel.kt`.

### Potential Problems
- Alternating between Website and Android for the same user causes Web Learn sync to reset Android's resume card position (`current_card_index` -> `0`) and overwrite completion timestamps, while Web Play sync can drop local `xp_events` IDs needed for cross-device replay deduplication.

---

## 6. Authentication Architecture

### Verified Facts
- **Website (`frontend/src/contexts/AuthContext.tsx`, `frontend/src/integrations/supabase/client.ts`)**:
  - Uses `@supabase/supabase-js` `persistSession: true`, `autoRefreshToken: true`, `detectSessionInUrl: true`, supporting Google OAuth and email/password.
  - **Duplicate client (`frontend/src/lib/api.ts:5`)**: Instantiates a separate `createClient(supabaseUrl, supabaseAnonKey)` (also used by `frontend/src/lib/analytics.ts:4`) instead of sharing `@/integrations/supabase/client`. Multiple GoTrue instances in the same browser context risk session-refresh/storage-lock races.
- **Android (`AuthNonce.kt`, `GoogleCredentialSignInManager.kt`, `AuthSessionManager.kt`, `AuthTokenCipher.kt`)**:
  - Generates a cryptographic nonce (`AuthNonce.kt`), passes the SHA-256 hashed nonce to Credential Manager for Google ID token retrieval against the Google Web Client ID, and sends raw nonce + Google ID token to Supabase `/auth/v1/token?grant_type=id_token`.
  - Stores encrypted tokens in DataStore (`datastore/future_you_auth.preferences_pb`) using Android Keystore AES-GCM (`AuthTokenCipher.kt`).
- **Broken AndroidTest compilation (`PhaseARuntimeAcceptanceTest.kt:45-52`)**:
  - `stubAuthApi` implementing `SupabaseAuthApi` fails `compileDebugAndroidTestKotlin` because commit `dc553ae` added `logout(...)` to `SupabaseAuthApi` without updating the test fake.

---

## 7. Existing Security Risks

### Verified Facts & Potential Problems
1. **Android Auto Backup exposure (`future-you-android/app/src/main/res/xml/backup_rules.xml`)**:
   - `data_extraction_rules.xml` excludes encrypted auth preferences, whereas legacy `backup_rules.xml` (Android <= 11 cloud backup) does **not** exclude `datastore/future_you_auth.preferences_pb`.
2. **Legacy migration hardcoded project URL and default fallback secrets**:
   - `supabase-organized/supabase/migrations/20241116000003_*` and `20241116000004_add_email_notifications.sql:75` hardcode `https://lgfrnuzuyammbqxcqgyo.supabase.co` and fall back to literal strings `'default-secret'` / `'default-key'`.
3. **Permissive view / table grants**:
   - `20241116000002_add_user_roles_and_uploads.sql` grants `SELECT` on `recordings_queue` (joining `profiles` + `recordings`) to `authenticated`.
   - `20260406000002` + `20261211000005` grant DML on `play_scores` directly to `authenticated` despite lack of an `UPDATE` RLS policy and a timestamp-scoped unique key `(user_id, level_id, created_at)` that allows repeated score row insertion outside `server.js`.
4. **Untracked archive in working tree**:
   - `.reverse-engineering.zip` sits untracked and unignored in repo root (must never be committed).
5. **Debug cleartext config**:
   - `future-you-android/app/src/debug/res/xml/network_security_config.xml` allows cleartext HTTP for local dev; release uses `app/src/main/res/xml/network_security_config.xml`.

---

## 8. Git Integration Risks

### Verified Facts
- **Branches & SHAs**:
  - Current `HEAD` / `android` / `origin/android`: `dc553ae8b13519d1a2df6023e6f5ced98d97e97`.
  - Local `main`: `5d705db23b604a2a63f995cc41efda3a9e0e7c33` (13 commits behind `origin/main` at `8f540f0f01038e3beab8ab5986dbd12d42068fa6`).
- **Single-parent merge history anomaly**:
  - `git merge-base origin/main origin/android` resolves to `5d705db` even though commit `71dd413e` (`Merge branch 'main' ...`) incorporated `origin/main` (`8f540f0`) file contents as a **single-parent commit** (parent `7e90b06` only, no second parent).
  - As a result, only 7 non-Android files differ between `origin/main` (`8f540f0`) and `HEAD` (`dc553ae`):
    - `backend/local-processor/server.js`
    - `backend/local-processor/tests/auth.test.js`
    - `backend/local-processor/tests/scoring.test.js`
    - `frontend/src/contexts/PlayContext.tsx`
    - `frontend/src/lib/cloudProgress.ts`
    - `frontend/src/pages/Learn.tsx`
    - `supabase-organized/supabase/migrations/20261218000001_add_learn_play_progress.sql`
  - **Risk**: Running a naive `git merge` or `git rebase` without accounting for `71dd413e` will produce unnecessary three-way merge conflicts back to `5d705db`.
- **Missing GitHub governance & CI**:
  - `.github/` does not exist yet (no `CODEOWNERS`, no PR template, no CI workflows).
  - Known GitHub usernames observed in Git history: `@yashmagar01`, `@renukaSandbhor01`, `@anjalikhonde`, `@shamdadge2`.
- **Windows symlink loop**:
  - `frontend/package.json` contains `"yash-reflections-mvp": "file:.."`, creating a self-referential link under `frontend/node_modules` that traps naive recursive directory walks.

---

## 9. Test Coverage & Baseline Results

### Verified Baseline Command Results (Stage 0)
| Area | Command | Observed Result |
|---|---|---|
| **Frontend Typecheck** | `cd frontend; npx tsc --noEmit` | Exit 0 |
| **Frontend Unit Tests** | `cd frontend; npm test -- --run` | **Passed**: 8 test files, 66 tests (`waitlist` 12, `playScoring` 13, `playProgress` 8, `playLevels` 12, `ExportReport` 3, `VideoRecorder` 3, `VideoEmbed` 11, `AnalysisResults` 4) |
| **Frontend Build** | `cd frontend; npm run build` | **Passed** (`vite build`, 3.17s) |
| **Backend Node Tests** | `cd backend/local-processor; npm test` | **Passed**: 3 test files, 37 tests (`server.test.js` 1, `scoring.test.js` 15, `auth.test.js` 21) |
| **Backend Local-Processor Python** | `python -m unittest discover -s backend/local-processor/tests -p "*_test.py"` | **Passed**: 5 tests (`venv/Scripts/python.exe` itself fails due to missing Python 3.11 binary; ran on Python 3.13.17) |
| **Backend AI Engine Python** | `python -m unittest discover -s backend/ai_engine/tests -p "test_*.py"` | **Failed (1 of 3)**: `test_cohesive_repetitive_unrelated_and_progressive_archetypes` (`ModuleNotFoundError: No module named 'sentence_transformers'`) |
| **Android Unit Tests** | `cd future-you-android; .\gradlew.bat testDebugUnitTest` | **Passed**: 8 suites, 34 tests (`AuthNonceTest` 2, `AuthSessionManagerTest` 8, `FutureYouViewModelTest` 5, `LearnLessonsTest` 2, `PlayScoreSyncTest` 2, `PlayScoringTest` 6, `RecordingUploadAndSyncTest` 6, `StreakCalculatorTest` 3) |
| **Android Instrumentation Compile** | `cd future-you-android; .\gradlew.bat compileDebugAndroidTestKotlin` | **Failed**: `PhaseARuntimeAcceptanceTest.kt:45` (`stubAuthApi` missing `logout`) |
| **Local Tooling** | `gh.exe`, `adb.exe`, `supabase` | `gh.exe` and `adb.exe` present; `supabase` CLI not installed on PATH |

### Test Coverage Gaps
- No cross-platform JSON schema or content parity tests between `flashLessons.ts` / `playLevels.ts` and Android `FlashLessonsData.kt` / `PlayLevelsData.kt`.
- No shared golden scoring vector tests executed identically by Web Vitest and Android JUnit.
- No Room migration tests (`exportSchema = false`) verifying `1 -> 2 -> 3` upgrades.
- No automated Web `cloudProgress.ts` unit tests verifying `current_card_index`, `completed_at`, and `xp_events` union behavior.
- Broken `PhaseARuntimeAcceptanceTest.kt` prevents instrumentation build/run.
- Python `ai_engine/venv` is broken on this workstation due to missing Python 3.11 executable + missing `sentence_transformers` dependency in system Python.

---

## 10. Unknowns Requiring External Verification

1. **Live Supabase database schema & RLS state**: `supabase` CLI is not installed locally and production database credentials are not inspected; therefore it is unverified whether `20261218000001_add_learn_play_progress.sql` and earlier migrations have all been applied identically to live production, or whether `cron_secret` / vault secrets are set in production to override `'default-secret'`.
2. **Google Cloud OAuth & Play Signing SHA-1**: Production/debug keystore SHA-1 fingerprints and exact Google Cloud Console OAuth Android/Web Client ID allowlists cannot be verified from local repo files alone.
3. **Hosting environment variables**: Vercel and Render production environment variables (`VITE_SUPABASE_*`, `SUPABASE_SERVICE_ROLE_KEY`, CORS origins, AI engine URLs) cannot be inspected locally (and `.env` files are strictly off-limits).
4. **Live Android device / emulator execution**: Instrumented runtime E2E tests against live Supabase Auth and WorkManager require an emulator/device plus valid test credentials.

---

## 11. Recommended Implementation Sequence

1. **Stage 1**: Formalize boundaries and service responsibilities in `docs/architecture/ARCHITECTURE.md`.
2. **Stage 2**: Define `docs/architecture/CONTENT_CONTRACTS.md`, extract canonical Learn (18 lessons) and Play (18 levels + badges + scoring config) into `shared-content/`, build zero-dependency schema validation + cross-platform adapters for Website and Android, and verify fallback handling + unit tests on both clients.
3. **Stage 3**: Formalize `docs/architecture/SCORING_AND_PROGRESSION_CONTRACT.md`, create `shared-content/scoring/test-vectors.json`, align badge/XP edge cases, and pass identical golden test vectors in both Vitest and JUnit.
4. **Stage 4**: Document `docs/architecture/SUPABASE_DATA_CONTRACT.md`, regenerate/align `frontend/src/integrations/supabase/types.ts`, verify migration history & add any strictly additive/safe hardening migration (with rollback SQL, not executed on production), and document legacy migration cleanup.
5. **Stage 5**: Document `docs/architecture/SYNC_STRATEGY.md`; fix `cloudProgress.ts` (`current_card_index`, `completed_at`, `xp_events` union), `FlashLessonPage.tsx` persistence, `MiniGames.tsx` `LINE_SECONDS`, `Play.tsx` leaderboard mapping, `api.ts` duplicate client, and Android `LOCAL_SCOPE` account-switching isolation + Room `exportSchema`; add sync tests.
6. **Stage 6**: Document `docs/architecture/AUTHENTICATION_CONTRACT.md`; fix `PhaseARuntimeAcceptanceTest.kt` `logout` stub and `backup_rules.xml` DataStore exclusion; verify Kotlin instrumentation build and auth tests.
7. **Stage 7**: Add `.github/CODEOWNERS`, `.github/PULL_REQUEST_TEMPLATE.md`, and `docs/team/TEAM_WORKFLOW.md` (with safe `origin/main` reconciliation instructions avoiding force-push or auto-merge).
8. **Stage 8**: Add path-aware `.github/workflows/` CI checks covering shared content, scoring vectors, Web, Android, Backend, and Supabase SQL validation.
9. **Stage 9**: Replace stale root `AGENTS.md` with accurate cross-platform guidelines.
10. **Stage 10**: Run all local builds, typechecks, unit tests, schema checks, and Android compile checks cleanly; write `docs/architecture/IMPLEMENTATION_REPORT.md`.
