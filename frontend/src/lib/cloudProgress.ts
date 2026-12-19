// Shared Supabase cloud persistence adapter for Learn and Play progress.
// Uses owner-only RLS tables from 20261218000001_add_learn_play_progress.sql.
import { supabase } from '@/integrations/supabase/client';
import type { Json } from '@/integrations/supabase/types';
import type { LevelProgress } from '@/data/playLevels';

const asRecordOfNumbers = (value: Json | null | undefined): Record<string, number> => {
  if (!value || typeof value !== 'object' || Array.isArray(value)) return {};
  const out: Record<string, number> = {};
  for (const [k, v] of Object.entries(value)) {
    const num = Number(v);
    if (Number.isFinite(num)) out[k] = num;
  }
  return out;
};

const asRecordOfStrings = (value: Json | null | undefined): Record<string, string> => {
  if (!value || typeof value !== 'object' || Array.isArray(value)) return {};
  const out: Record<string, string> = {};
  for (const [k, v] of Object.entries(value)) {
    if (typeof v === 'string') out[k] = v;
  }
  return out;
};

const asStringArray = (value: Json | null | undefined): string[] =>
  Array.isArray(value) ? value.filter((item): item is string => typeof item === 'string') : [];

export interface CloudLearnProgressRow {
  user_id: string;
  lesson_id: string;
  done: boolean;
  stars: number;
  xp: number;
  current_card_index: number;
  completed_at: string | null;
  updated_at?: string;
}

export interface CloudPlayLevelRow {
  user_id: string;
  level_id: string;
  best_score: number;
  stars: number;
  attempts: number;
  status: 'locked' | 'available' | 'completed';
  completed_at: string | null;
  updated_at?: string;
}

export interface CloudPlayUserStateRow {
  user_id: string;
  xp: number;
  legacy_base_xp: number;
  xp_events: Record<string, number>;
  badges: string[];
  badge_dates: Record<string, string>;
  streak: number;
  longest_streak: number;
  last_active_date: string | null;
  claimed_sessions: string[];
  updated_at?: string;
}

const pickEarliest = (a: string | null | undefined, b: string | null | undefined): string | null => {
  const ca = a?.trim() || null;
  const cb = b?.trim() || null;
  if (!ca) return cb;
  if (!cb) return ca;
  return ca <= cb ? ca : cb;
};

export function mergePlayLevelMaps(
  local: Record<string, LevelProgress>,
  remote: Record<string, LevelProgress>
): Record<string, LevelProgress> {
  const keys = new Set([...Object.keys(local), ...Object.keys(remote)]);
  const merged: Record<string, LevelProgress> = {};
  for (const key of keys) {
    const l = local[key];
    const r = remote[key];
    if (l && r) {
      const completed = l.status === 'completed' || r.status === 'completed';
      merged[key] = {
        bestScore: Math.max(l.bestScore, r.bestScore),
        stars: Math.max(l.stars, r.stars),
        attempts: Math.max(l.attempts, r.attempts),
        status: completed ? 'completed' : l.status === 'available' || r.status === 'available' ? 'available' : 'locked',
        completedAt: completed ? pickEarliest(l.completedAt, r.completedAt) : null,
      };
    } else if (l) {
      merged[key] = l;
    } else if (r) {
      merged[key] = r;
    }
  }
  return merged;
}

export function mergePlayXpEvents(
  localEvents: Record<string, number>,
  remoteEvents: Record<string, number>
): Record<string, number> {
  const merged: Record<string, number> = {};
  const keys = new Set([...Object.keys(localEvents ?? {}), ...Object.keys(remoteEvents ?? {})]);
  for (const sessionId of keys) {
    const lVal = Number.isFinite(Number(localEvents?.[sessionId])) ? Number(localEvents[sessionId]) : 0;
    const rVal = Number.isFinite(Number(remoteEvents?.[sessionId])) ? Number(remoteEvents[sessionId]) : 0;
    const amount = Math.max(0, Math.round(Math.max(lVal, rVal)));
    if (amount > 0) merged[sessionId] = amount;
  }
  return merged;
}

