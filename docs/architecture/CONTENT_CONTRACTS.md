# Shared Content Contracts (Stage 2)

> Authoritative specification for *The Future You* canonical curriculum and challenge data shared between Website (`frontend/`) and Native Android (`future-you-android/`).
>
> Related docs: [ARCHITECTURE.md](./ARCHITECTURE.md), [SOURCE_CONTENT_COMPARISON_REPORT.md](./SOURCE_CONTENT_COMPARISON_REPORT.md).

---

## 1. Canonical Ownership & Repository Layout

All curriculum, game challenge definitions, badges, ranks, and JSON Schemas live under root `shared-content/`:

```text
shared-content/
├── version.json                   # Canonical version manifest & integrity counts
├── schemas/
│   ├── common.schema.json         # Shared enums, slug regexes, semver
│   ├── version.schema.json        # Version manifest JSON Schema
│   ├── lesson.schema.json         # LearnLesson + 7 Card union schema
│   ├── play-level.schema.json     # PlayLevel, Task, Game, Guide schema
│   ├── play-scoring.schema.json   # Scoring configuration JSON Schema
│   └── progression.schema.json    # Progression rank/streak/milestone JSON Schema
├── learn/
│   ├── lessons.json               # Canonical 18 Learn lessons & legacy aliases
│   └── schema.json                # Learn catalog JSON Schema
├── play/
│   ├── levels.json                # Canonical 18 Play levels, 35 badges, task badges, quickQuizzes
│   └── schema.json                # Play catalog JSON Schema
├── scoring/
│   ├── play-scoring.json          # Configurable scoring thresholds & multipliers
│   └── progression.json           # Canonical 10 PlayerRanks & streak rules
└── scripts/
    ├── json-schema-validator.mjs  # Executable Draft 2020-12 JSON Schema engine
    ├── validate.mjs               # Schema execution + cross-catalog referential validator
    ├── validate.test.mjs          # Positive & negative validation tests
    └── sync-android-assets.mjs    # Deterministic sync & --check drift detector for Android assets
```

**Ownership & Review Rule**: Changes inside `shared-content/` affect both clients and require cross-platform review (Website + Android maintainers per `.github/CODEOWNERS`), validation (`node shared-content/scripts/validate.mjs`), Android asset synchronization (`node shared-content/scripts/sync-android-assets.mjs`), and client tests before merging.

---

## 2. Canonical Learn Schema & Card Types

File: `shared-content/learn/lessons.json` (`learn/schema.json`, `schemas/lesson.schema.json`)

- **`lessons` array (18 lessons, sorted in canonical Play ladder order `playLevelNumber: 1..18`)**:
  - `id`: Canonical kebab-case slug (`^[a-z0-9]+(?:-[a-z0-9]+)*$`). Never reused across topics.
  - `title` / `legacyTitle`: Canonical flashcard title and Web `learnLessons` title.
  - `legacyLearnId`: Optional legacy Learn slug mapped for backward compatibility (`learn_progress` DB normalization & Web routes), `null` when identical.
  - `topic`: Display topic label for the Web Learn grid.
  - `level`: `'easy' | 'medium' | 'hard'`.
  - `minutes` / `legacyMinutes`: Flashcard duration (`3`) and legacy Web grid duration (`3..10`).
  - `available`: Boolean gate used by Web legacy `learnLessons` grid cards.
  - `playLevelId` / `playLevelNumber`: 1:1 link to `shared-content/play/levels.json` (`1..18`).
  - `flashOrder`: `1..18` index preserving original Web `flashLessons` authoring sequence.
  - `cards`: Ordered card array of length **>= 7**. Must start with `hook` and end with `recap`. Notice Lessons 4 (`9`), 5 (`8`), 9 (`8`), and 12 (`8`) contain extra `flip` cards.

### Supported Learn Card Types (7)
| `kind` | Required Fields | Purpose |
|---|---|---|
| `hook` | `text` | Opening relatable communication problem |
| `concept` | `text` | Core mental model / rule in one line |
| `flip` | `question`, `answer` | Interactive Q&A recall card (multiple allowed) |
| `saythis` | `dont`, `say` | Concrete negative example vs recommended phrasing |
| `quiz` | `question`, `options[]` (>= 2), `answerIndex` | Quick comprehension check |
| `tryit` | `task` | 1-minute actionable speaking practice prompt |
| `recap` | `text` | Closing memory takeaway |

