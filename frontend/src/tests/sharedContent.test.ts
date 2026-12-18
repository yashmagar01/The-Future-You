import { describe, expect, it } from 'vitest';
import versionJson from '@shared-content/version.json';
import learnJson from '@shared-content/learn/lessons.json';
import playJson from '@shared-content/play/levels.json';
import scoringJson from '@shared-content/scoring/play-scoring.json';
import progressionJson from '@shared-content/scoring/progression.json';
import { flashLessons } from '@/data/flashLessons';
import { learnLessons } from '@/data/learnLessons';
import {
  ALL_BADGES,
  LEVEL_QUICK_QUIZZES,
  PLAY_LEVELS,
  PLAYER_RANKS,
  TASK_BADGE_IDS,
  calculatePlayerLevel,
  findBadge,
  getGameKindLabel,
  getNextPlayableLevel,
} from '@/data/playLevels';
import {
  checkContentVersionCompatibility,
  emptyLearnCatalog,
  emptyPlayCatalog,
  getFlashLessonById,
  loadSharedContentBundle,
  parseSharedContentBundle,
  parseSharedLearnCatalog,
  parseSharedPlayCatalog,
  resolveCanonicalLearnId,
  sharedCanonicalLearnLessons,
  sharedCompatibilityIssues,
  sharedContentBundle,
  sharedContentVersion,
} from '@/lib/shared-content';

describe('Canonical shared-content JSON integration on Website', () => {
  it('loads matching version 1.0.0 with zero compatibility issues and LOADED status', () => {
    expect(sharedContentBundle.status).toBe('loaded');
    expect(sharedContentBundle.rejected).toBe(false);
    expect(sharedContentVersion).toEqual(versionJson);
    expect(learnJson.contentVersion).toBe(versionJson.contentVersion);
    expect(playJson.contentVersion).toBe(versionJson.contentVersion);
    expect(scoringJson.contentVersion).toBe(versionJson.contentVersion);
    expect(progressionJson.contentVersion).toBe(versionJson.contentVersion);
    expect(sharedCompatibilityIssues).toEqual([]);
    expect(checkContentVersionCompatibility(versionJson).compatible).toBe(true);
  });

  it('provides all 18 Learn lessons with unique IDs and preserves multi-flip cards', () => {
    expect(flashLessons).toHaveLength(18);
    expect(learnLessons).toHaveLength(18);
    expect(sharedCanonicalLearnLessons).toHaveLength(18);

    const flashIds = flashLessons.map((l) => l.id);
    expect(new Set(flashIds).size).toBe(18);

    expect(getFlashLessonById('eye-contact-body-language')?.cards).toHaveLength(9);
    expect(getFlashLessonById('voice-3p')?.cards).toHaveLength(8);
    expect(getFlashLessonById('storytelling-car')?.cards).toHaveLength(8);
    expect(getFlashLessonById('thinking-fast-under-pressure')?.cards).toHaveLength(8);

    for (const lesson of flashLessons) {
      expect(lesson.cards.length).toBeGreaterThanOrEqual(7);
      expect(lesson.cards[0].kind).toBe('hook');
      expect(lesson.cards.at(-1)?.kind).toBe('recap');
    }
  });

  it('preserves 1:1 Learn-to-Play ladder order and legacy ID resolution', () => {
    learnLessons.forEach((lesson, idx) => {
      expect(lesson.playLevelId).toBe(PLAY_LEVELS[idx].id);
    });

    expect(resolveCanonicalLearnId('posture-and-body-language')).toBe('eye-contact-body-language');
    expect(resolveCanonicalLearnId('voice-energy-and-volume')).toBe('voice-3p');
    expect(resolveCanonicalLearnId('structuring-your-thoughts')).toBe('prep-structure');
    expect(resolveCanonicalLearnId('habits-to-stop')).toBe('five-habits-to-stop');
    expect(resolveCanonicalLearnId('storytelling-with-car')).toBe('storytelling-car');
    expect(resolveCanonicalLearnId('tone-and-expression')).toBe('using-humor');
    expect(getFlashLessonById('posture-and-body-language')?.id).toBe('eye-contact-body-language');
  });

  it('provides all 18 Play levels, 35 badges, 10 ranks, 12 task badges, and 18 quick quizzes', () => {
    expect(PLAY_LEVELS).toHaveLength(18);
    expect(new Set(PLAY_LEVELS.map((l) => l.id)).size).toBe(18);
    expect(ALL_BADGES).toHaveLength(35);
    expect(new Set(ALL_BADGES.map((b) => b.id)).size).toBe(35);
    expect(PLAYER_RANKS).toEqual(progressionJson.playerRanks);
    expect(Object.keys(TASK_BADGE_IDS)).toHaveLength(12);
    expect(Object.keys(LEVEL_QUICK_QUIZZES)).toHaveLength(18);

    for (const lvl of PLAY_LEVELS) {
      const badge = findBadge(lvl.badge);
      expect(badge).toBeDefined();
      expect(badge?.criteria).toContain(`${lvl.unlockAfterScore}+`);
      expect(TASK_BADGE_IDS[lvl.task.type]).toBeTruthy();
    }
  });
});

