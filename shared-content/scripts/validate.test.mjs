import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { validateSharedContent } from './validate.mjs';
import { checkAndroidAssetsSync } from './sync-android-assets.mjs';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const SHARED_ROOT = path.resolve(__dirname, '..');

function withTempSharedContent(mutator) {
  const tmpRoot = fs.mkdtempSync(path.join(os.tmpdir(), 'tfu-shared-'));
  try {
    fs.cpSync(SHARED_ROOT, tmpRoot, { recursive: true });
    mutator(tmpRoot);
    return validateSharedContent(tmpRoot);
  } finally {
    fs.rmSync(tmpRoot, { recursive: true, force: true });
  }
}

test('canonical shared-content catalog passes executable JSON Schema and referential checks', () => {
  const result = validateSharedContent();
  assert.equal(result.ok, true, `Validation errors: ${result.errors.join('; ')}`);
  assert.equal(result.summary.contentVersion, '1.0.0');
  assert.equal(result.summary.learnLessons, 18);
  assert.equal(result.summary.playLevels, 18);
  assert.equal(result.summary.badges, 35);
  assert.equal(result.summary.ranks, 10);
});

test('JSON Schema enforces required fields, additionalProperties:false, IDs, card oneOf variants, and score boundaries', () => {
  // Missing required fields + unexpected additional properties (only caught when executing schemas directly)
  const schemaViolations = withTempSharedContent((root) => {
    const learnPath = path.join(root, 'learn/lessons.json');
    const learnDoc = JSON.parse(fs.readFileSync(learnPath, 'utf8'));
    delete learnDoc.lessons[0].topic; // required property
    learnDoc.lessons[0].unexpectedExtraField = 'disallowed'; // additionalProperties: false
    learnDoc.lessons[0].id = 'Invalid_Upper_Slug'; // slugId regex
    learnDoc.lessons[0].cards[2] = { kind: 'flip', question: 'Missing answer field' }; // oneOf mismatch
    fs.writeFileSync(learnPath, JSON.stringify(learnDoc));

    const playPath = path.join(root, 'play/levels.json');
    const playDoc = JSON.parse(fs.readFileSync(playPath, 'utf8'));
    playDoc.levels[0].unlockAfterScore = 105; // maximum: 100 boundary
    playDoc.levels[0].unexpectedExtraLevelProp = true; // additionalProperties: false
    playDoc.levels[1].game.kind = 'unknown_mechanic'; // gameKind enum
    fs.writeFileSync(playPath, JSON.stringify(playDoc));
  });

  assert.equal(schemaViolations.ok, false);
  assert.ok(schemaViolations.errors.some((e) => e.includes('missing required property "topic"')));
  assert.ok(schemaViolations.errors.some((e) => e.includes('unexpected additional property "unexpectedExtraField"')));
  assert.ok(schemaViolations.errors.some((e) => e.includes('Invalid_Upper_Slug')));
  assert.ok(schemaViolations.errors.some((e) => e.includes('oneOf schema match')));
  assert.ok(schemaViolations.errors.some((e) => e.includes('unlockAfterScore: 105 > maximum 100')));
  assert.ok(schemaViolations.errors.some((e) => e.includes('unexpected additional property "unexpectedExtraLevelProp"')));
  assert.ok(schemaViolations.errors.some((e) => e.includes('unknown_mechanic')));
});

test('validator catches duplicate IDs, bad badge refs, cross-catalog mismatches, answerIndex bounds, and version drift', () => {
  const crossErrors = withTempSharedContent((root) => {
    const learnPath = path.join(root, 'learn/lessons.json');
    const learnDoc = JSON.parse(fs.readFileSync(learnPath, 'utf8'));
    learnDoc.lessons[1].id = learnDoc.lessons[0].id; // duplicate id
    learnDoc.lessons[2].playLevelNumber = 99; // exceeds 18 & mismatches PlayLevel
    const quizIdx = learnDoc.lessons[0].cards.findIndex((c) => c.kind === 'quiz');
    learnDoc.lessons[0].cards[quizIdx].answerIndex = 99; // out of options bounds
    fs.writeFileSync(learnPath, JSON.stringify(learnDoc));

    const playPath = path.join(root, 'play/levels.json');
    const playDoc = JSON.parse(fs.readFileSync(playPath, 'utf8'));
    playDoc.contentVersion = '2.0.0'; // version drift + unsupported major
    playDoc.levels[0].badge = 'Nonexistent Badge';
    fs.writeFileSync(playPath, JSON.stringify(playDoc));
  });

  assert.equal(crossErrors.ok, false);
  assert.ok(crossErrors.errors.some((e) => e.includes('Duplicate Learn id')));
  assert.ok(crossErrors.errors.some((e) => e.includes('invalid answerIndex 99')));
  assert.ok(crossErrors.errors.some((e) => e.includes('contentVersion')));
  assert.ok(crossErrors.errors.some((e) => e.includes('missing badge reference')));
});

test('packaged Android assets match canonical shared-content files with zero drift', () => {
  const syncStatus = checkAndroidAssetsSync();
  assert.equal(syncStatus.inSync, true, `Asset drifts: ${syncStatus.drifts.join('; ')}`);
  assert.equal(syncStatus.checkedFiles, 6);

  const canonicalCourseBlocksPath = path.join(SHARED_ROOT, 'learn', 'course-blocks.json');
  const androidCourseBlocksPath = path.resolve(
    SHARED_ROOT,
    '..',
    'future-you-android',
    'app',
    'src',
    'main',
    'assets',
    'shared-content',
    'learn',
    'course-blocks.json',
  );
  const canonicalCourseBlocks = fs.readFileSync(canonicalCourseBlocksPath, 'utf8').replace(/\r\n/g, '\n');
  const androidCourseBlocks = fs.readFileSync(androidCourseBlocksPath, 'utf8').replace(/\r\n/g, '\n');
  assert.equal(androidCourseBlocks, canonicalCourseBlocks, 'Android course-blocks.json must match canonical content');
});
