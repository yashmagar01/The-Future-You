# Synchronization Strategy

> Authoritative offline-first synchronization, merge, conflict-handling, and account-isolation contract for *The Future You* across Website (`frontend/`) and Native Android (`future-you-android/`).
>
> Related docs: [ARCHITECTURE.md](./ARCHITECTURE.md), [SUPABASE_DATA_CONTRACT.md](./SUPABASE_DATA_CONTRACT.md), [SCORING_AND_PROGRESSION_CONTRACT.md](./SCORING_AND_PROGRESSION_CONTRACT.md).

---

## 1. Core Principles (No Generic Last-Write-Wins)

| Domain | Merge Rule | Conflict / Stale-Data Safety |
|---|---|---|
| **Learn Progress (`learn_progress`)** | `done = local.done \|\| remote.done`, `stars = max`, `xp = max`, `current_card_index = max`, `completed_at = earliest` | Web `syncLearnProgressWithSupabase` preserves remote `current_card_index` and earliest `completed_at`. |
| **Play Level Progress (`play_level_progress`)** | `best_score = max`, `stars = max`, `attempts = max`, `status = completed > available > locked`, `completed_at = earliest` | Older client state cannot lower a best score or un-complete a level. |
| **Play User State (`play_user_state`)** | `badges = union`, `badge_dates = earliest per badge`, `claimed_sessions = union`, `xp_events = union (max per sessionId)`, `xp = max(local, remote, legacyBase + sum(xp_events))`, `longest_streak = max`, `streak = latest last_active_date (max on tie)` | Offline rewards from Web and Android merge without loss or double-counting. |
| **Play Score Leaderboard (`play_scores` / RPC)** | Backend validates canonical score/stars and commits atomically via `submit_play_score` RPC with `(user_id, session_id)` idempotency | Same `(user_id, session_id)` on same level returns `alreadyClaimed = true, rewardXp = 0`; cross-level reuse returns HTTP `409`. |

---

## 2. Android Sync Architecture (`future-you-android/`)

- **Local persistence:** Room `FutureYouDatabase` (`version = 5`), explicit migrations `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`, `MIGRATION_4_5` registered through the shared production builder (`ALL_MIGRATIONS`; Hilt uses `getInstance`), **zero destructive fallback**.
  - `MIGRATION_4_5` adds 21 durable Reflections video columns (`userScope`, `publicMediaUri`, `publicExportFileName`, `mimeType`, `fileSizeBytes`, `mediaValidationState`, `publicExportState`, `processingState`, `uploadProgressPercent`, `stutterCount`, `analysisVersion`, `analysisJson`, `serverErrorCode`, `notifiedAt`, `lastNotifiedEvent`, `isVideo`, `videoWidth`, `videoHeight`, `hasAudioTrack`, `hasVideoTrack`, `lastSyncAt`), promotes legacy rows (`overallScore > 0 AND syncStatus = 'LOCAL_CAPTURED'`) to `COMPLETED`, and creates indices `index_recordings_userScope_createdAt`, `index_recordings_syncStatus_createdAt`, and `index_recordings_publicExportState`.
- **Reflections media export (`MediaExportManager.kt`):**
  - Directory: `Internal Storage/Movies/future-you/` (`RELATIVE_PATH = Movies/future-you`).
  - Deterministic filename: `reflection_YYYYMMDD_HHmmss_<6-hex-id>.mp4` (never changes on retry; checks existing URI & MediaStore row to avoid duplicates).
  - API 29+: `MediaStore.Video.Media` with `IS_PENDING = 1 -> 0` streaming copy (64 KB buffer), byte-count verification, and checked `resolver.update` return count. API 24–28: `WRITE_EXTERNAL_STORAGE` runtime check + `.part` atomic rename + `MediaScannerConnection.scanFile`.
  - Safe deletion verifies `^reflection_\d{8}_\d{6}_[0-9a-f]{6}\.mp4$` ownership before removing any public entry.
- **Reflections upload & processing sync (`RecordingSyncRepository.kt`, `RecordingSyncWorker.kt`):**
  - Unique WorkManager job `"recording_sync_$recordingId"`, `NetworkType.CONNECTED`, exponential backoff (`30s` base), capped retries (`MAX_WORKER_RETRIES = 5` upload failures, `MAX_POLL_WORKER_RETRIES = 24` poll cycles).
  - Guarded `updateIfExists` updates under per-recording `Mutex` prevent deleted recordings from resurrecting.
  - Permanent HTTP rejections (`400`, `403`, `413`, `415`, `422`) transition to `PERMANENT_FAILURE` (never infinitely retried); `401` after forced refresh transitions to `AUTH_REQUIRED`; offline `IOException` transitions to `WAITING_FOR_NETWORK`.
  - Real byte-level progress via `ProgressRequestBody` (32 KB chunks, throttled); zero fake AI-processing percentages.
  - Account isolation: `FutureYouApplication` only retries pending uploads for the active signed-in `userScope` (skips `LOCAL_SCOPE`), `HomeViewModel` / `ProgressViewModel` / `ProfileViewModel` / `AnalysisViewModel` / `RecordingViewModel.updateProfileStats` all enforce `userScope`, and `retryAfterSignIn(userId)` claims anonymous guest `LOCAL_SCOPE` rows and resets `AUTH_REQUIRED` rows for `userId` only.
  - Notifications (`ReflectionNotificationManager.kt`): 3 channels (`reflection_analysis_ready`, `reflection_status_updates`, `reflection_action_required`), `POST_NOTIFICATIONS` gated on API 33+, `futureyou://analysis/{recordingId}` deep link, atomic dedup via `markNotifiedIfChanged`.
