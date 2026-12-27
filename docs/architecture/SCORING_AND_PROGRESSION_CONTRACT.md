# Scoring and Progression Contract

> Authoritative specification for score calculation, stars, XP rewards, streak multipliers, player ranks, badge eligibility, server-side reward verification, and auditable XP accounting across Website (`frontend/`), Native Android (`future-you-android/`), and Backend (`backend/local-processor/`).
>
> Related docs: [ARCHITECTURE.md](./ARCHITECTURE.md), [CONTENT_CONTRACTS.md](./CONTENT_CONTRACTS.md), [SUPABASE_DATA_CONTRACT.md](./SUPABASE_DATA_CONTRACT.md).

---

## 1. Canonical Configuration Sources

All tunable scoring constants and golden test vectors live under `shared-content/scoring/`:

| File | Purpose | Consumers |
|---|---|---|
| `shared-content/scoring/play-scoring.json` | Voice RMS threshold (`0.02`), filler words, star deltas (`+0`, `+8`, `+15`), breakdown weights (`50`/`30`/`20`), quiz timer/lives/bonuses, XP multipliers | Web (`playScoring.ts`), Android (`PlayScoring.kt`), Backend (`playValidation.js`, `server.js`) |
| `shared-content/scoring/progression.json` | 10 canonical `playerRanks` (`0`..`5000` XP), `streakMultipliers` (`0d=1.0x`, `3d=1.1x`, `7d=1.2x`), `milestoneBadges` (`badge-zero-fillers` >= `95`, `badge-quest-complete`) | Web (`playScoring.ts`, `playLevels.ts`), Android (`PlayScoring.kt`), Backend (`playValidation.js`) |
| `shared-content/scoring/test-vectors.json` | Golden cross-platform test vectors: 111 vectors across 14 calculation domains | Web Vitest (all domains), Android JUnit (all domains), Backend Vitest (`stars` vectors + payload/XP validation & canonical reward parity) |

---

## 2. Deterministic Scoring Rules

### 2.1 Score Clamping & Voice Activity
- `clampScore(v)`: Returns `0` for `NaN`/`Infinity`; otherwise rounds half-away/nearest integer (`Math.round` / `roundToInt`) and clamps to `[0, 100]`.
- `computeRms(bytes)`: Unsigned 8-bit Web Audio time-domain bytes centered at `128`: $\text{RMS} = \sqrt{\frac{1}{N}\sum_{i} ((b_i - 128)/128)^2}$. Android also provides `computeRmsPcm16(ShortArray)` for native `AudioRecord`.
- `isVoiceActivity(rms)`: `true` iff `rms` and threshold are finite and `rms > 0.02`.
- `resolveSpeakingSeconds`: If `needsMic = true` and `meterState != active`, returns `0`. Otherwise clamps detected seconds to `[0, capturedSeconds]`. When `needsMic = false`, returns clamped `capturedSeconds`.

### 2.2 Stars (Level Completion Thresholds)
Given canonical `level.unlockAfterScore`:
- `< unlockAfterScore + 0`: `0` stars (not cleared).
- `>= unlockAfterScore + 0`: `1` star.
- `>= unlockAfterScore + 8`: `2` stars.
- `>= unlockAfterScore + 15`: `3` stars.

Note: `level-full-command` has `unlockAfterScore = 86`, so `100` awards `2` stars (`86 + 15 = 101 > 100`).

### 2.3 Mini-Game & Breakdown Formulas
- **Score Breakdown (levels with `needsMic && speakSeconds > 0`)**:
  - `target = clamp(speakSeconds, 8, 120)`
  - `warmPts = round((clamp(warmup, 0, 100) / 100) * 50)`
  - `speakPts = round((clamp(seconds, 0, target) / target) * 30)`
  - `coverPts = round((clamp(covered, 0, challenges.length) / challenges.length) * 20)`
  - `total = min(100, warmPts + speakPts + coverPts)`
