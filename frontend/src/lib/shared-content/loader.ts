import type {
  CameraMode,
  CanonicalLearnLessonRecord,
  Card,
  ContentBundleStatus,
  ContentCompatibilityIssue,
  FlashLesson,
  GameKind,
  GamificationBadge,
  LearnLesson,
  LearnStage,
  LegacyRouteAlias,
  MilestoneBadgesConfig,
  PlayerRank,
  PlayLevel,
  PlayScoringConfig,
  PlayTaskType,
  ProgressionConfig,
  QuickQuiz,
  SharedVersionManifest,
  StreakMultiplierRule,
} from './types';

export const CLIENT_SUPPORTED_SCHEMA_VERSION = 1;
export const CLIENT_SUPPORTED_MAJOR_VERSIONS = [1] as const;

const KNOWN_CARD_KINDS = new Set<Card['kind']>([
  'hook',
  'concept',
  'flip',
  'saythis',
  'quiz',
  'tryit',
  'recap',
]);

const KNOWN_GAME_KINDS = new Set<Exclude<GameKind, 'unsupported'>>([
  'karaoke',
  'swipe_quiz',
  'pitch_builder',
  'posture_hold',
  'say_three_ways',
  'drag_order',
  'listening_quiz',
  'filler_hunt',
  'breathing',
  'curveball',
]);

const KNOWN_TASK_TYPES = new Set<PlayTaskType>([
  'articulation',
  'clarity',
  'conversation',
  'eye_contact',
  'voice',
  'structure',
  'listening',
  'habits',
  'storytelling',
  'humor',
  'composure',
  'pressure',
]);

const KNOWN_CAMERA_MODES = new Set<CameraMode>(['none', 'live', 'record']);

export interface VersionCompatibilityResult {
  compatible: boolean;
  majorVersion: number | null;
  code?: 'UNSUPPORTED_SCHEMA_VERSION' | 'UNSUPPORTED_CONTENT_VERSION' | 'INVALID_CONTENT_FORMAT';
  reason?: string;
}

export function checkContentVersionCompatibility(
  manifest: Pick<SharedVersionManifest, 'schemaVersion' | 'contentVersion'> | null | undefined,
  supportedMajorVersions: readonly number[] = CLIENT_SUPPORTED_MAJOR_VERSIONS
): VersionCompatibilityResult {
  if (!manifest || typeof manifest !== 'object') {
    return {
      compatible: false,
      majorVersion: null,
      code: 'INVALID_CONTENT_FORMAT',
      reason: 'Missing or invalid version metadata object.',
    };
  }

  if (
    !Number.isInteger(manifest.schemaVersion) ||
    manifest.schemaVersion < 1 ||
    manifest.schemaVersion > CLIENT_SUPPORTED_SCHEMA_VERSION
  ) {
    return {
      compatible: false,
      majorVersion: null,
      code: 'UNSUPPORTED_SCHEMA_VERSION',
      reason: `Unsupported schemaVersion ${String(manifest.schemaVersion)} (client supports 1..${CLIENT_SUPPORTED_SCHEMA_VERSION}).`,
    };
  }

  const rawVersion = String(manifest.contentVersion ?? '').trim();
  const parts = rawVersion.split('.');
  const major = Number(parts[0]);
  if (
    parts.length !== 3 ||
    !Number.isInteger(major) ||
    major < 1 ||
    parts.some((p) => !/^\d+$/.test(p))
  ) {
    return {
      compatible: false,
      majorVersion: null,
      code: 'INVALID_CONTENT_FORMAT',
      reason: `Invalid semantic contentVersion "${String(manifest.contentVersion)}".`,
    };
  }

  if (!supportedMajorVersions.includes(major)) {
    return {
      compatible: false,
      majorVersion: major,
      code: 'UNSUPPORTED_CONTENT_VERSION',
      reason: `Unsupported content major version ${major} (client supports ${supportedMajorVersions.join(', ')}).`,
    };
  }

  return { compatible: true, majorVersion: major };
}

function toLearnStage(level: CanonicalLearnLessonRecord['level']): LearnStage {
  if (level === 'easy') return 'Easy';
  if (level === 'medium') return 'Medium';
  return 'Hard';
}

