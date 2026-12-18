import { describe, expect, it } from 'vitest';
import vectors from '@shared-content/scoring/test-vectors.json';
import {
  buildScoreBreakdown,
  calculatePlayerLevel,
  computeStars,
  getLevelById,
  getStreakMultiplier,
  getStreakMultiplierLabel,
} from '@/data/playLevels';
import {
  clampScore,
  computeBreathingScore,
  computeDailyReflectionXp,
  computeFillerHuntScore,
  computeQuizScore,
  computeReplayXp,
  computeRms,
  isVoiceActivity,
  isZeroFillerEligible,
  resolveSpeakingSeconds,
  type VoiceMeterState,
} from '@/lib/playScoring';

function toNumber(raw: number | string | null): number {
  if (raw === 'NaN') return Number.NaN;
  if (raw === 'Infinity') return Number.POSITIVE_INFINITY;
  if (raw === '-Infinity') return Number.NEGATIVE_INFINITY;
  return Number(raw);
}

describe('shared scoring and progression test vectors', () => {
  it('matches clampScore vectors', () => {
    for (const v of vectors.clampScore) {
      expect(clampScore(toNumber(v.input))).toBe(v.expected);
    }
  });

  it('matches voiceRmsBytes vectors', () => {
    for (const v of vectors.voiceRmsBytes) {
      const actual = computeRms(new Uint8Array(v.bytes));
      expect(Math.abs(actual - v.expected)).toBeLessThanOrEqual(v.tolerance);
    }
  });

  it('matches voiceActivity vectors', () => {
    for (const v of vectors.voiceActivity) {
      expect(isVoiceActivity(toNumber(v.rms))).toBe(v.expected);
    }
  });

  it('matches speakingSeconds vectors', () => {
    for (const v of vectors.speakingSeconds) {
      const actual = resolveSpeakingSeconds({
        needsMic: v.needsMic,
        meterState: v.meterState as VoiceMeterState,
        detectedSeconds: toNumber(v.detectedSeconds),
        capturedSeconds: toNumber(v.capturedSeconds),
      });
      expect(actual).toBe(v.expected);
    }
  });

  it('matches stars vectors', () => {
    for (const v of vectors.stars) {
      const level = getLevelById(v.levelId);
      expect(level).toBeDefined();
      expect(computeStars(toNumber(v.score), level!)).toBe(v.expected);
    }
  });

  it('matches scoreBreakdown vectors', () => {
    for (const v of vectors.scoreBreakdown) {
      const level = getLevelById(v.levelId);
      expect(level).toBeDefined();
      const breakdown = buildScoreBreakdown({
        level: level!,
        warmup: v.warmup,
        seconds: toNumber(v.seconds),
        covered: v.covered,
      });
      expect(breakdown.total).toBe(v.expectedTotal);
      expect(breakdown.parts.map((p) => p.points)).toEqual(v.expectedPoints);
      if ('expectedSpeakingDetail' in v && v.expectedSpeakingDetail !== null) {
        expect(breakdown.parts[1]?.detail).toBe(v.expectedSpeakingDetail);
      }
      if ('expectedDetailContains' in v && v.expectedDetailContains) {
        expect(breakdown.parts[0]?.detail).toContain(v.expectedDetailContains);
      }
    }
  });

  it('matches quizScore vectors', () => {
    for (const v of vectors.quizScore) {
      expect(computeQuizScore(v.finalCorrect, v.total, v.bestStreak, v.finalPoints)).toBe(v.expected);
    }
  });

  it('matches fillerHuntScore vectors', () => {
    for (const v of vectors.fillerHuntScore) {
      expect(computeFillerHuntScore(v.found, v.totalFillers, v.wrongTaps)).toBe(v.expected);
    }
  });

  it('matches breathingScore vectors', () => {
    for (const v of vectors.breathingScore) {
      expect(computeBreathingScore(v.hits, v.bestCombo)).toBe(v.expected);
    }
  });

  it('matches streakMultiplier vectors', () => {
    for (const v of vectors.streakMultiplier) {
      expect(getStreakMultiplier(v.streakDays)).toBe(v.expectedMultiplier);
      expect(getStreakMultiplierLabel(v.streakDays)).toBe(v.expectedLabel);
    }
  });

  it('matches playerLevel vectors', () => {
    for (const v of vectors.playerLevel) {
      const info = calculatePlayerLevel(v.xp);
      expect(info.level).toBe(v.expectedLevel);
      expect(info.currentRank.title).toBe(v.expectedTitle);
      expect(info.progressPercent).toBe(v.expectedProgressPercent);
      expect(info.xpNeededForNextLevel).toBe(v.expectedXpNeeded);
    }
  });

  it('matches replayXp vectors', () => {
    for (const v of vectors.replayXp) {
      expect(
        computeReplayXp({
          xpReward: v.xpReward,
          firstClear: v.firstClear,
          cleared: v.cleared,
          previousStars: v.previousStars,
          nextStars: v.nextStars,
          previousBestScore: v.previousBestScore,
          safeScore: v.safeScore,
          streakDays: v.streakDays,
        })
      ).toBe(v.expected);
    }
  });

  it('matches dailyReflectionXp vectors', () => {
    for (const v of vectors.dailyReflectionXp) {
      const score = v.score === null ? null : toNumber(v.score);
      const reward = computeDailyReflectionXp({ score, streakDays: v.streakDays });
      expect(reward.xpEarned).toBe(v.expectedXp);
      expect(reward.zeroFillersEligible).toBe(v.expectedZeroFillers);
    }
  });

  it('matches badgeEligibility vectors', () => {
    for (const v of vectors.badgeEligibility) {
      const score = v.score === null ? null : toNumber(v.score);
      expect(isZeroFillerEligible(score)).toBe(v.expectedZeroFillers);
    }
  });
});
