# Source Content Comparison Report (Stage 2 — Step 1)

> Audit date: 2026-12-18  
> Audited sources:
> - Website Learn: `frontend/src/data/flashLessons.ts`, `frontend/src/data/learnLessons.ts`, `frontend/src/data/learnTypes.ts`, `frontend/src/pages/*Lesson.tsx`, `frontend/src/App.tsx`
> - Website Play: `frontend/src/data/playLevels.ts`
> - Android Learn: `future-you-android/app/src/main/java/com/yash/futureyou/data/learn/LearnModels.kt`, `FlashLessonsData.kt`
> - Android Play: `future-you-android/app/src/main/java/com/yash/futureyou/data/play/PlayModels.kt`, `PlayLevelsData.kt`

This report compares Website and Android definitions **before** extracting canonical JSON into `shared-content/`, ensuring zero silent overrides or accidental content drops.

---

## 1. Learn Content Summary

### A. Canonical 18 Lessons & Card Parity
Both `frontend/src/data/flashLessons.ts` and `future-you-android/.../FlashLessonsData.kt` define the exact same **18 lessons** with character-for-character identical titles, card types, and card copy:

| # (Array Index) | Ladder `playLevelNumber` | Canonical `id` | `legacyLearnId` | Mapped `playLevelId` | Difficulty | Card Count | Extra Cards Beyond Base 7 |
|---|---|---|---|---|---|---|---|
| 1 | 3 | `tongue-twisters` | — | `level-1` | `easy` | 7 | None |
| 2 | 4 | `seven-cs` | — | `level-2` | `easy` | 7 | None |
| 3 | 5 | `starting-a-conversation` | — | `level-3` | `easy` | 7 | None |
| 4 | 6 | `eye-contact-body-language` | `posture-and-body-language` | `level-4` | `medium` | **9** | **+2 `flip` cards** (total 3 `flip`) |
| 5 | 7 | `voice-3p` | `voice-energy-and-volume` | `level-5` | `medium` | **8** | **+1 `flip` card** (total 2 `flip`) |
| 6 | 8 | `prep-structure` | `structuring-your-thoughts` | `level-6` | `medium` | 7 | None |
| 7 | 9 | `listen-like-a-pro` | — | `level-7` | `medium` | 7 | None |
| 8 | 10 | `five-habits-to-stop` | `habits-to-stop` | `level-8` | `medium` | 7 | None |
| 9 | 13 | `storytelling-car` | `storytelling-with-car` | `level-9` | `hard` | **8** | **+1 `flip` card** (total 2 `flip`) |
| 10 | 14 | `using-humor` | `tone-and-expression` | `level-10` | `hard` | 7 | None |
| 11 | 15 | `staying-calm-in-conflict` | — | `level-11` | `hard` | 7 | None |
| 12 | 16 | `thinking-fast-under-pressure` | — | `level-12` | `hard` | **8** | **+1 `flip` card** (total 2 `flip`) |
| 13 | 1 | `calm-and-grounded` | — | `level-calm-grounded` | `easy` | 7 | None |
| 14 | 2 | `build-your-confidence` | — | `level-build-confidence` | `easy` | 7 | None |
| 15 | 11 | `clean-speech` | — | `level-clean-speech` | `medium` | 7 | None |
| 16 | 12 | `steady-pace` | — | `level-steady-pace` | `medium` | 7 | None |
| 17 | 17 | `pitch-command` | — | `level-pitch-command` | `hard` | 7 | None |
| 18 | 18 | `full-command` | — | `level-full-command` | `hard` | 7 | None |

All 7 Learn card types exist in both clients: `hook`, `concept`, `flip`, `saythis`, `quiz`, `tryit`, `recap`.

### B. Learn Discrepancies Found
1. **Stale documentation & comment claim of 7 cards**:
   - Root `AGENTS.md` and `frontend/src/data/learnTypes.ts:20` state `"the 7 cards, in order"`, whereas Lessons 4, 5, 9, and 12 actually contain 9, 8, 8, and 8 cards respectively in **both** Web and Android.
   - **Resolution**: Preserve all multi-flip card sequences; schema validates card kinds (`hook`, `concept`, `flip`, `saythis`, `quiz`, `tryit`, `recap`), requires `hook` first and `recap` last, and requires `>= 7` cards.
