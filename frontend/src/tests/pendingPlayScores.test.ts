import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import {
  PENDING_PLAY_SCORES_KEY,
  enqueuePendingScore,
  getPendingScoresForUser,
  markPendingScoreError,
  removePendingScore,
  resetVolatileQueueForTests,
} from '@/lib/pendingPlayScores';

describe('pendingPlayScores browser queue durability', () => {
  beforeEach(() => {
    localStorage.clear();
    resetVolatileQueueForTests();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('reports quota_exceeded explicitly when localStorage throws QuotaExceededError', () => {
    const quotaErr = new DOMException('Quota exceeded', 'QuotaExceededError');
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw quotaErr;
    });

    const res = enqueuePendingScore({
      userId: 'user-a',
      sessionId: 'sess-quota-1',
      levelId: 'level-calm-grounded',
      score: 82,
      stars: 3,
      xp: 40,
    });

    expect(res.ok).toBe(false);
    expect(res.reason).toBe('quota_exceeded');
    expect(res.error).toContain('Quota');
    // Volatile fallback keeps item retryable while tab remains open.
    expect(getPendingScoresForUser('user-a')).toHaveLength(1);
  });

  it('reports storage_unavailable explicitly when localStorage throws SecurityError', () => {
    const secErr = new DOMException('Storage blocked', 'SecurityError');
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw secErr;
    });

    const res = enqueuePendingScore({
      userId: 'user-a',
      sessionId: 'sess-sec-1',
      levelId: 'level-calm-grounded',
      score: 75,
      stars: 2,
      xp: 40,
    });

    expect(res.ok).toBe(false);
    expect(res.reason).toBe('storage_unavailable');
    const markRes = markPendingScoreError('user-a', 'sess-sec-1', 'offline');
    expect(markRes.ok).toBe(false);
    expect(markRes.reason).toBe('storage_unavailable');
    expect(markRes.item?.attempts).toBe(1);
  });

  it('recovers safely from malformed JSON and partial objects without crashing', () => {
    localStorage.setItem(PENDING_PLAY_SCORES_KEY, '{bad-json');
    expect(getPendingScoresForUser('user-a')).toEqual([]);

    localStorage.setItem(
      PENDING_PLAY_SCORES_KEY,
      JSON.stringify([
        { broken: true },
        null,
        {
          userId: 'user-a',
          sessionId: 'valid-1',
          levelId: 'level-calm-grounded',
          score: 78,
          stars: 3,
          xp: 40,
          attempts: 0,
          lastError: null,
          createdAt: '2026-12-18T12:00:00.000Z',
        },
      ])
    );

    const items = getPendingScoresForUser('user-a');
    expect(items).toHaveLength(1);
    expect(items[0].sessionId).toBe('valid-1');
  });

  it('deduplicates identical sessionId per user and survives simulated browser restart', async () => {
    const first = enqueuePendingScore({
      userId: 'user-a',
      sessionId: 'dup-sess-1',
      levelId: 'level-calm-grounded',
      score: 70,
      stars: 2,
      xp: 40,
    });
    expect(first.ok).toBe(true);
    expect(first.alreadyQueued).toBe(false);

    const dup = enqueuePendingScore({
      userId: 'user-a',
      sessionId: 'dup-sess-1',
      levelId: 'level-calm-grounded',
      score: 99,
      stars: 3,
      xp: 40,
    });
    expect(dup.ok).toBe(true);
    expect(dup.alreadyQueued).toBe(true);
    expect(getPendingScoresForUser('user-a')).toHaveLength(1);
    expect(getPendingScoresForUser('user-a')[0].score).toBe(70);

    // Different user keeps isolated queue even with identical sessionId.
    enqueuePendingScore({
      userId: 'user-b',
      sessionId: 'dup-sess-1',
      levelId: 'level-calm-grounded',
      score: 88,
      stars: 3,
      xp: 40,
    });
    expect(getPendingScoresForUser('user-a')).toHaveLength(1);
    expect(getPendingScoresForUser('user-b')).toHaveLength(1);

    // Simulate full browser reload by resetting module cache and reading persisted localStorage.
    vi.resetModules();
    const reloaded = await import('@/lib/pendingPlayScores');
    expect(reloaded.getPendingScoresForUser('user-a')).toHaveLength(1);
    expect(reloaded.getPendingScoresForUser('user-b')).toHaveLength(1);

    const rmRes = reloaded.removePendingScore('user-a', 'dup-sess-1');
    expect(rmRes.ok).toBe(true);
    expect(reloaded.getPendingScoresForUser('user-a')).toHaveLength(0);
    expect(reloaded.getPendingScoresForUser('user-b')).toHaveLength(1);
  });
});