- **Score Breakdown (non-speaking levels)**: `total = clamp(warmup, 0, 100)`; `posture_hold` reports `held/totalCues checkpoints held`.
- **Quiz Score**: `clamp((safeCorrect / total) * 100 * 0.88 + min(10, safeStreak * 2) + min(6, floor(safePoints / 40)))`.
- **Filler Hunt**: `clamp((found / max(1, totalFillers)) * 100 - wrongTaps * 8)`.
- **Breathing**: `clamp(30 + hits * 15 + bestCombo * 2 + (hits === 4 ? 10 : 0))` (`hits` in `0..4`, `bestCombo` in `0..5`).

---

## 3. Progression, XP & Badges

### 3.1 Streak Multipliers & Player Ranks
- Streak multipliers resolve by descending `minDays`: `>= 7` → `1.2x` (`+20% XP bonus`), `>= 3` → `1.1x` (`+10% XP bonus`), `>= 0` → `1.0x` (`No streak bonus yet`).
- Player level/rank selects the highest rank with `clampedXp >= rank.minXp` from the 10 canonical ranks in `progression.json`.

### 3.2 Client Replay XP & Daily Reflection XP
- **First clear**: `round(level.xpReward * streakMultiplier)`.
- **Replay with star improvement**: `round(round(level.xpReward * 0.2 * (nextStars - prevStars)) * streakMultiplier)`.
- **Replay with score improvement (same stars)**: `round(round(level.xpReward * 0.1) * streakMultiplier)`.
- **Replay with no improvement or not cleared**: `0`.
- **Daily reflection XP**: Base `50` + score bonus `round((safeScore - 80) * 1.5)` when `safeScore >= 80`, multiplied by streak multiplier.

### 3.3 Badge Eligibility
- `badge-streak-3`, `badge-streak-7`, `badge-streak-30`: awarded when streak hits threshold.
- Level badge (`level.badge`) and task badge (`taskBadgeIds[level.task.type]`): awarded on level clear.
- `badge-zero-fillers`: awarded when `clampScore(score) >= 95`.
- `badge-quest-complete`: awarded when all 18 levels have `status = completed`.

### 3.4 Idempotency
- Every play attempt carries a stable client-generated `sessionId` (<= `128` chars) that is **never regenerated across retries**.
- Client state tracks `claimedSessions` and `xpEvents` (`sessionId -> xpEarned`). Replaying a claimed `sessionId` returns `alreadyClaimed = true` and `xpEarned = 0`.

---

## 4. Server Authoritative Reward Ledger & Trust Model

Client-submitted `xp` is **never trusted as authoritative** by the backend or database:

1. **Backend validation (`backend/local-processor/playValidation.js`)**:
   - Validates `levelId` against `shared-content/play/levels.json`.
   - Validates finite `score` in `[0, 100]` and non-empty `sessionId` (`<= 128` chars).
   - Rejects malformed/out-of-range client `xp` with HTTP `400`, but ignores valid client `xp` (`clientXpIgnored: true`).
   - Recomputes `stars` and canonical `rewardXp` on the server **without** trusting unverified client streak multipliers.
2. **Atomic Database RPC (`public.submit_play_score`)**:
   - `SECURITY DEFINER`, `OWNER TO postgres`, `SET search_path TO 'public', 'pg_temp'`.
   - Execute granted strictly to `service_role` (revoked from `PUBLIC`, `anon`, `authenticated`).
   - Enforces `(user_id, session_id)` uniqueness via `play_score_sessions` and rejects cross-level `sessionId` reuse with SQLSTATE `23505` (mapped to HTTP `409`).
   - Inserts ledger rows into `server_reward_ledger` with `verified = false` until independent server telemetry verification exists.
   - Fails closed with HTTP `503` in `NODE_ENV=production` if RPC or ledger table is unavailable.
3. **Direct Client Writes Blocked**:
   - `authenticated` and `anon` have **no `INSERT`/`UPDATE`/`DELETE` grants** on `play_scores`, `play_score_sessions`, or `server_reward_ledger` (`SELECT` only for owner under RLS).
