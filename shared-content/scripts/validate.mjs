#!/usr/bin/env node
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const SHARED_ROOT = path.resolve(__dirname, '..');

const SLUG_RE = /^[a-z0-9]+(?:-[a-z0-9]+)*$/;
const SEMVER_RE = /^\d+\.\d+\.\d+$/;

const VALID_LEVELS = new Set(['easy', 'medium', 'hard']);
const VALID_CARD_KINDS = new Set(['hook', 'concept', 'flip', 'saythis', 'quiz', 'tryit', 'recap']);
const VALID_TASK_TYPES = new Set([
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
const VALID_GAME_KINDS = new Set([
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
const VALID_CAMERA_MODES = new Set(['none', 'live', 'record']);
const VALID_BADGE_CATEGORIES = new Set(['Level', 'Streak', 'Skill', 'Milestone', 'Task']);
const VALID_BADGE_RARITIES = new Set(['Common', 'Rare', 'Epic', 'Legendary']);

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

  // 1. Validate schema files parse cleanly
  const schemaPaths = [
    'schemas/common.schema.json',
    'schemas/lesson.schema.json',
    'schemas/play-level.schema.json',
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
  const version = readJson(sharedRoot, 'version.json');
  const learn = readJson(sharedRoot, 'learn/lessons.json');
  const play = readJson(sharedRoot, 'play/levels.json');
  const playScoring = readJson(sharedRoot, 'scoring/play-scoring.json');
  const progression = readJson(sharedRoot, 'scoring/progression.json');

  // 3. Version validation
  assert(Number.isInteger(version.schemaVersion) && version.schemaVersion >= 1, 'version.json: invalid schemaVersion');
  assert(typeof version.contentVersion === 'string' && SEMVER_RE.test(version.contentVersion), 'version.json: invalid contentVersion');
  const major = Number(String(version.contentVersion).split('.')[0]);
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

  // 4. Play validation first (so Learn can cross-reference Play levels)
  const playLevelIds = new Set();
  const playLevelById = new Map();
  const playLevelNumbers = new Set();
  const badgeById = new Map();
  const badgeByTitle = new Map();

  assert(Array.isArray(play.badges) && play.badges.length === version.badgeCount, `play/levels.json: expected ${version.badgeCount} badges`);
  for (const badge of play.badges ?? []) {
    assert(typeof badge.id === 'string' && SLUG_RE.test(badge.id), `Invalid badge id: ${badge.id}`);
    assert(!badgeById.has(badge.id), `Duplicate badge id: ${badge.id}`);
    badgeById.set(badge.id, badge);
    badgeByTitle.set(badge.title, badge);
    assert(typeof badge.title === 'string' && badge.title.trim().length > 0, `Badge ${badge.id}: missing title`);
    assert(typeof badge.emoji === 'string' && badge.emoji.trim().length > 0, `Badge ${badge.id}: missing emoji`);
    assert(VALID_BADGE_CATEGORIES.has(badge.category), `Badge ${badge.id}: invalid category ${badge.category}`);
    assert(VALID_BADGE_RARITIES.has(badge.rarity), `Badge ${badge.id}: invalid rarity ${badge.rarity}`);
    assert(typeof badge.description === 'string' && badge.description.trim().length > 0, `Badge ${badge.id}: missing description`);
    assert(typeof badge.criteria === 'string' && badge.criteria.trim().length > 0, `Badge ${badge.id}: missing criteria`);
  }

  assert(Array.isArray(play.supportedTaskTypes), 'play/levels.json: missing supportedTaskTypes');
  assert(Array.isArray(play.supportedGameKinds), 'play/levels.json: missing supportedGameKinds');
  assert(Array.isArray(play.supportedCameraModes), 'play/levels.json: missing supportedCameraModes');

  assert(play.taskBadgeIds && typeof play.taskBadgeIds === 'object', 'play/levels.json: missing taskBadgeIds');
  for (const taskType of VALID_TASK_TYPES) {
    const mappedBadgeId = play.taskBadgeIds?.[taskType];
    assert(typeof mappedBadgeId === 'string' && badgeById.has(mappedBadgeId), `taskBadgeIds[${taskType}] references missing badge: ${mappedBadgeId}`);
  }

  assert(Array.isArray(play.levels) && play.levels.length === version.playLevelCount, `play/levels.json: expected ${version.playLevelCount} levels`);
  for (const lvl of play.levels ?? []) {
    assert(typeof lvl.id === 'string' && SLUG_RE.test(lvl.id), `Play level invalid id: ${lvl.id}`);
    assert(!playLevelIds.has(lvl.id), `Duplicate Play level id: ${lvl.id}`);
    playLevelIds.add(lvl.id);
    playLevelById.set(lvl.id, lvl);

    assert(Number.isInteger(lvl.level) && lvl.level >= 1 && lvl.level <= version.playLevelCount, `Play level ${lvl.id}: invalid level number ${lvl.level}`);
    assert(!playLevelNumbers.has(lvl.level), `Duplicate Play level number: ${lvl.level}`);
    playLevelNumbers.add(lvl.level);

    assert(Number.isInteger(lvl.difficulty) && lvl.difficulty >= 1 && lvl.difficulty <= 18, `Play level ${lvl.id}: invalid difficulty ${lvl.difficulty}`);
    assert(Number.isInteger(lvl.unlockAfterScore) && lvl.unlockAfterScore >= 1 && lvl.unlockAfterScore <= 100, `Play level ${lvl.id}: invalid unlockAfterScore`);
    assert(Number.isInteger(lvl.xpReward) && lvl.xpReward > 0, `Play level ${lvl.id}: invalid xpReward`);
    assert(Number.isInteger(lvl.durationTargetSec) && lvl.durationTargetSec > 0, `Play level ${lvl.id}: invalid durationTargetSec`);
    assert(Array.isArray(lvl.focusMetrics) && lvl.focusMetrics.length > 0, `Play level ${lvl.id}: missing focusMetrics`);
    assert(badgeById.has(lvl.badge) || badgeByTitle.has(lvl.badge), `Play level ${lvl.id}: missing badge reference "${lvl.badge}"`);

    assert(lvl.task && VALID_TASK_TYPES.has(lvl.task.type), `Play level ${lvl.id}: invalid task.type "${lvl.task?.type}"`);
    assert(Number.isInteger(lvl.task?.durationSec) && lvl.task.durationSec > 0, `Play level ${lvl.id}: invalid task.durationSec`);

    const game = lvl.game;
    assert(game && VALID_GAME_KINDS.has(game.kind), `Play level ${lvl.id}: invalid game.kind "${game?.kind}"`);
    assert(game && VALID_CAMERA_MODES.has(game.camera), `Play level ${lvl.id}: invalid game.camera "${game?.camera}"`);
    assert(typeof game?.howToPlay === 'string' && game.howToPlay.trim().length > 0, `Play level ${lvl.id}: missing game.howToPlay`);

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

    assert(lvl.guide && typeof lvl.guide.confidence === 'string' && Array.isArray(lvl.guide.steps) && lvl.guide.steps.length > 0, `Play level ${lvl.id}: invalid guide`);
  }

  for (const [levelId, qq] of Object.entries(play.quickQuizzes ?? {})) {
    assert(playLevelById.has(levelId), `quickQuizzes key "${levelId}" does not reference a valid Play level`);
    assert(Array.isArray(qq.options) && qq.options.length >= 2, `quickQuizzes[${levelId}]: options < 2`);
    assert(Number.isInteger(qq.answerIndex) && qq.answerIndex >= 0 && qq.answerIndex < qq.options.length, `quickQuizzes[${levelId}]: answerIndex out of range`);
  }

  // 5. Learn validation
  const lessonIds = new Set();
  const legacyLearnIds = new Set();
  const mappedPlayIds = new Set();
  const flashOrders = new Set();
  const ladderNumbers = new Set();

  assert(Array.isArray(learn.lessons) && learn.lessons.length === version.learnLessonCount, `learn/lessons.json: expected ${version.learnLessonCount} lessons`);
  for (const lesson of learn.lessons ?? []) {
    assert(typeof lesson.id === 'string' && SLUG_RE.test(lesson.id), `Learn invalid id: ${lesson.id}`);
    assert(!lessonIds.has(lesson.id), `Duplicate Learn id: ${lesson.id}`);
    lessonIds.add(lesson.id);

    if (lesson.legacyLearnId) {
      assert(!legacyLearnIds.has(lesson.legacyLearnId), `Duplicate legacyLearnId: ${lesson.legacyLearnId}`);
      assert(!lessonIds.has(lesson.legacyLearnId), `legacyLearnId collides with canonical id: ${lesson.legacyLearnId}`);
      legacyLearnIds.add(lesson.legacyLearnId);
    }

    assert(VALID_LEVELS.has(lesson.level), `Learn ${lesson.id}: invalid level "${lesson.level}"`);
    assert(Number.isInteger(lesson.minutes) && lesson.minutes > 0, `Learn ${lesson.id}: invalid minutes`);
    assert(Number.isInteger(lesson.legacyMinutes) && lesson.legacyMinutes > 0, `Learn ${lesson.id}: invalid legacyMinutes`);
    assert(typeof lesson.available === 'boolean', `Learn ${lesson.id}: invalid available`);
    assert(Number.isInteger(lesson.flashOrder) && lesson.flashOrder >= 1 && lesson.flashOrder <= version.learnLessonCount, `Learn ${lesson.id}: invalid flashOrder`);
    assert(!flashOrders.has(lesson.flashOrder), `Duplicate flashOrder: ${lesson.flashOrder}`);
    flashOrders.add(lesson.flashOrder);

    assert(Number.isInteger(lesson.playLevelNumber) && lesson.playLevelNumber >= 1 && lesson.playLevelNumber <= version.playLevelCount, `Learn ${lesson.id}: invalid playLevelNumber`);
    assert(!ladderNumbers.has(lesson.playLevelNumber), `Duplicate playLevelNumber: ${lesson.playLevelNumber}`);
    ladderNumbers.add(lesson.playLevelNumber);

    const linkedPlay = playLevelById.get(lesson.playLevelId);
    assert(!!linkedPlay, `Learn ${lesson.id}: playLevelId "${lesson.playLevelId}" does not exist in play/levels.json`);
    if (linkedPlay) {
      assert(linkedPlay.level === lesson.playLevelNumber, `Learn ${lesson.id}: playLevelNumber (${lesson.playLevelNumber}) != Play level (${linkedPlay.level})`);
    }
    assert(!mappedPlayIds.has(lesson.playLevelId), `Duplicate playLevelId mapping in Learn: ${lesson.playLevelId}`);
    mappedPlayIds.add(lesson.playLevelId);

    assert(Array.isArray(lesson.cards) && lesson.cards.length >= 7, `Learn ${lesson.id}: must have >= 7 cards`);
    if (Array.isArray(lesson.cards) && lesson.cards.length > 0) {
      assert(lesson.cards[0].kind === 'hook', `Learn ${lesson.id}: first card must be hook`);
      assert(lesson.cards[lesson.cards.length - 1].kind === 'recap', `Learn ${lesson.id}: last card must be recap`);
      lesson.cards.forEach((card, idx) => {
        assert(VALID_CARD_KINDS.has(card.kind), `Learn ${lesson.id} card[${idx}]: invalid kind "${card.kind}"`);
        if (card.kind === 'hook' || card.kind === 'concept' || card.kind === 'recap') {
          assert(typeof card.text === 'string' && card.text.trim().length > 0, `Learn ${lesson.id} card[${idx}]: missing text`);
        } else if (card.kind === 'flip') {
          assert(typeof card.question === 'string' && card.question.trim().length > 0, `Learn ${lesson.id} card[${idx}]: missing question`);
          assert(typeof card.answer === 'string' && card.answer.trim().length > 0, `Learn ${lesson.id} card[${idx}]: missing answer`);
        } else if (card.kind === 'saythis') {
          assert(typeof card.dont === 'string' && card.dont.trim().length > 0, `Learn ${lesson.id} card[${idx}]: missing dont`);
          assert(typeof card.say === 'string' && card.say.trim().length > 0, `Learn ${lesson.id} card[${idx}]: missing say`);
        } else if (card.kind === 'quiz') {
          assert(typeof card.question === 'string' && card.question.trim().length > 0, `Learn ${lesson.id} card[${idx}]: missing question`);
          assert(Array.isArray(card.options) && card.options.length >= 2, `Learn ${lesson.id} card[${idx}]: quiz options < 2`);
          assert(Number.isInteger(card.answerIndex) && card.answerIndex >= 0 && card.answerIndex < card.options.length, `Learn ${lesson.id} card[${idx}]: invalid answerIndex`);
        } else if (card.kind === 'tryit') {
          assert(typeof card.task === 'string' && card.task.trim().length > 0, `Learn ${lesson.id} card[${idx}]: missing task`);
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

  // 6. Scoring & Progression validation
  const bd = playScoring.breakdown;
  assert(
    bd && bd.warmupWeight + bd.speakingWeight + bd.challengesWeight === 100,
    'play-scoring.json: breakdown weights must sum to 100'
  );
  assert(
    playScoring.stars.oneStarDelta < playScoring.stars.twoStarDelta &&
      playScoring.stars.twoStarDelta < playScoring.stars.threeStarDelta,
    'play-scoring.json: star deltas must strictly increase'
  );

  assert(Array.isArray(progression.playerRanks) && progression.playerRanks.length === version.rankCount, `progression.json: expected ${version.rankCount} ranks`);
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
