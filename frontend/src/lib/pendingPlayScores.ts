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

export const PENDING_PLAY_SCORES_KEY = 'tfu_play_pending_scores_v1';

function readAll(): PendingPlayScoreItem[] {
  try {
    const raw = localStorage.getItem(PENDING_PLAY_SCORES_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed)) return [];
    return parsed.filter(
      (item): item is PendingPlayScoreItem =>
        Boolean(
          item &&
            typeof item === 'object' &&
            typeof item.userId === 'string' &&
            item.userId.trim() &&
            typeof item.sessionId === 'string' &&
            item.sessionId.trim() &&
            typeof item.levelId === 'string' &&
            item.levelId.trim()
        )
    );
  } catch {
    return [];
  }
}

function writeAll(items: PendingPlayScoreItem[]): void {
  try {
    localStorage.setItem(PENDING_PLAY_SCORES_KEY, JSON.stringify(items));
  } catch {
    /* storage unavailable */
  }
}

export function getPendingScoresForUser(userId: string): PendingPlayScoreItem[] {
  if (!userId) return [];
  return readAll().filter((item) => item.userId === userId);
}

export function enqueuePendingScore(input: {
  userId: string;
  sessionId: string;
  levelId: string;
  score: number;
  stars: number;
  xp: number;
  displayName?: string;
}): PendingPlayScoreItem {
  const all = readAll();
  const existing = all.find((item) => item.userId === input.userId && item.sessionId === input.sessionId);
  if (existing) return existing;

  const entry: PendingPlayScoreItem = {
    userId: input.userId,
    sessionId: input.sessionId,
    levelId: input.levelId,
    score: Math.max(0, Math.min(100, Math.round(input.score))),
    stars: Math.max(0, Math.min(3, Math.round(input.stars))),
    xp: Math.max(0, Math.round(input.xp)),
    displayName: input.displayName,
    attempts: 0,
    lastError: null,
    createdAt: new Date().toISOString(),
  };
  writeAll([...all, entry]);
  return entry;
}

export function removePendingScore(userId: string, sessionId: string): void {
  const next = readAll().filter((item) => !(item.userId === userId && item.sessionId === sessionId));
  writeAll(next);
}

export function markPendingScoreError(userId: string, sessionId: string, message: string): void {
  const next = readAll().map((item) =>
    item.userId === userId && item.sessionId === sessionId
      ? { ...item, attempts: item.attempts + 1, lastError: message }
      : item
  );
  writeAll(next);
}
