#!/usr/bin/env node
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const SHARED_ROOT = path.resolve(__dirname, '..');
const REPO_ROOT = path.resolve(SHARED_ROOT, '..');
const ANDROID_ASSETS_DIR = path.join(REPO_ROOT, 'future-you-android', 'app', 'src', 'main', 'assets', 'shared-content');

const ASSET_FILES = [
  'version.json',
  'learn/lessons.json',
  'learn/course-blocks.json',
  'play/levels.json',
  'scoring/play-scoring.json',
  'scoring/progression.json',
];

function sha256Normalized(filePath) {
  const content = fs.readFileSync(filePath, 'utf8').replace(/\r\n/g, '\n');
  return crypto.createHash('sha256').update(content, 'utf8').digest('hex');
}

export function checkAndroidAssetsSync() {
  const drifts = [];
  for (const rel of ASSET_FILES) {
    const src = path.join(SHARED_ROOT, rel);
    const dst = path.join(ANDROID_ASSETS_DIR, rel);
    if (!fs.existsSync(src)) {
      drifts.push(`Missing canonical file: shared-content/${rel}`);
      continue;
    }
    if (!fs.existsSync(dst)) {
      drifts.push(`Missing Android asset: assets/shared-content/${rel}`);
      continue;
    }
    if (sha256Normalized(src) !== sha256Normalized(dst)) {
      drifts.push(`Drift detected in assets/shared-content/${rel}`);
    }
  }
  return { inSync: drifts.length === 0, drifts, checkedFiles: ASSET_FILES.length };
}

export function syncAndroidAssets() {
  const copied = [];
  for (const rel of ASSET_FILES) {
    const src = path.join(SHARED_ROOT, rel);
    const dst = path.join(ANDROID_ASSETS_DIR, rel);
    fs.mkdirSync(path.dirname(dst), { recursive: true });
    const normalized = fs.readFileSync(src, 'utf8').replace(/\r\n/g, '\n');
    fs.writeFileSync(dst, normalized, 'utf8');
    copied.push(rel);
  }
  return copied;
}

if (process.argv[1] && path.resolve(process.argv[1]) === path.resolve(__filename)) {
  const isCheck = process.argv.includes('--check');
  if (isCheck) {
    const result = checkAndroidAssetsSync();
    if (!result.inSync) {
      console.error('Android shared-content asset sync check FAILED:');
      for (const d of result.drifts) console.error(' -', d);
      console.error('Run `node shared-content/scripts/sync-android-assets.mjs` to resync.');
      process.exit(1);
    }
    console.log(`Android shared-content assets are in sync (${result.checkedFiles} files verified).`);
  } else {
    const copied = syncAndroidAssets();
    console.log(`Synchronized ${copied.length} shared-content assets to Android:`, copied.join(', '));
  }
}