export async function syncPlayStateWithSupabase(opts: {
  userId: string;
  progress: Record<string, LevelProgress>;
  xp: number;
  legacyBaseXp?: number;
  xpEvents?: Record<string, number>;
  badges: string[];
  badgeDates: Record<string, string>;
  streak: number;
  longestStreak: number;
  lastActiveDate: string | null;
  claimedSessions: string[];
}): Promise<{
  progress: Record<string, LevelProgress>;
  xp: number;
  legacyBaseXp: number;
  xpEvents: Record<string, number>;
  badges: string[];
  badgeDates: Record<string, string>;
  streak: number;
  longestStreak: number;
  lastActiveDate: string | null;
  claimedSessions: string[];
} | null> {
  try {
    const [levelsRes, stateRes] = await Promise.all([
      supabase.from('play_level_progress').select('*').eq('user_id', opts.userId),
      supabase.from('play_user_state').select('*').eq('user_id', opts.userId),
    ]);

    if (levelsRes.error || stateRes.error) {
      return null;
    }

    const remoteLevels: Record<string, LevelProgress> = {};
    for (const row of levelsRes.data ?? []) {
      remoteLevels[row.level_id] = {
        bestScore: Number(row.best_score) || 0,
        stars: Number(row.stars) || 0,
        attempts: Number(row.attempts) || 0,
        status: row.status === 'completed' ? 'completed' : row.status === 'locked' ? 'locked' : 'available',
        completedAt: row.completed_at ?? null,
      };
    }

    const mergedProgress = mergePlayLevelMaps(opts.progress, remoteLevels);
    const levelRows: CloudPlayLevelRow[] = Object.entries(mergedProgress).map(([levelId, p]) => ({
      user_id: opts.userId,
      level_id: levelId,
      best_score: Math.max(0, Math.min(100, Math.round(p.bestScore))),
      stars: Math.max(0, Math.min(3, Math.round(p.stars))),
      attempts: Math.max(0, Math.round(p.attempts)),
      status: p.status,
      completed_at: p.completedAt ?? null,
    }));
    if (levelRows.length > 0) {
      const levelsUpsertRes = await supabase
        .from('play_level_progress')
        .upsert(levelRows, { onConflict: 'user_id,level_id' });
      if (levelsUpsertRes?.error) {
        return null;
      }
    }

    const rawRemoteState = stateRes.data?.[0];
    const remoteBadges = asStringArray(rawRemoteState?.badges);
    const remoteBadgeDates = asRecordOfStrings(rawRemoteState?.badge_dates);
    const remoteClaimed = asStringArray(rawRemoteState?.claimed_sessions);
    const remoteXpEvents = asRecordOfNumbers(rawRemoteState?.xp_events);
    const mergedBadges = Array.from(new Set([...(opts.badges ?? []), ...remoteBadges]));
    const mergedBadgeDates: Record<string, string> = { ...(opts.badgeDates ?? {}) };
    for (const [k, v] of Object.entries(remoteBadgeDates)) {
      const earliest = pickEarliest(mergedBadgeDates[k], v);
      if (earliest) mergedBadgeDates[k] = earliest;
    }
    const mergedClaimed = Array.from(new Set([...(opts.claimedSessions ?? []), ...remoteClaimed]));
    const remoteDate = rawRemoteState?.last_active_date ?? null;
    const localDate = opts.lastActiveDate ?? null;
    let resolvedDate = localDate;
    let resolvedStreak = opts.streak;
    if (remoteDate && (!localDate || remoteDate > localDate)) {
      resolvedDate = remoteDate;
      resolvedStreak = rawRemoteState?.streak ?? 0;
    } else if (remoteDate && localDate && remoteDate === localDate) {
      resolvedStreak = Math.max(opts.streak, rawRemoteState?.streak ?? 0);
    }
    const mergedLongest = Math.max(opts.longestStreak, rawRemoteState?.longest_streak ?? 0, resolvedStreak);
    const mergedXpEvents = mergePlayXpEvents(opts.xpEvents ?? {}, remoteXpEvents);
    const eventsSum = Object.values(mergedXpEvents).reduce((sum, val) => sum + val, 0);
    const mergedLegacyBase = Math.max(0, Math.round(opts.legacyBaseXp ?? 0), Math.round(rawRemoteState?.legacy_base_xp ?? 0));
    const mergedXp = Math.max(opts.xp, rawRemoteState?.xp ?? 0, mergedLegacyBase + eventsSum);

    const payload: CloudPlayUserStateRow = {
      user_id: opts.userId,
      xp: mergedXp,
      legacy_base_xp: mergedLegacyBase,
      xp_events: mergedXpEvents,
      badges: mergedBadges,
      badge_dates: mergedBadgeDates,
      streak: resolvedStreak,
      longest_streak: mergedLongest,
      last_active_date: resolvedDate,
      claimed_sessions: mergedClaimed,
    };
    const stateUpsertRes = await supabase.from('play_user_state').upsert(payload, { onConflict: 'user_id' });
    if (stateUpsertRes?.error) {
      return null;
    }

    return {
      progress: mergedProgress,
      xp: mergedXp,
      legacyBaseXp: mergedLegacyBase,
      xpEvents: mergedXpEvents,
      badges: mergedBadges,
      badgeDates: mergedBadgeDates,
      streak: resolvedStreak,
      longestStreak: mergedLongest,
      lastActiveDate: resolvedDate,
      claimedSessions: mergedClaimed,
    };
  } catch {
    return null;
  }
}