4. **Summary Endpoint (`GET /api/play/rewards/summary`)**:
   - Scoped strictly by `req.user.id` from verified Bearer JWT.
   - Returns `{ serverDerivedXp, verifiedXp, clientStateAuthoritative: false, trustModel: "server_ledger_canonical_unverified_scores" }`.

---

## 5. Auditable XP Accounting Invariants (Web & Android)

Both `computeXpTrustBreakdown` in `playScoring.ts` and `PlayScoring.kt` preserve two strict invariants:

1. **Local Display Invariant**:
   `historicalXp + clientRecordedXp + pendingOfflineXp === totalDisplayXp`
   - `historicalXp`: Pre-ledger / untracked XP (`totalDisplayXp - effectiveTracked`).
   - `pendingOfflineXp`: Portion of tracked `xpEvents` whose `sessionId` is still in the pending sync queue.
   - `clientRecordedXp`: Tracked `xpEvents` not currently in the pending sync queue.
2. **Server Ledger Invariant** (when `serverSummaryStatus === 'loaded'`):
   `verifiedXp + unverifiedServerDerivedXp === serverDerivedXp`
   - `verifiedXp` is strictly `<= serverDerivedXp` and currently `0` under `server_ledger_canonical_unverified_scores`.

---

## 6. Rollout and Follow-Up Boundaries

- **Production cutover:** The repository defines 23 canonical migrations, including `20261218000001..004`; this document does not assert externally verified production state. Apply production migrations only through the mandatory checklist in [docs/deployment/DEPLOYMENT.md](../deployment/DEPLOYMENT.md) (verified backup/PITR, read-only preflight, explicit owner approval, post-deploy checks, and recovery plan). Deploying the backend (`backend/local-processor`) and promoting the matching website (`frontend/`) build still require explicit operator approval.
- **Legacy client compatibility:** Legacy web clients that do not send `sessionId` receive HTTP `400` from `/api/play/score`; promote the matching website build alongside the backend release.
- **Local telemetry verification:** Independent audio/video telemetry verification is required before `score_verified` / `xp_verified` can transition from `false` to `true`.

---

## 7. Reflections Video & Evidence-Backed Analysis Contract (v4.0)

Reflections analysis uses schema `4.0` and scoring model `v4.0-evidence-backed` (`backend/local-processor/scoring.js`, `backend/ai_engine/main.py`).

### 7.1 Audio Signal Quality Gate
- Every audio track is classified via `rms_dbfs`, `peak_dbfs`, `noise_floor_dbfs`, and `snr_db` into: `usable`, `low_level`, `noise_floor`, `silent`, `no_stream`, or `missing_audio`.
- When audio is `silent`, `noise_floor`, `no_stream`, or `missing_audio` (for example, the Vivo V2065 CameraX `CAMCORDER` `-80.3 dBFS` noise-floor bug):
  - `audio_available` is `false`.
  - Praat pitch and HNR extraction are **not** run on noise-floor frames (energy gate `>= -45 dBFS`; `HNR_MIN_VALID_DB = -5.0`).
  - `energyScore` is `null` (never `0`).
  - `wordsPerMinute`, `fillerPerMinute`, and `stutterCount` are never coerced from `null` to `0`.
  - `overallScore` is `null` (withheld) rather than averaging posture alone.
- Digital levels are always reported in **`dBFS`**, never calibrated **`dB SPL`**.

### 7.2 Honest Pillar Labels & Evidence Coverage
- Each analysis includes `evidenceCoverage` (`measuredPillarCount`, `totalPillarCount`, `measuredWeightRatio`, `coveragePercent`, `level`, `activePillars`, `missingPillars`, `note`) and `pillarContributions` (object keyed by pillar with `score`, `weight`, `effectiveWeight`, `status`, `source`, `reason`).
- `visual_presence` / posture is labeled **Visual Presence** (not clinically validated psychological confidence).
- `tone` is labeled **Text Sentiment (Transcript)** (not acoustic emotion).
- `energy` is labeled **Digital Signal Level (dBFS)**.
- Multimodal fusion (`backend/ai_engine/fusion.py`) requires **at least 2 distinct modalities** (`vocal`, `text`, `visual`).

