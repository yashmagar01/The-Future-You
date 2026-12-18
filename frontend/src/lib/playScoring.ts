/** Shared pure scoring and browser voice activity helpers driven by canonical JSON config. */
import {
  sharedMilestoneBadges,
  sharedScoringConfig,
  sharedStreakMultipliers,
  type PlayScoringConfig,
  type StreakMultiplierRule,
} from '@/lib/shared-content';

export type VoiceMeterState = 'idle' | 'active' | 'unavailable';

/** RMS gate for voice activity detection (0..1 amplitude). */
export const VOICE_RMS_THRESHOLD = sharedScoringConfig.voice.rmsThreshold;

/** Canonical filler words used by Filler Hunt. */
export const FILLER_WORDS: ReadonlySet<string> = new Set(
  sharedScoringConfig.voice.fillerWords.map((w) => w.toLowerCase())
);

/** Quiz timer and lives read from canonical play-scoring.json. */
export const QUIZ_SECONDS = sharedScoringConfig.quiz.timerSeconds;
export const QUIZ_LIVES = sharedScoringConfig.quiz.lives;

/** Clamp any score input safely to integer [0, 100], returning 0 for NaN/Infinity. */
export const clampScore = (value: number): number => {
  if (!Number.isFinite(value)) return 0;
  const rounded = Math.round(value);
  return Math.max(0, Math.min(100, rounded === 0 ? 0 : rounded));
};

/**
 * Root-mean-square of Web Audio time-domain bytes (silence is centred on 128).
 */
export const computeRms = (timeDomainData: Uint8Array): number => {
  if (timeDomainData.length === 0) return 0;
  let sum = 0;
  for (let i = 0; i < timeDomainData.length; i++) {
    const value = (timeDomainData[i] - 128) / 128;
    sum += value * value;
  }
  return Math.sqrt(sum / timeDomainData.length);
};

export const isVoiceActivity = (
  rms: number,
  threshold: number = VOICE_RMS_THRESHOLD
): boolean => Number.isFinite(rms) && Number.isFinite(threshold) && rms > threshold;

/**
 * Only actual detected voice time counts. If the meter never started (old
 * browser, blocked AudioContext, uploaded take), speaking points are 0 instead
 * of silently crediting the full duration.
 */
export const resolveSpeakingSeconds = (opts: {
  needsMic: boolean;
  meterState: VoiceMeterState;
  detectedSeconds: number;
  capturedSeconds: number;
}): number => {
  const captured = Number.isFinite(opts.capturedSeconds) ? Math.max(0, opts.capturedSeconds) : 0;
  if (!opts.needsMic) return captured;
  if (opts.meterState !== 'active') return 0;
  const detected = Number.isFinite(opts.detectedSeconds) ? Math.max(0, opts.detectedSeconds) : 0;
  return Math.min(captured, detected);
};

export const computeQuizScore = (
  finalCorrect: number,
  total: number,
  bestStreak: number,
  finalPoints: number,
  config: PlayScoringConfig['quiz'] = sharedScoringConfig.quiz
): number => {
  if (!Number.isFinite(total) || total <= 0) return 0;
  const safeCorrect = Number.isFinite(finalCorrect) ? Math.max(0, Math.min(total, finalCorrect)) : 0;
  const safeStreak = Number.isFinite(bestStreak) ? Math.max(0, bestStreak) : 0;
  const safePoints = Number.isFinite(finalPoints) ? Math.max(0, finalPoints) : 0;
  const base = (safeCorrect / total) * 100;
  const bonus = Math.min(config.maxStreakBonus, safeStreak * config.streakBonusPerHit);
  const ptsBonus = Math.min(config.maxPointsBonus, Math.floor(safePoints / config.pointsPerBonusStep));
  return clampScore(base * config.baseWeight + bonus + ptsBonus);
};

export const computeFillerHuntScore = (
  found: number,
  totalFillers: number,
  wrongTaps: number
): number => {
  const safeTotal = Number.isFinite(totalFillers) ? Math.max(1, totalFillers) : 1;
  const safeFound = Number.isFinite(found) ? Math.max(0, found) : 0;
  const safeWrong = Number.isFinite(wrongTaps) ? Math.max(0, wrongTaps) : 0;
  return clampScore((safeFound / safeTotal) * 100 - safeWrong * 8);
};

export const computeBreathingScore = (hits: number, bestCombo: number): number => {
  const safeHits = Number.isFinite(hits) ? Math.max(0, Math.min(4, Math.trunc(hits))) : 0;
  const safeCombo = Number.isFinite(bestCombo) ? Math.max(0, Math.min(5, Math.trunc(bestCombo))) : 0;
  return clampScore(30 + safeHits * 15 + safeCombo * 2 + (safeHits === 4 ? 10 : 0));
};

