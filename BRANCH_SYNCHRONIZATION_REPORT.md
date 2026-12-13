# Branch Synchronization Report — Phase 4.1 into `main` and `regain/next-phase`

## 1. Original Branch Graph (Before Synchronization)
```
3881b85 (main, origin/main) Merge PR #27 (Play leaderboard Supabase persistence)
  └── 67e85e3 Merge PR #26 (integration/regain-main; includes 7a50b9c origin/Regain)
        └── 0fa3758 (regain/next-phase) Phases 1-3 + Supabase grants
              └── 67b1348 (fix/recording-and-ai-calibration, Phase 4)
                    └── 67f93e0 (fix/scoring-reliability-availability, Phase 4.1)
```
Backup refs were created locally under `refs/backups/sync-20261211/{main,origin-main,regain-next-phase,origin-Regain,phase4,phase4_1}` prior to any merge.

## 2. Final Branch Graph
```
df26763 (main, origin/main) Merge PR #31 from yashmagar01/regain/next-phase
  ├── 3881b85 (previous main)
  └── 184a15a (regain/next-phase prior to report) Merge PR #29 (Phase 4.1)
        ├── e2ff30a Merge PR #28 (Phase 4)
        │     ├── 0fa3758 (previous regain/next-phase)
        │     └── 67b1348 (fix/recording-and-ai-calibration)
        └── 67f93e0 (fix/scoring-reliability-availability)

7a50b9c (origin/Regain, backup/Regain-before-main-integration) — preserved untouched
```

## 3. Local and Remote HEADs

| Branch | Local HEAD | Remote HEAD (`origin`) | Status |
|---|---|---|---|
| `main` | `df26763049becb31effdc8691296681c4d5bd195` | `df26763049becb31effdc8691296681c4d5bd195` | Synchronized |
| `regain/next-phase` | Active dev branch (report commit on top of `184a15a`) | Synchronized via push | Active dev |
| `fix/recording-and-ai-calibration` | `67b13488622a7389074233f63cc736ee0555141c` | `67b13488622a7389074233f63cc736ee0555141c` | Preserved |
| `fix/scoring-reliability-availability` | `67f93e043d7db9522ad7e0d6aa3b23372c53855b` | `67f93e043d7db9522ad7e0d6aa3b23372c53855b` | Preserved |
| `Regain` | `backup/Regain-before-main-integration` (`7a50b9c559ad12548f6c510aaf983b20676053df`) | `7a50b9c559ad12548f6c510aaf983b20676053df` | Untouched historical |

## 4. Commits Integrated
- Phase 1–3 (`6723b03..0fa3758`): AI Phase 1/2 pipeline contracts, native Android authenticated upload/Room sync (`future-you-android/`), frontend integration fixes, and Supabase schema/grant migrations.
- Phase 4 (`93d7ced..67b1348`): `VideoRecorder` object URL lifecycle, partial-tail pace calculation (`MIN_RELIABLE_BUCKET_SEC = 4.0`), offline `faster-whisper` cache loading, and structure-score archetype tests.
- Phase 4.1 (`c6600c5..67f93e0`): Explicit insufficient WPM variance (`wpm_std_dev = null` when `< 2` reliable buckets), unvalidated sentence similarity separated from `structureScore`, unreliable `< 4.0s` timeline buckets marked `wpm: null`, and UI/PDF unavailable states.

## 5. Pull Requests Created & Merged
- **PR #28**: `fix/recording-and-ai-calibration` → `regain/next-phase` (merged as `e2ff30a436f58c1122bb7fb77d3c30ce50c96261`).
- **PR #29**: `fix/scoring-reliability-availability` → `regain/next-phase` (merged as `184a15a1fa69d93125fb1906518a7f9727dc2d7f`).
- **PR #31**: `regain/next-phase` → `main` (merged as `df26763049becb31effdc8691296681c4d5bd195`).
- Open teammate PR #25 (`anjalikhonde:feat/learn-ui-polish`) was left untouched.

## 6. Features Preserved from `main`
Play Mode mini-games and leaderboard persistence, Learn Mode and 18 flashcard lessons, `LessonPlayer`, certificates, authentication, and legacy `android/` were all preserved intact.

## 7. Original `Regain` Branch Reconciliation Status
`git merge-base --is-ancestor origin/Regain origin/main` exited `0`, and `git diff --diff-filter=D --name-only origin/Regain..regain/next-phase` returned zero files. All meaningful work from `origin/Regain` (`7a50b9c`) was already integrated via PR #26; `origin/Regain` was preserved untouched.

## 8. Conflict Resolutions
Zero merge conflicts occurred across PR #28, PR #29, and PR #31 (strict linear ancestry).

## 9. Combined Verification Results (on consolidated `regain/next-phase` `184a15a`)
- Python worker tests (`worker_test.py`): 5/5 passed (exit `0`).
- AI engine tests (`test_text_analysis.py`): 3/3 passed (exit `0`).
- Backend Vitest (`npm test`): 3 files, 33/33 passed (exit `0`).
- Frontend TypeScript (`npx tsc --noEmit`), ESLint (`npm run lint`), Vitest (`5` files, `33/33` passed), and `vite build`: all exit `0`.
- Android (`.\gradlew.bat testDebugUnitTest assembleDebug`): `BUILD SUCCESSFUL` (exit `0`).
- **Live Supabase / Device Integration**:
  - Physical Android device test: **Not tested** (no device/AVD attached).
  - Live Supabase E2E on `184a15a`: `task-1020`/`task-1042` surfaced an operational race where the previously deployed `process-recordings` Edge Function on `lgfrnuzuyammbqxcqgyo` (triggered by `invoke_processing_worker` cron) wrote placeholder `75` scores before the local Node worker claimed the job; `task-1066` hit a transient `fetch failed` on Storage upload.

## 10. Remaining Divergence & Blockers
- **Windows NTFS reflog quirk**: Local `.git/logs/refs/remotes/origin/Regain` blocks `git fetch` from updating `refs/remotes/origin/regain/next-phase` locally, though `git push origin regain/next-phase` and `git fetch --no-tags origin refs/heads/regain/next-phase` work cleanly.
- **Deployed Edge Function vs Git**: `supabase-organized/supabase/functions/process-recordings/index.ts` is deprecated (`410`) in Git, but the old deployed version on `lgfrnuzuyammbqxcqgyo` remains active until redeployed/disabled by the owner.
- **Pending Acceptance**: Physical Android device testing and human-recording AI calibration remain open.
