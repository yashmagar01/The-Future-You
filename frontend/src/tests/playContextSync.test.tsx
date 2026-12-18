import { act, render, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

const authMock = {
  sessionUserId: null as string | null,
  listener: null as ((event: string, session: { user: { id: string } } | null) => void) | null,
};

const syncMock = vi.fn();
const savePlayScoreMock = vi.fn();
const fetchRewardsSummaryMock = vi.fn();

vi.mock('@/integrations/supabase/client', () => ({
  supabase: {
    auth: {
      getSession: async () => ({
        data: { session: authMock.sessionUserId ? { user: { id: authMock.sessionUserId } } : null },
      }),
      onAuthStateChange: (cb: (event: string, session: { user: { id: string } } | null) => void) => {
        authMock.listener = cb;
        return { data: { subscription: { unsubscribe: vi.fn() } } };
      },
    },
  },
}));

vi.mock('@/lib/cloudProgress', () => ({
  syncPlayStateWithSupabase: (...args: unknown[]) => syncMock(...args),
}));

vi.mock('@/lib/api', () => ({
  api: {
    savePlayScore: (...args: unknown[]) => savePlayScoreMock(...args),
    fetchPlayRewardsSummary: (...args: unknown[]) => fetchRewardsSummaryMock(...args),
  },
}));

import { PlayProvider, usePlay } from '@/contexts/PlayContext';
import {
  PENDING_PLAY_SCORES_KEY,
  getPendingScoresForUser,
  resetVolatileQueueForTests,
} from '@/lib/pendingPlayScores';

let latestPlay: ReturnType<typeof usePlay> | null = null;
function Consumer() {
  latestPlay = usePlay();
  return null;
}

describe('PlayContext account isolation, legacy migration, durable pending queue, and XP reconciliation', () => {
  beforeEach(() => {
    localStorage.clear();
    resetVolatileQueueForTests();
    vi.restoreAllMocks();
    authMock.sessionUserId = null;
    authMock.listener = null;
    syncMock.mockReset();
    savePlayScoreMock.mockReset();
    fetchRewardsSummaryMock.mockReset();
    fetchRewardsSummaryMock.mockResolvedValue({ status: 'unavailable', summary: null });
    latestPlay = null;
  });

  it('migrates anonymous legacy XP on first sign-in without losing progress', async () => {
    localStorage.setItem('tfu_play_xp_v1', '120');
    authMock.sessionUserId = 'user-a';
    syncMock.mockImplementation(async (opts) => ({
      progress: opts.progress,
      xp: opts.xp,
      legacyBaseXp: opts.legacyBaseXp,
      xpEvents: opts.xpEvents,
      badges: opts.badges,
      badgeDates: opts.badgeDates,
      streak: opts.streak,
      longestStreak: opts.longestStreak,
      lastActiveDate: opts.lastActiveDate,
      claimedSessions: opts.claimedSessions,
    }));

    render(
      <PlayProvider>
        <Consumer />
      </PlayProvider>
    );

    await waitFor(() => expect(syncMock).toHaveBeenCalled());
    expect(syncMock.mock.calls[0][0].userId).toBe('user-a');
    expect(syncMock.mock.calls[0][0].xp).toBe(120);
    expect(syncMock.mock.calls[0][0].legacyBaseXp).toBe(120);
    expect(localStorage.getItem('tfu_play_owner_user_id_v1')).toBe('user-a');
  });

  it('clears cached local progress and ignores other users pending scores when switching accounts', async () => {
    localStorage.setItem('tfu_play_owner_user_id_v1', 'user-a');
    localStorage.setItem('tfu_play_xp_v1', '500');
    localStorage.setItem('tfu_play_badges_v1', JSON.stringify(['badge-calm-starter']));
    localStorage.setItem('tfu_play_claimed_sessions_v1', JSON.stringify(['sess-a-1']));
    localStorage.setItem(
      PENDING_PLAY_SCORES_KEY,
      JSON.stringify([
        {
          userId: 'user-a',
          sessionId: 'pending-a-1',
          levelId: 'level-calm-grounded',
          score: 80,
          stars: 3,
          xp: 40,
          attempts: 1,
          lastError: 'offline',
          createdAt: '2026-12-18T12:00:00.000Z',
        },
      ])
    );
    authMock.sessionUserId = 'user-b';

    syncMock.mockImplementation(async (opts) => ({
      progress: opts.progress,
      xp: opts.xp,
      legacyBaseXp: opts.legacyBaseXp,
      xpEvents: opts.xpEvents,
      badges: opts.badges,
      badgeDates: opts.badgeDates,
      streak: opts.streak,
      longestStreak: opts.longestStreak,
      lastActiveDate: opts.lastActiveDate,
      claimedSessions: opts.claimedSessions,
    }));

    render(
      <PlayProvider>
        <Consumer />
      </PlayProvider>
    );

    await waitFor(() => expect(syncMock).toHaveBeenCalled());
    const payload = syncMock.mock.calls[0][0];
    expect(payload.userId).toBe('user-b');
    expect(payload.xp).toBe(0);
    expect(payload.legacyBaseXp).toBe(0);
    expect(payload.badges).toEqual([]);
    expect(payload.claimedSessions).toEqual([]);
    // Must never upload user-a's pending score under user-b's session.
    expect(savePlayScoreMock).not.toHaveBeenCalled();
    expect(getPendingScoresForUser('user-a')).toHaveLength(1);
    expect(localStorage.getItem('tfu_play_owner_user_id_v1')).toBe('user-b');
  });

  it('retains failed submissions when response drops after server commit and clears on duplicate-safe retry', async () => {
    authMock.sessionUserId = 'user-a';
    syncMock.mockImplementation(async (opts) => ({
      progress: opts.progress,
      xp: opts.xp,
      legacyBaseXp: opts.legacyBaseXp,
      xpEvents: opts.xpEvents,
      badges: opts.badges,
      badgeDates: opts.badgeDates,
      streak: opts.streak,
      longestStreak: opts.longestStreak,
      lastActiveDate: opts.lastActiveDate,
      claimedSessions: opts.claimedSessions,
    }));
    savePlayScoreMock
      .mockRejectedValueOnce(new Error('response lost after server commit'))
      .mockResolvedValueOnce({ ok: true, alreadyClaimed: true, rewardXp: 0 });
    fetchRewardsSummaryMock.mockResolvedValue({
      status: 'loaded',
      summary: {
        userId: 'user-a',
        serverDerivedXp: 40,
        verifiedXp: 0,
        entriesCount: 1,
        clientStateAuthoritative: false,
        trustModel: 'server_ledger_canonical_unverified_scores',
      },
    });

    render(
      <PlayProvider>
        <Consumer />
      </PlayProvider>
    );

    await waitFor(() => expect(syncMock).toHaveBeenCalledTimes(1));

    let outcome: { synced: boolean; pending: boolean; sessionId: string; durablePersistenceOk: boolean } | undefined;
    await act(async () => {
      latestPlay!.recordLevelResult('level-calm-grounded', 75, 'stable-sess-42');
      outcome = await latestPlay!.submitPlayScoreWithRetry({
        userId: 'user-a',
        sessionId: 'stable-sess-42',
        levelId: 'level-calm-grounded',
        score: 75,
        stars: 3,
        xp: 40,
      });
    });

    expect(outcome).toMatchObject({
      synced: false,
      pending: true,
      sessionId: 'stable-sess-42',
      durablePersistenceOk: true,
    });
    expect(getPendingScoresForUser('user-a')).toHaveLength(1);
    expect(latestPlay?.xpBreakdown.pendingOfflineXp).toBe(40);
    expect(latestPlay?.xpBreakdown.pendingSubmissionsCount).toBe(1);

    await act(async () => {
      window.dispatchEvent(new Event('online'));
    });

    await waitFor(() => expect(savePlayScoreMock).toHaveBeenCalledTimes(2));
    expect(savePlayScoreMock.mock.calls[1][0].sessionId).toBe('stable-sess-42');
    await waitFor(() => expect(getPendingScoresForUser('user-a')).toHaveLength(0));
    await waitFor(() => expect(latestPlay?.xpBreakdown.serverDerivedXp).toBe(40));
    expect(latestPlay?.xpBreakdown.pendingOfflineXp).toBe(0);
    expect(latestPlay?.xpBreakdown.verifiedXp).toBe(0);
    expect(latestPlay?.xpBreakdown.serverSummaryStatus).toBe('loaded');
    expect(latestPlay?.xpBreakdown.pendingSubmissionsCount).toBe(0);
  });

  it('surfaces storage failure without falsely claiming durable queuing', async () => {
    authMock.sessionUserId = 'user-a';
    syncMock.mockImplementation(async (opts) => ({
      progress: opts.progress,
      xp: opts.xp,
      legacyBaseXp: opts.legacyBaseXp,
      xpEvents: opts.xpEvents,
      badges: opts.badges,
      badgeDates: opts.badgeDates,
      streak: opts.streak,
      longestStreak: opts.longestStreak,
      lastActiveDate: opts.lastActiveDate,
      claimedSessions: opts.claimedSessions,
    }));

    render(
      <PlayProvider>
        <Consumer />
      </PlayProvider>
    );
    await waitFor(() => expect(syncMock).toHaveBeenCalledTimes(1));

    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new DOMException('Quota exceeded', 'QuotaExceededError');
    });
    savePlayScoreMock.mockRejectedValueOnce(new Error('offline'));

    let outcome: { durablePersistenceOk: boolean; error?: string } | undefined;
    await act(async () => {
      outcome = await latestPlay!.submitPlayScoreWithRetry({
        userId: 'user-a',
        sessionId: 'quota-fail-1',
        levelId: 'level-calm-grounded',
        score: 70,
        stars: 2,
        xp: 40,
      });
    });

    expect(outcome?.durablePersistenceOk).toBe(false);
    expect(outcome?.error).toContain('keep this tab open');
    expect(latestPlay?.xpBreakdown.durablePersistenceOk).toBe(false);
    expect(latestPlay?.xpBreakdown.queuePersistenceError).toBeTruthy();
  });

  it('clears server summary immediately on sign-out even while a submission is in flight', async () => {
    authMock.sessionUserId = 'user-a';
    syncMock.mockImplementation(async (opts) => ({
      progress: opts.progress,
      xp: opts.xp,
      legacyBaseXp: opts.legacyBaseXp,
      xpEvents: opts.xpEvents,
      badges: opts.badges,
      badgeDates: opts.badgeDates,
      streak: opts.streak,
      longestStreak: opts.longestStreak,
      lastActiveDate: opts.lastActiveDate,
      claimedSessions: opts.claimedSessions,
    }));
    let resolveInFlight: ((val: unknown) => void) | null = null;
    savePlayScoreMock.mockImplementation(
      () => new Promise((resolve) => { resolveInFlight = resolve; })
    );
    fetchRewardsSummaryMock.mockResolvedValue({
      status: 'loaded',
      summary: {
        userId: 'user-a',
        serverDerivedXp: 40,
        verifiedXp: 0,
        entriesCount: 1,
        clientStateAuthoritative: false,
        trustModel: 'server_ledger_canonical_unverified_scores',
      },
    });

    render(
      <PlayProvider>
        <Consumer />
      </PlayProvider>
    );
    await waitFor(() => expect(latestPlay?.xpBreakdown.serverDerivedXp).toBe(40));

    let inFlightPromise: Promise<unknown> | undefined;
    await act(async () => {
      inFlightPromise = latestPlay!.submitPlayScoreWithRetry({
        userId: 'user-a',
        sessionId: 'inflight-signout-1',
        levelId: 'level-calm-grounded',
        score: 80,
        stars: 3,
        xp: 40,
      });
    });

    // Sign out before the HTTP call finishes.
    await act(async () => {
      authMock.sessionUserId = null;
      authMock.listener?.('SIGNED_OUT', null);
    });
    expect(latestPlay?.xpBreakdown.serverDerivedXp).toBeNull();
    expect(latestPlay?.xpBreakdown.serverSummaryStatus).toBe('idle');

    // Late resolution for signed-out session must NOT restore user-a summary.
    await act(async () => {
      resolveInFlight?.({ ok: true, rewardXp: 40 });
      await inFlightPromise;
    });
    expect(latestPlay?.xpBreakdown.serverDerivedXp).toBeNull();
  });

  it('retries failed cloud sync automatically when the browser fires online', async () => {
    authMock.sessionUserId = 'user-a';
    syncMock.mockResolvedValueOnce(null).mockImplementationOnce(async (opts) => ({
      progress: opts.progress,
      xp: 40,
      legacyBaseXp: 0,
      xpEvents: { 'sess-1': 40 },
      badges: [],
      badgeDates: {},
      streak: 1,
      longestStreak: 1,
      lastActiveDate: '2026-12-18',
      claimedSessions: ['sess-1'],
    }));

    render(
      <PlayProvider>
        <Consumer />
      </PlayProvider>
    );

    await waitFor(() => expect(syncMock).toHaveBeenCalledTimes(1));

    await act(async () => {
      window.dispatchEvent(new Event('online'));
    });

    await waitFor(() => expect(syncMock).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(latestPlay?.xp).toBe(40));
  });
});