function normalizeCard(
  lessonId: string,
  rawCard: Record<string, unknown>,
  issues: ContentCompatibilityIssue[]
): Card {
  const kind = String(rawCard?.kind ?? '');
  if (!KNOWN_CARD_KINDS.has(kind as Card['kind'])) {
    issues.push({
      domain: 'learn',
      itemId: lessonId,
      code: 'UNSUPPORTED_CARD_KIND',
      rawValue: kind,
      fallbackApplied: 'concept',
    });
    const fallbackText =
      typeof rawCard?.text === 'string' && rawCard.text.trim()
        ? rawCard.text
        : typeof rawCard?.task === 'string' && rawCard.task.trim()
          ? rawCard.task
          : typeof rawCard?.question === 'string' && rawCard.question.trim()
            ? rawCard.question
            : 'Update the app to view this new lesson card format.';
    return { kind: 'concept', text: fallbackText };
  }
  return rawCard as unknown as Card;
}

export interface ParsedLearnCatalog {
  rejected: boolean;
  rejectionReason?: string;
  contentVersion: string;
  lessons: CanonicalLearnLessonRecord[];
  flashLessons: FlashLesson[];
  learnLessons: LearnLesson[];
  legacyRouteAliases: LegacyRouteAlias[];
  canonicalIdMap: Readonly<Record<string, string>>;
  compatibilityIssues: ContentCompatibilityIssue[];
}

export function emptyLearnCatalog(
  reason?: string,
  issues: ContentCompatibilityIssue[] = []
): ParsedLearnCatalog {
  return {
    rejected: Boolean(reason),
    rejectionReason: reason,
    contentVersion: '0.0.0',
    lessons: [],
    flashLessons: [],
    learnLessons: [],
    legacyRouteAliases: [],
    canonicalIdMap: {},
    compatibilityIssues: issues,
  };
}

