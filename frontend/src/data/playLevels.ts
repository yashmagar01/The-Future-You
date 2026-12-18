import {
  sharedBadges,
  sharedMilestoneBadges,
  sharedPlayLevels,
  sharedPlayerRanks,
  sharedQuickQuizzes,
  sharedScoringConfig,
  sharedStreakMultipliers,
  sharedTaskBadgeIds,
} from '@/lib/shared-content';
import { clampScore, resolveStreakMultiplierRule } from '@/lib/playScoring';
import type {
  GamificationBadge,
  LevelProgress,
  PlayGame,
  PlayGuide,
  PlayLevel,
  PlayTask,
  PlayTaskType,
  PlayerLevelInfo,
  PlayerRank,
  GameKind,
  ScoreBreakdown,
} from '@/lib/shared-content/types';

export type {
  PlayTaskType,
  PlayTask,
  GameKind,
  CameraMode,
  QuizItem,
  OrderItem,
  ChoiceItem,
  PlayGame,
  PlayGuide,
  ScorePart,
  ScoreBreakdown,
  PlayLevel,
  QuickQuiz,
  LevelProgress,
  PlayerRank,
  PlayerLevelInfo,
  GamificationBadge,
} from '@/lib/shared-content/types';

export const PLAY_LEVELS: PlayLevel[] = sharedPlayLevels;

export const LEVEL_QUICK_QUIZZES = sharedQuickQuizzes;

export const PLAYER_RANKS: PlayerRank[] = sharedPlayerRanks;

export const TASK_BADGE_IDS: Record<PlayTaskType, string> = sharedTaskBadgeIds;

export const ALL_BADGES: GamificationBadge[] = sharedBadges;

export const getLevelGuide = (level: PlayLevel): PlayGuide =>
  level.guide ?? {
    confidence: level.tagline,
    steps: [level.task.instruction],
    example: level.prompt,
  };

export const getLevelById = (id: string): PlayLevel | undefined =>
  PLAY_LEVELS.find((l) => l.id === id);

export const getLevelByNumber = (number: number): PlayLevel | undefined =>
  PLAY_LEVELS.find((l) => l.level === number);

export const computeStars = (score: number, level: PlayLevel): number => {
  if (!Number.isFinite(score)) return 0;
  const safeScore = clampScore(score);
  const { oneStarDelta, twoStarDelta, threeStarDelta } = sharedScoringConfig.stars;
  if (safeScore < level.unlockAfterScore + oneStarDelta) return 0;
  if (safeScore >= level.unlockAfterScore + threeStarDelta) return 3;
  if (safeScore >= level.unlockAfterScore + twoStarDelta) return 2;
  return 1;
};

export const buildScoreBreakdown = (opts: {
  level: PlayLevel;
  warmup: number;
  seconds: number;
  covered: number;
}): ScoreBreakdown => {
  const bd = sharedScoringConfig.breakdown;
  const warm = clampScore(opts.warmup);
  const hasSpeak = !!opts.level.game.needsMic && opts.level.game.speakSeconds > 0;

  if (!hasSpeak) {
    const total = warm;
    if (opts.level.game.kind === 'posture_hold') {
      const totalCues = opts.level.game.challenges?.length || bd.defaultPostureCheckpointCount;
      const held = Math.round((total / 100) * totalCues);
      return {
        total,
        parts: [
          { label: 'Posture checkpoints', points: total, max: 100, detail: `${held}/${totalCues} checkpoints held` },
        ],
      };
    }
    return {
      total,
      parts: [{ label: 'Accuracy', points: total, max: 100, detail: `${total}% correct` }],
    };
  }

  const target = Math.min(bd.maxTargetSeconds, Math.max(bd.minTargetSeconds, opts.level.game.speakSeconds));
  const rawSeconds = Number.isFinite(opts.seconds) ? opts.seconds : 0;
  const duration = Math.min(target, Math.max(0, rawSeconds));
  const durationFactor = target > 0 ? duration / target : 0;
  const totalChallenges = opts.level.game.challenges?.length ?? 0;
  const safeCovered = Number.isFinite(opts.covered) ? Math.max(0, Math.min(totalChallenges, opts.covered)) : 0;

  const warmPts = Math.round((warm / 100) * bd.warmupWeight);
  const speakPts = Math.round(durationFactor * bd.speakingWeight);
  const coverPts = totalChallenges > 0 ? Math.round((safeCovered / totalChallenges) * bd.challengesWeight) : 0;
  const total = Math.min(100, warmPts + speakPts + coverPts);

  return {
    total,
    parts: [
      { label: 'Warm-up game', points: warmPts, max: bd.warmupWeight, detail: `${warm}% correct` },
      {
        label: 'Speaking time',
        points: speakPts,
        max: bd.speakingWeight,
        detail: `${Math.round(duration)}s of ${target}s${duration < target * bd.lowSpeakingPromptRatio ? ' — speak longer' : ''}`,
      },
      {
        label: 'Challenges covered',
        points: coverPts,
        max: bd.challengesWeight,
        detail: totalChallenges > 0 ? `${safeCovered}/${totalChallenges} ticked` : 'No checklist',
      },
    ],
  };
};

