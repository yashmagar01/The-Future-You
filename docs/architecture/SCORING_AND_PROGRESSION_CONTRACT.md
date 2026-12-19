# Scoring and Progression Contract (Stage 3)

> Authoritative specification for score calculation, stars, XP rewards, streak multipliers, player ranks, badge eligibility, server-side reward verification, and auditable XP accounting across Website (`frontend/`), Native Android (`future-you-android/`), and Backend (`backend/local-processor/`).
>
> Related docs: [ARCHITECTURE.md](./ARCHITECTURE.md), [CONTENT_CONTRACTS.md](./CONTENT_CONTRACTS.md), [STAGE3_FINAL_SIGNOFF_AND_CUTOVER_CHECKLIST.md](./STAGE3_FINAL_SIGNOFF_AND_CUTOVER_CHECKLIST.md).

---

## 1. Canonical Configuration Sources

All tunable scoring constants and golden test vectors live under `shared-content/scoring/`:

| File | Purpose | Consumers |
|---|---|---|
| `shared-content/scoring/play-scoring.json` | Voice RMS threshold (`0.02`), filler words, star deltas (`+0`, `+8`, `+15`), breakdown weights (`50`/`30`/`20`), quiz timer/lives/bonuses, XP multipliers | Web (`playScoring.ts`), Android (`PlayScoring.kt`), Backend (`playValidation.js`, `server.js`) |
| `shared-content/scoring/progression.json` | 10 canonical `playerRanks` (`0`..`5000` XP), `streakMultipliers` (`0d=1.0x`, `3d=1.1x`, `7d=1.2x`), `milestoneBadges` (`badge-zero-fillers` >= `95`, `badge-quest-complete`) | Web (`playScoring.ts`, `playLevels.ts`), Android (`PlayScoring.kt`), Backend (`playValidation.js`) |
| `shared-content/scoring/test-vectors.json` | Golden cross-platform test vectors across 12 calculation domains | Web Vitest, Android JUnit, Backend tests |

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

## 6. Known Rollout & Follow-Up Boundaries

- **Backend & Website cutover**: Production Supabase migrations `20261218000001..004` are verified live (`23/23`), but deploying the Stage 3 backend (`backend/local-processor`) and promoting the Stage 3 website (`frontend/`) require explicit operator approval.
- **Unverified legacy client compatibility**: Legacy `origin/main` web clients do not send `sessionId` and will receive HTTP `400` after Stage 3 backend deployment; promote the Stage 3 web build simultaneously.
- **Local telemetry verification**: Future independent audio/video telemetry verification is required before `score_verified` / `xp_verified` can transition from `false` to `true`.