export function parseSharedLearnCatalog(
  raw: unknown,
  options?: { fallback?: ParsedLearnCatalog }
): ParsedLearnCatalog {
  const compatibilityIssues: ContentCompatibilityIssue[] = [];
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) {
    const reason = 'Malformed Learn catalog payload: expected object.';
    compatibilityIssues.push({
      domain: 'learn',
      itemId: 'learn/lessons.json',
      code: 'INVALID_CONTENT_FORMAT',
      rawValue: String(raw),
      fallbackApplied: options?.fallback ? 'retained_fallback' : 'rejected_empty',
    });
    return options?.fallback
      ? {
          ...options.fallback,
          rejected: true,
          rejectionReason: reason,
          compatibilityIssues,
        }
      : emptyLearnCatalog(reason, compatibilityIssues);
  }

  const doc = raw as Record<string, unknown>;
  const versionCheck = checkContentVersionCompatibility({
    schemaVersion: Number(doc.schemaVersion),
    contentVersion: String(doc.contentVersion ?? ''),
  });

  if (!versionCheck.compatible) {
    const reason = versionCheck.reason ?? 'Incompatible Learn content version.';
    compatibilityIssues.push({
      domain: 'version',
      itemId: 'learn/lessons.json',
      code: versionCheck.code ?? 'UNSUPPORTED_CONTENT_VERSION',
      rawValue: `${String(doc.schemaVersion)}:${String(doc.contentVersion)}`,
      fallbackApplied: options?.fallback ? 'retained_fallback' : 'rejected_empty',
    });
    return options?.fallback
      ? {
          ...options.fallback,
          rejected: true,
          rejectionReason: reason,
          compatibilityIssues,
        }
      : emptyLearnCatalog(reason, compatibilityIssues);
  }

  if (!Array.isArray(doc.lessons)) {
    const reason = 'Malformed Learn catalog payload: missing lessons array.';
    compatibilityIssues.push({
      domain: 'learn',
      itemId: 'learn/lessons.json',
      code: 'INVALID_CONTENT_FORMAT',
      rawValue: typeof doc.lessons,
      fallbackApplied: options?.fallback ? 'retained_fallback' : 'rejected_empty',
    });
    return options?.fallback
      ? {
          ...options.fallback,
          rejected: true,
          rejectionReason: reason,
          compatibilityIssues,
        }
      : emptyLearnCatalog(reason, compatibilityIssues);
  }

  try {
    const lessons: CanonicalLearnLessonRecord[] = (doc.lessons as Array<Record<string, unknown>>).map(
      (entry, index) => {
        if (!entry || typeof entry !== 'object' || !entry.id || !entry.title || !entry.playLevelId) {
          throw new Error(`Invalid lesson record at index ${index}`);
        }
        const id = String(entry.id);
        const rawCards = Array.isArray(entry.cards) ? (entry.cards as Array<Record<string, unknown>>) : [];
        const cards = rawCards.map((card) => normalizeCard(id, card, compatibilityIssues));
        return {
          id,
          title: String(entry.title),
          legacyLearnId: entry.legacyLearnId ? String(entry.legacyLearnId) : null,
          legacyTitle: String(entry.legacyTitle ?? entry.title),
          topic: String(entry.topic ?? entry.title) as CanonicalLearnLessonRecord['topic'],
          level: String(entry.level ?? 'easy') as CanonicalLearnLessonRecord['level'],
          minutes: Number(entry.minutes ?? 3),
          legacyMinutes: Number(entry.legacyMinutes ?? entry.minutes ?? 3),
          available: Boolean(entry.available),
          playLevelId: String(entry.playLevelId),
          playLevelNumber: Number(entry.playLevelNumber ?? index + 1),
          flashOrder: Number(entry.flashOrder ?? index + 1),
          cards,
        };
      }
    );

    const flashLessons: FlashLesson[] = [...lessons]
      .sort((a, b) => a.flashOrder - b.flashOrder)
      .map((lesson) => ({
        id: lesson.id,
        title: lesson.title,
        level: lesson.level,
        minutes: lesson.minutes,
        cards: lesson.cards,
      }));

    const learnLessons: LearnLesson[] = [...lessons]
      .sort((a, b) => a.playLevelNumber - b.playLevelNumber)
      .map((lesson) => ({
        id: lesson.legacyLearnId ?? lesson.id,
        title: lesson.legacyTitle,
        topic: lesson.topic,
        stage: toLearnStage(lesson.level),
        minutes: lesson.legacyMinutes,
        available: lesson.available,
        playLevelId: lesson.playLevelId,
      }));

    const legacyAliases = Array.isArray(doc.legacyRouteAliases)
      ? (doc.legacyRouteAliases as LegacyRouteAlias[])
      : [];
    const aliasMap: Record<string, string> = {};
    for (const lesson of lessons) {
      aliasMap[lesson.id] = lesson.id;
      if (lesson.legacyLearnId) {
        aliasMap[lesson.legacyLearnId] = lesson.id;
      }
    }
    for (const alias of legacyAliases) {
      if (alias?.legacyId && alias?.canonicalId) {
        aliasMap[alias.legacyId] = alias.canonicalId;
      }
    }

    return {
      rejected: false,
      contentVersion: String(doc.contentVersion),
      lessons,
      flashLessons,
      learnLessons,
      legacyRouteAliases: legacyAliases,
      canonicalIdMap: aliasMap,
      compatibilityIssues,
    };
  } catch (err) {
    const reason = err instanceof Error ? err.message : 'Failed to parse Learn catalog.';
    compatibilityIssues.push({
      domain: 'learn',
      itemId: 'learn/lessons.json',
      code: 'INVALID_CONTENT_FORMAT',
      rawValue: reason,
      fallbackApplied: options?.fallback ? 'retained_fallback' : 'rejected_empty',
    });
    return options?.fallback
      ? {
          ...options.fallback,
          rejected: true,
          rejectionReason: reason,
          compatibilityIssues,
        }
      : emptyLearnCatalog(reason, compatibilityIssues);
  }
}

export interface ParsedPlayCatalog {
  rejected: boolean;
  rejectionReason?: string;
  contentVersion: string;
  levels: PlayLevel[];
  badges: GamificationBadge[];
  taskBadgeIds: Record<PlayTaskType, string>;
  quickQuizzes: Record<string, QuickQuiz>;
  gameHowTo: Record<string, string>;
  compatibilityIssues: ContentCompatibilityIssue[];
}