- **Pending Play Score Queue (`pending_play_score_sync`):**
  - `syncState`: `PENDING` | `CONFLICT_FAILED` | `SYNCED`.
  - Transient errors (`408`, `429`, `5xx`, `IOException`): remain `PENDING`, retry with bounded exponential backoff (`30s` base, `MAX_AUTO_RETRY_ATTEMPTS = 5`) via WorkManager (`ProgressSyncWorker`).
  - `401` (`AUTH_EXPIRED`) after forced refresh: row preserved in `PENDING`, worker returns `Result.failure()`, UI surfaces `AUTH_REQUIRED`.
  - Permanent `409` / `4xx`: quarantined to `CONFLICT_FAILED`, original `sessionId` and payload preserved, excluded from automatic retry queries, surfaced in Play (`CONFLICT_FAILED` banner) and Learn (`Sync issue` chip).
- **Account Isolation (`LOCAL_SCOPE`):**
  - Signed-out progress writes under `LOCAL_SCOPE = "local"`.
  - On sign-in, `mergeLocalScopeIntoUser(userId)` merges `LOCAL_SCOPE` into `userId` and **clears migrated `LOCAL_SCOPE` rows** (`deleteLearnProgressForScope`, `deletePlayLevelProgressForScope`, `deletePlayUserStateForScope`) and re-scopes `pending_play_score_sync` rows — preventing a subsequent account signing in on the same device from inheriting the previous user's offline progress.

---

## 3. Website Sync Architecture (`frontend/`)

- **Single Supabase client:** `frontend/src/lib/api.ts` re-exports `supabase` and `supabaseUrl` from `@/integrations/supabase/client` (eliminates duplicate GoTrue client / session lock races across `api.ts` and `analytics.ts`).
- **Durable pending queue (`pendingPlayScores.ts`):** Keyed per `userId`, preserves original `sessionId` across retries, surfaces storage persistence failures via `xpBreakdown`.
- **Leaderboard contract (`Play.tsx`):** Consumes actual `api.fetchLeaderboard` shape (`user_id`, `name`, `score`, `stars`, `xp`, `recorded_at`, `demo`), computing `isMe = Boolean(user?.id && entry.user_id === user.id)`.
- **Learn cloud sync (`cloudProgress.ts`):** Typed directly against `Database['public']['Tables']['learn_progress']`, preserves remote `current_card_index` and earliest `completed_at`.
- **Learn card/block persistence (`learnProgress.ts` + `LearnLessonPage.tsx` + `LearnCourse.tsx`):** Implemented on the reconciled `/learn/:lessonId` course route.
  - Local storage keys are scoped per Supabase UUID (or `anon` when signed out): `learn:<userId|anon>:<canonicalLessonId>` and `learn:<userId|anon>:last-active`.
  - Every section advance persists `currentCardIndex = max(prev, next)` immediately (offline-safe) and resumes at the clamped index on remount; cloud upsert is debounced (`1.5s`) and flushed on `online`, `visibilitychange`, unmount, completion, and user switch.
  - Completion sets sticky `done = true` once and preserves the earliest valid `completedAt`; records merge monotonically (`max` index/stars/xp, earliest timestamp, `done || done`).
  - Legacy unscoped `learn:<id>` keys, PR #33 long-slug aliases, shared-content legacy aliases, and `learn:last-active` migrate once into the active scope (including first sign-in migration of `anon` progress, with `anon` keys deleted so a second account cannot inherit them).
  - Failed Supabase sync (`syncLearnProgressWithSupabase` returns `null`) keeps the local state and per-user pending queue (`learn-pending-sync:<userId>`) for idempotent retry; successful sync clears the queue and canonicalizes any cloud alias IDs into canonical lesson IDs.

---

## 4. Deferred Items and Constraints

- **Legacy Learn routes:** `/learn/<legacy-id>` and `/learn/flash/:id` redirect through canonical/shared-content alias maps to `/learn/:lessonId`. The prototype `FillerWordsLesson.tsx` / `PaceLesson.tsx` route files remain in the repository but are no longer mounted; voice-demo assets are not part of the current build.
- **Room `exportSchema = true`:** Currently `false` in `FutureYouDatabase.kt` (schema/column parity is verified by `RoomMigrationUnitTest` and `RoomMigration4To5Test`). Enabling `room.schemaLocation` JSON snapshots can accompany the next schema bump.
- **Intentional account resets:** Generic monotonic merge never deletes progress; explicit reset flows must use a dedicated authenticated API/RPC action outside background sync.