2. **Legacy Web `learnLessons.ts` catalog & aliases**:
   - `frontend/src/data/learnLessons.ts` defines a parallel 18-item array ordered by ladder `1..18` with `title` formatting differences (`&` / `—`), `topic`, `stage` (`Easy`/`Medium`/`Hard`), `minutes` (`3..10` vs flat `3` in `flashLessons.ts`), and `available` booleans (`true` for levels 4, 5, 6, 8, 10).
   - 6 ID aliases map legacy Learn IDs to canonical flash lesson IDs:
     - `posture-and-body-language` -> `eye-contact-body-language`
     - `voice-energy-and-volume` -> `voice-3p`
     - `structuring-your-thoughts` -> `prep-structure`
     - `habits-to-stop` -> `five-habits-to-stop` (note: marked `available: true` in `learnLessons.ts`, though `App.tsx` has no `/learn/habits-to-stop` route)
     - `storytelling-with-car` -> `storytelling-car`
     - `tone-and-expression` -> `using-humor`
   - 2 additional standalone interactive prototype routes exist in `frontend/src/App.tsx:149-150` (`FillerWordsLesson.tsx` at `/learn/cutting-filler-words` and `PaceLesson.tsx` at `/learn/finding-your-pace`) whose topics appear in `LearnTopic` but are not entries in `learnLessons` or `flashLessons`.
   - **Resolution**: Preserve `playLevelNumber`, `playLevelId`, `legacyLearnId`, `legacyTitle`, `topic`, `legacyMinutes`, `available`, and `flashOrder` metadata in `shared-content/learn/lessons.json` so Web keeps both `flashLessons` and `learnLessons` exports and all existing routes (`FillerWordsLesson`, `PaceLesson`, etc.), while Android uses canonical ladder order cleanly.
3. **Array ordering difference (`flashLessons` vs `orderedByLadder`)**:
   - Web `flashLessons.ts` preserves original authoring order (`3..10, 13..16, 1, 2, 11, 12, 17, 18`), whereas Android `LearnViewModel` uses `orderedByLadder` (`1..18`), and Web `learnLessons.ts` uses ladder order (`1..18`).
   - **Resolution**: Store `flashOrder` and `playLevelNumber` explicitly on every canonical lesson so both `flashLessons` (authoring order) and `learnLessons` / Android `orderedByLadder` (ladder order) derive deterministically from the single JSON catalog.

---

## 2. Play Content Summary

### A. 18 Levels & 10 Mechanics Parity
Both `frontend/src/data/playLevels.ts` and `future-you-android/.../PlayLevelsData.kt` define the exact same 18 `PlayLevel` records in ladder order `1..18`:

| Ladder # | `id` | Title | `task.type` | `game.kind` | `camera` | `needsMic` | `unlockAfterScore` | `xpReward` | `badge` |
|---|---|---|---|---|---|---|---|---|---|
| 1 | `level-calm-grounded` | Calm & Grounded | `composure` | `breathing` | `live` | `true` | 60 | 40 | Calm Starter |
| 2 | `level-build-confidence` | Build Your Confidence | `conversation` | `swipe_quiz` | `none` | `false` | 55 | 50 | Confidence Spark |
| 3 | `level-1` | Tongue Twisters | `articulation` | `karaoke` | `none` | `true` | 58 | 50 | Twister Tongue |
| 4 | `level-2` | The 7 Cs of Communication | `clarity` | `swipe_quiz` | `none` | `false` | 60 | 55 | Seven-C Master |
| 5 | `level-3` | Starting a Conversation | `conversation` | `pitch_builder` | `none` | `true` | 55 | 60 | Conversation Opener |
| 6 | `level-4` | Eye Contact & Body Language | `eye_contact` | `posture_hold` | `record` | `false` | 58 | 65 | Presence Pro |
| 7 | `level-5` | Voice 3P — Pitch, Pace, Pause | `voice` | `say_three_ways` | `none` | `true` | 61 | 70 | Voice Artist |
| 8 | `level-6` | PREP — Structure Your Answer | `structure` | `drag_order` | `none` | `true` | 64 | 75 | PREP Master |
| 9 | `level-7` | Listen Like a Pro | `listening` | `listening_quiz` | `none` | `true` | 67 | 80 | Active Listener |
| 10 | `level-8` | Five Habits to Stop | `habits` | `filler_hunt` | `none` | `true` | 70 | 85 | Habit Breaker |
| 11 | `level-clean-speech` | Clean Speech | `habits` | `karaoke` | `none` | `true` | 72 | 85 | Clean Speaker |
| 12 | `level-steady-pace` | Steady Pace | `voice` | `say_three_ways` | `none` | `true` | 73 | 85 | Pace Master |
| 13 | `level-9` | Storytelling with CAR | `storytelling` | `drag_order` | `record` | `true` | 75 | 100 | CAR Storyteller |
| 14 | `level-10` | Using Humor | `humor` | `pitch_builder` | `none` | `true` | 76 | 105 | Warm Wit |
| 15 | `level-11` | Staying Calm in Conflict | `composure` | `breathing` | `live` | `true` | 80 | 115 | Conflict Cool |
| 16 | `level-12` | Thinking Fast Under Pressure | `pressure` | `curveball` | `record` | `true` | 82 | 120 | Pressure Thinker |
| 17 | `level-pitch-command` | Pitch Command | `structure` | `pitch_builder` | `none` | `true` | 84 | 130 | Pitch Pro |
| 18 | `level-full-command` | Full Command | `pressure` | `drag_order` | `record` | `true` | 86 | 160 | Future You |

