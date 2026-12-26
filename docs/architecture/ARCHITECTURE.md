# Cross-Platform Architecture

> Authoritative architecture for *The Future You* across Website (`frontend/`), Native Android (`future-you-android/`), Shared Contracts (`shared-content/`), Supabase (`supabase-organized/`), and Backend AI Services (`backend/`).

---

## 1. Architectural Principles

1. **Preserve Native Client Strengths**: Website remains React + Vite + TypeScript; Android remains Kotlin + Jetpack Compose + Room + WorkManager. Neither client embeds the other.
2. **Single Canonical Domain Content**: Learn lessons, Play levels, badges, scoring parameters, progression constants, and validation schemas live once under `shared-content/` and are consumed through thin platform adapters.
3. **Single Cloud Identity & Progress Source of Truth**: Both clients authenticate into the same Supabase project so identical users resolve to the same `auth.users.id` UUID, reading/writing user-owned progress in PostgreSQL under Row Level Security (RLS).
4. **Preserve Specialized AI Pipeline**: Recording processing and speech/NLP analysis remain in `backend/local-processor` + `backend/ai_engine` behind authenticated HTTP APIs rather than being rewritten into Edge Functions.
5. **Offline-First Android with Idempotent Cloud Sync**: Android persists locally in Room (`FutureYouDatabase`) and synchronizes via WorkManager (`ProgressSyncWorker`) using monotonic merges and idempotent event IDs.
6. **Backward Compatibility & Controlled Degradation**: Clients validate content versions and gracefully handle unsupported `gameKind` or unknown card types without crashing older installed APKs.

---

## 2. System Boundaries & Diagram

```mermaid
flowchart LR
    subgraph Clients["Native & Web Clients"]
        WEB["Website Client (React + TypeScript + Vite)"]
        AND["Android Client (Kotlin + Compose + Room + WorkManager)"]
    end

    subgraph Contracts["Shared Repository Contracts (shared-content/)"]
        SC_LEARN["learn/lessons.json"]
        SC_PLAY["play/levels.json"]
        SC_SCORE["scoring/play-scoring.json & progression.json"]
        SC_SCHEMA["schemas/*.schema.json & version.json"]
        SC_VEC["scoring/test-vectors.json"]
    end

    subgraph Cloud["Shared Cloud Platform (Supabase)"]
        AUTH["Supabase Auth (Google ID Token / OAuth / Email)"]
        PG["PostgreSQL + RLS (profiles, learn_progress, play_level_progress, play_user_state, play_scores, recordings, feedback)"]
        STOR["Supabase Storage (recordings bucket)"]
        EDGE["Edge Functions (onboard, record-prepare, record-complete, track-event)"]
    end

    subgraph Backend["Processing & AI Backend (backend/)"]
        NODE["Node Local Processor (backend/local-processor/server.js)"]
        PY["Python AI Engine (backend/ai_engine/)"]
    end

    SC_LEARN --> WEB
    SC_PLAY --> WEB
    SC_SCORE --> WEB
    SC_LEARN --> AND
    SC_PLAY --> AND
    SC_SCORE --> AND

    WEB -->|"Auth SDK / REST + JWT"| AUTH
    AND -->|"Credential Manager + id_token"| AUTH
    WEB -->|"Typed Cloud Adapter"| PG
    AND -->|"ProgressSyncRepository + Retrofit"| PG
    WEB --> STOR
    AND --> STOR
    WEB --> EDGE
    AND --> EDGE

    WEB -->|"Bearer JWT + Media/Text/Leaderboard APIs"| NODE
    AND -->|"Bearer JWT + Media/Leaderboard APIs"| NODE
    NODE -->|"Subprocess / Pipeline"| PY
    NODE -->|"service_role Verified Writes"| PG
```

---

## 3. Component Responsibilities

### A. Website (`frontend/`)
Owns:
- React UI rendering, responsive desktop/mobile layout, Tailwind + shadcn/ui components, and Framer Motion animations (`LessonPlayer.tsx`, `MiniGameModal.tsx`, `MiniGames.tsx`).
- Browser routing (`App.tsx`), React contexts (`AuthContext.tsx`, `PlayContext.tsx`), and single shared Supabase client (`frontend/src/integrations/supabase/client.ts`).
- Website shared-content adapter (`frontend/src/lib/shared-content/`) consuming canonical `shared-content/` data and mapping legacy Learn routes (`learnLessons` aliases) without breaking existing URLs.
- Website progress cloud adapter (`frontend/src/lib/cloudProgress.ts`) backed by generated/aligned types (`frontend/src/integrations/supabase/types.ts`).

Must NOT:
- Hardcode duplicate authoritative Learn/Play catalogs outside `shared-content/`.
- Instantiate secondary Supabase Auth clients or hold `service_role` keys.

### B. Native Android (`future-you-android/`)
Owns:
- Native Jetpack Compose UI (`presentation/`) and ViewModels (`PlayViewModel`, `LearnViewModel`, `ProfileViewModel`, `AnalysisViewModel`).
- Android hardware integration (camera/microphone recording, permissions) and native Google Credential Manager auth (`GoogleCredentialSignInManager.kt`, `AuthNonce.kt`, Keystore-backed `AuthTokenCipher.kt`).
- Offline-first Room persistence (`FutureYouDatabase.kt`, explicit migrations) and retry-safe WorkManager synchronization (`ProgressSyncWorker.kt`, `ProgressSyncRepository.kt`, `ProgressMerger.kt`).
- Android shared-content loader reading packaged canonical `shared-content/` JSON assets (`app/src/main/assets/shared-content/` synced and verified from `shared-content/`).

