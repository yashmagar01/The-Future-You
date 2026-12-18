export type Card =
  | { kind: 'hook'; text: string }
  | { kind: 'concept'; text: string }
  | { kind: 'flip'; question: string; answer: string }
  | { kind: 'saythis'; dont: string; say: string }
  | { kind: 'quiz'; question: string; options: string[]; answerIndex: number }
  | { kind: 'tryit'; task: string }
  | { kind: 'recap'; text: string };

export type Level = 'easy' | 'medium' | 'hard';

export interface FlashLesson {
  id: string;
  title: string;
  level: Level;
  minutes: number;
  cards: Card[];
}

export type LearnTopic =
  | 'Calm and grounded'
  | 'Build your confidence'
  | 'Tongue twisters / articulation'
  | 'The 7 Cs of communication'
  | 'Starting a conversation'
  | 'Eye contact and body language'
  | 'Voice 3P (pitch, pace, pause)'
  | 'Structuring your thoughts'
  | 'Listening like a pro'
  | 'Habits to stop'
  | 'Clean speech'
  | 'Steady pace'
  | 'Storytelling with CAR'
  | 'Using humor'
  | 'Staying calm in conflict'
  | 'Thinking fast under pressure'
  | 'Pitch command'
  | 'Full command'
  | 'Cutting filler words'
  | 'Finding your pace'
  | 'Posture and body language'
  | 'Voice energy and volume'
  | 'Tone and expression';

export type LearnStage = 'Easy' | 'Medium' | 'Hard';

export interface LearnLesson {
  id: string;
  title: string;
  topic: LearnTopic;
  stage: LearnStage;
  minutes: number;
  available: boolean;
  playLevelId?: string;
}

export type PlayTaskType =
  | 'articulation'
  | 'clarity'
  | 'conversation'
  | 'eye_contact'
  | 'voice'
  | 'structure'
  | 'listening'
  | 'habits'
  | 'storytelling'
  | 'humor'
  | 'composure'
  | 'pressure';

export interface PlayTask {
  type: PlayTaskType;
  durationSec: number;
  title: string;
  instruction: string;
}

export type GameKind =
  | 'karaoke'
  | 'swipe_quiz'
  | 'pitch_builder'
  | 'posture_hold'
  | 'say_three_ways'
  | 'drag_order'
  | 'listening_quiz'
  | 'filler_hunt'
  | 'breathing'
  | 'curveball'
  | 'unsupported';

export type CameraMode = 'none' | 'live' | 'record';

export interface QuizItem {
  text: string;
  answer: boolean;
  explain: string;
}

export interface OrderItem {
  id: string;
  label: string;
  hint: string;
}

export interface ChoiceItem {
  text: string;
  correct?: boolean;
}

export interface PlayGame {
  kind: GameKind;
  rawKind?: string;
  isSupported?: boolean;
  label: string;
  summary: string;
  camera: CameraMode;
  needsMic: boolean;
  speakSeconds: number;
  phrases?: string[];
  quiz?: QuizItem[];
  order?: OrderItem[];
  choices?: ChoiceItem[];
  prompt?: string;
  fillers?: string;
  emotions?: string[];
  emotionsWithEmoji?: string[];
  topics?: string[];
  challenges?: string[];
  howToPlay?: string;
}

export interface PlayGuide {
  confidence: string;
  steps: string[];
  example: string;
}

export interface ScorePart {
  label: string;
  points: number;
  max: number;
  detail: string;
}

export interface ScoreBreakdown {
  total: number;
  parts: ScorePart[];
}

export interface PlayLevel {
  id: string;
  level: number;
  title: string;
  tagline: string;
  category: string;
  emoji: string;
  difficulty: number;
  prompt: string;
  task: PlayTask;
  game: PlayGame;
  guide?: PlayGuide;
  durationTargetSec: number;
  focusMetrics: string[];
  unlockAfterScore: number;
  xpReward: number;
  badge: string;
}

export interface QuickQuiz {
  question: string;
  options: string[];
  answerIndex: number;
  explain: string;
}