export function emptyPlayCatalog(
  reason?: string,
  issues: ContentCompatibilityIssue[] = []
): ParsedPlayCatalog {
  return {
    rejected: Boolean(reason),
    rejectionReason: reason,
    contentVersion: '0.0.0',
    levels: [],
    badges: [],
    taskBadgeIds: {} as Record<PlayTaskType, string>,
    quickQuizzes: {},
    gameHowTo: {},
    compatibilityIssues: issues,
  };
}

export function parseSharedPlayCatalog(
  raw: unknown,
  options?: { fallback?: ParsedPlayCatalog }
): ParsedPlayCatalog {
  const compatibilityIssues: ContentCompatibilityIssue[] = [];
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) {
    const reason = 'Malformed Play catalog payload: expected object.';
    compatibilityIssues.push({
      domain: 'play',
      itemId: 'play/levels.json',
      code: 'INVALID_CONTENT_FORMAT',
      rawValue: String(raw),
      fallbackApplied: options?.fallback ? 'retained_fallback' : 'rejected_empty',
    });
    return options?.fallback
      ? {
          ...options.fallback,
          rejected: true,
          rejectionReason: reason,
          compatibilityIssues,
        }
      : emptyPlayCatalog(reason, compatibilityIssues);
  }

  const doc = raw as Record<string, unknown>;
  const versionCheck = checkContentVersionCompatibility({
    schemaVersion: Number(doc.schemaVersion),
    contentVersion: String(doc.contentVersion ?? ''),
  });

  if (!versionCheck.compatible) {
    const reason = versionCheck.reason ?? 'Incompatible Play content version.';
    compatibilityIssues.push({
      domain: 'version',
      itemId: 'play/levels.json',
      code: versionCheck.code ?? 'UNSUPPORTED_CONTENT_VERSION',
      rawValue: `${String(doc.schemaVersion)}:${String(doc.contentVersion)}`,
      fallbackApplied: options?.fallback ? 'retained_fallback' : 'rejected_empty',
    });
    return options?.fallback
      ? {
          ...options.fallback,
          rejected: true,
          rejectionReason: reason,
          compatibilityIssues,
        }
      : emptyPlayCatalog(reason, compatibilityIssues);
  }

  if (!Array.isArray(doc.levels) || !Array.isArray(doc.badges)) {
    const reason = 'Malformed Play catalog payload: missing levels or badges array.';
    compatibilityIssues.push({
      domain: 'play',
      itemId: 'play/levels.json',
      code: 'INVALID_CONTENT_FORMAT',
      rawValue: `levels=${typeof doc.levels},badges=${typeof doc.badges}`,
      fallbackApplied: options?.fallback ? 'retained_fallback' : 'rejected_empty',
    });
    return options?.fallback
      ? {
          ...options.fallback,
          rejected: true,
          rejectionReason: reason,
          compatibilityIssues,
        }
      : emptyPlayCatalog(reason, compatibilityIssues);
  }

  try {
    const gameHowTo = (doc.gameHowTo ?? {}) as Record<string, string>;
    const levels: PlayLevel[] = (doc.levels as Array<Record<string, unknown>>)
      .map((entry, idx) => {
        if (!entry || typeof entry !== 'object' || !entry.id || !entry.title || !entry.game || !entry.task) {
          throw new Error(`Invalid Play level record at index ${idx}`);
        }
        const id = String(entry.id);
        const rawTask = entry.task as Record<string, unknown>;
        const rawTaskType = String(rawTask.type ?? '');
        const safeTaskType: PlayTaskType = KNOWN_TASK_TYPES.has(rawTaskType as PlayTaskType)
          ? (rawTaskType as PlayTaskType)
          : 'clarity';
        if (!KNOWN_TASK_TYPES.has(rawTaskType as PlayTaskType)) {
          compatibilityIssues.push({
            domain: 'play',
            itemId: id,
            code: 'UNSUPPORTED_TASK_TYPE',
            rawValue: rawTaskType,
            fallbackApplied: 'clarity',
          });
        }

        const rawGame = entry.game as Record<string, unknown>;
        const rawKind = String(rawGame.kind ?? '');
        const kindSupported = KNOWN_GAME_KINDS.has(rawKind as Exclude<GameKind, 'unsupported'>);
        const kind: GameKind = kindSupported ? (rawKind as GameKind) : 'unsupported';
        if (!kindSupported) {
          compatibilityIssues.push({
            domain: 'play',
            itemId: id,
            code: 'UNSUPPORTED_GAME_KIND',
            rawValue: rawKind,
            fallbackApplied: 'unsupported->guided-fallback',
          });
        }

        const rawCam = String(rawGame.camera ?? 'none');
        const safeCamera: CameraMode = !kindSupported
          ? 'none'
          : KNOWN_CAMERA_MODES.has(rawCam as CameraMode)
            ? (rawCam as CameraMode)
            : 'none';

        const emotions = Array.isArray(rawGame.emotionsWithEmoji)
          ? (rawGame.emotionsWithEmoji as string[])
          : Array.isArray(rawGame.emotions)
            ? (rawGame.emotions as string[])
            : undefined;

        return {
          id,
          level: Number(entry.level),
          title: String(entry.title),
          tagline: String(entry.tagline ?? ''),
          category: String(entry.category ?? ''),
          emoji: String(entry.emoji ?? '🎯'),
          difficulty: Number(entry.difficulty ?? entry.level),
          prompt: String(entry.prompt ?? ''),
          task: {
            type: safeTaskType,
            durationSec: Number(rawTask.durationSec ?? entry.durationTargetSec ?? 45),
            title: String(rawTask.title ?? entry.title),
            instruction: String(rawTask.instruction ?? entry.prompt ?? ''),
          },
          game: {
            kind,
            rawKind,
            isSupported: kindSupported,
            label: kindSupported ? String(rawGame.label ?? entry.title) : 'Guided practice',
            summary: String(rawGame.summary ?? entry.tagline ?? ''),
            camera: safeCamera,
            needsMic: kindSupported ? Boolean(rawGame.needsMic) : false,
            speakSeconds: kindSupported ? Number(rawGame.speakSeconds ?? 0) : 0,
            phrases: rawGame.phrases as string[] | undefined,
            quiz: rawGame.quiz as PlayLevel['game']['quiz'],
            order: rawGame.order as PlayLevel['game']['order'],
            choices: rawGame.choices as PlayLevel['game']['choices'],
            prompt: rawGame.prompt ? String(rawGame.prompt) : undefined,
            fillers: rawGame.fillers ? String(rawGame.fillers) : undefined,
            emotions,
            emotionsWithEmoji: rawGame.emotionsWithEmoji as string[] | undefined,
            topics: rawGame.topics as string[] | undefined,
            challenges: rawGame.challenges as string[] | undefined,
            howToPlay: rawGame.howToPlay ? String(rawGame.howToPlay) : gameHowTo[rawKind],
          },
          guide: entry.guide as PlayLevel['guide'],
          durationTargetSec: Number(entry.durationTargetSec ?? 45),
          focusMetrics: Array.isArray(entry.focusMetrics) ? (entry.focusMetrics as string[]) : [],
          unlockAfterScore: Number(entry.unlockAfterScore ?? 60),
          xpReward: Number(entry.xpReward ?? 40),
          badge: String(entry.badge ?? ''),
        };
      })
      .sort((a, b) => a.level - b.level);

    return {
      rejected: false,
      contentVersion: String(doc.contentVersion),
      levels,
      badges: doc.badges as GamificationBadge[],
      taskBadgeIds: (doc.taskBadgeIds ?? {}) as Record<PlayTaskType, string>,
      quickQuizzes: (doc.quickQuizzes ?? {}) as Record<string, QuickQuiz>,
      gameHowTo,
      compatibilityIssues,
    };
  } catch (err) {
    const reason = err instanceof Error ? err.message : 'Failed to parse Play catalog.';
    compatibilityIssues.push({
      domain: 'play',
      itemId: 'play/levels.json',
      code: 'INVALID_CONTENT_FORMAT',
      rawValue: reason,
      fallbackApplied: options?.fallback ? 'retained_fallback' : 'rejected_empty',
    });
    return options?.fallback
      ? {
          ...options.fallback,
          rejected: true,
          rejectionReason: reason,
          compatibilityIssues,
        }
      : emptyPlayCatalog(reason, compatibilityIssues);
  }
}

