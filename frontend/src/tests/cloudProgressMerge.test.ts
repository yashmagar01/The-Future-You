import { beforeEach, describe, expect, it, vi } from 'vitest';

const mockState = {
  selectResponses: {} as Record<string, { data: unknown[] | null; error: { code?: string; message?: string } | null }>,
  upsertErrors: {} as Record<string, { code?: string; message?: string } | null>,
  upsertCalls: [] as Array<{ table: string; values: unknown }>,
};

vi.mock('@/integrations/supabase/client', () => ({
  supabase: {
    from: (table: string) => ({
      select: () => ({
        eq: async () => mockState.selectResponses[table] ?? { data: [], error: null },
      }),
      upsert: async (values: unknown) => {
        mockState.upsertCalls.push({ table, values });
        return { error: mockState.upsertErrors[table] ?? null };
      },
    }),
  },
}));

import {
  mergePlayXpEvents,
  syncLearnProgressWithSupabase,
  syncPlayStateWithSupabase,
} from '@/lib/cloudProgress';

describe('mergePlayXpEvents', () => {
  it('merges distinct offline session XP events without losing either device reward', () => {
    const merged = mergePlayXpEvents(
      { 'sess-web-1': 50 },
      { 'sess-android-1': 40 }
    );
    expect(merged).toEqual({
      'sess-web-1': 50,
      'sess-android-1': 40,
    });
    const total = Object.values(merged).reduce((sum, val) => sum + val, 0);
    expect(total).toBe(90);
  });

  it('deduplicates identical session IDs using max instead of double counting', () => {
    const merged = mergePlayXpEvents(
      { 'sess-1': 40, 'sess-bad': -10 },
      { 'sess-1': 48, 'sess-zero': 0 }
    );
    expect(merged).toEqual({ 'sess-1': 48 });
  });
});

