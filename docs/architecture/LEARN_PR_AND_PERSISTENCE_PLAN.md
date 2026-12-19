# Learn PR Reconciliation & Card-Level Persistence Plan

> Read-only integration plan covering open PRs `#33` and `#25` plus the follow-up Web Learn persistence implementation. Neither PR has been merged, closed, retargeted, or modified, and no Learn source files were changed in this pass.

---

## 1. Open Pull Requests Comparison

| Field | PR `#33` | PR `#25` |
|---|---|---|
| **Title** | `feat(learn): introduce structured 18-lesson course experience` | `Learn: card colours, voice demo avatars and new Learn page` |
| **Author** | `@anjalikhonde` | `@anjalikhonde` |
| **Branch / Head SHA** | `feat/learn-course-redesign` (`4caff02bcd73a4f6768bfaef27146d677153db27`) | `feat/learn-ui-polish` (`dc1344ef6149fa2f71bb1e024b0eb6551c31a929`) |
| **Base** | `main` (`8f540f0f01038e3beab8ab5986dbd12d42068fa6`) | `main` (`8f540f0f` current base; review notes older commit ancestry) |
| **State / Mergeable** | `OPEN`, `MERGEABLE` | `OPEN`, `MERGEABLE` |
| **Changed files** | **21 files** (deletes `FlashLessonPage.tsx` + 6 legacy `*Lesson.tsx` pages; adds `LearnCourse.tsx`, `LearnDiagram.tsx`, `LearnWorkspace.tsx`, `LearnLessonPage.tsx`, `learnProgress.ts`, 4 test files; modifies `App.tsx`, `Learn.tsx`, `flashLessons.ts`, `learnTypes.ts`, `frontend/Docs/learn-content.md`) | **12 files** (adds 7 MP3 files under `frontend/public/audio/`; modifies `.gitignore`, `LessonPlayer.tsx`, `flashLessons.ts`, `learnTypes.ts`, `Learn.tsx`) |
| **Reviews / Threads** | `0` reviews | `1` owner review (`COMMENTED`, `2026-12-13`): requests (1) sync with current `main`, (2) align lesson order to canonical 18-lesson Play ladder, (3) regression tests for voice-demo card, variants, playback, and audio cleanup, (4) fresh `tsc`, ESLint, Vitest, build, and browser voice-demo test |
| **CI / Vercel Status** | Vercel `FAILURE` (team authorization required); no GitHub Actions run yet | Vercel `FAILURE` (team authorization required); no GitHub Actions run yet |

---

## 2. File Overlap & Architectural Conflict Analysis

- **Direct file overlaps between PR `#33` and PR `#25`:**
  1. `frontend/src/pages/Learn.tsx`
  2. `frontend/src/data/flashLessons.ts`
  3. `frontend/src/data/learnTypes.ts`
- **Structural overlap:** PR `#33` **deletes** `FlashLessonPage.tsx` and replaces the lesson flow with `LearnLessonPage.tsx` + `LearnWorkspace.tsx` + `learnProgress.ts`, whereas PR `#25` invests heavily in `LessonPlayer.tsx` (`+401/-52`) and 7 voice-demo MP3 assets.
- **Cross-platform (`android` branch) conflict:** On `android`, `frontend/src/data/flashLessons.ts` and `learnTypes.ts` are thin adapters consuming canonical **`shared-content/learn/lessons.json`** (mirrored to Android assets). Both PRs edit `flashLessons.ts` directly against `main` (which predates `shared-content/`). **Neither PR should be merged directly onto `android` or `main` without migrating any accepted lesson text/metadata into `shared-content/learn/lessons.json`.**

---

## 3. Recommended Integration Order

1. **Choose the canonical Learn UI direction first (owner decision):**
   - **Option A (Recommended if adopting the structured course):** Select PR `#33` as the new Learn shell (`LearnCourse.tsx`, `LearnWorkspace.tsx`, `LearnLessonPage.tsx`), harvest PR `#25`'s 7 audio assets + voice-demo ideas if desired, and close/supersede PR `#25` cleanly.
   - **Option B (Recommended if keeping `LessonPlayer.tsx`):** Finish PR `#25`'s 4 outstanding owner review items first (sync with `main`, align 18-lesson order to Play ladder, add voice-demo/cleanup regression tests, run fresh `tsc`/ESLint/Vitest/build/browser test), then rebase/re-scope PR `#33` to avoid deleting `FlashLessonPage.tsx`.