Must NOT:
- Embed Google Web Client Secrets, Supabase `service_role` keys, or unencrypted tokens in Auto Backup (`backup_rules.xml` must exclude DataStore auth prefs).
- Silently wipe local Room data on schema updates.

### C. Shared Content & Contracts (`shared-content/`)
Owns:
- Canonical Learn lessons (`shared-content/learn/lessons.json`) — all 18 lessons, legacy ID alias map, and ordered card sequences.
- Canonical Play levels & badges (`shared-content/play/levels.json`) — all 18 levels, difficulty tiers, game mechanics, and badge definitions.
- Shared scoring thresholds, rank tiers, streak rules, XP constants (`shared-content/scoring/play-scoring.json`, `progression.json`), and deterministic cross-platform assertions (`shared-content/scoring/test-vectors.json`).
- JSON Schemas (`shared-content/schemas/`) and semantic content versioning (`shared-content/version.json`).

### D. Supabase (`supabase-organized/`)
Owns:
- User identity (`auth.users`) and user profiles (`profiles`).
- Authoritative user-owned progress tables: `learn_progress`, `play_level_progress`, `play_user_state`.
- Global/session leaderboard submissions (`play_scores`) and recording/coaching tables (`recordings`, `feedback`, `transcripts`, `habits`, `habit_logs`, `companion_messages`, `reflections_memories`, `events_analytics`, etc.).
- Strict RLS policies ensuring user isolation and canonical migrations exclusively under `supabase-organized/supabase/migrations/`.

### E. Node & Python Backend (`backend/`)
Owns:
- Video/audio recording ingestion, transcription orchestration, and NLP/speech evaluation (`backend/local-processor/server.js`, `backend/ai_engine/`).
- JWT verification against Supabase JWKS/Auth, authoritative server-side Play evaluation (`backend/local-processor/scoring.js`), and server-mediated `play_scores` leaderboard queries/submissions.

---

## 4. Key Architectural Decision Records (ADRs)

| ID | Decision | Rationale |
|---|---|---|
| **ADR-001** | Keep canonical content in repo `shared-content/` JSON files rather than PostgreSQL-only dynamic CMS | Works 100% offline on Android cold launch, enables strict Git PR review/CODEOWNERS across all 4 engineers, supports CI schema & parity tests, and avoids latency or partial-load bugs while keeping `contentVersion` ready for future remote overlays. |
| **ADR-002** | Preserve Node/Python AI backend outside Supabase Edge Functions | `backend/ai_engine/` depends on Python ML/NLP libraries (`sentence_transformers`, audio processing) incompatible with Deno Edge runtimes. |
| **ADR-003** | Separate progress persistence (`play_level_progress`, `play_user_state`, `learn_progress`) from leaderboard history (`play_scores`) | Progress state requires monotonic union merges and `xp_events` deduplication; leaderboard tracks ranked score submissions mediated safely by backend/RLS. |
| **ADR-004** | Retain legacy Website Learn URLs via alias mapping rather than changing URLs | Preserves bookmarks, analytics continuity, and existing route links in `App.tsx` while routing completion to canonical `learn_progress` IDs. |
| **ADR-005** | Sync Android assets (`assets/shared-content/`) directly from `shared-content/` and enforce parity in CI & unit tests | Avoids fragile Gradle cross-directory asset sourceSets on Windows while guaranteeing exact byte/content parity via deterministic sync + CI drift check. |
| **ADR-006** | Video-first Android Reflections with independent MediaStore export (`Movies/future-you/`) and WorkManager upload | Keeps user media safe locally across rotation, offline states, process death, and backend outages; neither public export nor backend upload blocks the other. |
| **ADR-007** | WorkManager-backed local notifications with deep links (`futureyou://analysis/{id}`) until FCM deps/credentials are approved | Avoids adding unapproved Firebase dependencies (`firebase-messaging` / `firebase-admin` / `google-services` Gradle plugin) while delivering deduplicated completion and action-required notifications. |

---

## 5. Android Reflections Video Lifecycle & Notification Flow

```mermaid
flowchart LR
    CAP["CAPTURED (CameraX 720p/1080p, 49 MB cap)"] --> VAL["VALIDATED (MediaValidator)"]
    VAL --> PRIV["SAVED_PRIVATE (filesDir/recordings/userScope)"]
    PRIV --> EXP["EXPORTING (MediaStore IS_PENDING=1)"]
    EXP --> EXPD["EXPORTED (Movies/future-you/reflection_YYYYMMDD_HHmmss_id.mp4)"]
    EXP -->|"retryable error; private kept"| EXPF["FAILED (Retry save to Gallery)"]

    PRIV --> WM["WorkManager (CONNECTED, exp. backoff)"]
    WM --> UP["UPLOADING (streaming ProgressRequestBody)"]
    UP --> Q["QUEUED (uploaded, idempotent clientRecordingId)"]
    Q --> PROC["PROCESSING (worker lease + single-pass AI v3.0)"]
    PROC --> DONE["COMPLETED (complete_recording_analysis RPC)"]
    DONE --> NOTIF["Notification (deduped) -> futureyou://analysis/id"]
```

- **Mascot identity:** **Saarthi** is canonical across Website and Android (`CompanionCharacter.kt`, including `WAITING` mood for queue states).
- **Backup privacy:** `backup_rules.xml` and `data_extraction_rules.xml` exclude `future_you_auth.preferences_pb`, SQLite `-wal`/`-shm`, `recordings/`, and `play_takes/` from cloud backup.
- **FCM status:** `firebase-messaging`, `com.google.gms.google-services`, and `firebase-admin` are not currently approved dependencies; WorkManager status recovery drives Android notifications until push credentials and dependency approvals are granted.
