const fs = require('fs');
const path = require('path');

const SHARED_CONTENT_ROOT = path.resolve(__dirname, '..', '..', 'shared-content');

function loadJson(relativePath) {
  const fullPath = path.join(SHARED_CONTENT_ROOT, relativePath);
  return JSON.parse(fs.readFileSync(fullPath, 'utf8'));
}

const playLevelsCatalog = loadJson(path.join('play', 'levels.json'));
const playScoringConfig = loadJson(path.join('scoring', 'play-scoring.json'));
const progressionConfig = loadJson(path.join('scoring', 'progression.json'));

const levelsById = new Map(
  (playLevelsCatalog.levels || []).map((level) => [level.id, level])
);

const maxLevelXpReward = (playLevelsCatalog.levels || []).reduce(
  (max, level) => Math.max(max, Number(level.xpReward) || 0),
  0
);
const maxStreakMultiplier = (progressionConfig.streakMultipliers || []).reduce(
  (max, rule) => Math.max(max, Number(rule.multiplier) || 1),
  1
);

const MAX_LEADERBOARD_XP = Math.ceil(maxLevelXpReward * maxStreakMultiplier);
const MAX_SESSION_ID_LENGTH = 128;

function resolvePlayLevel(levelId) {
  if (typeof levelId !== 'string') return null;
  const cleanId = levelId.trim();
  if (!cleanId) return null;
  return levelsById.get(cleanId) || null;
}

function computeStars(score, level) {
  if (!level || !Number.isFinite(score)) return 0;
  const clamped = Math.max(0, Math.min(100, Math.round(score)));
  const threshold = Number(level.unlockAfterScore);
  const { oneStarDelta = 0, twoStarDelta = 8, threeStarDelta = 15 } = playScoringConfig.stars || {};
  if (clamped < threshold + oneStarDelta) return 0;
  if (clamped >= threshold + threeStarDelta) return 3;
  if (clamped >= threshold + twoStarDelta) return 2;
  return 1;
}

/**
 * Derive leaderboard XP strictly from canonical shared-content rules without
 * trusting client-submitted XP or unverified streak multipliers.
 */
function computeCanonicalLeaderboardXp({ level, score, stars, existingRow }) {
  if (!level || !Number.isFinite(score)) {
    return { cleared: false, rewardXp: 0, totalXp: 0, improved: false };
  }
  const threshold = Number(level.unlockAfterScore);
  const baseReward = Math.max(0, Math.round(Number(level.xpReward) || 0));
  const cleared = score >= threshold;
  const xpCfg = playScoringConfig.xp || {};
  const starMult = Number(xpCfg.replayStarImprovementMultiplier ?? 0.2);
  const scoreMult = Number(xpCfg.replayScoreImprovementMultiplier ?? 0.1);

  const prevScore = existingRow ? Number(existingRow.score ?? 0) : -1;
  const prevStars = existingRow ? Number(existingRow.stars ?? 0) : 0;
  const prevXp = existingRow ? Math.max(0, Math.round(Number(existingRow.xp ?? 0))) : 0;
  const previouslyCleared = Boolean(existingRow) && prevScore >= threshold;

  if (!existingRow) {
    const rewardXp = cleared ? baseReward : 0;
    return { cleared, rewardXp, totalXp: rewardXp, improved: true };
  }

  if (score <= prevScore) {
    return { cleared: previouslyCleared, rewardXp: 0, totalXp: prevXp, improved: false };
  }

  let rewardXp = 0;
  if (cleared) {
    if (!previouslyCleared) {
      rewardXp = baseReward;
    } else if (stars > prevStars) {
      rewardXp = Math.round(baseReward * starMult * (stars - prevStars));
    } else {
      rewardXp = Math.round(baseReward * scoreMult);
    }
  }
  return {
    cleared: cleared || previouslyCleared,
    rewardXp: Math.max(0, rewardXp),
    totalXp: prevXp + Math.max(0, rewardXp),
    improved: true,
  };
}

function validatePlayScorePayload(body) {
  const { levelId, score, xp, sessionId } = body || {};
  const level = resolvePlayLevel(levelId);
  if (!level) {
    return {
      ok: false,
      status: 400,
      error: typeof levelId === 'string' && levelId.trim()
        ? `Unknown play level: ${levelId.trim()}`
        : 'levelId is required',
    };
  }

  if (typeof score !== 'number' || !Number.isFinite(score) || score < 0 || score > 100) {
    return {
      ok: false,
      status: 400,
      error: 'score must be a finite number between 0 and 100',
    };
  }

  // Still reject malformed/negative/abusive client xp values, but never persist them directly.
  if (xp !== undefined && xp !== null) {
    if (typeof xp !== 'number' || !Number.isFinite(xp) || xp < 0 || xp > MAX_LEADERBOARD_XP) {
      return {
        ok: false,
        status: 400,
        error: `xp must be a finite number between 0 and ${MAX_LEADERBOARD_XP}`,
      };
    }
  }

  let cleanSessionId = null;
  if (sessionId !== undefined && sessionId !== null) {
    if (typeof sessionId !== 'string' || !sessionId.trim() || sessionId.trim().length > MAX_SESSION_ID_LENGTH) {
      return {
        ok: false,
        status: 400,
        error: `sessionId must be a non-empty string up to ${MAX_SESSION_ID_LENGTH} characters`,
      };
    }
    cleanSessionId = sessionId.trim();
  }

  const safeScore = Math.round(score);
  return {
    ok: true,
    level,
    levelId: level.id,
    levelNumber: Number(level.level),
    score: safeScore,
    stars: computeStars(safeScore, level),
    sessionId: cleanSessionId,
    clientXpIgnored: xp !== undefined && xp !== null,
  };
}

module.exports = {
  MAX_LEADERBOARD_XP,
  MAX_SESSION_ID_LENGTH,
  computeCanonicalLeaderboardXp,
  computeStars,
  resolvePlayLevel,
  validatePlayScorePayload,
};