### Legacy Website Aliases & Prototype Routes
1. **Six mapped `legacyLearnId` -> canonical `id` pairs** (stored in `legacyRouteAliases` and resolved via `resolveCanonicalLearnId` on Web and `FlashLessonsData.canonicalId` on Android):
   - `posture-and-body-language` -> `eye-contact-body-language` (`/learn/posture-and-body-language`)
   - `voice-energy-and-volume` -> `voice-3p` (`/learn/voice-energy-and-volume`)
   - `structuring-your-thoughts` -> `prep-structure` (`/learn/structuring-your-thoughts`)
   - `habits-to-stop` -> `five-habits-to-stop` (no dedicated React route in `App.tsx`)
   - `storytelling-with-car` -> `storytelling-car`
   - `tone-and-expression` -> `using-humor` (`/learn/tone-and-expression`)
2. **Two standalone interactive prototype routes** (`standaloneLegacyRoutes`):
   - `/learn/cutting-filler-words` (`FillerWordsLesson.tsx`, related to `clean-speech`)
   - `/learn/finding-your-pace` (`PaceLesson.tsx`, related to `steady-pace`)

---

## 3. Canonical Play Schema, Mechanics & Badges

File: `shared-content/play/levels.json` (`play/schema.json`, `schemas/play-level.schema.json`)

- **`levels` array (18 levels, `level: 1..18`)**:
  - Preserves all 12 legacy IDs (`level-1`..`level-12`) and 6 inserted ladder IDs (`level-calm-grounded`, `level-build-confidence`, `level-clean-speech`, `level-steady-pace`, `level-pitch-command`, `level-full-command`).
  - **Ladder unlock rule**: Unlocking evaluates **sequential `levels` index**, never numeric digits inside `id` strings.
  - **`task.type` (12 valid enum values)**: `articulation`, `clarity`, `conversation`, `eye_contact`, `voice`, `structure`, `listening`, `habits`, `storytelling`, `humor`, `composure`, `pressure`.
  - **`camera` (3 valid values)**: `none`, `live`, `record`.
  - **`game.kind` (10 supported mechanics)**:
    1. `breathing` (Levels 1, 15) — requires `challenges`
    2. `swipe_quiz` (Levels 2, 4) — requires `quiz`
    3. `karaoke` (Levels 3, 11) — requires `phrases`
    4. `pitch_builder` (Levels 5, 14, 17) — requires `choices` (>= 1 `correct: true`)
    5. `posture_hold` (Level 6) — requires `challenges`
    6. `say_three_ways` (Levels 7, 12) — requires `emotions` (clean labels; Web presentation may use `emotionsWithEmoji`)
    7. `drag_order` (Levels 8, 13, 18) — requires `order`
    8. `listening_quiz` (Level 9) — requires `quiz`
    9. `filler_hunt` (Level 10) — requires `fillers`
    10. `curveball` (Level 16) — requires `topics`
- **`badges` (35 badges)**:
  - 18 Level badges (`Level`), 12 Task badges (`Task`, mapped 1:1 by `taskBadgeIds`), 3 Streak badges (`Streak`), 1 Skill badge (`badge-zero-fillers`), 1 Milestone badge (`badge-quest-complete`).
  - Level 1–4 badge `criteria` are aligned with authoritative `unlockAfterScore` (`60+`, `55+`, `58+`, `60+`).
- **`quickQuizzes`**:
  - Optional 18-entry map retained for Web `LEVEL_QUICK_QUIZZES` backward compatibility.

---

## 4. Content Versioning & Backward Compatibility

File: `shared-content/version.json`