export const resolveStreakMultiplierRule = (
  streakDays: number,
  rules: readonly StreakMultiplierRule[] = sharedStreakMultipliers
): StreakMultiplierRule => {
  const safeDays = Number.isFinite(streakDays) ? Math.max(0, Math.trunc(streakDays)) : 0;
  const sorted = [...rules].sort((a, b) => b.minDays - a.minDays);
  return sorted.find((rule) => safeDays >= rule.minDays) ?? { minDays: 0, multiplier: 1, label: 'No streak bonus yet' };
};

export const computeReplayXp = (opts: {
  xpReward: number;
  firstClear: boolean;
  cleared: boolean;
  previousStars: number;
  nextStars: number;
  previousBestScore: number;
  safeScore: number;
  streakDays: number;
  xpConfig?: PlayScoringConfig['xp'];
  streakRules?: readonly StreakMultiplierRule[];
}): number => {
  if (!opts.cleared) return 0;
  const xpCfg = opts.xpConfig ?? sharedScoringConfig.xp;
  const reward = Number.isFinite(opts.xpReward) ? Math.max(0, opts.xpReward) : 0;
  const prevStars = Number.isFinite(opts.previousStars) ? Math.max(0, opts.previousStars) : 0;
  const nextStars = Number.isFinite(opts.nextStars) ? Math.max(0, opts.nextStars) : 0;
  const prevBest = Number.isFinite(opts.previousBestScore) ? Math.max(0, opts.previousBestScore) : 0;
  const safeScore = clampScore(opts.safeScore);

  let baseXp = 0;
  if (opts.firstClear) {
    baseXp = reward;
  } else if (nextStars > prevStars) {
    baseXp = Math.round(reward * xpCfg.replayStarImprovementMultiplier * (nextStars - prevStars));
  } else if (safeScore > prevBest) {
    baseXp = Math.round(reward * xpCfg.replayScoreImprovementMultiplier);
  }
  const multiplier = resolveStreakMultiplierRule(opts.streakDays, opts.streakRules).multiplier;
  return Math.max(0, Math.round(baseXp * multiplier));
};

export const computeDailyReflectionXp = (opts: {
  score?: number | null;
  streakDays: number;
  xpConfig?: PlayScoringConfig['xp'];
  streakRules?: readonly StreakMultiplierRule[];
}): { xpEarned: number; zeroFillersEligible: boolean } => {
  const xpCfg = opts.xpConfig ?? sharedScoringConfig.xp;
  const hasValidScore = typeof opts.score === 'number' && Number.isFinite(opts.score);
  const safeScore = hasValidScore ? clampScore(opts.score!) : undefined;
  const scoreBonus =
    safeScore !== undefined && safeScore >= xpCfg.dailyReflectionScoreBonusThreshold
      ? Math.round((safeScore - xpCfg.dailyReflectionScoreBonusThreshold) * xpCfg.dailyReflectionScoreBonusMultiplier)
      : 0;
  const multiplier = resolveStreakMultiplierRule(opts.streakDays, opts.streakRules).multiplier;
  const xpEarned = Math.max(0, Math.round((xpCfg.dailyReflectionBaseXp + scoreBonus) * multiplier));
  const zeroFillersEligible =
    safeScore !== undefined && safeScore >= Math.max(xpCfg.zeroFillersScoreThreshold, sharedMilestoneBadges.zeroFillersMinScore);
  return { xpEarned, zeroFillersEligible };
};

export const isZeroFillerEligible = (
  score: number | null | undefined,
  minScore: number = sharedMilestoneBadges.zeroFillersMinScore
): boolean => typeof score === 'number' && Number.isFinite(score) && clampScore(score) >= minScore;

export type ServerSummaryStatus = 'idle' | 'loaded' | 'unavailable' | 'error';

export interface XpTrustBreakdown {
  /** Total progression XP displayed locally (strict identity: historicalXp + clientRecordedXp + pendingOfflineXp). */
  totalDisplayXp: number;
  /** Pre-ledger / imported XP (never verified server-side). */
  historicalXp: number;
  /** Local session XP (reflections, streaks, confirmed client plays) not in the pending score queue. */
  clientRecordedXp: number;
  /** Portion of local session XP linked to unconfirmed pending score submissions. */
  pendingOfflineXp: number;
  /** Sum of canonical XP estimates for pending queue entries not yet mapped in xpEvents. */
  pendingSubmissionEstimatedXp: number;
  /** Number of play score submissions still waiting to be accepted by the server. */
  pendingSubmissionsCount: number;
  /** Whether local pending queue storage is durably persisted. */
  durablePersistenceOk: boolean;
  /** Storage failure message if local queue persistence failed. */
  queuePersistenceError: string | null;
  /** Cumulative XP recorded in the tamper-resistant server reward ledger (null if unavailable/error/signed-out). */
  serverDerivedXp: number | null;
  /** Portion of serverDerivedXp that is unverified (telemetry not independently verified). */
  unverifiedServerDerivedXp: number | null;
  /** Independently verified XP (always <= serverDerivedXp when loaded; 0 without server telemetry verification). */
  verifiedXp: number;
  serverSummaryStatus: ServerSummaryStatus;
}