describe('Shared content version compatibility & strict rejection policy', () => {
  it('rejects unsupported major content versions, unsupported schema versions, and malformed versions', () => {
    const futureMajor = checkContentVersionCompatibility({
      schemaVersion: 1,
      contentVersion: '2.0.0',
    });
    expect(futureMajor.compatible).toBe(false);
    expect(futureMajor.code).toBe('UNSUPPORTED_CONTENT_VERSION');

    const futureSchema = checkContentVersionCompatibility({
      schemaVersion: 99,
      contentVersion: '1.0.0',
    });
    expect(futureSchema.compatible).toBe(false);
    expect(futureSchema.code).toBe('UNSUPPORTED_SCHEMA_VERSION');

    const badSemver = checkContentVersionCompatibility({
      schemaVersion: 1,
      contentVersion: 'invalid',
    });
    expect(badSemver.compatible).toBe(false);
    expect(badSemver.code).toBe('INVALID_CONTENT_FORMAT');
  });

  it('rejects incompatible bundles cleanly without partially parsing lessons or levels', () => {
    const futureBundle = parseSharedContentBundle({
      version: { ...versionJson, contentVersion: '2.0.0' },
      learn: { ...learnJson, contentVersion: '2.0.0' },
      play: { ...playJson, contentVersion: '2.0.0' },
      progression: { ...progressionJson, contentVersion: '2.0.0' },
      scoring: { ...scoringJson, contentVersion: '2.0.0' },
    });
    expect(futureBundle.status).toBe('rejected_incompatible');
    expect(futureBundle.rejected).toBe(true);
    expect(futureBundle.learn.flashLessons).toHaveLength(0);
    expect(futureBundle.play.levels).toHaveLength(0);
    expect(futureBundle.compatibilityIssues.some((i) => i.code === 'UNSUPPORTED_CONTENT_VERSION')).toBe(
      true
    );

    const malformedBundle = loadSharedContentBundle({
      version: versionJson,
      learn: { schemaVersion: 1, contentVersion: '1.0.0', lessons: null },
      play: 'corrupt-json',
      progression: progressionJson,
    });
    expect(malformedBundle.status).toBe('rejected_invalid');
    expect(malformedBundle.rejected).toBe(true);
    expect(malformedBundle.learn.flashLessons).toHaveLength(0);
    expect(malformedBundle.play.levels).toHaveLength(0);
    expect(emptyLearnCatalog('reason').flashLessons).toHaveLength(0);
    expect(emptyPlayCatalog('reason').levels).toHaveLength(0);
    expect(getNextPlayableLevel({})).toBeDefined();
    expect(calculatePlayerLevel(150).level).toBe(2);
  });

  it('retains a previous known-compatible bundle when an incompatible or malformed bundle is rejected', () => {
    const retained = loadSharedContentBundle(
      {
        version: { ...versionJson, schemaVersion: 99 },
        learn: learnJson,
        play: playJson,
        progression: progressionJson,
        scoring: scoringJson,
      },
      sharedContentBundle
    );
    expect(retained.status).toBe('retained_fallback');
    expect(retained.rejected).toBe(true);
    expect(retained.learn.flashLessons).toHaveLength(18);
    expect(retained.play.levels).toHaveLength(18);
    expect(retained.compatibilityIssues[0].code).toBe('UNSUPPORTED_SCHEMA_VERSION');
  });

  it('degrades unknown gameKind and card kind gracefully within a supported schema and disables unsupported mic/camera demands', () => {
    const futurePlay = structuredClone(playJson) as Record<string, unknown> & {
      levels: Array<{ id: string; game: Record<string, unknown> }>;
    };
    futurePlay.contentVersion = '1.2.0';
    futurePlay.levels[0].game.kind = 'ai_roleplay_arena';
    futurePlay.levels[0].game.needsMic = true;
    futurePlay.levels[0].game.camera = 'record';

    const parsedPlay = parseSharedPlayCatalog(futurePlay);
    expect(parsedPlay.rejected).toBe(false);
    expect(parsedPlay.levels[0].game.kind).toBe('unsupported');
    expect(parsedPlay.levels[0].game.rawKind).toBe('ai_roleplay_arena');
    expect(parsedPlay.levels[0].game.isSupported).toBe(false);
    expect(parsedPlay.levels[0].game.needsMic).toBe(false);
    expect(parsedPlay.levels[0].game.camera).toBe('none');
    expect(parsedPlay.levels[0].game.speakSeconds).toBe(0);
    expect(getGameKindLabel(parsedPlay.levels[0].game.kind)).toBe('Guided practice');
    expect(parsedPlay.compatibilityIssues.some((i) => i.code === 'UNSUPPORTED_GAME_KIND')).toBe(
      true
    );

    const futureLearn = structuredClone(learnJson) as {
      schemaVersion: number;
      contentVersion: string;
      lessons: Array<{ id: string; cards: Array<Record<string, unknown>> }>;
    };
    futureLearn.contentVersion = '1.2.0';
    futureLearn.lessons[0].cards.push({ kind: 'video_duet', text: 'Practice duet prompt' });

    const parsedLearn = parseSharedLearnCatalog(futureLearn);
    expect(parsedLearn.rejected).toBe(false);
    expect(parsedLearn.lessons[0].cards.at(-1)).toEqual({
      kind: 'concept',
      text: 'Practice duet prompt',
    });
    expect(parsedLearn.compatibilityIssues.some((i) => i.code === 'UNSUPPORTED_CARD_KIND')).toBe(
      true
    );
  });
});