2. **Preserve `shared-content/` as single source of truth:** Port any accepted Learn metadata/ordering/audio-demo fields into `shared-content/learn/lessons.json`, bump `shared-content/version.json`, run `validate.mjs` + `sync-android-assets.mjs`, and verify Android renders unsupported/optional web-only fields safely (no crash on older APKs).
3. **Preserve legacy route aliases:** If PR `#33`'s deletion of the 6 legacy `*Lesson.tsx` pages is accepted, verify `App.tsx` redirects legacy routes (`/learn/posture-and-body-language`, etc.) cleanly to canonical lesson IDs (`CONTENT_CONTRACTS.md` Section 2).
4. **Verify via `CI required gate`:** Ensure the reconciled PR runs against the updated `.github/workflows/ci.yml` (`CI required gate` green) and receives Vercel preview authorization before merge.

---

## 4. Web Learn Card-Level Progress Persistence Plan (Do Not Implement Until Step 1 Above Resolves)

Target whichever lesson page survives (`FlashLessonPage.tsx` OR `LearnLessonPage.tsx` / `learnProgress.ts`):

1. **Canonical record key & storage:**
   - Key local storage by `${userId ?? 'local'}` + canonical `lessonId` (resolved via `resolveCanonicalLearnId`) so switching accounts on a shared browser cannot leak local progress.
   - Store `{ done, stars, xp, currentCardIndex, completedAt, updatedAt }` matching `CloudLearnProgressRow` in `frontend/src/lib/cloudProgress.ts`.
2. **Card-level resume:**
   - On lesson mount: load local record (and trigger non-blocking `syncLearnProgressWithSupabase` when signed in); initialize active card index to `clamp(saved.currentCardIndex, 0, lesson.cards.length - 1)`.
   - On card advance (`Back`/`Next` or step selection): persist `currentCardIndex = Math.max(prev, nextIndex)` locally immediately; debounce cloud upsert (`~1.5s`) and flush on `visibilitychange` / unmount.
3. **Completion timestamp & monotonic merge:**
   - When reaching the closing `recap` card (or explicit Complete action): mark `done = true`, preserve `completedAt = prev.completedAt ?? new Date().toISOString()`, award canonical stars/XP once.
   - Reuse `syncLearnProgressWithSupabase` (already strictly typed and tested in `cloudProgressMerge.test.ts` to keep `max(currentCardIndex)`, `max(stars)`, `max(xp)`, `done || done`, and earliest `completedAt`).
4. **Offline & retry behavior:**
   - Local storage writes succeed immediately offline with zero UI blocking.
   - On failed cloud upsert (`returns null`), keep dirty flag set for that `userId` and retry on next `online` event / lesson reopen / `Learn.tsx` load.
   - Retries must remain idempotent (`onConflict: 'user_id,lesson_id'`, monotonic merge).
5. **Account switching & isolation:**
   - On sign-out: clear active in-memory lesson state and stop pending debounced timers scoped to the outgoing `userId`.
   - On sign-in: migrate `'local'`-scoped progress into `userId` **once** and delete the migrated `'local'` keys so a subsequent account signing in cannot inherit them (matching Android's Stage 5 fix).
6. **Required regression tests (Vitest):**
   - Start lesson, advance to card 4, unmount & remount → resumes at card 4.
   - Complete lesson at `T1`, revisit and sync at `T2` → `completedAt` stays `T1`.
   - Offline advance → upsert fails → reconnect retry succeeds without regressing `currentCardIndex`.
   - Account A progress → sign out → Account B opens same lesson → starts at card 0 (no leakage).
   - Duplicate/concurrent sync with stale lower `currentCardIndex` → preserved at highest index.
