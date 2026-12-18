import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import type { ReactNode } from 'react';
import {
  PLAY_LEVELS,
  ALL_BADGES,
  computeStars,
  findBadge,
  getLevelById,
  getLevelStatus,
  getStreakMultiplier,
  hasBadge,
  isLevelUnlocked as isPlayLevelUnlocked,
  calculatePlayerLevel,
  TASK_BADGE_IDS,
  type LevelProgress,
  type PlayLevel,
  type PlayerLevelInfo,
  type GamificationBadge,
  type ScoreBreakdown,
} from '@/data/playLevels';
import { PLAY_PROGRESS_STORAGE_KEY, migrateProgress } from '@/lib/playProgress';
import {
  clampScore,
  computeDailyReflectionXp,
  computeReplayXp,
  computeXpTrustBreakdown,
  isZeroFillerEligible,
  type ServerSummaryStatus,
  type XpTrustBreakdown,
} from '@/lib/playScoring';
import { sharedMilestoneBadges } from '@/lib/shared-content';
import { syncPlayStateWithSupabase } from '@/lib/cloudProgress';
import {
  enqueuePendingScore,
  getPendingScoresForUser,
  markPendingScoreError,
  removePendingScore,
} from '@/lib/pendingPlayScores';
import { api } from '@/lib/api';
import { supabase } from '@/integrations/supabase/client';

export type { ServerSummaryStatus, XpTrustBreakdown };

export interface ScoreSubmissionOutcome {
  synced: boolean;
  pending: boolean;
  sessionId: string;
  durablePersistenceOk: boolean;
  error?: string;
}

export interface LevelResult {
  levelId: string;
  level: PlayLevel;
  score: number;
  stars: number;
  xpEarned: number;
  badgeEarned: boolean;
  /** Badge ids unlocked by this submission. */
  badgesEarned: string[];
  cleared: boolean;
  /** True when this recording had already been counted (e.g. page refresh). */
  alreadyClaimed: boolean;
  /** Component-by-component explanation of the score. */
  breakdown?: ScoreBreakdown;
}

interface PlayContextValue {
  progress: Record<string, LevelProgress>;
  xp: number;
  xpBreakdown: XpTrustBreakdown;
  badges: string[];
  /** ISO unlock date keyed by badge id. */
  badgeDates: Record<string, string>;
  streak: number;
  longestStreak: number;
  streakMultiplier: number;
  playerLevel: PlayerLevelInfo;
  allBadges: GamificationBadge[];
  lastResult: LevelResult | null;
  /** Submit a score for a play level. Returns the computed result. */
  recordLevelResult: (
    levelId: string,
    score: number,
    sessionId?: string,
    breakdown?: ScoreBreakdown
  ) => LevelResult;
  /** Award XP for completing a regular daily reflection session */
  awardReflectionXp: (score?: number, sessionId?: string) => { xpEarned: number; newBadge?: string };
  /** Queue and submit a play score to the backend with durable retry on failure. */
  submitPlayScoreWithRetry: (submission: {
    userId: string;
    sessionId: string;
    levelId: string;
    score: number;
    stars: number;
    xp: number;
    displayName?: string;
  }) => Promise<ScoreSubmissionOutcome>;
  /** Dismiss the last completion result (after celebration). */
  clearLastResult: () => void;
  /** Level numbers (1-based) that are currently unlocked. */
  unlockedLevels: number[];
  /** Resolve status for a level. */
  getStatus: (level: PlayLevel) => LevelProgress;
  /** True when the given level number is unlocked. */
  isUnlocked: (levelNumber: number) => boolean;
}

const PlayContext = createContext<PlayContextValue | undefined>(undefined);

// v4: stable activity ids for all 18 levels. Older keys are migrated in
// lib/playProgress.ts (v3 interim ladder by activity, v2 shipped ladder 1:1).
const STORAGE_KEY = PLAY_PROGRESS_STORAGE_KEY;
const OWNER_USER_ID_KEY = 'tfu_play_owner_user_id_v1';
const XP_STORAGE_KEY = 'tfu_play_xp_v1';
const LEGACY_BASE_XP_KEY = 'tfu_play_legacy_base_xp_v1';
const XP_EVENTS_KEY = 'tfu_play_xp_events_v1';
const BADGES_STORAGE_KEY = 'tfu_play_badges_v1';
const BADGE_DATES_KEY = 'tfu_play_badge_dates_v1';
const STREAK_STORAGE_KEY = 'tfu_play_streak_v1';
const LONGEST_STREAK_KEY = 'tfu_play_longest_streak_v1';
const LAST_ACTIVE_KEY = 'tfu_play_last_active_v1';
const CLAIMED_SESSIONS_KEY = 'tfu_play_claimed_sessions_v1';