### 7.3 Benchmarks & Version Compatibility
- Reproducible ground-truth evaluation lives under `backend/benchmarks/` (`schema/`, `RUBRIC.md`, `evaluate_benchmark.py`, `tests/`). Private media is strictly gitignored under `backend/benchmarks/private/`.
- Android `PreviousReflectionComparison` only compares reflections whose major `analysisVersion` matches.


---

## 7. Reflections AI Analysis v3.0 Measurement Definitions

Schema version: **`3.0`** (`scoring_model.version = "v3.0-explainable"`). Every missing, unvoiced, occluded, or too-short observation returns `null` plus an entry in `unavailableReasons` — never `0` or `1.0`.

| Metric | Unit | Source & Rules |
|---|---|---|
| Speaking speed (`wordsPerMinute`) | `WPM` | Filler-token-adjusted words / minutes; `null` when duration `< 1.0s` or transcript empty. Unified target band: **`120–160 WPM`**. |
| Pacing consistency penalty | points (`0..20`) | Normalized CV penalty when `>= 2` reliable `>= 4s` buckets (`min(20, max(0, (cv - 0.15) * 40))`); no target-band bypass. |
| Filler frequency (`fillerPerMinute`) | `occurrences/min` | Word-boundary phrase matching + punctuation-aware context checks (`like`/`actually`/`basically` default `false`). |
| Stutter count (`stutterCount`) | count | Punctuation/space/hyphen word repetitions & partial-word stutters, excluding grammatical doubles (`that that`, `had had`). |
| Pitch mean / median / std / range | `Hz` | Praat voiced frames only; `null` when unvoiced. Expressive pitch variation is **never** framed as confidence or penalized. |
| Harmonics-to-Noise Ratio (`hnrDb`) | `dB` | Praat frames `> -20 dB` (excludes `-200` sentinel); acoustic periodicity/noise ratio, **not** confidence. |
| Digital level (`rmsDbfs`, `speechRmsDbfs`) | `dBFS` | True RMS relative to full-scale PCM (`int16`); gain/AGC-dependent digital level, **never** physical `dB SPL`. |
| Pause ratio / avg / max duration | `%`, `s` | Word-gap `>= 0.4s` (or adaptive `p90 - 20 dB` energy fallback clamped to `[-45, -25] dBFS`). |
| Body / face visibility | `%` | `visible_frames / total_sampled_frames * 100` (distinct from posture score over visible frames). |
| Posture / shoulder alignment / framing | `0–100` / ratio | Aspect-ratio-corrected pixel geometry, strict `visibility > 0.5` gating, time-based sampling (`0.2s`), wrist deadzone (`0.03` shoulder widths). |
| Gesture activity | `shoulder_widths/s` | Normalized cumulative wrist displacement per second across visible frames. |
| Text sentiment (`toneScore`) | `0–100` | Transcript emotion classifier (`text_sentiment`, `{ topk: null }`, `neutral = 0.5`, chunked `> 1500` chars) — **not** vocal tone. |
| Semantic coherence (`flow_score`) | cosine `[-1, 1]` | Adjacent-sentence topical similarity (`null` for `< 2` sentences or empty/error) — **not** proven logical flow. |
| Confidence (`confidenceScore`) | `0–100` | Strictly posture/alignment/centering-backed when video signals exist; `null` when unavailable. Experimental multimodal consistency never penalizes confidence (`"fake emotion"` / `authenticity_warning` removed). |
| Overall score (`overallScore`) | `0–100` | Requires `clarityScore != null` OR at least `2` measured pillars (`energyScore`-only returns `null`). |
