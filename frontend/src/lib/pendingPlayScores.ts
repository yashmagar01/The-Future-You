export interface PendingPlayScoreItem {
  userId: string;
  sessionId: string;
  levelId: string;
  score: number;
  stars: number;
  xp: number;
  displayName?: string;
  attempts: number;
  lastError: string | null;
  createdAt: string;
}

export type QueuePersistenceFailureReason =
  | 'quota_exceeded'
  | 'storage_unavailable'
  | 'invalid_input';

export interface QueuePersistenceResult {
  ok: boolean;
  item?: PendingPlayScoreItem;
  alreadyQueued?: boolean;
  reason?: QueuePersistenceFailureReason;
  error?: string;
}

export const PENDING_PLAY_SCORES_KEY = 'tfu_play_pending_scores_v1';

// Volatile fallback kept only in memory when browser storage rejects writes so the active tab can still retry.
let volatileFallbackQueue: PendingPlayScoreItem[] = [];
let lastStorageHealthy = true;

function classifyStorageError(err: unknown): { reason: QueuePersistenceFailureReason; message: string } {
  if (err && typeof err === 'object') {
    const anyErr = err as { name?: string; code?: number; message?: string };
    const name = String(anyErr.name || '');
    const msg = String(anyErr.message || 'Storage write failed');
    if (
      name === 'QuotaExceededError' ||
      name === 'NS_ERROR_DOM_QUOTA_REACHED' ||
      anyErr.code === 22 ||
      anyErr.code === 1014 ||
      msg.toLowerCase().includes('quota')
    ) {
      return { reason: 'quota_exceeded', message: msg };
    }
    return { reason: 'storage_unavailable', message: msg };
  }
  return { reason: 'storage_unavailable', message: 'Browser storage unavailable' };
}

function isValidItem(item: unknown): item is PendingPlayScoreItem {
  if (!item || typeof item !== 'object') return false;
  const candidate = item as Record<string, unknown>;
  return (
    typeof candidate.userId === 'string' &&
    candidate.userId.trim().length > 0 &&
    typeof candidate.sessionId === 'string' &&
    candidate.sessionId.trim().length > 0 &&
    typeof candidate.levelId === 'string' &&
    candidate.levelId.trim().length > 0 &&
    typeof candidate.score === 'number' &&
    Number.isFinite(candidate.score) &&
    typeof candidate.stars === 'number' &&
    Number.isFinite(candidate.stars) &&
    typeof candidate.xp === 'number' &&
    Number.isFinite(candidate.xp) &&
    typeof candidate.attempts === 'number' &&
    Number.isFinite(candidate.attempts)
  );
}

function readAll(): { items: PendingPlayScoreItem[]; storageReadable: boolean; recoveredMalformed: boolean } {
  try {
    const raw = localStorage.getItem(PENDING_PLAY_SCORES_KEY);
    if (!raw) {
      const merged = lastStorageHealthy ? [] : volatileFallbackQueue;
      return { items: merged, storageReadable: true, recoveredMalformed: false };
    }
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed)) {
      return { items: [...volatileFallbackQueue], storageReadable: true, recoveredMalformed: true };
    }
    const valid = parsed.filter(isValidItem);
    const recoveredMalformed = valid.length !== parsed.length;
    if (lastStorageHealthy) {
      volatileFallbackQueue = valid;
      return { items: valid, storageReadable: true, recoveredMalformed };
    }
    const combined = new Map<string, PendingPlayScoreItem>();
    for (const item of valid) combined.set(`${item.userId}:${item.sessionId}`, item);
    for (const item of volatileFallbackQueue) combined.set(`${item.userId}:${item.sessionId}`, item);
    return { items: [...combined.values()], storageReadable: true, recoveredMalformed };
  } catch (err) {
    // JSON.parse failure means corrupt payload; storage.getItem failure means storage blocked.
    if (err instanceof SyntaxError) {
      return { items: [...volatileFallbackQueue], storageReadable: true, recoveredMalformed: true };
    }
    return { items: [...volatileFallbackQueue], storageReadable: false, recoveredMalformed: false };
  }
}

function writeAll(items: PendingPlayScoreItem[]): {
  ok: boolean;
  reason?: QueuePersistenceFailureReason;
  error?: string;
} {
  volatileFallbackQueue = items;
  try {
    localStorage.setItem(PENDING_PLAY_SCORES_KEY, JSON.stringify(items));
    lastStorageHealthy = true;
    return { ok: true };
  } catch (err) {
    lastStorageHealthy = false;
    const classified = classifyStorageError(err);
    return { ok: false, reason: classified.reason, error: classified.message };
  }
}

export function resetVolatileQueueForTests(): void {
  volatileFallbackQueue = [];
  lastStorageHealthy = true;
}

export function getPendingScoresForUser(userId: string): PendingPlayScoreItem[] {
  if (!userId) return [];
  return readAll().items.filter((item) => item.userId === userId);
}

export function enqueuePendingScore(input: {
  userId: string;
  sessionId: string;
  levelId: string;
  score: number;
  stars: number;
  xp: number;
  displayName?: string;
}): QueuePersistenceResult {
  const cleanUser = typeof input.userId === 'string' ? input.userId.trim() : '';
  const cleanSession = typeof input.sessionId === 'string' ? input.sessionId.trim() : '';
  const cleanLevel = typeof input.levelId === 'string' ? input.levelId.trim() : '';
  if (!cleanUser || !cleanSession || !cleanLevel) {
    return {
      ok: false,
      reason: 'invalid_input',
      error: 'userId, sessionId, and levelId are required to queue a score.',
    };
  }

  const { items } = readAll();
  const existing = items.find((item) => item.userId === cleanUser && item.sessionId === cleanSession);
  if (existing) {
    return { ok: lastStorageHealthy, item: existing, alreadyQueued: true };
  }

  const entry: PendingPlayScoreItem = {
    userId: cleanUser,
    sessionId: cleanSession,
    levelId: cleanLevel,
    score: Number.isFinite(input.score) ? Math.max(0, Math.min(100, Math.round(input.score))) : 0,
    stars: Number.isFinite(input.stars) ? Math.max(0, Math.min(3, Math.round(input.stars))) : 0,
    xp: Number.isFinite(input.xp) ? Math.max(0, Math.round(input.xp)) : 0,
    displayName: input.displayName,
    attempts: 0,
    lastError: null,
    createdAt: new Date().toISOString(),
  };

  const writeRes = writeAll([...items, entry]);
  if (!writeRes.ok) {
    return {
      ok: false,
      item: entry,
      reason: writeRes.reason,
      error: writeRes.error,
    };
  }
  return { ok: true, item: entry, alreadyQueued: false };
}

export function removePendingScore(userId: string, sessionId: string): QueuePersistenceResult {
  const { items } = readAll();
  const next = items.filter((item) => !(item.userId === userId && item.sessionId === sessionId));
  const writeRes = writeAll(next);
  return writeRes.ok ? { ok: true } : { ok: false, reason: writeRes.reason, error: writeRes.error };
}

export function markPendingScoreError(userId: string, sessionId: string, message: string): QueuePersistenceResult {
  const { items } = readAll();
  let updated: PendingPlayScoreItem | undefined;
  const next = items.map((item) => {
    if (item.userId === userId && item.sessionId === sessionId) {
      updated = { ...item, attempts: item.attempts + 1, lastError: message };
      return updated;
    }
    return item;
  });
  const writeRes = writeAll(next);
  return writeRes.ok
    ? { ok: true, item: updated }
    : { ok: false, item: updated, reason: writeRes.reason, error: writeRes.error };
}