const getTodayString = () => new Date().toISOString().split('T')[0];

const readStorage = (key: string): string | null => {
  try {
    return localStorage.getItem(key);
  } catch {
    return null;
  }
};

const writeStorage = (key: string, value: string) => {
  try {
    localStorage.setItem(key, value);
  } catch {
    /* storage unavailable */
  }
};

const loadProgress = (): Record<string, LevelProgress> => {
  const { progress, sourceKey } = migrateProgress(readStorage);
  // Persist only when we actually migrated older data; the normal effect below
  // writes the current key for every session anyway.
  if (sourceKey && sourceKey !== STORAGE_KEY) {
    writeStorage(STORAGE_KEY, JSON.stringify(progress));
  }
  return progress;
};

const loadNumber = (key: string, fallback: number) => {
  const raw = readStorage(key);
  const n = raw ? Number(raw) : NaN;
  return Number.isFinite(n) ? n : fallback;
};

/** Migrate legacy badge titles to badge ids so lookups stay stable. */
const loadBadges = (): string[] => {
  try {
    const raw = readStorage(BADGES_STORAGE_KEY);
    const parsed = raw ? JSON.parse(raw) : [];
    if (!Array.isArray(parsed)) return [];
    return parsed
      .map((entry) => (typeof entry === 'string' ? findBadge(entry)?.id ?? entry : null))
      .filter((entry): entry is string => !!entry);
  } catch {
    return [];
  }
};

const loadBadgeDates = (): Record<string, string> => {
  try {
    const raw = readStorage(BADGE_DATES_KEY);
    const parsed = raw ? JSON.parse(raw) : {};
    return typeof parsed === 'object' && parsed !== null ? (parsed as Record<string, string>) : {};
  } catch {
    return {};
  }
};

const loadClaimedSessions = (): Set<string> => {
  try {
    const raw = readStorage(CLAIMED_SESSIONS_KEY);
    const parsed = raw ? JSON.parse(raw) : [];
    return new Set(Array.isArray(parsed) ? parsed.filter((v): v is string => typeof v === 'string') : []);
  } catch {
    return new Set();
  }
};

const loadXpEvents = (): Record<string, number> => {
  try {
    const raw = readStorage(XP_EVENTS_KEY);
    const parsed = raw ? JSON.parse(raw) : {};
    if (!parsed || typeof parsed !== 'object') return {};
    const out: Record<string, number> = {};
    for (const [k, v] of Object.entries(parsed as Record<string, unknown>)) {
      const n = Number(v);
      if (Number.isFinite(n) && n > 0) out[k] = Math.round(n);
    }
    return out;
  } catch {
    return {};
  }
};

const loadLegacyBaseXp = (): number => {
  const storedBase = readStorage(LEGACY_BASE_XP_KEY);
  if (storedBase !== null) {
    const n = Number(storedBase);
    return Number.isFinite(n) && n >= 0 ? Math.round(n) : 0;
  }
  // Seed legacy base XP once from existing local XP so event-ledger upgrades never drop prior progress.
  return Math.max(0, Math.round(loadNumber(XP_STORAGE_KEY, 0)));
};