All 10 Play mechanics (`breathing`, `swipe_quiz`, `karaoke`, `pitch_builder`, `posture_hold`, `say_three_ways`, `drag_order`, `listening_quiz`, `filler_hunt`, `curveball`), all 12 `PlayTaskType` values, all 18 `LEVEL_GUIDES`, all 10 `gameHowTo` strings, all 10 `PLAYER_RANKS`, and all 35 `ALL_BADGES` are present on both platforms.

### B. Play Discrepancies Found
1. **Badge `criteria` mismatch for Levels 1–4**:
   - Web `playLevels.ts:1398-1401` states `45+`, `50+`, `52+`, `54+` score criteria for `badge-calm-starter`, `badge-confidence-spark`, `badge-twister-tongue`, `badge-seven-c`.
   - Android `PlayLevelsData.kt:974-977` states `60+`, `55+`, `58+`, `60+` — matching actual `unlockAfterScore` values on Levels 1–4 (`60`, `55`, `58`, `60`).
   - **Resolution**: Canonical `badges` in `shared-content/play/levels.json` use the accurate thresholds (`60+`, `55+`, `58+`, `60+`) matching `unlockAfterScore`. Both clients consume the canonical criteria.
2. **Presentation `emoji` and `color` metadata on Web**:
   - Web includes `emoji` on `PlayLevel`, `GamificationBadge`, `PlayerRank`, and Tailwind `color` classes on `PlayerRank`; Android omits them and renders native icons/theme tokens.
   - **Resolution**: Store `emoji` and Tailwind `color` as optional presentation fields in canonical JSON (`schema` validates them cleanly); Web consumes them, Android continues ignoring UI styling tokens.
3. **`say_three_ways` `emotions` trailing emoji variance (Levels 7 & 12)**:
   - Level 7 (`level-5`): Web has `['Happy 😄', 'Calm 😌', 'Confident 😎']`, Android has `['Happy', 'Calm', 'Confident']`.
   - Level 12 (`level-steady-pace`): Web has `['Slow & Clear 🐢', 'Steady & Natural 🚶', 'Energized & Sharp ⚡']`, Android has `['Slow & Clear', 'Steady & Natural', 'Energized & Sharp']`.
   - **Resolution**: Store clean canonical strings `emotions` (`["Happy", "Calm", "Confident"]`, `["Slow & Clear", "Steady & Natural", "Energized & Sharp"]`) plus optional `emotionsWithEmoji` for Web button fidelity so neither client suffers unintended visual change while sharing canonical definitions.
4. **`LEVEL_QUICK_QUIZZES` (Web-only)**:
   - Web `playLevels.ts:775-884` exports `LEVEL_QUICK_QUIZZES` (18 quick quiz items), which is unused in active Web components (`MiniGameModal.tsx`) and absent in `PlayLevelsData.kt`.
   - **Resolution**: Preserve `quickQuizzes` inside `shared-content/play/levels.json` under an explicit optional section so Web keeps its `LEVEL_QUICK_QUIZZES` export identically without deleting existing symbols, while Android is not forced to render unused UI.
5. **Level 6 (`level-4`) internal duration asymmetry (identical on both platforms)**:
   - `task.durationSec` = `32` (`game.speakSeconds` = `32`) while `durationTargetSec` = `45`.
   - **Resolution**: Preserved verbatim (`32` and `45`) in both platforms to avoid changing Level 6 scoring behavior or checkpoint timing in Stage 2.

---

## 3. Scoring & Progression Configuration Preview

Note: Stage 2 extracts configurable metadata cleanly without altering existing scoring formulas (Stage 3 owns shared algorithm vector verification).
- `shared-content/scoring/play-scoring.json`: canonical voice RMS threshold (`0.02`), speaking target bounds (`8..120`), breakdown point weights (`50 / 30 / 20`), star delta thresholds (`+0 / +8 / +15`), replay XP weights (`0.2`, `0.1`), daily reflection base XP (`50`, threshold `80`, bonus slope `1.5`), filler words list, and quiz scoring parameters.
- `shared-content/scoring/progression.json`: canonical `playerRanks` (10 tiers), `streakMultipliers` (`3+ days -> 1.1`, `7+ days -> 1.2`), `taskBadgeIds` (12 mappings), and milestone badge rules (`badge-zero-fillers` >= 95, `badge-quest-complete` all 18 levels).