export async function syncLearnProgressWithSupabase(
  userId: string,
  localLessons: Record<
    string,
    { done?: boolean; stars?: number; xp?: number; currentCardIndex?: number; completedAt?: string | null }
  >
): Promise<
  Record<
    string,
    { done: boolean; stars: number; xp: number; currentCardIndex: number; completedAt: string | null }
  > | null
> {
  try {
    const res = await supabase.from('learn_progress').select('*').eq('user_id', userId);
    if (res.error) return null;

    const merged: Record<
      string,
      { done: boolean; stars: number; xp: number; currentCardIndex: number; completedAt: string | null }
    > = {};
    for (const row of (res.data ?? []) as CloudLearnProgressRow[]) {
      merged[row.lesson_id] = {
        done: Boolean(row.done),
        stars: Number(row.stars) || 0,
        xp: Number(row.xp) || 0,
        currentCardIndex: Math.max(0, Math.round(Number(row.current_card_index) || 0)),
        completedAt: row.completed_at ?? null,
      };
    }
    for (const [lessonId, local] of Object.entries(localLessons)) {
      const existing = merged[lessonId];
      const done = Boolean(existing?.done || local.done);
      const existingCard = existing?.currentCardIndex ?? 0;
      const localCard = Math.max(0, Math.round(Number(local.currentCardIndex) || 0));
      const preservedCompletedAt = done
        ? pickEarliest(existing?.completedAt, local.completedAt) ?? new Date().toISOString()
        : null;
      merged[lessonId] = {
        done,
        stars: Math.max(existing?.stars ?? 0, local.stars ?? 0),
        xp: Math.max(existing?.xp ?? 0, local.xp ?? 0),
        currentCardIndex: Math.max(existingCard, localCard),
        completedAt: preservedCompletedAt,
      };
    }
    const rows: CloudLearnProgressRow[] = Object.entries(merged).map(([lessonId, v]) => ({
      user_id: userId,
      lesson_id: lessonId,
      done: v.done,
      stars: v.stars,
      xp: v.xp,
      current_card_index: v.currentCardIndex,
      completed_at: v.completedAt,
    }));
    if (rows.length > 0) {
      const learnUpsertRes = await supabase
        .from('learn_progress')
        .upsert(rows, { onConflict: 'user_id,lesson_id' });
      if (learnUpsertRes?.error) {
        return null;
      }
    }
    return merged;
  } catch {
    return null;
  }
}