describe('Supabase upsert error handling', () => {
  beforeEach(() => {
    mockState.selectResponses = {
      play_level_progress: { data: [], error: null },
      play_user_state: { data: [], error: null },
      learn_progress: { data: [], error: null },
    };
    mockState.upsertErrors = {};
    mockState.upsertCalls = [];
  });

  it('returns null when play_level_progress upsert fails instead of claiming success', async () => {
    mockState.upsertErrors.play_level_progress = { code: '500', message: 'write failed' };
    const result = await syncPlayStateWithSupabase({
      userId: 'user-a',
      progress: {
        'level-calm-grounded': {
          bestScore: 80,
          stars: 3,
          attempts: 1,
          status: 'completed',
          completedAt: '2026-12-18T12:00:00.000Z',
        },
      },
      xp: 40,
      legacyBaseXp: 0,
      xpEvents: { 'sess-1': 40 },
      badges: [],
      badgeDates: {},
      streak: 1,
      longestStreak: 1,
      lastActiveDate: '2026-12-18',
      claimedSessions: ['sess-1'],
    });
    expect(result).toBeNull();
  });

  it('returns null when play_user_state upsert fails instead of claiming success', async () => {
    mockState.upsertErrors.play_user_state = { code: '500', message: 'write failed' };
    const result = await syncPlayStateWithSupabase({
      userId: 'user-a',
      progress: {},
      xp: 40,
      legacyBaseXp: 0,
      xpEvents: { 'sess-1': 40 },
      badges: [],
      badgeDates: {},
      streak: 1,
      longestStreak: 1,
      lastActiveDate: '2026-12-18',
      claimedSessions: ['sess-1'],
    });
    expect(result).toBeNull();
  });

  it('returns null when learn_progress upsert fails instead of claiming success', async () => {
    mockState.upsertErrors.learn_progress = { code: '500', message: 'write failed' };
    const result = await syncLearnProgressWithSupabase('user-a', {
      'lesson-1': { done: true, stars: 3, xp: 20 },
    });
    expect(result).toBeNull();
  });

  it('merges web and android xp_events and returns total only when all upserts succeed', async () => {
    mockState.selectResponses.play_user_state = {
      data: [{
        user_id: 'user-a',
        xp: 40,
        legacy_base_xp: 0,
        xp_events: { 'sess-android-1': 40 },
        badges: ['badge-calm-starter'],
        badge_dates: {},
        streak: 1,
        longest_streak: 1,
        last_active_date: '2026-12-18',
        claimed_sessions: ['sess-android-1'],
      }],
      error: null,
    };

    const result = await syncPlayStateWithSupabase({
      userId: 'user-a',
      progress: {},
      xp: 50,
      legacyBaseXp: 0,
      xpEvents: { 'sess-web-1': 50 },
      badges: [],
      badgeDates: {},
      streak: 1,
      longestStreak: 1,
      lastActiveDate: '2026-12-18',
      claimedSessions: ['sess-web-1'],
    });
    expect(result).not.toBeNull();
    expect(result?.xpEvents).toEqual({ 'sess-android-1': 40, 'sess-web-1': 50 });
    expect(result?.xp).toBe(90);
    expect(result?.badges).toContain('badge-calm-starter');
  });

  it('preserves remote current_card_index and earliest completed_at during learn sync', async () => {
    const androidCompletedAt = '2026-12-10T08:00:00.000Z';
    mockState.selectResponses.learn_progress = {
      data: [{
        user_id: 'user-a',
        lesson_id: 'eye-contact-body-language',
        done: true,
        stars: 2,
        xp: 20,
        current_card_index: 6,
        completed_at: androidCompletedAt,
      }],
      error: null,
    };

    const result = await syncLearnProgressWithSupabase('user-a', {
      'eye-contact-body-language': {
        done: true,
        stars: 3,
        xp: 30,
        currentCardIndex: 2,
        completedAt: '2026-12-18T12:00:00.000Z',
      },
    });

    expect(result).not.toBeNull();
    expect(result?.['eye-contact-body-language']).toEqual({
      done: true,
      stars: 3,
      xp: 30,
      currentCardIndex: 6,
      completedAt: androidCompletedAt,
    });
    const learnUpsert = mockState.upsertCalls.find((call) => call.table === 'learn_progress');
    expect(learnUpsert?.values).toEqual([{
      user_id: 'user-a',
      lesson_id: 'eye-contact-body-language',
      done: true,
      stars: 3,
      xp: 30,
      current_card_index: 6,
      completed_at: androidCompletedAt,
    }]);
  });

  it('does not reset remote current_card_index when local web entry omits card index', async () => {
    mockState.selectResponses.learn_progress = {
      data: [{
        user_id: 'user-a',
        lesson_id: 'prep-structure',
        done: false,
        stars: 0,
        xp: 0,
        current_card_index: 4,
        completed_at: null,
      }],
      error: null,
    };

    const result = await syncLearnProgressWithSupabase('user-a', {
      'prep-structure': { done: false, stars: 0, xp: 0 },
    });

    expect(result?.['prep-structure'].currentCardIndex).toBe(4);
    expect(result?.['prep-structure'].completedAt).toBeNull();
  });

  it('supports partial resume, retry idempotency, and isolates per-user learn progress queries', async () => {
    mockState.selectResponses.learn_progress = {
      data: [{
        user_id: 'user-a',
        lesson_id: 'seven-cs',
        done: false,
        stars: 0,
        xp: 0,
        current_card_index: 3,
        completed_at: null,
      }],
      error: null,
    };

    const first = await syncLearnProgressWithSupabase('user-a', {
      'seven-cs': { done: false, stars: 0, xp: 0, currentCardIndex: 5 },
    });
    expect(first?.['seven-cs']).toEqual({
      done: false,
      stars: 0,
      xp: 0,
      currentCardIndex: 5,
      completedAt: null,
    });

    // Retry with stale lower card index must not regress saved resume index.
    mockState.selectResponses.learn_progress = {
      data: [{
        user_id: 'user-a',
        lesson_id: 'seven-cs',
        done: false,
        stars: 0,
        xp: 0,
        current_card_index: 5,
        completed_at: null,
      }],
      error: null,
    };
    const retry = await syncLearnProgressWithSupabase('user-a', {
      'seven-cs': { done: false, stars: 0, xp: 0, currentCardIndex: 2 },
    });
    expect(retry?.['seven-cs'].currentCardIndex).toBe(5);

    // Account B starting with empty remote rows never inherits user-a progress.
    mockState.selectResponses.learn_progress = { data: [], error: null };
    mockState.upsertCalls = [];
    const userB = await syncLearnProgressWithSupabase('user-b', {});
    expect(userB).toEqual({});
    expect(mockState.upsertCalls).toHaveLength(0);
  });
});