export const summarizeBreakdown = (b: ScoreBreakdown): string =>
  b.parts.map((p) => `${p.label} ${p.points}/${p.max}`).join(' · ');

export const getTaskDurationSec = (level: PlayLevel): number => level.task?.durationSec ?? level.durationTargetSec;

export const getTaskGuidance = (task: PlayTask): string => {
  switch (task.type) {
    case 'articulation': return 'Say every word crisply — slow first, then build speed without slurring.';
    case 'clarity': return 'Make one clear point and support it with one concrete detail.';
    case 'conversation': return 'Open with a real hook — common ground, a specific compliment, or an opinion question.';
    case 'eye_contact': return 'Look directly into the camera and hold steady eye contact for the whole task.';
    case 'voice': return 'Vary your pitch, keep a steady pace, and pause before the important words.';
    case 'structure': return 'Use PREP: Point, Reason, Example, Point. Keep it tight.';
    case 'listening': return 'Echo their key phrase and show you understood how they felt.';
    case 'habits': return 'Name the habit you are dropping and the replacement you will use instead.';
    case 'storytelling': return 'Tell one arc: Conflict, Action, Result. No extra side stories.';
    case 'humor': return 'Land one light, relatable line — never punch down, and read the room.';
    case 'composure': return 'Stay calm, grounded and relaxed for the whole task.';
    case 'pressure': return 'Pause for 3 seconds, then make one solid point and build from it.';
    default: return task.instruction;
  }
};

export const getTaskTypeLabel = (taskType: PlayTaskType): string =>
  taskType.split('_').map((part) => part.charAt(0).toUpperCase() + part.slice(1)).join(' ');

export const getGameCameraLabel = (game: PlayGame): string => {
  switch (game.camera) {
    case 'live': return 'Live camera · not recorded';
    case 'record': return 'Camera recording';
    default: return game.needsMic ? 'Mic only · no camera' : 'No camera needed';
  }
};

export const getGameKindLabel = (kind: GameKind): string => {
  switch (kind) {
    case 'swipe_quiz': return 'Swipe quiz';
    case 'listening_quiz': return 'Listening quiz';
    case 'pitch_builder': return 'Pick & say';
    case 'posture_hold': return 'Live posture hold';
    case 'say_three_ways': return 'Voice play';
    case 'drag_order': return 'Tap-to-order puzzle';
    case 'filler_hunt': return 'Filler hunt';
    case 'breathing': return 'Breathing game';
    case 'curveball': return 'Curveball challenge';
    case 'unsupported': return 'Guided practice';
    case 'karaoke':
    default: return 'Karaoke reading';
  }
};

export const formatTaskDuration = (seconds: number): string => {
  const mins = Math.floor(seconds / 60);
  const secs = seconds % 60;
  if (mins <= 0) return `${secs} sec`;
  if (secs === 0) return `${mins} min`;
  return `${mins} min ${secs} sec`;
};

export const getNextPlayableLevel = (
  progress: Record<string, LevelProgress>
): PlayLevel | undefined => {
  if (PLAY_LEVELS.length === 0) return undefined;
  const available = PLAY_LEVELS.find((l) => getLevelStatus(l, progress).status === 'available');
  return available ?? PLAY_LEVELS[PLAY_LEVELS.length - 1];
};