export const DEFAULT_MILESTONE_BADGES: MilestoneBadgesConfig = {
  zeroFillersBadgeId: 'badge-zero-fillers',
  zeroFillersMinScore: 95,
  questCompleteBadgeId: 'badge-quest-complete',
};

export const DEFAULT_STREAK_MULTIPLIERS: StreakMultiplierRule[] = [
  { minDays: 7, multiplier: 1.2, label: '+20% XP bonus' },
  { minDays: 3, multiplier: 1.1, label: '+10% XP bonus' },
  { minDays: 0, multiplier: 1, label: 'No streak bonus yet' },
];

export const DEFAULT_PLAY_SCORING_CONFIG: PlayScoringConfig = {
  schemaVersion: 1,
  contentVersion: '1.0.0',
  voice: {
    rmsThreshold: 0.02,
    fillerWords: ['um', 'uh', 'like', 'basically', 'so', 'you', 'know', 'actually', 'literally', 'right'],
  },
  stars: {
    oneStarDelta: 0,
    twoStarDelta: 8,
    threeStarDelta: 15,
  },
  breakdown: {
    minTargetSeconds: 8,
    maxTargetSeconds: 120,
    warmupWeight: 50,
    speakingWeight: 30,
    challengesWeight: 20,
    lowSpeakingPromptRatio: 0.6,
    defaultPostureCheckpointCount: 4,
  },
  quiz: {
    timerSeconds: 8,
    lives: 3,
    baseWeight: 0.88,
    maxStreakBonus: 10,
    streakBonusPerHit: 2,
    maxPointsBonus: 6,
    pointsPerBonusStep: 40,
  },
  xp: {
    replayStarImprovementMultiplier: 0.2,
    replayScoreImprovementMultiplier: 0.1,
    dailyReflectionBaseXp: 50,
    dailyReflectionScoreBonusThreshold: 80,
    dailyReflectionScoreBonusMultiplier: 1.5,
    zeroFillersScoreThreshold: 95,
  },
};

