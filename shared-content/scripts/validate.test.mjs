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

test('canonical shared-content catalog passes all schema and referential checks', () => {
  const result = validateSharedContent();
  assert.equal(result.ok, true, `Validation errors: ${result.errors.join('; ')}`);
  assert.equal(result.summary.contentVersion, '1.0.0');
  assert.equal(result.summary.learnLessons, 18);
  assert.equal(result.summary.playLevels, 18);
  assert.equal(result.summary.badges, 35);
  assert.equal(result.summary.ranks, 10);
});

test('validator rejects duplicate IDs, invalid card/game kinds, bad badge refs, and version mismatches', () => {
  const dupLearn = withTempSharedContent((root) => {
    const p = path.join(root, 'learn/lessons.json');
    const doc = JSON.parse(fs.readFileSync(p, 'utf8'));
    doc.lessons[1].id = doc.lessons[0].id;
    doc.lessons[1].cards[0] = { kind: 'alien_card', text: 'bad' };
    fs.writeFileSync(p, JSON.stringify(doc));
  });
  assert.equal(dupLearn.ok, false);
  assert.ok(dupLearn.errors.some((e) => e.includes('Duplicate Learn id')));
  assert.ok(dupLearn.errors.some((e) => e.includes('invalid kind')));

  const badPlay = withTempSharedContent((root) => {
    const p = path.join(root, 'play/levels.json');
    const doc = JSON.parse(fs.readFileSync(p, 'utf8'));
    doc.contentVersion = '9.9.9';
    doc.levels[0].difficulty = 99;
    doc.levels[0].game.kind = 'unknown_mechanic';
    doc.levels[0].badge = 'Nonexistent Badge';
    fs.writeFileSync(p, JSON.stringify(doc));
  });
  assert.equal(badPlay.ok, false);
  assert.ok(badPlay.errors.some((e) => e.includes('contentVersion')));
  assert.ok(badPlay.errors.some((e) => e.includes('invalid difficulty')));
  assert.ok(badPlay.errors.some((e) => e.includes('invalid game.kind')));
  assert.ok(badPlay.errors.some((e) => e.includes('missing badge reference')));
});

test('packaged Android assets match canonical shared-content files with zero drift', () => {
  const syncStatus = checkAndroidAssetsSync();
  assert.equal(syncStatus.inSync, true, `Asset drifts: ${syncStatus.drifts.join('; ')}`);
  assert.equal(syncStatus.checkedFiles, 5);
});