export const getStreakMultiplier = (streakDays: number): number =>
  resolveStreakMultiplierRule(streakDays, sharedStreakMultipliers).multiplier;

export const getStreakMultiplierLabel = (streakDays: number): string =>
  resolveStreakMultiplierRule(streakDays, sharedStreakMultipliers).label;

export const MILESTONE_BADGES = sharedMilestoneBadges;

export const findBadge = (idOrTitle: string): GamificationBadge | undefined =>
  ALL_BADGES.find((b) => b.id === idOrTitle || b.title === idOrTitle);

export const hasBadge = (badges: string[], badge: GamificationBadge | string): boolean => {
  const key = typeof badge === 'string' ? badge : badge.id;
  const title = typeof badge === 'string' ? findBadge(badge)?.title : badge.title;
  return badges.includes(key) || (!!title && badges.includes(title));
};

export const getInitialLevelProgress = (): LevelProgress => ({
  bestScore: 0,
  stars: 0,
  attempts: 0,
  status: 'available',
  completedAt: null,
});

/**
 * Previous level in the displayed ladder. Unlock checks use ladder order, not
 * the numeric suffix in an id, because stable ids are not guaranteed to match
 * the level number (legacy activities keep their original ids).
 */
export const getPreviousLevel = (level: PlayLevel): PlayLevel | undefined => {
  const index = PLAY_LEVELS.findIndex((candidate) => candidate.id === level.id);
  return index > 0 ? PLAY_LEVELS[index - 1] : undefined;
};

export const getLevelStatus = (
  level: PlayLevel,
  progress: Record<string, LevelProgress>
): LevelProgress => {
  const stored = progress[level.id];
  if (stored?.status === 'completed') return stored;

  const prev = getPreviousLevel(level);
  if (prev && progress[prev.id]?.status !== 'completed') {
    return { bestScore: 0, stars: 0, attempts: 0, status: 'locked', completedAt: null };
  }
  return stored ?? { ...getInitialLevelProgress(), status: 'available' };
};

export const isLevelUnlocked = (
  levelNumber: number,
  progress: Record<string, LevelProgress>
): boolean => {
  const level = getLevelByNumber(levelNumber);
  if (!level) return false;
  const prev = getPreviousLevel(level);
  if (!prev) return true;
  return progress[prev.id]?.status === 'completed';
};

export const calculatePlayerLevel = (xp: number): PlayerLevelInfo => {
  const clampedXp = Number.isFinite(xp) ? Math.max(0, Math.round(xp)) : 0;
  if (PLAYER_RANKS.length === 0) {
    const fallbackRank: PlayerRank = {
      level: 1,
      title: 'Novice Speaker',
      emoji: '🌱',
      minXp: 0,
      maxXp: 100,
      perk: 'Unlocks Core Video Analysis',
      description: 'Starting the journey to overcome camera shyness and find your natural speaking voice.',
      color: 'from-emerald-400 to-green-600',
    };
    return {
      currentRank: fallbackRank,
      nextRank: null,
      level: 1,
      totalXp: clampedXp,
      xpInCurrentLevel: clampedXp,
      xpNeededForNextLevel: 0,
      progressPercent: 100,
    };
  }
  let currentRank = PLAYER_RANKS[0];
  for (const rank of PLAYER_RANKS) {
    if (clampedXp >= rank.minXp) currentRank = rank;
  }
  const currentIndex = PLAYER_RANKS.findIndex((r) => r.level === currentRank.level);
  const nextRank = currentIndex < PLAYER_RANKS.length - 1 ? PLAYER_RANKS[currentIndex + 1] : null;
  if (!nextRank) {
    return { currentRank, nextRank: null, level: currentRank.level, totalXp: clampedXp, xpInCurrentLevel: clampedXp - currentRank.minXp, xpNeededForNextLevel: 0, progressPercent: 100 };
  }
  const xpSpan = nextRank.minXp - currentRank.minXp;
  const xpProgress = clampedXp - currentRank.minXp;
  const progressPercent = Math.min(100, Math.max(0, Math.round((xpProgress / xpSpan) * 100)));
  return { currentRank, nextRank, level: currentRank.level, totalXp: clampedXp, xpInCurrentLevel: xpProgress, xpNeededForNextLevel: Math.max(0, nextRank.minXp - clampedXp), progressPercent };
};