export interface LevelProgress {
  bestScore: number;
  stars: number;
  attempts: number;
  status: 'locked' | 'available' | 'completed';
  completedAt: string | null;
}

export interface PlayerRank {
  level: number;
  title: string;
  emoji: string;
  minXp: number;
  maxXp: number;
  perk: string;
  description: string;
  color: string;
}

export interface PlayerLevelInfo {
  currentRank: PlayerRank;
  nextRank: PlayerRank | null;
  level: number;
  totalXp: number;
  xpInCurrentLevel: number;
  xpNeededForNextLevel: number;
  progressPercent: number;
}

export interface GamificationBadge {
  id: string;
  title: string;
  emoji: string;
  category: 'Level' | 'Streak' | 'Skill' | 'Milestone' | 'Task';
  rarity: 'Common' | 'Rare' | 'Epic' | 'Legendary';
  description: string;
  criteria: string;
}

export interface SharedVersionManifest {
  schemaVersion: number;
  contentVersion: string;
  supportedMajorVersions: number[];
  minWebContentVersion: string;
  minAndroidContentVersion: string;
  learnLessonCount: number;
  playLevelCount: number;
  badgeCount: number;
  rankCount: number;
  updatedAt: string;
}

export interface LegacyRouteAlias {
  legacyId: string;
  canonicalId: string;
  routePath: string | null;
}

export interface CanonicalLearnLessonRecord {
  id: string;
  title: string;
  legacyLearnId: string | null;
  legacyTitle: string;
  topic: LearnTopic;
  level: Level;
  minutes: number;
  legacyMinutes: number;
  available: boolean;
  playLevelId: string;
  playLevelNumber: number;
  flashOrder: number;
  cards: Card[];
}

export interface PlayScoringConfig {
  schemaVersion: number;
  contentVersion: string;
  voice: {
    rmsThreshold: number;
    fillerWords: string[];
  };
  stars: {
    oneStarDelta: number;
    twoStarDelta: number;
    threeStarDelta: number;
  };
  breakdown: {
    minTargetSeconds: number;
    maxTargetSeconds: number;
    warmupWeight: number;
    speakingWeight: number;
    challengesWeight: number;
    lowSpeakingPromptRatio: number;
    defaultPostureCheckpointCount: number;
  };
  quiz: {
    timerSeconds: number;
    lives: number;
    baseWeight: number;
    maxStreakBonus: number;
    streakBonusPerHit: number;
    maxPointsBonus: number;
    pointsPerBonusStep: number;
  };
  xp: {
    replayStarImprovementMultiplier: number;
    replayScoreImprovementMultiplier: number;
    dailyReflectionBaseXp: number;
    dailyReflectionScoreBonusThreshold: number;
    dailyReflectionScoreBonusMultiplier: number;
    zeroFillersScoreThreshold: number;
  };
}

export interface StreakMultiplierRule {
  minDays: number;
  multiplier: number;
  label: string;
}

export interface MilestoneBadgesConfig {
  zeroFillersBadgeId: string;
  zeroFillersMinScore: number;
  questCompleteBadgeId: string;
}

export interface ProgressionConfig {
  schemaVersion: number;
  contentVersion: string;
  playerRanks: PlayerRank[];
  streakMultipliers: StreakMultiplierRule[];
  milestoneBadges: MilestoneBadgesConfig;
}

export type CompatibilityIssueCode =
  | 'UNSUPPORTED_CONTENT_VERSION'
  | 'UNSUPPORTED_SCHEMA_VERSION'
  | 'INVALID_CONTENT_FORMAT'
  | 'UNSUPPORTED_CARD_KIND'
  | 'UNSUPPORTED_GAME_KIND'
  | 'UNSUPPORTED_TASK_TYPE';

export interface ContentCompatibilityIssue {
  domain: 'version' | 'learn' | 'play' | 'scoring';
  itemId: string;
  code: CompatibilityIssueCode;
  rawValue: string;
  fallbackApplied: string;
}

export type ContentBundleStatus =
  | 'loaded'
  | 'rejected_incompatible'
  | 'rejected_invalid'
  | 'retained_fallback';
