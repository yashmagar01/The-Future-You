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

function validatePlayScorePayload(body) {
  const { levelId, score, xp } = body || {};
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

  let safeXp = 0;
  if (xp !== undefined && xp !== null) {
    if (typeof xp !== 'number' || !Number.isFinite(xp) || xp < 0 || xp > MAX_LEADERBOARD_XP) {
      return {
        ok: false,
        status: 400,
        error: `xp must be a finite number between 0 and ${MAX_LEADERBOARD_XP}`,
      };
    }
    safeXp = Math.round(xp);
  }

  const safeScore = Math.round(score);
  return {
    ok: true,
    level,
    levelId: level.id,
    levelNumber: Number(level.level),
    score: safeScore,
    stars: computeStars(safeScore, level),
    xp: safeXp,
  };
}

module.exports = {
  MAX_LEADERBOARD_XP,
  computeStars,
  resolvePlayLevel,
  validatePlayScorePayload,
};