- `schemaVersion` (`1`): Structural contract integer (`1..CLIENT_SUPPORTED_SCHEMA_VERSION`).
- `contentVersion` (`1.0.0`): Semantic version (`MAJOR.MINOR.PATCH`). Breaking contract changes bump `MAJOR`; additive levels/lessons or new mechanics compatible with fallbacks bump `MINOR`; text edits bump `PATCH`.
- **Strict Rejection & Controlled Degradation Rules (Web & Android parity)**:
  - **Supported `schemaVersion` & `MAJOR` version**: Bundle loads with `status = loaded`, `rejected = false`.
  - **Unsupported `MAJOR` version or unsupported `schemaVersion`**: The entire bundle is **rejected** (never partially parsed). If a previous compatible bundle exists, adapters retain it cleanly with `status = retained_fallback`, `rejected = true`, and a compatibility diagnostic; on initial load, adapters return an explicit rejected empty bundle (`rejected_incompatible`) and UI screens render an unavailable banner without crashing.
  - **Malformed JSON or missing required root sections**: Bundle is rejected (`rejected_invalid`) without crashing.
  - **Unknown `game.kind` within a supported schema/major version**:
    - Compatibility issue recorded (`UNSUPPORTED_GAME_KIND`), `needsMic` forced `false`, `camera` forced `'none'`, `speakSeconds` forced `0`.
    - Web renders `Guided Practice Mode` showing level title, original prompt, instructions, and completion button (not `KaraokeStage`).
    - Android routes via `resolveMiniGameStageRoute` to dedicated `UnsupportedGameFallbackStage` (`GuidedFallback`) showing level title, original prompt, general instructions, and a controlled `"Complete guided practice"` completion action with zero mic/camera requirements.
  - **Unknown Learn `card.kind` within a supported schema/major version**:
    - Web coerces unknown cards to `{ kind: 'concept', text: ... }` (`UNSUPPORTED_CARD_KIND`); Android maps to `LessonCard.Unsupported`.

> Note on Stage 2.1 vs Stage 3 scoring: Android (`SharedContentCatalog`) now loads and version-validates all five synchronized JSON files (`version.json`, `learn/lessons.json`, `play/levels.json`, `scoring/play-scoring.json`, `scoring/progression.json`), while scoring formula unification (`play-scoring.json` runtime parameterization + golden test vectors) remains scoped to Stage 3.

---

## 5. Platform Adapters

### Website (`frontend/src/lib/shared-content/`)
- Bundled directly at build time via Vite `@shared-content/*` alias (`tsconfig.app.json`, `vite.config.ts`, `vitest.config.ts`). Zero runtime remote fetching.
- Re-exported through `frontend/src/data/flashLessons.ts`, `learnLessons.ts`, `learnTypes.ts`, and `playLevels.ts` so all React pages and hooks require zero UI rewrites.

### Native Android (`future-you-android/app/src/main/java/com/yash/futureyou/data/sharedcontent/SharedContentAdapter.kt`)
- Packaged offline inside `future-you-android/app/src/main/assets/shared-content/`.
- Initialized synchronously at startup in `FutureYouApplication.onCreate()` from Android `AssetManager`, with automatic JVM classpath fallback for Robolectric-free unit tests (`sourceSets["test"].resources.srcDir("src/main/assets")`).
- Delegated through `FlashLessonsData.kt` and `PlayLevelsData.kt` so existing ViewModels, Compose screens, Room sync merger, and unit tests remain binary/source-compatible without maintaining any second hardcoded Kotlin catalog.

---

## 6. Content Update Workflow

1. Edit canonical files exclusively in `shared-content/` (`learn/lessons.json`, `play/levels.json`, `scoring/*.json`, and bump `version.json` + each document's `contentVersion`).
2. Run validation & Android sync:
   ```bash
   node shared-content/scripts/validate.mjs
   node shared-content/scripts/sync-android-assets.mjs
   ```
3. Verify drift check & platform test suites:
   ```bash
   node shared-content/scripts/sync-android-assets.mjs --check
   cd frontend && npx tsc --noEmit && npm test -- --run && npm run build
   cd future-you-android && ./gradlew testDebugUnitTest assembleDebug
   ```
4. Commit both `shared-content/` and synced `future-you-android/app/src/main/assets/shared-content/` in the same PR. CI rejects out-of-sync Android assets.
