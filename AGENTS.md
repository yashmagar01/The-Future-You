# The Future You

AI communication-coaching platform spanning Website (`frontend/`), Native Android (`future-you-android/`), Canonical Shared Content (`shared-content/`), Backend AI Processing (`backend/`), and Supabase (`supabase-organized/`).

## Repository Layout
- `frontend/` — React + Vite + TypeScript + Tailwind + shadcn/ui website (dev port `8080`).
- `future-you-android/` — Native Kotlin + Jetpack Compose + Room + WorkManager + Hilt Android app.
- `shared-content/` — Single canonical source for Learn (`18` lessons), Play (`18` levels, `35` badges), scoring config, `10` ranks, JSON Schemas, and golden test vectors.
- `backend/` — Node.js API & worker (`backend/local-processor/server.js`) and Python speech/NLP engine (`backend/ai_engine/`).
- `supabase-organized/supabase/migrations/` — Canonical PostgreSQL migrations, RLS policies, grants, and RPCs (`23` migrations). Do **not** use legacy `supabase-organized/migrations/`.
- `docs/architecture/` — Authoritative architecture and contract docs (`ARCHITECTURE.md`, `AUTHENTICATION_CONTRACT.md`, `CONTENT_CONTRACTS.md`, `SCORING_AND_PROGRESSION_CONTRACT.md`, `SUPABASE_DATA_CONTRACT.md`, `SYNC_STRATEGY.md`).
- `docs/development/` — `SETUP.md`, `TESTING.md`.
- `docs/team/TEAM_WORKFLOW.md` — Branch, PR, and migration workflow.
- `docs/deployment/` — `DEPLOYMENT.md`.
- `.github/` — `CODEOWNERS`, PR template, and path-aware CI workflow (`ci.yml`).

## Cross-Platform Rules
- **Branch discipline:** `main` is the only active development branch. Work on short-lived feature branches off `main` and merge through a PR into `main`; never force-push, rewrite history, or reuse the legacy `android` branch. Do not merge or close unrelated open PRs without approval.
- **Docs policy:** One authoritative document per subject; no historical audits, phase reports, or retired-architecture docs in the active tree. Delete obsolete docs (Git history preserves them) and update the existing owner document instead of adding a new report. Keep component READMEs and architecture contracts in sync with code.
- **Shared content is canonical:** Edit Learn/Play/scoring definitions only in `shared-content/`, then run:
  - `node shared-content/scripts/validate.mjs`
  - `node shared-content/scripts/sync-android-assets.mjs`
  - `node shared-content/scripts/sync-android-assets.mjs --check`
- **Learn card contract:** Lessons have at least `7` cards starting with `hook` and ending with `recap` (extra `flip` cards are allowed; lessons 4/5/9/12 have 9/8/8/8 cards). Preserve `frontend/src/components/learn/LessonPlayer.tsx` design and animations unless explicitly requested.
- **Learn course:** `frontend/src/pages/Learn.tsx` is the web course welcome page and `/learn/:lessonId` renders `LearnLessonPage`/`LearnCourse` from the canonical `shared-content/learn/course-blocks.json`, which is synced to Android assets by `shared-content/scripts/sync-android-assets.mjs`. Canonical IDs remain `seven-cs`, `eye-contact-body-language`, `prep-structure`, `storytelling-car`; `tone-and-expression` resolves to `using-humor` (and other legacy URLs redirect via alias maps). Persist web progress through `frontend/src/data/learnProgress.ts` (user-scoped local cache + pending sync queue + `cloudProgress.ts`).
- **Supabase & scoring trust:** Never trust client-supplied XP as authoritative. `public.submit_play_score` RPC (`service_role` only) owns leaderboard/ledger writes. Never run production migrations or deployments without explicit approval.
- **Single Supabase client (Web):** Import `supabase` from `@/integrations/supabase/client` (re-exported by `@/lib/api`). Do not instantiate extra GoTrue clients.
- **Offline safety (Android):** Never add `.fallbackToDestructiveMigration()` to Room. Exclude `datastore/future_you_auth.preferences_pb` from backup/transfer rules. Clear migrated `LOCAL_SCOPE` rows on sign-in so accounts stay isolated.
- **Secrets:** Never read, print, or commit `.env*` files, API keys, service-role tokens, or signing credentials.
- **Dependencies:** Do not add new libraries without explicit justification and approval. Backend installs use `pnpm` only.

## Verification Commands
- Shared content: `node shared-content/scripts/validate.mjs; node --test shared-content/scripts/validate.test.mjs; node shared-content/scripts/sync-android-assets.mjs --check`
- Frontend: `cd frontend; npx tsc --noEmit; npm test -- --run; npm run build`
- Backend: `cd backend/local-processor; pnpm test`
- Local PostgreSQL RPC/RLS: `node --test supabase-organized/tests/stage3_real_postgres.test.mjs`
- Android: `cd future-you-android; .\gradlew.bat testDebugUnitTest assembleDebug compileDebugAndroidTestKotlin --console=plain`
- Physical Android device: `adb devices -l` then target an explicit serial with `$env:ANDROID_SERIAL='<serial>'`
