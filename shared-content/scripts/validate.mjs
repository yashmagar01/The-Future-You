#!/usr/bin/env node
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { createSchemaRegistry } from './json-schema-validator.mjs';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const SHARED_ROOT = path.resolve(__dirname, '..');

function readJson(sharedRoot, relPath) {
  const fullPath = path.join(sharedRoot, relPath);
  if (!fs.existsSync(fullPath)) {
    throw new Error(`Missing required file: shared-content/${relPath}`);
  }
  return JSON.parse(fs.readFileSync(fullPath, 'utf8'));
}

export function validateSharedContent(sharedRoot = SHARED_ROOT) {
  const errors = [];
  const assert = (cond, msg) => {
    if (!cond) errors.push(msg);
  };

  // 1. Verify schema files parse cleanly
  const schemaPaths = [
    'schemas/common.schema.json',
    'schemas/version.schema.json',
    'schemas/lesson.schema.json',
    'schemas/play-level.schema.json',
    'schemas/play-scoring.schema.json',
    'schemas/progression.schema.json',
    'learn/schema.json',
    'play/schema.json',
  ];
  for (const rel of schemaPaths) {
    try {
      const schema = readJson(sharedRoot, rel);
      assert(typeof schema.$schema === 'string' && schema.$schema.length > 0, `${rel}: missing $schema`);
      assert(typeof schema.$id === 'string' && schema.$id.length > 0, `${rel}: missing $id`);
    } catch (err) {
      errors.push(`${rel}: invalid JSON schema (${err.message})`);
    }
  }

  // 2. Load data files
  let version;
  let learn;
  let play;
  let playScoring;
  let progression;
  try {
    version = readJson(sharedRoot, 'version.json');
    learn = readJson(sharedRoot, 'learn/lessons.json');
    play = readJson(sharedRoot, 'play/levels.json');
    playScoring = readJson(sharedRoot, 'scoring/play-scoring.json');
    progression = readJson(sharedRoot, 'scoring/progression.json');
  } catch (err) {
    errors.push(err.message);
    return { ok: false, errors, summary: null };
  }

  // 3. Execute authoritative JSON Schema validation against every document
  const registry = createSchemaRegistry(sharedRoot);
  errors.push(...registry.validateFileAgainstSchema(version, 'schemas/version.schema.json', 'version.json'));
  errors.push(...registry.validateFileAgainstSchema(learn, 'learn/schema.json', 'learn/lessons.json'));
  errors.push(...registry.validateFileAgainstSchema(play, 'play/schema.json', 'play/levels.json'));
  errors.push(...registry.validateFileAgainstSchema(playScoring, 'schemas/play-scoring.schema.json', 'scoring/play-scoring.json'));
  errors.push(...registry.validateFileAgainstSchema(progression, 'schemas/progression.schema.json', 'scoring/progression.json'));

  // 4. Cross-document version & manifest count consistency
  const major = Number(String(version.contentVersion ?? '').split('.')[0]);
  assert(
    Array.isArray(version.supportedMajorVersions) && version.supportedMajorVersions.includes(major),
    'version.json: supportedMajorVersions must include current major version'
  );

  for (const [name, doc] of [
    ['learn/lessons.json', learn],
    ['play/levels.json', play],
    ['scoring/play-scoring.json', playScoring],
    ['scoring/progression.json', progression],
  ]) {
    assert(doc.schemaVersion === version.schemaVersion, `${name}: schemaVersion (${doc.schemaVersion}) != version.json (${version.schemaVersion})`);
    assert(doc.contentVersion === version.contentVersion, `${name}: contentVersion (${doc.contentVersion}) != version.json (${version.contentVersion})`);
  }

  // 5. Cross-catalog uniqueness & semantic integrity checks
  const badgeById = new Map();
  const badgeByTitle = new Map();
  assert(play.badges?.length === version.badgeCount, `play/levels.json: badge count (${play.badges?.length}) != version.badgeCount (${version.badgeCount})`);

  for (const badge of play.badges ?? []) {
    assert(!badgeById.has(badge.id), `Duplicate badge id: ${badge.id}`);
    badgeById.set(badge.id, badge);
    badgeByTitle.set(badge.title, badge);
  }

  for (const taskType of play.supportedTaskTypes ?? []) {
    const mappedBadgeId = play.taskBadgeIds?.[taskType];
    assert(typeof mappedBadgeId === 'string' && badgeById.has(mappedBadgeId), `taskBadgeIds[${taskType}] references missing badge: ${mappedBadgeId}`);
  }

  const playLevelIds = new Set();
  const playLevelById = new Map();
  const playLevelNumbers = new Set();
  assert(play.levels?.length === version.playLevelCount, `play/levels.json: level count (${play.levels?.length}) != version.playLevelCount (${version.playLevelCount})`);

  for (const lvl of play.levels ?? []) {
    assert(!playLevelIds.has(lvl.id), `Duplicate Play level id: ${lvl.id}`);
    playLevelIds.add(lvl.id);
    playLevelById.set(lvl.id, lvl);

    assert(!playLevelNumbers.has(lvl.level), `Duplicate Play level number: ${lvl.level}`);
    playLevelNumbers.add(lvl.level);

    assert(badgeById.has(lvl.badge) || badgeByTitle.has(lvl.badge), `Play level ${lvl.id}: missing badge reference "${lvl.badge}"`);

    const game = lvl.game;
    if (game?.kind === 'karaoke') assert(Array.isArray(game.phrases) && game.phrases.length > 0, `Play level ${lvl.id}: karaoke missing phrases`);
    if (game?.kind === 'swipe_quiz' || game?.kind === 'listening_quiz') assert(Array.isArray(game.quiz) && game.quiz.length > 0, `Play level ${lvl.id}: quiz missing items`);
    if (game?.kind === 'drag_order') assert(Array.isArray(game.order) && game.order.length > 0, `Play level ${lvl.id}: drag_order missing order`);
    if (game?.kind === 'pitch_builder') {
      assert(Array.isArray(game.choices) && game.choices.length > 0, `Play level ${lvl.id}: pitch_builder missing choices`);
      assert((game.choices ?? []).some((c) => c.correct === true), `Play level ${lvl.id}: pitch_builder missing correct choice`);
    }
    if (game?.kind === 'say_three_ways') assert(Array.isArray(game.emotions) && game.emotions.length > 0, `Play level ${lvl.id}: say_three_ways missing emotions`);
    if (game?.kind === 'filler_hunt') assert(typeof game.fillers === 'string' && game.fillers.trim().length > 0, `Play level ${lvl.id}: filler_hunt missing fillers`);
    if (game?.kind === 'curveball') assert(Array.isArray(game.topics) && game.topics.length > 0, `Play level ${lvl.id}: curveball missing topics`);
    if (game?.kind === 'breathing' || game?.kind === 'posture_hold') assert(Array.isArray(game.challenges) && game.challenges.length > 0, `Play level ${lvl.id}: ${game.kind} missing challenges`);
  }

  for (const [levelId, qq] of Object.entries(play.quickQuizzes ?? {})) {
    assert(playLevelById.has(levelId), `quickQuizzes key "${levelId}" does not reference a valid Play level`);
    assert(Number.isInteger(qq.answerIndex) && qq.answerIndex >= 0 && qq.answerIndex < (qq.options?.length ?? 0), `quickQuizzes[${levelId}]: answerIndex out of range`);
  }

  const lessonIds = new Set();
  const legacyLearnIds = new Set();
  const mappedPlayIds = new Set();
  const flashOrders = new Set();
  const ladderNumbers = new Set();
  assert(learn.lessons?.length === version.learnLessonCount, `learn/lessons.json: lesson count (${learn.lessons?.length}) != version.learnLessonCount (${version.learnLessonCount})`);

  for (const lesson of learn.lessons ?? []) {
    assert(!lessonIds.has(lesson.id), `Duplicate Learn id: ${lesson.id}`);
    lessonIds.add(lesson.id);

    if (lesson.legacyLearnId) {
      assert(!legacyLearnIds.has(lesson.legacyLearnId), `Duplicate legacyLearnId: ${lesson.legacyLearnId}`);
      assert(!lessonIds.has(lesson.legacyLearnId), `legacyLearnId collides with canonical id: ${lesson.legacyLearnId}`);
      legacyLearnIds.add(lesson.legacyLearnId);
    }

    assert(!flashOrders.has(lesson.flashOrder), `Duplicate flashOrder: ${lesson.flashOrder}`);
    flashOrders.add(lesson.flashOrder);

    assert(!ladderNumbers.has(lesson.playLevelNumber), `Duplicate playLevelNumber: ${lesson.playLevelNumber}`);
    ladderNumbers.add(lesson.playLevelNumber);

    const linkedPlay = playLevelById.get(lesson.playLevelId);
    assert(!!linkedPlay, `Learn ${lesson.id}: playLevelId "${lesson.playLevelId}" does not exist in play/levels.json`);
    if (linkedPlay) {
      assert(linkedPlay.level === lesson.playLevelNumber, `Learn ${lesson.id}: playLevelNumber (${lesson.playLevelNumber}) != Play level (${linkedPlay.level})`);
    }
    assert(!mappedPlayIds.has(lesson.playLevelId), `Duplicate playLevelId mapping in Learn: ${lesson.playLevelId}`);
    mappedPlayIds.add(lesson.playLevelId);

    if (Array.isArray(lesson.cards) && lesson.cards.length > 0) {
      assert(lesson.cards[0].kind === 'hook', `Learn ${lesson.id}: first card must be hook`);
      assert(lesson.cards[lesson.cards.length - 1].kind === 'recap', `Learn ${lesson.id}: last card must be recap`);
      lesson.cards.forEach((card, idx) => {
        if (card.kind === 'quiz') {
          assert(
            Number.isInteger(card.answerIndex) && card.answerIndex >= 0 && card.answerIndex < (card.options?.length ?? 0),
            `Learn ${lesson.id} card[${idx}]: invalid answerIndex ${card.answerIndex}`
          );
        }
      });
    }
  }

  for (const alias of learn.legacyRouteAliases ?? []) {
    assert(lessonIds.has(alias.canonicalId), `legacyRouteAliases: missing canonicalId "${alias.canonicalId}"`);
    const target = (learn.lessons ?? []).find((l) => l.id === alias.canonicalId);
    assert(target && target.legacyLearnId === alias.legacyId, `legacyRouteAliases: ${alias.legacyId} does not match target legacyLearnId`);
  }
  for (const standalone of learn.standaloneLegacyRoutes ?? []) {
    assert(lessonIds.has(standalone.relatedCanonicalId), `standaloneLegacyRoutes: missing relatedCanonicalId "${standalone.relatedCanonicalId}"`);
  }

  const bd = playScoring.breakdown;
  assert(
    bd && bd.warmupWeight + bd.speakingWeight + bd.challengesWeight === 100,
    'play-scoring.json: breakdown weights must sum to 100'
  );
  assert(
    playScoring.stars?.oneStarDelta < playScoring.stars?.twoStarDelta &&
      playScoring.stars?.twoStarDelta < playScoring.stars?.threeStarDelta,
    'play-scoring.json: star deltas must strictly increase'
  );

  assert(progression.playerRanks?.length === version.rankCount, `progression.json: rank count != version.rankCount (${version.rankCount})`);
  for (let i = 0; i < (progression.playerRanks ?? []).length; i++) {
    const rank = progression.playerRanks[i];
    assert(rank.level === i + 1, `Rank level mismatch at index ${i}: got ${rank.level}`);
    assert(rank.minXp < rank.maxXp, `Rank ${rank.level}: minXp must be < maxXp`);
    if (i > 0) {
      assert(rank.minXp === progression.playerRanks[i - 1].maxXp, `Rank ${rank.level}: minXp must equal previous rank maxXp`);
    }
  }
  assert(badgeById.has(progression.milestoneBadges?.zeroFillersBadgeId), 'progression.json: invalid zeroFillersBadgeId');
  assert(badgeById.has(progression.milestoneBadges?.questCompleteBadgeId), 'progression.json: invalid questCompleteBadgeId');

  return {
    ok: errors.length === 0,
    errors,
    summary: {
      contentVersion: version.contentVersion,
      learnLessons: learn.lessons?.length ?? 0,
      playLevels: play.levels?.length ?? 0,
      badges: play.badges?.length ?? 0,
      ranks: progression.playerRanks?.length ?? 0,
    },
  };
}

if (process.argv[1] && path.resolve(process.argv[1]) === path.resolve(__filename)) {
  const result = validateSharedContent();
  if (!result.ok) {
    console.error('Shared content validation FAILED:');
    for (const err of result.errors) console.error(' -', err);
    process.exit(1);
  }
  console.log('Shared content validation PASSED:', JSON.stringify(result.summary));
}
