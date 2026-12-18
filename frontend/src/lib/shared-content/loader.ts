import type {
  CameraMode,
  CanonicalLearnLessonRecord,
  Card,
  ContentCompatibilityIssue,
  FlashLesson,
  GameKind,
  GamificationBadge,
  LearnLesson,
  LearnStage,
  LegacyRouteAlias,
  PlayerRank,
  PlayLevel,
  PlayTaskType,
  QuickQuiz,
  SharedVersionManifest,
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
  reason?: string;
}

export function checkContentVersionCompatibility(
  manifest: Pick<SharedVersionManifest, 'schemaVersion' | 'contentVersion'> & {
    supportedMajorVersions?: number[];
  },
  supportedMajorVersions: readonly number[] = CLIENT_SUPPORTED_MAJOR_VERSIONS
): VersionCompatibilityResult {
  const parts = String(manifest.contentVersion ?? '').trim().split('.');
  const major = Number(parts[0]);
  if (parts.length !== 3 || !Number.isInteger(major) || major < 0 || parts.some((p) => !/^\d+$/.test(p))) {
    return {
      compatible: false,
      majorVersion: null,
      reason: `Invalid semantic contentVersion "${manifest.contentVersion}".`,
    };
  }
  if (!supportedMajorVersions.includes(major)) {
    return {
      compatible: false,
      majorVersion: major,
      reason: `Unsupported content major version ${major} (client supports ${supportedMajorVersions.join(', ')}).`,
    };
  }
  if (
    Number.isInteger(manifest.schemaVersion) &&
    manifest.schemaVersion > CLIENT_SUPPORTED_SCHEMA_VERSION
  ) {
    return {
      compatible: false,
      majorVersion: major,
      reason: `Unsupported schemaVersion ${manifest.schemaVersion} (client supports <= ${CLIENT_SUPPORTED_SCHEMA_VERSION}).`,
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
      typeof rawCard?.text === 'string'
        ? rawCard.text
        : typeof rawCard?.task === 'string'
          ? rawCard.task
          : typeof rawCard?.question === 'string'
            ? rawCard.question
            : 'Update the app to view this new lesson card format.';
    return { kind: 'concept', text: fallbackText };
  }
  return rawCard as unknown as Card;
}

export interface ParsedLearnCatalog {
  contentVersion: string;
  lessons: CanonicalLearnLessonRecord[];
  flashLessons: FlashLesson[];
  learnLessons: LearnLesson[];
  legacyRouteAliases: LegacyRouteAlias[];
  canonicalIdMap: Readonly<Record<string, string>>;
  compatibilityIssues: ContentCompatibilityIssue[];
}

export function parseSharedLearnCatalog(raw: {
  schemaVersion: number;
  contentVersion: string;
  lessons: Array<Record<string, unknown>>;
  legacyRouteAliases?: LegacyRouteAlias[];
}): ParsedLearnCatalog {
  const compatibilityIssues: ContentCompatibilityIssue[] = [];
  const versionCheck = checkContentVersionCompatibility(raw);
  if (!versionCheck.compatible) {
    compatibilityIssues.push({
      domain: 'version',
      itemId: 'learn/lessons.json',
      code: 'UNSUPPORTED_CONTENT_VERSION',
      rawValue: `${raw.schemaVersion}:${raw.contentVersion}`,
      fallbackApplied: versionCheck.reason ?? 'best-effort-parse',
    });
  }

  const lessons: CanonicalLearnLessonRecord[] = (raw.lessons ?? []).map((entry) => {
    const id = String(entry.id);
    const rawCards = Array.isArray(entry.cards) ? (entry.cards as Array<Record<string, unknown>>) : [];
    const cards = rawCards.map((card) => normalizeCard(id, card, compatibilityIssues));
    return {
      id,
      title: String(entry.title),
      legacyLearnId: entry.legacyLearnId ? String(entry.legacyLearnId) : null,
      legacyTitle: String(entry.legacyTitle ?? entry.title),
      topic: String(entry.topic) as CanonicalLearnLessonRecord['topic'],
      level: String(entry.level) as CanonicalLearnLessonRecord['level'],
      minutes: Number(entry.minutes ?? 3),
      legacyMinutes: Number(entry.legacyMinutes ?? entry.minutes ?? 3),
      available: Boolean(entry.available),
      playLevelId: String(entry.playLevelId),
      playLevelNumber: Number(entry.playLevelNumber),
      flashOrder: Number(entry.flashOrder),
      cards,
    };
  });

  // Preserve original authoring order for flashcard gallery while deriving 1..18 ladder for Learn path.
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

  const aliasMap: Record<string, string> = {};
  for (const lesson of lessons) {
    aliasMap[lesson.id] = lesson.id;
    if (lesson.legacyLearnId) {
      aliasMap[lesson.legacyLearnId] = lesson.id;
    }
  }
  for (const alias of raw.legacyRouteAliases ?? []) {
    aliasMap[alias.legacyId] = alias.canonicalId;
  }

  return {
    contentVersion: String(raw.contentVersion),
    lessons,
    flashLessons,
    learnLessons,
    legacyRouteAliases: raw.legacyRouteAliases ?? [],
    canonicalIdMap: aliasMap,
    compatibilityIssues,
  };
}

export interface ParsedPlayCatalog {
  contentVersion: string;
  levels: PlayLevel[];
  badges: GamificationBadge[];
  taskBadgeIds: Record<PlayTaskType, string>;
  quickQuizzes: Record<string, QuickQuiz>;
  gameHowTo: Record<string, string>;
  compatibilityIssues: ContentCompatibilityIssue[];
}

export function parseSharedPlayCatalog(raw: {
  schemaVersion: number;
  contentVersion: string;
  levels: Array<Record<string, unknown>>;
  badges: GamificationBadge[];
  taskBadgeIds: Record<string, string>;
  quickQuizzes?: Record<string, QuickQuiz>;
  gameHowTo?: Record<string, string>;
}): ParsedPlayCatalog {
  const compatibilityIssues: ContentCompatibilityIssue[] = [];
  const versionCheck = checkContentVersionCompatibility(raw);
  if (!versionCheck.compatible) {
    compatibilityIssues.push({
      domain: 'version',
      itemId: 'play/levels.json',
      code: 'UNSUPPORTED_CONTENT_VERSION',
      rawValue: `${raw.schemaVersion}:${raw.contentVersion}`,
      fallbackApplied: versionCheck.reason ?? 'best-effort-parse',
    });
  }

  const levels: PlayLevel[] = (raw.levels ?? [])
    .map((entry) => {
      const id = String(entry.id);
      const rawTask = (entry.task ?? {}) as Record<string, unknown>;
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

      const rawGame = (entry.game ?? {}) as Record<string, unknown>;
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
      const camera: CameraMode = KNOWN_CAMERA_MODES.has(rawCam as CameraMode)
        ? (rawCam as CameraMode)
        : 'none';

      // Preserve emoji-suffixed labels in Web UI when canonical JSON provides both variants.
      const emotions = Array.isArray(rawGame.emotionsWithEmoji)
        ? (rawGame.emotionsWithEmoji as string[])
        : Array.isArray(rawGame.emotions)
          ? (rawGame.emotions as string[])
          : undefined;

      return {
        id,
        level: Number(entry.level),
        title: String(entry.title),
        tagline: String(entry.tagline),
        category: String(entry.category),
        emoji: String(entry.emoji ?? '🎯'),
        difficulty: Number(entry.difficulty),
        prompt: String(entry.prompt),
        task: {
          type: safeTaskType,
          durationSec: Number(rawTask.durationSec ?? entry.durationTargetSec ?? 45),
          title: String(rawTask.title ?? entry.title),
          instruction: String(rawTask.instruction ?? entry.prompt),
        },
        game: {
          kind,
          rawKind,
          isSupported: kindSupported,
          label: String(rawGame.label ?? entry.title),
          summary: String(rawGame.summary ?? entry.tagline),
          camera,
          needsMic: Boolean(rawGame.needsMic),
          speakSeconds: Number(rawGame.speakSeconds ?? 0),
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
          howToPlay: rawGame.howToPlay
            ? String(rawGame.howToPlay)
            : raw.gameHowTo?.[rawKind],
        },
        guide: entry.guide as PlayLevel['guide'],
        durationTargetSec: Number(entry.durationTargetSec),
        focusMetrics: Array.isArray(entry.focusMetrics) ? (entry.focusMetrics as string[]) : [],
        unlockAfterScore: Number(entry.unlockAfterScore),
        xpReward: Number(entry.xpReward),
        badge: String(entry.badge),
      };
    })
    .sort((a, b) => a.level - b.level);

  return {
    contentVersion: String(raw.contentVersion),
    levels,
    badges: raw.badges ?? [],
    taskBadgeIds: (raw.taskBadgeIds ?? {}) as Record<PlayTaskType, string>,
    quickQuizzes: raw.quickQuizzes ?? {},
    gameHowTo: raw.gameHowTo ?? {},
    compatibilityIssues,
  };
}

export function parseSharedProgressionConfig(raw: {
  playerRanks: PlayerRank[];
}) {
  return {
    playerRanks: raw.playerRanks ?? [],
  };
}
