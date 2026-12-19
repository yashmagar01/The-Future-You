## Summary
<!-- Briefly describe what changed and why. -->

## Affected Areas
- [ ] `shared-content/` (requires `validate.mjs` + `sync-android-assets.mjs --check`)
- [ ] `frontend/` (React + Vite + TypeScript)
- [ ] `future-you-android/` (Kotlin + Jetpack Compose)
- [ ] `backend/` (Node.js / Python AI pipeline)
- [ ] `supabase-organized/` (migrations, RLS, Edge Functions)
- [ ] `docs/` / `.github/`

## Safety & Compatibility Checklist
- [ ] No `.env` files, API keys, service-role tokens, or signing keys committed.
- [ ] No destructive SQL or production migrations executed without explicit approval.
- [ ] No Room destructive migration fallback added.
- [ ] Cross-platform contracts preserved (Learn/Play IDs, scoring vectors, `sessionId` idempotency, RLS ownership).
- [ ] If `shared-content/` changed, Android assets were synced (`node shared-content/scripts/sync-android-assets.mjs`).
- [ ] Existing UI animations (including `LessonPlayer.tsx`) preserved unless explicitly requested.

## Verification Run
<!-- Paste exact commands, exit codes, and test counts. Separate mocked, local PG, physical-device, and production checks. -->
- Shared content:
- Frontend (`tsc`, `vitest`, `build`):
- Backend (`npm test`):
- Android (`testDebugUnitTest`, `assembleDebug`, `compileDebugAndroidTestKotlin`):
- Physical device / browser smoke test (if applicable):

## Rollback / Migration Notes
<!-- Required for any Supabase, Room, backend API, or Docker changes. -->