export function parseSharedScoringConfig(raw: unknown): {
  rejected: boolean;
  rejectionReason?: string;
  config: PlayScoringConfig;
  compatibilityIssues: ContentCompatibilityIssue[];
} {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) {
    return {
      rejected: true,
      rejectionReason: 'Malformed play scoring configuration: expected object.',
      config: DEFAULT_PLAY_SCORING_CONFIG,
      compatibilityIssues: [
        {
          domain: 'scoring',
          itemId: 'scoring/play-scoring.json',
          code: 'INVALID_CONTENT_FORMAT',
          rawValue: String(raw),
          fallbackApplied: 'default_scoring_config',
        },
      ],
    };
  }
  const doc = raw as Record<string, unknown>;
  const versionCheck = checkContentVersionCompatibility({
    schemaVersion: Number(doc.schemaVersion),
    contentVersion: String(doc.contentVersion ?? ''),
  });
  const hasSections =
    doc.voice &&
    doc.stars &&
    doc.breakdown &&
    doc.quiz &&
    doc.xp &&
    typeof doc.voice === 'object' &&
    typeof doc.stars === 'object' &&
    typeof doc.breakdown === 'object' &&
    typeof doc.quiz === 'object' &&
    typeof doc.xp === 'object';
  if (!versionCheck.compatible || !hasSections) {
    return {
      rejected: true,
      rejectionReason:
        versionCheck.reason ?? 'Malformed play scoring configuration: missing required sections.',
      config: DEFAULT_PLAY_SCORING_CONFIG,
      compatibilityIssues: [
        {
          domain: 'scoring',
          itemId: 'scoring/play-scoring.json',
          code: versionCheck.code ?? 'INVALID_CONTENT_FORMAT',
          rawValue: `${String(doc.schemaVersion)}:${String(doc.contentVersion)}`,
          fallbackApplied: 'default_scoring_config',
        },
      ],
    };
  }
  return {
    rejected: false,
    config: doc as unknown as PlayScoringConfig,
    compatibilityIssues: [],
  };
}

