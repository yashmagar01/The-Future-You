import versionJson from '@shared-content/version.json';
import learnJson from '@shared-content/learn/lessons.json';
import playJson from '@shared-content/play/levels.json';
import scoringJson from '@shared-content/scoring/play-scoring.json';
import progressionJson from '@shared-content/scoring/progression.json';
import {
  checkContentVersionCompatibility,
  parseSharedLearnCatalog,
  parseSharedPlayCatalog,
  parseSharedProgressionConfig,
} from './loader';
import type { ContentCompatibilityIssue, FlashLesson, SharedVersionManifest } from './types';

export * from './types';
export {
  CLIENT_SUPPORTED_MAJOR_VERSIONS,
  CLIENT_SUPPORTED_SCHEMA_VERSION,
  checkContentVersionCompatibility,
  parseSharedLearnCatalog,
  parseSharedPlayCatalog,
  parseSharedProgressionConfig,
} from './loader';

export const sharedContentVersion: SharedVersionManifest = versionJson;

export const sharedLearnCatalog = parseSharedLearnCatalog(learnJson);
export const sharedPlayCatalog = parseSharedPlayCatalog(playJson);
export const sharedProgressionConfig = parseSharedProgressionConfig(progressionJson);
export const sharedScoringConfig = scoringJson;

export const sharedCompatibilityIssues: ContentCompatibilityIssue[] = [
  ...sharedLearnCatalog.compatibilityIssues,
  ...sharedPlayCatalog.compatibilityIssues,
];

export const sharedFlashLessons = sharedLearnCatalog.flashLessons;
export const sharedLearnLessons = sharedLearnCatalog.learnLessons;
export const sharedCanonicalLearnLessons = sharedLearnCatalog.lessons;
export const sharedPlayLevels = sharedPlayCatalog.levels;
export const sharedBadges = sharedPlayCatalog.badges;
export const sharedTaskBadgeIds = sharedPlayCatalog.taskBadgeIds;
export const sharedQuickQuizzes = sharedPlayCatalog.quickQuizzes;
export const sharedPlayerRanks = sharedProgressionConfig.playerRanks;

export const resolveCanonicalLearnId = (rawId: string): string =>
  sharedLearnCatalog.canonicalIdMap[rawId] ?? rawId;

export const getFlashLessonById = (idOrLegacyId: string): FlashLesson | undefined => {
  const canonicalId = resolveCanonicalLearnId(idOrLegacyId);
  return sharedFlashLessons.find((lesson) => lesson.id === canonicalId);
};

export const isSharedContentCompatible = (): boolean =>
  checkContentVersionCompatibility(sharedContentVersion).compatible;