export const PlayProvider = ({ children }: { children: ReactNode }) => {
  const [progress, setProgress] = useState<Record<string, LevelProgress>>(loadProgress);
  const [xp, setXp] = useState<number>(() => loadNumber(XP_STORAGE_KEY, 0));
  const [badges, setBadges] = useState<string[]>(loadBadges);
  const [badgeDates, setBadgeDates] = useState<Record<string, string>>(loadBadgeDates);
  const [streak, setStreak] = useState<number>(() => loadNumber(STREAK_STORAGE_KEY, 0));
  const [longestStreak, setLongestStreak] = useState<number>(() =>
    Math.max(loadNumber(LONGEST_STREAK_KEY, 0), loadNumber(STREAK_STORAGE_KEY, 0))
  );
  const [lastActiveDate, setLastActiveDate] = useState<string | null>(() => readStorage(LAST_ACTIVE_KEY));
  const [lastResult, setLastResult] = useState<LevelResult | null>(null);
  const [serverDerivedXp, setServerDerivedXp] = useState<number | null>(null);
  const [verifiedXp, setVerifiedXp] = useState<number>(0);
  const [serverSummaryStatus, setServerSummaryStatus] = useState<ServerSummaryStatus>('idle');
  const [pendingSubmissionsCount, setPendingSubmissionsCount] = useState<number>(0);
  const [durablePersistenceOk, setDurablePersistenceOk] = useState<boolean>(true);
  const [queuePersistenceError, setQueuePersistenceError] = useState<string | null>(null);
  const [xpStateVersion, setXpStateVersion] = useState<number>(0);

  // Refs keep sequential awards in one render accurate (state updates are async).
  const progressRef = useRef(progress);
  const badgesRef = useRef(badges);
  const streakRef = useRef(streak);
  const longestStreakRef = useRef(longestStreak);
  const lastActiveRef = useRef(lastActiveDate);
  const claimedSessionsRef = useRef(loadClaimedSessions());
  const xpEventsRef = useRef<Record<string, number>>(loadXpEvents());
  const legacyBaseXpRef = useRef<number>(loadLegacyBaseXp());
  const xpRef = useRef(xp);
  const badgeDatesRef = useRef(badgeDates);
  const authedUserIdRef = useRef<string | null>(null);
  const cloudSyncTimerRef = useRef<number | null>(null);
  const pendingCloudSyncRef = useRef(false);
  const syncInFlightRef = useRef(false);
  const syncQueuedRef = useRef(false);
  const syncGenerationRef = useRef(0);

  // Derive 10-level Player Rank info
  const playerLevel = useMemo(() => calculatePlayerLevel(xp), [xp]);
  const streakMultiplier = getStreakMultiplier(streak);
  const xpBreakdown = useMemo<XpTrustBreakdown>(() => {
    void xpStateVersion;
    const uid = authedUserIdRef.current ?? readStorage(OWNER_USER_ID_KEY) ?? '';
    const pendingItems = uid
      ? getPendingScoresForUser(uid).map((item) => ({ sessionId: item.sessionId, xp: item.xp }))
      : [];
    return computeXpTrustBreakdown({
      totalLocalXp: xp,
      legacyBaseXp: legacyBaseXpRef.current,
      xpEvents: xpEventsRef.current,
      pendingSubmissions: pendingItems,
      serverDerivedXp,
      verifiedXp,
      serverSummaryStatus,
      durablePersistenceOk,
      queuePersistenceError,
    });
  }, [
    xp,
    xpStateVersion,
    serverDerivedXp,
    verifiedXp,
    pendingSubmissionsCount,
    serverSummaryStatus,
    durablePersistenceOk,
    queuePersistenceError,
  ]);

  useEffect(() => {
    writeStorage(STORAGE_KEY, JSON.stringify(progress));
    progressRef.current = progress;
  }, [progress]);

  useEffect(() => {
    writeStorage(XP_STORAGE_KEY, String(xp));
    xpRef.current = xp;
  }, [xp]);

  useEffect(() => {
    writeStorage(BADGES_STORAGE_KEY, JSON.stringify(badges));
    badgesRef.current = badges;
  }, [badges]);

  useEffect(() => {
    writeStorage(BADGE_DATES_KEY, JSON.stringify(badgeDates));
    badgeDatesRef.current = badgeDates;
  }, [badgeDates]);

  useEffect(() => {
    writeStorage(STREAK_STORAGE_KEY, String(streak));
    streakRef.current = streak;
  }, [streak]);

  useEffect(() => {
    writeStorage(LONGEST_STREAK_KEY, String(longestStreak));
    longestStreakRef.current = longestStreak;
  }, [longestStreak]);

  useEffect(() => {
    if (lastActiveDate) writeStorage(LAST_ACTIVE_KEY, lastActiveDate);
    lastActiveRef.current = lastActiveDate;
  }, [lastActiveDate]);

  const resetLocalStateForAccountSwitch = useCallback((nextUserId: string) => {
    progressRef.current = {};
    setProgress({});
    legacyBaseXpRef.current = 0;
    writeStorage(LEGACY_BASE_XP_KEY, '0');
    xpEventsRef.current = {};
    writeStorage(XP_EVENTS_KEY, '{}');
    xpRef.current = 0;
    setXp(0);
    badgesRef.current = [];
    setBadges([]);
    badgeDatesRef.current = {};
    setBadgeDates({});
    streakRef.current = 0;
    setStreak(0);
    longestStreakRef.current = 0;
    setLongestStreak(0);
    lastActiveRef.current = null;
    setLastActiveDate(null);
    claimedSessionsRef.current = new Set();
    writeStorage(CLAIMED_SESSIONS_KEY, '[]');
    setLastResult(null);
    setServerDerivedXp(null);
    setVerifiedXp(0);
    setServerSummaryStatus('idle');
    setDurablePersistenceOk(true);
    setQueuePersistenceError(null);
    setPendingSubmissionsCount(getPendingScoresForUser(nextUserId).length);
    setXpStateVersion((v) => v + 1);
    pendingCloudSyncRef.current = false;
    writeStorage(OWNER_USER_ID_KEY, nextUserId);
  }, []);

  const refreshServerRewardSummary = useCallback(async (userId: string) => {
    try {
      const res = await api.fetchPlayRewardsSummary();
      if (authedUserIdRef.current !== userId) return;
      if (res.status === 'unavailable' || !res.summary) {
        setServerDerivedXp(null);
        setVerifiedXp(0);
        setServerSummaryStatus('unavailable');
        return;
      }
      if (res.summary.userId && res.summary.userId !== userId) {
        setServerDerivedXp(null);
        setVerifiedXp(0);
        setServerSummaryStatus('error');
        return;
      }
      const nextServerXp = Number(res.summary.serverDerivedXp);
      const nextVerifiedXp = Number(res.summary.verifiedXp);
      if (!Number.isFinite(nextServerXp) || nextServerXp < 0 || !Number.isFinite(nextVerifiedXp) || nextVerifiedXp < 0) {
        setServerDerivedXp(null);
        setVerifiedXp(0);
        setServerSummaryStatus('error');
        return;
      }
      setServerDerivedXp(Math.round(nextServerXp));
      setVerifiedXp(Math.min(Math.round(nextServerXp), Math.round(nextVerifiedXp)));
      setServerSummaryStatus('loaded');
    } catch {
      if (authedUserIdRef.current !== userId) return;
      setServerDerivedXp(null);
      setVerifiedXp(0);
      setServerSummaryStatus('error');
    }
  }, []);

  const flushPendingPlayScores = useCallback(
    async (userId: string): Promise<{ flushed: number; remaining: number }> => {
      const items = getPendingScoresForUser(userId);
      setPendingSubmissionsCount(items.length);
      if (items.length === 0) return { flushed: 0, remaining: 0 };

      let flushed = 0;
      for (const item of items) {
        if (authedUserIdRef.current !== userId) {
          break;
        }
        try {
          await api.savePlayScore({
            userId: item.userId,
            levelId: item.levelId,
            score: item.score,
            stars: item.stars,
            xp: item.xp,
            sessionId: item.sessionId,
            displayName: item.displayName,
          });
          const rmRes = removePendingScore(userId, item.sessionId);
          if (rmRes.ok) {
            setDurablePersistenceOk(true);
            setQueuePersistenceError(null);
          } else {
            setDurablePersistenceOk(false);
            setQueuePersistenceError(rmRes.error ?? 'Could not update offline score queue.');
          }
          flushed += 1;
        } catch (err) {
          const message = err instanceof Error ? err.message : 'Score sync failed';
          const markRes = markPendingScoreError(userId, item.sessionId, message);
          if (!markRes.ok) {
            setDurablePersistenceOk(false);
            setQueuePersistenceError(markRes.error ?? 'Could not save retry state.');
          }
        }
      }
      const remaining = getPendingScoresForUser(userId).length;
      if (authedUserIdRef.current === userId) {
        setPendingSubmissionsCount(remaining);
        setXpStateVersion((v) => v + 1);
        if (flushed > 0) {
          void refreshServerRewardSummary(userId);
        }
      }
      return { flushed, remaining };
    },
    [refreshServerRewardSummary]
  );

  const submitPlayScoreWithRetry = useCallback(
    async (submission: {
      userId: string;
      sessionId: string;
      levelId: string;
      score: number;
      stars: number;
      xp: number;
      displayName?: string;
    }): Promise<ScoreSubmissionOutcome> => {
      const enqueueRes = enqueuePendingScore(submission);
      if (enqueueRes.ok) {
        if (authedUserIdRef.current === submission.userId) {
          setDurablePersistenceOk(true);
          setQueuePersistenceError(null);
        }
      } else if (authedUserIdRef.current === submission.userId) {
        setDurablePersistenceOk(false);
        setQueuePersistenceError(
          enqueueRes.error ?? 'Could not persist score to browser storage.'
        );
      }
      if (authedUserIdRef.current === submission.userId) {
        setPendingSubmissionsCount(getPendingScoresForUser(submission.userId).length);
        setXpStateVersion((v) => v + 1);
      }
      try {
        await api.savePlayScore(submission);
        const rmRes = removePendingScore(submission.userId, submission.sessionId);
        if (authedUserIdRef.current === submission.userId) {
          if (rmRes.ok) {
            setDurablePersistenceOk(true);
            setQueuePersistenceError(null);
          } else {
            setDurablePersistenceOk(false);
            setQueuePersistenceError(rmRes.error ?? 'Could not update offline score queue.');
          }
          setPendingSubmissionsCount(getPendingScoresForUser(submission.userId).length);
          setXpStateVersion((v) => v + 1);
          void refreshServerRewardSummary(submission.userId);
        }
        return {
          synced: true,
          pending: false,
          sessionId: submission.sessionId,
          durablePersistenceOk: enqueueRes.ok,
        };
      } catch (err) {
        const message = err instanceof Error ? err.message : 'Score sync failed';
        const markRes = markPendingScoreError(submission.userId, submission.sessionId, message);
        const durableOk = enqueueRes.ok && markRes.ok;
        if (authedUserIdRef.current === submission.userId) {
          setPendingSubmissionsCount(getPendingScoresForUser(submission.userId).length);
          setXpStateVersion((v) => v + 1);
          if (!durableOk) {
            setDurablePersistenceOk(false);
            setQueuePersistenceError(
              enqueueRes.error ?? markRes.error ?? 'Could not save failed submission offline.'
            );
          }
        }
        return {
          synced: false,
          pending: true,
          sessionId: submission.sessionId,
          durablePersistenceOk: durableOk,
          error: durableOk
            ? message
            : `${message} (offline browser storage unavailable: keep this tab open to retry)`,
        };
      }
    },
    [refreshServerRewardSummary]
  );

  // Serialized, generation-guarded cloud sync prevents stale responses from clobbering newer state
  // or uploading across account switches.
  const runCloudSync = useCallback(async (userId: string) => {
    if (syncInFlightRef.current) {
      syncQueuedRef.current = true;
      return;
    }
    syncInFlightRef.current = true;
    const startGeneration = syncGenerationRef.current;
    try {
      const merged = await syncPlayStateWithSupabase({
        userId,
        progress: progressRef.current,
        xp: xpRef.current,
        legacyBaseXp: legacyBaseXpRef.current,
        xpEvents: xpEventsRef.current,
        badges: badgesRef.current,
        badgeDates: badgeDatesRef.current,
        streak: streakRef.current,
        longestStreak: longestStreakRef.current,
        lastActiveDate: lastActiveRef.current,
        claimedSessions: [...claimedSessionsRef.current],
      });
      if (authedUserIdRef.current !== userId) {
        return;
      }
      if (!merged) {
        pendingCloudSyncRef.current = true;
        return;
      }
      if (syncGenerationRef.current !== startGeneration) {
        // Local state changed mid-sync: re-run to merge cleanly instead of overwriting newer state.
        syncQueuedRef.current = true;
        return;
      }
      pendingCloudSyncRef.current = false;
      progressRef.current = merged.progress;
      setProgress(merged.progress);
      legacyBaseXpRef.current = merged.legacyBaseXp;
      writeStorage(LEGACY_BASE_XP_KEY, String(merged.legacyBaseXp));
      xpEventsRef.current = merged.xpEvents;
      writeStorage(XP_EVENTS_KEY, JSON.stringify(merged.xpEvents));
      xpRef.current = merged.xp;
      setXp(merged.xp);
      badgesRef.current = merged.badges;
      setBadges(merged.badges);
      badgeDatesRef.current = merged.badgeDates;
      setBadgeDates(merged.badgeDates);
      streakRef.current = merged.streak;
      setStreak(merged.streak);
      longestStreakRef.current = merged.longestStreak;
      setLongestStreak(merged.longestStreak);
      if (merged.lastActiveDate) {
        lastActiveRef.current = merged.lastActiveDate;
        setLastActiveDate(merged.lastActiveDate);
      }
      claimedSessionsRef.current = new Set(merged.claimedSessions);
      writeStorage(CLAIMED_SESSIONS_KEY, JSON.stringify(merged.claimedSessions));
    } finally {
      syncInFlightRef.current = false;
      if (syncQueuedRef.current && authedUserIdRef.current === userId) {
        syncQueuedRef.current = false;
        void runCloudSync(userId);
      }
    }
  }, []);

  const activateUserSession = useCallback(
    (uid: string | null) => {
      const changed = uid !== authedUserIdRef.current;
      authedUserIdRef.current = uid;
      if (!uid) {
        pendingCloudSyncRef.current = false;
        setServerDerivedXp(null);
        setVerifiedXp(0);
        setServerSummaryStatus('idle');
        setPendingSubmissionsCount(0);
        return;
      }
      const storedOwner = readStorage(OWNER_USER_ID_KEY);
      if (storedOwner && storedOwner !== uid) {
        // Prevent previous user's localStorage cache from leaking into the newly signed-in account.
        syncGenerationRef.current += 1;
        resetLocalStateForAccountSwitch(uid);
      } else if (!storedOwner) {
        writeStorage(OWNER_USER_ID_KEY, uid);
      }
      if (changed) {
        setPendingSubmissionsCount(getPendingScoresForUser(uid).length);
        void flushPendingPlayScores(uid);
        void refreshServerRewardSummary(uid);
        void runCloudSync(uid);
      }
    },
    [flushPendingPlayScores, refreshServerRewardSummary, resetLocalStateForAccountSwitch, runCloudSync]
  );

  useEffect(() => {
    supabase.auth.getSession().then(({ data: { session } }) => {
      activateUserSession(session?.user?.id ?? null);
    });
    const { data: { subscription } } = supabase.auth.onAuthStateChange((_event, session) => {
      activateUserSession(session?.user?.id ?? null);
    });
    const handleOnline = () => {
      const uid = authedUserIdRef.current;
      if (!uid) return;
      void flushPendingPlayScores(uid);
      if (pendingCloudSyncRef.current) {
        void runCloudSync(uid);
      }
    };
    window.addEventListener('online', handleOnline);
    return () => {
      window.removeEventListener('online', handleOnline);
      subscription.unsubscribe();
      if (cloudSyncTimerRef.current !== null) window.clearTimeout(cloudSyncTimerRef.current);
    };
  }, [activateUserSession, flushPendingPlayScores, runCloudSync]);

  // Debounced background push after local state mutations while signed in.
  useEffect(() => {
    syncGenerationRef.current += 1;
    const uid = authedUserIdRef.current;
    if (!uid) return;
    if (cloudSyncTimerRef.current !== null) window.clearTimeout(cloudSyncTimerRef.current);
    cloudSyncTimerRef.current = window.setTimeout(() => {
      void runCloudSync(uid);
    }, 1200);
  }, [progress, xp, badges, badgeDates, streak, longestStreak, lastActiveDate, runCloudSync]);

  const persistClaimedSessions = useCallback(() => {
    writeStorage(CLAIMED_SESSIONS_KEY, JSON.stringify([...claimedSessionsRef.current]));
  }, []);

  const recordXpAward = useCallback((xpEarned: number, sessionId?: string) => {
    if (xpEarned <= 0) return;
    if (sessionId) {
      const nextEvents = { ...xpEventsRef.current, [sessionId]: xpEarned };
      xpEventsRef.current = nextEvents;
      writeStorage(XP_EVENTS_KEY, JSON.stringify(nextEvents));
      const eventsSum = Object.values(nextEvents).reduce((sum, val) => sum + val, 0);
      const nextXp = Math.max(xpRef.current + xpEarned, legacyBaseXpRef.current + eventsSum);
      xpRef.current = nextXp;
      setXp(nextXp);
      return;
    }
    const nextXp = xpRef.current + xpEarned;
    xpRef.current = nextXp;
    setXp(nextXp);
  }, []);

  const awardBadge = useCallback((badgeIdOrTitle: string): boolean => {
    const badge = findBadge(badgeIdOrTitle);
    const id = badge?.id ?? badgeIdOrTitle;
    if (hasBadge(badgesRef.current, id)) return false;

    const next = [...badgesRef.current, id];
    badgesRef.current = next;
    setBadges(next);
    setBadgeDates((prev) => ({ ...prev, [id]: new Date().toISOString() }));
    return true;
  }, []);

  const updateStreak = useCallback((): number => {
    const today = getTodayString();
    const lastActive = lastActiveRef.current;

    if (!lastActive) {
      streakRef.current = 1;
      lastActiveRef.current = today;
      setStreak(1);
      setLongestStreak((prev) => {
        const next = Math.max(prev, 1);
        longestStreakRef.current = next;
        return next;
      });
      setLastActiveDate(today);
      return 1;
    }

    if (lastActive === today) {
      return streakRef.current;
    }

    const yesterday = new Date();
    yesterday.setDate(yesterday.getDate() - 1);
    const yesterdayStr = yesterday.toISOString().split('T')[0];

    const nextStreak = lastActive === yesterdayStr ? streakRef.current + 1 : 1;
    streakRef.current = nextStreak;
    lastActiveRef.current = today;
    setStreak(nextStreak);
    setLastActiveDate(today);

    const nextLongest = Math.max(longestStreakRef.current, nextStreak);
    longestStreakRef.current = nextLongest;
    setLongestStreak(nextLongest);

    if (nextStreak >= 3) awardBadge('badge-streak-3');
    if (nextStreak >= 7) awardBadge('badge-streak-7');
    if (nextStreak >= 30) awardBadge('badge-streak-30');

    return nextStreak;
  }, [awardBadge]);

  const writeProgress = useCallback((next: Record<string, LevelProgress>) => {
    progressRef.current = next;
    setProgress(next);
  }, []);

  const isUnlocked = useCallback(
    (levelNumber: number): boolean =>
      isPlayLevelUnlocked(levelNumber, progressRef.current),
    []
  );

  const unlockedLevels = useMemo(() => {
    const unlocked: number[] = [];
    for (const level of PLAY_LEVELS) {
      if (isUnlocked(level.level)) unlocked.push(level.level);
    }
    return unlocked;
  }, [isUnlocked, progress]);

  const getStatus = useCallback(
    (level: PlayLevel): LevelProgress => getLevelStatus(level, progress),
    [progress]
  );

  const recordLevelResult = useCallback(
    (levelId: string, score: number, sessionId?: string, breakdown?: ScoreBreakdown): LevelResult => {
      const level = getLevelById(levelId);
      if (!level) throw new Error(`Unknown play level: ${levelId}`);

      const safeScore = clampScore(score);
      const cleared = safeScore >= level.unlockAfterScore;
      const stars = computeStars(safeScore, level);

      // A recording is only ever counted once, even if the analysis page is refreshed.
      if (sessionId) {
        if (claimedSessionsRef.current.has(sessionId)) {
          const stored = progressRef.current[levelId];
          const alreadyResult: LevelResult = {
            levelId,
            level,
            score: stored?.bestScore ?? safeScore,
            stars: stored?.stars ?? stars,
            xpEarned: 0,
            badgeEarned: false,
            badgesEarned: [],
            cleared: stored?.status === 'completed',
            alreadyClaimed: true,
            breakdown,
          };
          setLastResult(alreadyResult);
          return alreadyResult;
        }
        claimedSessionsRef.current.add(sessionId);
        persistClaimedSessions();
      }

      const streakDays = updateStreak();
      const prev: LevelProgress =
        progressRef.current[levelId] ?? {
          bestScore: 0,
          stars: 0,
          attempts: 0,
          status: 'available',
          completedAt: null,
        };

      const firstClear = cleared && prev.status !== 'completed';
      const nextStars = cleared ? Math.max(prev.stars, stars) : prev.stars;

      const next: LevelProgress = {
        bestScore: Math.max(prev.bestScore, safeScore),
        stars: nextStars,
        attempts: prev.attempts + 1,
        status: cleared ? 'completed' : prev.status,
        completedAt: cleared ? prev.completedAt ?? new Date().toISOString() : prev.completedAt,
      };

      const nextProgress = { ...progressRef.current, [levelId]: next };
      writeProgress(nextProgress);

      const badgesEarned: string[] = [];
      let xpEarned = 0;

      if (cleared) {
        // First clear = full reward. Replays only pay for genuine improvement.
        xpEarned = computeReplayXp({
          xpReward: level.xpReward,
          firstClear,
          cleared,
          previousStars: prev.stars,
          nextStars,
          previousBestScore: prev.bestScore,
          safeScore,
          streakDays,
        });

        if (awardBadge(level.badge)) {
          const badge = findBadge(level.badge);
          if (badge) badgesEarned.push(badge.id);
        }
        if (isZeroFillerEligible(safeScore) && awardBadge(sharedMilestoneBadges.zeroFillersBadgeId)) {
          badgesEarned.push(sharedMilestoneBadges.zeroFillersBadgeId);
        }

        const allCleared = PLAY_LEVELS.every(
          (l) => nextProgress[l.id]?.status === 'completed'
        );
        if (allCleared && awardBadge(sharedMilestoneBadges.questCompleteBadgeId)) {
          badgesEarned.push(sharedMilestoneBadges.questCompleteBadgeId);
        }

        // Task badge: the level's bot task was completed (eye contact, stability, posture, composure, breathing...).
        const taskBadgeId = TASK_BADGE_IDS[level.task.type];
        if (taskBadgeId) {
          const taskBadge = findBadge(taskBadgeId);
          if (taskBadge && awardBadge(taskBadgeId)) {
            badgesEarned.push(taskBadgeId);
          }
        }
      }

      recordXpAward(xpEarned, sessionId);

      const result: LevelResult = {
        levelId,
        level,
        score: safeScore,
        stars: nextStars,
        xpEarned,
        badgeEarned: badgesEarned.length > 0,
        badgesEarned,
        cleared,
        alreadyClaimed: false,
        breakdown,
      };

      setLastResult(result);
      return result;
    },
    [awardBadge, persistClaimedSessions, recordXpAward, updateStreak, writeProgress]
  );

  const awardReflectionXp = useCallback(
    (score?: number, sessionId?: string) => {
      if (sessionId) {
        if (claimedSessionsRef.current.has(sessionId)) {
          return { xpEarned: 0 };
        }
        claimedSessionsRef.current.add(sessionId);
        persistClaimedSessions();
      }

      const streakDays = updateStreak();
      const { xpEarned, zeroFillersEligible } = computeDailyReflectionXp({ score, streakDays });

      recordXpAward(xpEarned, sessionId);

      let newBadge: string | undefined;
      if (zeroFillersEligible && awardBadge(sharedMilestoneBadges.zeroFillersBadgeId)) {
        newBadge = findBadge(sharedMilestoneBadges.zeroFillersBadgeId)?.title ?? 'Zero Filler Ninja';
      }

      return { xpEarned, newBadge };
    },
    [awardBadge, persistClaimedSessions, recordXpAward, updateStreak]
  );

  const clearLastResult = useCallback(() => setLastResult(null), []);

  const value = useMemo<PlayContextValue>(
    () => ({
      progress,
      xp,
      xpBreakdown,
      badges,
      badgeDates,
      streak,
      longestStreak,
      streakMultiplier,
      playerLevel,
      allBadges: ALL_BADGES,
      lastResult,
      recordLevelResult,
      awardReflectionXp,
      submitPlayScoreWithRetry,
      clearLastResult,
      isUnlocked,
      getStatus,
      unlockedLevels,
    }),
    [
      progress,
      xp,
      xpBreakdown,
      badges,
      badgeDates,
      streak,
      longestStreak,
      streakMultiplier,
      playerLevel,
      lastResult,
      recordLevelResult,
      awardReflectionXp,
      submitPlayScoreWithRetry,
      clearLastResult,
      isUnlocked,
      getStatus,
      unlockedLevels,
    ]
  );

  return <PlayContext.Provider value={value}>{children}</PlayContext.Provider>;
};

export const usePlay = (): PlayContextValue => {
  const ctx = useContext(PlayContext);
  if (!ctx) throw new Error('usePlay must be used within a PlayProvider');
  return ctx;
};