/**
 * Auditable XP accounting model separating client-writable local progression from the
 * tamper-resistant server reward ledger.
 * Invariant 1 (Local): historicalXp + clientRecordedXp + pendingOfflineXp === totalDisplayXp.
 * Invariant 2 (Server): when loaded, verifiedXp + unverifiedServerDerivedXp === serverDerivedXp.
 */
export const computeXpTrustBreakdown = (opts: {
  totalLocalXp: number;
  legacyBaseXp: number;
  xpEvents: Record<string, number>;
  pendingSubmissions: ReadonlyArray<{ sessionId: string; xp: number }>;
  serverDerivedXp: number | null;
  verifiedXp: number;
  serverSummaryStatus: ServerSummaryStatus;
  durablePersistenceOk?: boolean;
  queuePersistenceError?: string | null;
}): XpTrustBreakdown => {
  const safeTotal = Number.isFinite(opts.totalLocalXp) ? Math.max(0, Math.round(opts.totalLocalXp)) : 0;
  const safeLegacy = Number.isFinite(opts.legacyBaseXp) ? Math.max(0, Math.round(opts.legacyBaseXp)) : 0;

  let trackedEventsSum = 0;
  const cleanEvents: Record<string, number> = {};
  for (const [k, v] of Object.entries(opts.xpEvents ?? {})) {
    const cleanVal = Number.isFinite(Number(v)) ? Math.max(0, Math.round(Number(v))) : 0;
    if (cleanVal > 0) {
      cleanEvents[k] = cleanVal;
      trackedEventsSum += cleanVal;
    }
  }

  // Clamp tracked events if local total is unexpectedly lower, preserving exact additive sum.
  const effectiveTracked = Math.min(safeTotal, trackedEventsSum);
  const historicalXp = Math.max(safeLegacy, safeTotal - effectiveTracked) > safeTotal
    ? safeTotal
    : safeTotal - effectiveTracked;

  const uniquePendingIds = new Set<string>();
  const uniquePendingItems: Array<{ sessionId: string; xp: number }> = [];
  for (const item of opts.pendingSubmissions ?? []) {
    if (item.sessionId && !uniquePendingIds.has(item.sessionId)) {
      uniquePendingIds.add(item.sessionId);
      uniquePendingItems.push(item);
    }
  }

  let pendingInTracked = 0;
  let pendingSubmissionEstimatedXp = 0;
  for (const item of uniquePendingItems) {
    const ev = cleanEvents[item.sessionId] ?? 0;
    pendingInTracked += ev;
    const est = Number.isFinite(item.xp) ? Math.max(0, Math.round(item.xp)) : 0;
    pendingSubmissionEstimatedXp += ev > 0 ? ev : est;
  }

  const pendingOfflineXp = Math.min(effectiveTracked, pendingInTracked);
  const clientRecordedXp = Math.max(0, effectiveTracked - pendingOfflineXp);

  const serverLoaded =
    opts.serverSummaryStatus === 'loaded' &&
    typeof opts.serverDerivedXp === 'number' &&
    Number.isFinite(opts.serverDerivedXp);
  const cleanServerXp = serverLoaded ? Math.max(0, Math.round(opts.serverDerivedXp!)) : null;
  const cleanVerified =
    cleanServerXp === null
      ? 0
      : Math.min(
          cleanServerXp,
          Number.isFinite(opts.verifiedXp) ? Math.max(0, Math.round(opts.verifiedXp)) : 0
        );
  const unverifiedServerDerivedXp =
    cleanServerXp === null ? null : Math.max(0, cleanServerXp - cleanVerified);

  return {
    totalDisplayXp: safeTotal,
    historicalXp,
    clientRecordedXp,
    pendingOfflineXp,
    pendingSubmissionEstimatedXp,
    pendingSubmissionsCount: uniquePendingItems.length,
    durablePersistenceOk: opts.durablePersistenceOk ?? true,
    queuePersistenceError: opts.queuePersistenceError ?? null,
    serverDerivedXp: cleanServerXp,
    unverifiedServerDerivedXp,
    verifiedXp: cleanVerified,
    serverSummaryStatus: opts.serverSummaryStatus,
  };
};

export const takeFileExtension = (mimeType: string): string => {
  const type = mimeType.toLowerCase();
  if (type.includes('mp4')) return 'mp4';
  if (type.includes('ogg')) return 'ogg';
  if (type.includes('wav')) return 'wav';
  return 'webm';
};

export const takeFileName = (
  levelNumber: number,
  mimeType: string,
  now: number = Date.now()
): string => `future-you-level-${levelNumber}-${now}.${takeFileExtension(mimeType)}`;

/** Release the previous blob URL before replacing it (no-op for null). */
export const revokePreviousObjectUrl = (
  previous: string | null,
  revoke: (url: string) => void = (url) => URL.revokeObjectURL(url)
): void => {
  if (previous) revoke(previous);
};
