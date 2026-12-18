import versionJson from '@shared-content/version.json';
import learnJson from '@shared-content/learn/lessons.json';
import playJson from '@shared-content/play/levels.json';
import scoringJson from '@shared-content/scoring/play-scoring.json';
import progressionJson from '@shared-content/scoring/progression.json';
import {
  DEFAULT_MILESTONE_BADGES,
  DEFAULT_PLAY_SCORING_CONFIG,
  DEFAULT_STREAK_MULTIPLIERS,
  checkContentVersionCompatibility,
  parseSharedContentBundle,
  parseSharedLearnCatalog,
  parseSharedPlayCatalog,
  parseSharedProgressionConfig,
  parseSharedScoringConfig,
  type SharedContentBundleResult,
} from './loader';
import type {
  ContentCompatibilityIssue,
  FlashLesson,
  PlayScoringConfig,
  SharedVersionManifest,
} from './types';

export * from './types';
export {
  CLIENT_SUPPORTED_MAJOR_VERSIONS,
  CLIENT_SUPPORTED_SCHEMA_VERSION,
  DEFAULT_MILESTONE_BADGES,
  DEFAULT_PLAY_SCORING_CONFIG,
  DEFAULT_STREAK_MULTIPLIERS,
  checkContentVersionCompatibility,
  emptyLearnCatalog,
  emptyPlayCatalog,
  parseSharedContentBundle,
  parseSharedLearnCatalog,
  parseSharedPlayCatalog,
  parseSharedProgressionConfig,
  parseSharedScoringConfig,
  type SharedContentBundleResult,
} from './loader';

export function loadSharedContentBundle(
  input: {
    version: unknown;
    learn: unknown;
    play: unknown;
    progression: unknown;
    scoring?: unknown;
  },
  previousCompatible?: SharedContentBundleResult<PlayScoringConfig>
): SharedContentBundleResult<PlayScoringConfig> {
  return parseSharedContentBundle<PlayScoringConfig>(input, previousCompatible);
}

export const sharedContentBundle = loadSharedContentBundle({
  version: versionJson,
  learn: learnJson,
  play: playJson,
  progression: progressionJson,
  scoring: scoringJson,
});

export const sharedContentVersion: SharedVersionManifest = sharedContentBundle.version;
export const sharedLearnCatalog = sharedContentBundle.learn;
export const sharedPlayCatalog = sharedContentBundle.play;
export const sharedProgressionConfig = {
  playerRanks: sharedContentBundle.playerRanks,
  streakMultipliers: sharedContentBundle.streakMultipliers,
  milestoneBadges: sharedContentBundle.milestoneBadges,
};
export const sharedScoringConfig: PlayScoringConfig = sharedContentBundle.scoringConfig;

export const sharedCompatibilityIssues: ContentCompatibilityIssue[] =
  sharedContentBundle.compatibilityIssues;

export const sharedFlashLessons = sharedLearnCatalog.flashLessons;
export const sharedLearnLessons = sharedLearnCatalog.learnLessons;
export const sharedCanonicalLearnLessons = sharedLearnCatalog.lessons;
export const sharedPlayLevels = sharedPlayCatalog.levels;
export const sharedBadges = sharedPlayCatalog.badges;
export const sharedTaskBadgeIds = sharedPlayCatalog.taskBadgeIds;
export const sharedQuickQuizzes = sharedPlayCatalog.quickQuizzes;
export const sharedPlayerRanks = sharedContentBundle.playerRanks;
export const sharedStreakMultipliers = sharedContentBundle.streakMultipliers;
export const sharedMilestoneBadges = sharedContentBundle.milestoneBadges;

export const resolveCanonicalLearnId = (rawId: string): string =>
  sharedLearnCatalog.canonicalIdMap[rawId] ?? rawId;

export const getFlashLessonById = (idOrLegacyId: string): FlashLesson | undefined => {
  const canonicalId = resolveCanonicalLearnId(idOrLegacyId);
  return sharedFlashLessons.find((lesson) => lesson.id === canonicalId);
};

export const isSharedContentCompatible = (): boolean =>
  !sharedContentBundle.rejected && checkContentVersionCompatibility(sharedContentVersion).compatible;