export function parseSharedProgressionConfig(raw: unknown): {
  rejected: boolean;
  rejectionReason?: string;
  playerRanks: PlayerRank[];
  streakMultipliers: StreakMultiplierRule[];
  milestoneBadges: MilestoneBadgesConfig;
  compatibilityIssues: ContentCompatibilityIssue[];
} {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) {
    const reason = 'Malformed progression configuration: expected object.';
    return {
      rejected: true,
      rejectionReason: reason,
      playerRanks: [],
      streakMultipliers: DEFAULT_STREAK_MULTIPLIERS,
      milestoneBadges: DEFAULT_MILESTONE_BADGES,
      compatibilityIssues: [
        {
          domain: 'scoring',
          itemId: 'scoring/progression.json',
          code: 'INVALID_CONTENT_FORMAT',
          rawValue: String(raw),
          fallbackApplied: 'rejected_empty',
        },
      ],
    };
  }
  const doc = raw as Record<string, unknown>;
  const versionCheck = checkContentVersionCompatibility({
    schemaVersion: Number(doc.schemaVersion),
    contentVersion: String(doc.contentVersion ?? ''),
  });
  if (!versionCheck.compatible || !Array.isArray(doc.playerRanks)) {
    const reason = versionCheck.reason ?? 'Malformed progression configuration: missing playerRanks.';
    return {
      rejected: true,
      rejectionReason: reason,
      playerRanks: [],
      streakMultipliers: DEFAULT_STREAK_MULTIPLIERS,
      milestoneBadges: DEFAULT_MILESTONE_BADGES,
      compatibilityIssues: [
        {
          domain: 'scoring',
          itemId: 'scoring/progression.json',
          code: versionCheck.code ?? 'INVALID_CONTENT_FORMAT',
          rawValue: `${String(doc.schemaVersion)}:${String(doc.contentVersion)}`,
          fallbackApplied: 'rejected_empty',
        },
      ],
    };
  }
  const rawStreaks = Array.isArray(doc.streakMultipliers)
    ? ([...(doc.streakMultipliers as StreakMultiplierRule[])].sort((a, b) => b.minDays - a.minDays))
    : DEFAULT_STREAK_MULTIPLIERS;
  const rawMilestones =
    doc.milestoneBadges && typeof doc.milestoneBadges === 'object'
      ? (doc.milestoneBadges as MilestoneBadgesConfig)
      : DEFAULT_MILESTONE_BADGES;

  return {
    rejected: false,
    playerRanks: doc.playerRanks as PlayerRank[],
    streakMultipliers: rawStreaks,
    milestoneBadges: rawMilestones,
    compatibilityIssues: [],
  };
}

export interface SharedContentBundleResult<TScoring = PlayScoringConfig> {
  status: ContentBundleStatus;
  rejected: boolean;
  rejectionReason?: string;
  version: SharedVersionManifest;
  learn: ParsedLearnCatalog;
  play: ParsedPlayCatalog;
  playerRanks: PlayerRank[];
  streakMultipliers: StreakMultiplierRule[];
  milestoneBadges: MilestoneBadgesConfig;
  scoringConfig: TScoring;
  compatibilityIssues: ContentCompatibilityIssue[];
}

