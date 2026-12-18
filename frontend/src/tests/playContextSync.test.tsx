import { act, render, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

const authMock = {
  sessionUserId: null as string | null,
  listener: null as ((event: string, session: { user: { id: string } } | null) => void) | null,
};

const syncMock = vi.fn();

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

import { PlayProvider, usePlay } from '@/contexts/PlayContext';

let latestPlay: ReturnType<typeof usePlay> | null = null;
function Consumer() {
  latestPlay = usePlay();
  return null;
}

describe('PlayContext account isolation, legacy migration, and retry behavior', () => {
  beforeEach(() => {
    localStorage.clear();
    authMock.sessionUserId = null;
    authMock.listener = null;
    syncMock.mockReset();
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

  it('clears cached local progress when switching from user-a to user-b so data never leaks', async () => {
    localStorage.setItem('tfu_play_owner_user_id_v1', 'user-a');
    localStorage.setItem('tfu_play_xp_v1', '500');
    localStorage.setItem('tfu_play_badges_v1', JSON.stringify(['badge-calm-starter']));
    localStorage.setItem('tfu_play_claimed_sessions_v1', JSON.stringify(['sess-a-1']));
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
    expect(localStorage.getItem('tfu_play_owner_user_id_v1')).toBe('user-b');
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