export function parseSharedContentBundle<TScoring = PlayScoringConfig>(
  input: {
    version: unknown;
    learn: unknown;
    play: unknown;
    progression: unknown;
    scoring?: unknown;
  },
  previousCompatible?: SharedContentBundleResult<TScoring>
): SharedContentBundleResult<TScoring> {
  const issues: ContentCompatibilityIssue[] = [];

  const rejectWith = (
    status: 'rejected_incompatible' | 'rejected_invalid',
    reason: string,
    extraIssues: ContentCompatibilityIssue[] = []
  ): SharedContentBundleResult<TScoring> => {
    const mergedIssues = [...issues, ...extraIssues];
    if (previousCompatible && !previousCompatible.rejected) {
      return {
        ...previousCompatible,
        status: 'retained_fallback',
        rejected: true,
        rejectionReason: reason,
        compatibilityIssues: mergedIssues,
      };
    }
    return {
      status,
      rejected: true,
      rejectionReason: reason,
      version: {
        schemaVersion: CLIENT_SUPPORTED_SCHEMA_VERSION,
        contentVersion: '0.0.0',
        supportedMajorVersions: [...CLIENT_SUPPORTED_MAJOR_VERSIONS],
        minWebContentVersion: '1.0.0',
        minAndroidContentVersion: '1.0.0',
        learnLessonCount: 0,
        playLevelCount: 0,
        badgeCount: 0,
        rankCount: 0,
        updatedAt: '',
      },
      learn: emptyLearnCatalog(reason, mergedIssues),
      play: emptyPlayCatalog(reason, mergedIssues),
      playerRanks: [],
      streakMultipliers: DEFAULT_STREAK_MULTIPLIERS,
      milestoneBadges: DEFAULT_MILESTONE_BADGES,
      scoringConfig: DEFAULT_PLAY_SCORING_CONFIG as unknown as TScoring,
      compatibilityIssues: mergedIssues,
    };
  };

  try {
    const versionCheck = checkContentVersionCompatibility(
      input.version as SharedVersionManifest
    );
    if (!versionCheck.compatible) {
      const code = versionCheck.code ?? 'UNSUPPORTED_CONTENT_VERSION';
      issues.push({
        domain: 'version',
        itemId: 'version.json',
        code,
        rawValue: JSON.stringify(input.version ?? null),
        fallbackApplied: previousCompatible ? 'retained_fallback' : 'rejected_bundle',
      });
      return rejectWith(
        code === 'INVALID_CONTENT_FORMAT' ? 'rejected_invalid' : 'rejected_incompatible',
        versionCheck.reason ?? 'Incompatible content bundle version.'
      );
    }

    let scoringConfig: PlayScoringConfig = DEFAULT_PLAY_SCORING_CONFIG;
    if (input.scoring !== undefined) {
      const parsedScoring = parseSharedScoringConfig(input.scoring);
      if (parsedScoring.rejected) {
        const firstCode = parsedScoring.compatibilityIssues[0]?.code ?? 'UNSUPPORTED_CONTENT_VERSION';
        return rejectWith(
          firstCode === 'INVALID_CONTENT_FORMAT' ? 'rejected_invalid' : 'rejected_incompatible',
          parsedScoring.rejectionReason ?? 'Incompatible scoring config.',
          parsedScoring.compatibilityIssues
        );
      }
      scoringConfig = parsedScoring.config;
    }

    const learn = parseSharedLearnCatalog(input.learn);
    const play = parseSharedPlayCatalog(input.play);
    const progression = parseSharedProgressionConfig(input.progression);

    if (learn.rejected || play.rejected || progression.rejected) {
      const reason =
        learn.rejectionReason ||
        play.rejectionReason ||
        progression.rejectionReason ||
        'Shared content bundle validation failed.';
      const allIssues = [
        ...learn.compatibilityIssues,
        ...play.compatibilityIssues,
        ...progression.compatibilityIssues,
      ];
      const hasFormatError = allIssues.some((i) => i.code === 'INVALID_CONTENT_FORMAT');
      return rejectWith(
        hasFormatError ? 'rejected_invalid' : 'rejected_incompatible',
        reason,
        allIssues
      );
    }

    return {
      status: 'loaded',
      rejected: false,
      version: input.version as SharedVersionManifest,
      learn,
      play,
      playerRanks: progression.playerRanks,
      streakMultipliers: progression.streakMultipliers,
      milestoneBadges: progression.milestoneBadges,
      scoringConfig: scoringConfig as unknown as TScoring,
      compatibilityIssues: [
        ...learn.compatibilityIssues,
        ...play.compatibilityIssues,
        ...progression.compatibilityIssues,
      ],
    };
  } catch (err) {
    const reason = err instanceof Error ? err.message : 'Unexpected failure loading shared content.';
    return rejectWith('rejected_invalid', reason, [
      {
        domain: 'version',
        itemId: 'shared-content-bundle',
        code: 'INVALID_CONTENT_FORMAT',
        rawValue: reason,
        fallbackApplied: previousCompatible ? 'retained_fallback' : 'rejected_bundle',
      },
    ]);
  }
}
