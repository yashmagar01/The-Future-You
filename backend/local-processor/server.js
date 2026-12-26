const crypto = require('crypto');
const express = require('express');
const { createClient } = require('@supabase/supabase-js');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn } = require('child_process');
const { StringDecoder } = require('string_decoder');
// const fetch = require('node-fetch'); // Native fetch is available in Node 18+
const cors = require('cors');
const multer = require('multer');
const { SCORE_WEIGHTS, computeScores } = require('./scoring');
const { computeCanonicalLeaderboardXp, validatePlayScorePayload } = require('./playValidation');
const {
  DEFAULT_MAX_UPLOAD_BYTES,
  DEFAULT_MAX_DURATION_SECONDS,
  validateUploadMetadata,
  validateUuid,
  verifyStorageOwnershipPath,
  validateHeaderBytes,
  validateFileHeader,
  deriveProcessingState,
} = require('./uploadValidation');
const playScoringConfig = require('../../shared-content/scoring/play-scoring.json');

// Always read this service's own .env, regardless of the directory it is started from.
require('dotenv').config({ path: path.join(__dirname, '.env') });

// Optional AI dependency: a missing package must not stop the base server from starting.
let GoogleGenerativeAI = null;
try {
  ({ GoogleGenerativeAI } = require('@google/generative-ai'));
} catch (err) {
  console.warn('@google/generative-ai unavailable; /api/chat will use the local fallback:', err.message);
}

// Initialize Gemini client if API key is provided
const geminiApiKey = process.env.GEMINI_API_KEY || process.env.VITE_GEMINI_API_KEY;
const genAI = geminiApiKey && GoogleGenerativeAI ? new GoogleGenerativeAI(geminiApiKey) : null;
// Circuit breaker: skip dead Gemini calls temporarily when key/quota is rejected.
let geminiDisabledUntil = 0;
const GEMINI_BACKOFF_MS = 10 * 60 * 1000;
function geminiAvailable() {
  return !!genAI && Date.now() >= geminiDisabledUntil;
}
if (genAI) {
  console.log("Google Gemini AI Companion initialized.");
} else {
  console.warn("GEMINI_API_KEY not configured. Falling back to local context companion coach.");
}

// Singleton for Transformers.js pipeline (Emotion classifier)
let emotionPipeline;
async function getEmotionModel() {
  if (!emotionPipeline) {
    try {
      console.log("Loading Emotion Model (MicahB/emotion_text_classifier)...");
      const { pipeline } = await import('@xenova/transformers');
      // MicahB model - explicitly converted for transformers.js (ONNX verified)
      // Detects: joy, sadness, anger, fear, surprise, disgust, neutral
      emotionPipeline = await pipeline('text-classification', 'MicahB/emotion_text_classifier');
      console.log("Emotion Model Loaded.");
    } catch (err) {
      throw new Error(`Emotion model unavailable (@xenova/transformers): ${err.message}`);
    }
  }
  return emotionPipeline;
}

const app = express();
const port = Number(process.env.PORT) || 3001;
const host = process.env.HOST || '0.0.0.0';
const enableQueue = String(process.env.ENABLE_QUEUE || '').toLowerCase() === 'true';
const isProduction = process.env.NODE_ENV === 'production';
const rawCorsOrigins = (process.env.CORS_ORIGINS || '')
  .split(',')
  .map(origin => origin.trim())
  .filter(Boolean);
const corsOrigins = isProduction
  ? rawCorsOrigins.filter(origin => origin !== '*')
  : rawCorsOrigins;
if (isProduction && rawCorsOrigins.includes('*')) {
  console.warn('[CORS WARNING] Wildcard CORS_ORIGINS=* is ignored in production.');
}

// Middleware
if (corsOrigins.length > 0) {
  app.use(cors({
    origin: (origin, callback) => {
      // Allow non-browser clients without an Origin header (mobile apps, curl, server-to-server)
      if (!origin || corsOrigins.includes(origin)) {
        return callback(null, true);
      }
      return callback(null, false);
    },
  }));
} else if (isProduction) {
  console.warn('[CORS WARNING] CORS_ORIGINS is unset in production; cross-origin browser requests are disabled.');
  app.use(cors({ origin: false }));
} else {
  app.use(cors());
}
app.use(express.json());

// Supabase configuration
const supabaseUrl = process.env.SUPABASE_URL || process.env.VITE_SUPABASE_URL;
const supabaseServiceKey = process.env.SUPABASE_SERVICE_ROLE_KEY;

if (!supabaseUrl || !supabaseServiceKey) {
  console.error('Error: SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY must be set in .env');
  process.exit(1);
}

// let (not const) so tests can inject a mock client without real credentials.
let supabase = createClient(supabaseUrl, supabaseServiceKey);

// Verifies the Supabase access token and attaches the verified user to req.user.
// Service-role queries bypass RLS, so every route below must still filter by req.user.id.
// Cache stores SHA-256 digests (never raw JWTs), clamps expiry to JWT `exp`, defaults to 15s,
// and is bypassed on sensitive score/reward/DELETE routes so revocation applies immediately.
const authCache = new Map(); // sha256(token) -> { user, expiresAt }
const MAX_AUTH_CACHE_TTL_MS = 60 * 1000;
const parsedAuthTtl = Number(process.env.AUTH_CACHE_TTL_MS);
let authCacheTtlMs = Number.isFinite(parsedAuthTtl)
  ? Math.max(0, Math.min(MAX_AUTH_CACHE_TTL_MS, Math.trunc(parsedAuthTtl)))
  : 15 * 1000;

function hashAuthToken(token) {
  return crypto.createHash('sha256').update(token).digest('hex');
}

function decodeJwtExpMs(token) {
  const parts = String(token).split('.');
  if (parts.length !== 3) return null;
  try {
    const payload = JSON.parse(Buffer.from(parts[1], 'base64url').toString('utf8'));
    return typeof payload?.exp === 'number' && Number.isFinite(payload.exp)
      ? payload.exp * 1000
      : null;
  } catch {
    return null;
  }
}

function shouldBypassAuthCache(req) {
  const p = String(req.path || req.originalUrl || '');
  if (req.method === 'DELETE') return true;
  return p === '/play/score' || p === '/play/rewards/summary'
    || p === '/api/play/score' || p === '/api/play/rewards/summary';
}

async function requireAuth(req, res, next) {
  const header = req.headers.authorization || '';
  const token = header.startsWith('Bearer ') ? header.slice(7).trim() : '';

  if (!token) {
    return res.status(401).json({ error: 'Authentication required' });
  }

  const now = Date.now();
  const jwtExpMs = decodeJwtExpMs(token);
  const cacheKey = hashAuthToken(token);

  if (jwtExpMs !== null && jwtExpMs <= now) {
    authCache.delete(cacheKey);
    return res.status(401).json({ error: 'Invalid or expired token' });
  }

  const bypassCache = authCacheTtlMs <= 0 || shouldBypassAuthCache(req);
  if (!bypassCache) {
    const cached = authCache.get(cacheKey);
    if (cached && cached.expiresAt > now) {
      req.user = cached.user;
      return next();
    }
    if (cached) authCache.delete(cacheKey);
  }

  try {
    const { data, error } = await supabase.auth.getUser(token);
    if (error || !data || !data.user) {
      authCache.delete(cacheKey);
      return res.status(401).json({ error: 'Invalid or expired token' });
    }
    if (authCacheTtlMs > 0) {
      const expiresAt = jwtExpMs !== null
        ? Math.min(Date.now() + authCacheTtlMs, jwtExpMs)
        : Date.now() + authCacheTtlMs;
      if (expiresAt > Date.now()) {
        authCache.set(cacheKey, { user: data.user, expiresAt });
      }
      if (authCache.size > 500) {
        const pruneNow = Date.now();
        for (const [key, value] of authCache) {
          if (value.expiresAt <= pruneNow) authCache.delete(key);
        }
      }
    }
    req.user = data.user;
    next();
  } catch (err) {
    console.error('[AUTH ERROR]:', err);
    authCache.delete(cacheKey);
    res.status(401).json({ error: 'Invalid or expired token' });
  }
}

// Returns the verified user id, or null after rejecting a conflicting client-supplied id.
function resolveUserId(req, res, suppliedUserId) {
  if (suppliedUserId && suppliedUserId !== req.user.id) {
    res.status(403).json({ error: 'userId does not match the authenticated user' });
    return null;
  }
  return req.user.id;
}

app.use('/api', requireAuth);

// Runtime directories: relative values resolve from this file, absolute values are used as-is.
function resolveRuntimeDir(value, fallback) {
  if (!value) return path.join(__dirname, fallback);
  return path.isAbsolute(value) ? value : path.join(__dirname, value);
}
const tmpDir = resolveRuntimeDir(process.env.TMP_DIR, 'tmp');
const uploadsDir = resolveRuntimeDir(process.env.UPLOADS_DIR, 'uploads');
const dataDir = resolveRuntimeDir(process.env.DATA_DIR, 'data');
for (const dir of [tmpDir, uploadsDir, dataDir]) {
  if (!fs.existsSync(dir)) {
    fs.mkdirSync(dir, { recursive: true });
  }
}

// External process configuration (Python/FFmpeg are only needed by the background queue).
function resolveDefaultPythonCommand() {
  if (process.env.PYTHON_BIN) return process.env.PYTHON_BIN;
  const venvCandidate = process.platform === 'win32'
    ? path.join(__dirname, '..', 'ai_engine', 'venv', 'Scripts', 'python.exe')
    : path.join(__dirname, '..', 'ai_engine', 'venv', 'bin', 'python');
  if (fs.existsSync(venvCandidate)) return venvCandidate;
  return process.platform === 'win32' ? 'python' : 'python3';
}
const pythonCommand = resolveDefaultPythonCommand();
const pythonTimeoutMs = Number(process.env.PYTHON_TIMEOUT_MS) || 15 * 60 * 1000;
const activeChildren = new Set();

function spawnPython(args) {
  const child = spawn(pythonCommand, args, { cwd: __dirname });
  activeChildren.add(child);
  child.on('exit', () => activeChildren.delete(child));
  child.on('error', (err) => console.error(`Failed to start ${pythonCommand}: ${err.message}`));

  const timer = setTimeout(() => {
    console.warn(`Python process exceeded ${pythonTimeoutMs}ms; terminating.`);
    child.kill('SIGTERM');
    setTimeout(() => child.kill('SIGKILL'), 5000).unref();
  }, pythonTimeoutMs);
  timer.unref();
  child.on('exit', () => clearTimeout(timer));

  return child;
}

// Health check endpoint
app.get('/', (req, res) => {
  res.send('Local Processor is running!');
});

// ==========================================
// BACKGROUND WORKER LOGIC
// ==========================================

async function renewLease(recordingId) {
  const leaseUntilIso = new Date(Date.now() + workerLeaseMs).toISOString();
  const { data, error } = await supabase
    .from('recordings')
    .update({
      processing_lease_until: leaseUntilIso,
      updated_at: new Date().toISOString(),
    })
    .eq('id', recordingId)
    .eq('processing_worker_id', workerId)
    .eq('status', 'processing')
    .select('id')
    .maybeSingle();

  if (error) {
    console.error(`[${workerId}] Lease renewal failed for ${recordingId}:`, error.message);
    return false;
  }
  return Boolean(data);
}

async function verifyWorkerOwnership(recordingId) {
  const { data, error } = await supabase
    .from('recordings')
    .select('id, status, processing_worker_id')
    .eq('id', recordingId)
    .eq('processing_worker_id', workerId)
    .eq('status', 'processing')
    .maybeSingle();

  if (error) {
    console.error(`[${workerId}] Ownership verification failed for ${recordingId}:`, error.message);
    return false;
  }
  return Boolean(data);
}

const EMOTION_WEIGHTS = {
  joy: 1.0,
  love: 0.9,
  optimism: 0.8,
  trust: 0.7,
  anticipation: 0.6,
  neutral: 0.5,
  surprise: 0.5,
  sadness: 0.3,
  fear: 0.25,
  pessimism: 0.2,
  disgust: 0.15,
  anger: 0.1,
};

const MAX_STDOUT_BYTES = 10 * 1024 * 1024; // 10 MiB cap for worker JSON stdout

function chunkTranscript(text, maxChars = 1500) {
  const clean = String(text || '').trim();
  if (!clean) return [];
  if (clean.length <= maxChars) return [clean];
  const chunks = [];
  let offset = 0;
  while (offset < clean.length) {
    let end = Math.min(clean.length, offset + maxChars);
    if (end < clean.length) {
      const lastSpace = clean.lastIndexOf(' ', end);
      if (lastSpace > offset + Math.floor(maxChars * 0.5)) {
        end = lastSpace;
      }
    }
    const piece = clean.slice(offset, end).trim();
    if (piece) chunks.push(piece);
    offset = end;
  }
  return chunks;
}

async function analyzeTextSentiment(transcript, classifierOverride = null) {
  const chunks = chunkTranscript(transcript, 1500);
  if (chunks.length === 0) {
    return {
      toneScore: null,
      sentimentLabel: 'Unavailable',
      detectedEmotions: [],
      source: 'text_sentiment',
      modality: 'text',
      chunkCount: 0,
    };
  }

  const emotionClassifier = classifierOverride || (await getEmotionModel());
  const labelTotals = new Map();
  let totalChars = 0;

  for (const chunk of chunks) {
    const rawOutput = await emotionClassifier(chunk, { topk: null });
    const items = Array.isArray(rawOutput?.[0]) ? rawOutput[0] : rawOutput;
    if (!Array.isArray(items) || items.length === 0) continue;

    const weight = chunk.length;
    totalChars += weight;
    for (const entry of items) {
      if (!entry || typeof entry.label !== 'string' || !Number.isFinite(Number(entry.score))) {
        continue;
      }
      const label = entry.label.toLowerCase();
      labelTotals.set(label, (labelTotals.get(label) || 0) + Number(entry.score) * weight);
    }
  }

  if (totalChars <= 0 || labelTotals.size === 0) {
    return {
      toneScore: null,
      sentimentLabel: 'Unavailable',
      detectedEmotions: [],
      source: 'text_sentiment',
      modality: 'text',
      chunkCount: chunks.length,
    };
  }

  const averaged = Array.from(labelTotals.entries())
    .map(([label, sum]) => ({ label, score: sum / totalChars }))
    .sort((a, b) => b.score - a.score);

  let weightedSum = 0;
  let totalWeight = 0;
  const detectedEmotions = [];

  for (const emotion of averaged) {
    const emotionWeight = EMOTION_WEIGHTS[emotion.label] ?? 0.5;
    weightedSum += emotion.score * emotionWeight;
    totalWeight += emotion.score;
    if (emotion.score > 0.1) {
      detectedEmotions.push({
        label: emotion.label,
        confidence: Math.round(emotion.score * 100),
      });
    }
  }

  // Symmetric [0..100] mapping across weighted emotion polarities (text sentiment, not vocal tone).
  const toneScore = totalWeight > 0
    ? Math.max(0, Math.min(100, Math.round((weightedSum / totalWeight) * 100)))
    : null;
  const dominant = averaged[0];
  const sentimentLabel = dominant
    ? dominant.label.charAt(0).toUpperCase() + dominant.label.slice(1)
    : 'Unavailable';

  return {
    toneScore,
    sentimentLabel,
    detectedEmotions,
    source: 'text_sentiment',
    modality: 'text',
    chunkCount: chunks.length,
  };
}

function parseLastJsonObject(rawOutput) {
  const text = String(rawOutput || '').trim();
  if (!text) {
    throw new Error('Empty JSON output from worker');
  }
  try {
    const parsed = JSON.parse(text);
    if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
      return parsed;
    }
  } catch {
    // Fall through to scan from the bottom for noisy C++/MediaPipe/TF stdout lines
  }
  const lines = text.split(/\r?\n/);
  for (let i = lines.length - 1; i >= 0; i--) {
    const line = lines[i].trim();
    if (!line.startsWith('{') || !line.endsWith('}')) continue;
    try {
      const parsed = JSON.parse(line);
      if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
        return parsed;
      }
    } catch {
      // Keep scanning upward
    }
  }
  throw new Error('No valid JSON object found in worker output');
}

function unlinkIfExists(filePath) {
  if (!filePath) return;
  try {
    if (fs.existsSync(filePath)) fs.unlinkSync(filePath);
  } catch {}
}

function isPathInsideDir(candidatePath, baseDir) {
  if (!candidatePath || !baseDir) return false;
  const resolvedCandidate = path.resolve(candidatePath);
  const resolvedBase = path.resolve(baseDir);
  return resolvedCandidate.startsWith(resolvedBase + path.sep);
}

async function completeRecordingWithOwnership(recordingId, feedbackData, analysisVersion = '3.0') {
  if (typeof supabase.rpc === 'function') {
    const rpcRes = await supabase.rpc('complete_recording_analysis', {
      p_recording_id: recordingId,
      p_worker_id: workerId,
      p_feedback: feedbackData,
      p_analysis_version: analysisVersion,
    });
    if (!rpcRes.error) {
      const committed = Boolean(Array.isArray(rpcRes.data) ? rpcRes.data[0] : rpcRes.data);
      if (!committed) {
        console.warn(`[${workerId}] Atomic completion RPC aborted: lease lost for ${recordingId}.`);
      }
      return { completed: committed, stale: !committed };
    }
    if (!isMissingRpcError(rpcRes.error, 'complete_recording_analysis')) {
      throw new Error(`Atomic recording completion RPC failed: ${rpcRes.error.message}`);
    }
  }

  const stillOwned = await verifyWorkerOwnership(recordingId);
  if (!stillOwned) {
    console.warn(`[${workerId}] Stale worker aborted completion write for ${recordingId}.`);
    return { completed: false, stale: true };
  }

  const { error: upsertError } = await supabase
    .from('feedback')
    .upsert(feedbackData, { onConflict: 'recording_id' });
  if (upsertError) {
    throw new Error(`Supabase feedback upsert failed: ${upsertError.message}`);
  }

  let updatePayload = {
    status: 'completed',
    processing_worker_id: null,
    processing_lease_until: null,
    failure_code: null,
    analysis_version: analysisVersion,
    updated_at: new Date().toISOString(),
  };

  let statusResult = null;
  for (let attempt = 0; attempt < 3; attempt++) {
    statusResult = await supabase
      .from('recordings')
      .update(updatePayload)
      .eq('id', recordingId)
      .eq('processing_worker_id', workerId)
      .eq('status', 'processing')
      .select('id')
      .maybeSingle();

    if (!statusResult.error) break;
    let stripped = false;
    const nextPayload = { ...updatePayload };
    for (const optionalCol of ['failure_code', 'analysis_version']) {
      if (optionalCol in nextPayload && isMissingColumnError(statusResult.error, optionalCol)) {
        delete nextPayload[optionalCol];
        stripped = true;
      }
    }
    if (!stripped) break;
    updatePayload = nextPayload;
  }

  if (statusResult.error) {
    throw new Error(`Failed to mark recording completed: ${statusResult.error.message}`);
  }
  if (!statusResult.data) {
    console.warn(`[${workerId}] Lost ownership before completion status update for ${recordingId}.`);
    return { completed: false, stale: true };
  }
  return { completed: true, stale: false };
}

async function finalizeRecordingFailure(recordingId, failureReason = null, failureCode = null) {
  const cleanReason =
    typeof failureReason === 'string' && failureReason.trim()
      ? failureReason.trim().slice(0, 300)
      : null;
  const cleanCode =
    typeof failureCode === 'string' && failureCode.trim()
      ? failureCode.trim().toUpperCase().slice(0, 64)
      : null;
  let updatePayload = {
    status: 'failed',
    processing_worker_id: null,
    processing_lease_until: null,
    updated_at: new Date().toISOString(),
    ...(cleanCode ? { failure_code: cleanCode } : {}),
  };

  if (cleanReason || cleanCode) {
    const { data: current, error: readError } = await supabase
      .from('recordings')
      .select('metadata')
      .eq('id', recordingId)
      .eq('processing_worker_id', workerId)
      .eq('status', 'processing')
      .maybeSingle();

    if (!readError) {
      if (!current) {
        return;
      }
      const existingMeta =
        current.metadata && typeof current.metadata === 'object' ? current.metadata : {};
      updatePayload.metadata = {
        ...existingMeta,
        ...(cleanReason ? { failure_reason: cleanReason } : {}),
        ...(cleanCode ? { failure_code: cleanCode } : {}),
      };
    }
  }

  let res = await supabase
    .from('recordings')
    .update(updatePayload)
    .eq('id', recordingId)
    .eq('processing_worker_id', workerId)
    .eq('status', 'processing');

  if (res.error && 'failure_code' in updatePayload && isMissingColumnError(res.error, 'failure_code')) {
    const nextPayload = { ...updatePayload };
    delete nextPayload.failure_code;
    res = await supabase
      .from('recordings')
      .update(nextPayload)
      .eq('id', recordingId)
      .eq('processing_worker_id', workerId)
      .eq('status', 'processing');
  }

  if (res.error) {
    console.error(`[${workerId}] Failed to mark ${recordingId} failed:`, res.error.message);
  }
}

async function processRecording(recording_id, video_path, ownerUserId = null, options = {}) {
  console.log(`Starting processing for recording: ${recording_id}`);
  const heartbeatIntervalMs = Math.max(5000, Math.floor(workerLeaseMs / 3));
  let leaseLost = false;
  let activeChildProcess = null;
  const heartbeatTimer = setInterval(async () => {
    const ok = await renewLease(recording_id);
    if (!ok) {
      const stillOwned = await verifyWorkerOwnership(recording_id);
      if (!stillOwned) {
        leaseLost = true;
        console.warn(`[${workerId}] Lost lease for recording ${recording_id} during processing.`);
        if (activeChildProcess && !activeChildProcess.killed) {
          try { activeChildProcess.kill('SIGTERM'); } catch {}
        }
      }
    }
  }, heartbeatIntervalMs);
  if (typeof heartbeatTimer.unref === 'function') heartbeatTimer.unref();

  let localVideoPath = null;
  let extractedWavPath = null;
  let reportedWavPath = null;
  let transcriptPath = null;
  try {
    // 1. Validate storage path ownership and download media preserving source extension
    const rawPath = typeof video_path === 'string' ? video_path : '';
    const storagePath = normalizeStorageObjectPath(rawPath);
    if (
      !storagePath ||
      rawPath.includes('\\') ||
      rawPath.includes('..') ||
      (ownerUserId && !verifyStorageOwnershipPath(storagePath, ownerUserId)) ||
      (!ownerUserId && (storagePath.includes('..') || storagePath.includes('\\')))
    ) {
      console.warn(`[${workerId}] Rejecting invalid storage path for recording ${recording_id}.`);
      await finalizeRecordingFailure(recording_id, 'Invalid storage object path.', 'INVALID_STORAGE_PATH');
      return;
    }

    const rawExt = path.extname(storagePath.split('?')[0] || '').toLowerCase();
    const safeExt = /^\.[a-z0-9]{2,5}$/.test(rawExt) ? rawExt : '.mp4';

    const { data: signedUrlData, error: signedUrlError } = await supabase
      .storage
      .from('recordings')
      .createSignedUrl(storagePath, 60);

    if (signedUrlError || !signedUrlData?.signedUrl) {
      await finalizeRecordingFailure(
        recording_id,
        `Failed to create signed URL: ${signedUrlError?.message || 'missing URL'}`,
        'STORAGE_UNAVAILABLE'
      );
      return;
    }

    localVideoPath = path.join(tmpDir, `${recording_id}${safeExt}`);

    const response = await fetch(signedUrlData.signedUrl);
    if (!response.ok || !response.body) {
      await finalizeRecordingFailure(
        recording_id,
        `Failed to download media: ${response.statusText || response.status}`,
        'DOWNLOAD_FAILED'
      );
      return;
    }

    const fileStream = fs.createWriteStream(localVideoPath);
    const { Readable } = require('stream');
    // @ts-ignore
    const nodeStream = Readable.fromWeb(response.body);

    await new Promise((resolve, reject) => {
      const fail = (err) => {
        fileStream.destroy();
        reject(err);
      };
      nodeStream.on('error', fail);
      fileStream.on('error', fail);
      fileStream.on('finish', resolve);
      nodeStream.pipe(fileStream);
    });

    // 2. Spawn Whisper Python worker (preserve extracted WAV when ai_engine/main.py exists)
    const aiEngineScript = path.join(__dirname, '..', 'ai_engine', 'main.py');
    const hasAiEngine = fs.existsSync(aiEngineScript);
    const workerArgs = [path.join(__dirname, 'worker_whisper.py'), localVideoPath, String(recording_id)];
    if (hasAiEngine) {
      extractedWavPath = path.join(tmpDir, `${recording_id}_extracted.wav`);
      workerArgs.push('--keep-wav', extractedWavPath);
    }

    console.log(`Spawning Python worker for recording ${recording_id}...`);
    const pythonProcess = spawnPython(workerArgs);
    activeChildProcess = pythonProcess;

    const stdoutDecoder = new StringDecoder('utf8');
    const stderrDecoder = new StringDecoder('utf8');
    let pythonData = '';
    let pythonStdoutBytes = 0;
    let stdoutOverflow = false;
    let pythonError = '';

    pythonProcess.stdout.on('data', (chunk) => {
      const buf = Buffer.isBuffer(chunk) ? chunk : Buffer.from(chunk);
      pythonStdoutBytes += buf.length;
      if (pythonStdoutBytes > MAX_STDOUT_BYTES) {
        stdoutOverflow = true;
        try { pythonProcess.kill('SIGTERM'); } catch {}
        return;
      }
      pythonData += stdoutDecoder.write(buf);
    });

    pythonProcess.stderr.on('data', (chunk) => {
      const buf = Buffer.isBuffer(chunk) ? chunk : Buffer.from(chunk);
      const text = stderrDecoder.write(buf);
      if (pythonError.length < 32 * 1024) {
        pythonError += text;
      }
      console.error(`[Worker ${recording_id}] ${text.trim()}`);
    });

    await new Promise((resolve, reject) => {
      let settled = false;
      const done = (fn, arg) => {
        if (settled) return;
        settled = true;
        fn(arg);
      };

      pythonProcess.on('error', async (spawnErr) => {
        await finalizeRecordingFailure(recording_id, `Failed to spawn analysis worker: ${spawnErr.message}`, 'PROCESS_ERROR');
        done(reject, spawnErr);
      });

      pythonProcess.on('close', async (code) => {
        pythonData += stdoutDecoder.end();
        pythonError += stderrDecoder.end();
        console.log(`Python worker for ${recording_id} exited with code ${code} (${pythonStdoutBytes} stdout bytes)`);

        if (stdoutOverflow) {
          await finalizeRecordingFailure(recording_id, 'Analysis worker output exceeded safety limit.', 'PROCESS_ERROR');
          done(reject, new Error('Worker stdout exceeded 10 MiB limit'));
          return;
        }

        if (code === 0) {
          try {
            const results = parseLastJsonObject(pythonData);
            if (typeof results.extracted_wav_path === 'string' && isPathInsideDir(results.extracted_wav_path, tmpDir)) {
              reportedWavPath = results.extracted_wav_path;
            }
            console.log(`Analysis results parsed successfully for ${recording_id}.`);

            // Text Sentiment Analysis (explicitly labeled as text_sentiment, never vocal tone)
            let toneScore = null;
            let sentimentLabel = 'Unavailable';
            let detectedEmotions = [];

            try {
              const sentiment = await analyzeTextSentiment(results.transcript);
              toneScore = sentiment.toneScore;
              sentimentLabel = sentiment.sentimentLabel;
              detectedEmotions = sentiment.detectedEmotions;
              if (detectedEmotions.length > 0) {
                console.log(
                  `Detected text_sentiment for ${recording_id}: ${detectedEmotions.map(e => `${e.label}(${e.confidence}%)`).join(', ')}`
                );
              }
            } catch (sentimentError) {
              console.error('Text Sentiment Analysis Failed:', sentimentError.message);
            }

            // ==========================================
            // PHASE 2: ADVANCED AI ENGINE
            // ==========================================
            let advancedMetrics = null;
            if (!leaseLost && hasAiEngine) {
              transcriptPath = path.join(tmpDir, `${recording_id}_transcript.txt`);
              try {
                console.log(`Starting Phase 2 Advanced Analysis for ${recording_id}...`);
                fs.writeFileSync(transcriptPath, results.transcript || '');

                const advancedArgs = [
                  aiEngineScript,
                  '--video', localVideoPath,
                  '--transcript-file', transcriptPath,
                ];
                if (toneScore != null) {
                  advancedArgs.push('--sentiment', String(toneScore));
                }

                const wavCandidate = (reportedWavPath && fs.existsSync(reportedWavPath))
                  ? reportedWavPath
                  : (extractedWavPath && fs.existsSync(extractedWavPath) ? extractedWavPath : null);
                if (wavCandidate) {
                  advancedArgs.push('--audio-wav', wavCandidate);
                }

                const promptText = typeof options?.prompt === 'string' ? options.prompt.trim().slice(0, 500) : '';
                if (promptText) {
                  advancedArgs.push('--prompt', promptText);
                }

                const advancedProcess = spawnPython(advancedArgs);
                activeChildProcess = advancedProcess;

                const advStdoutDecoder = new StringDecoder('utf8');
                const advStderrDecoder = new StringDecoder('utf8');
                let advancedData = '';
                let advBytes = 0;
                let advOverflow = false;
                let advancedError = '';

                advancedProcess.stdout.on('data', (chunk) => {
                  const buf = Buffer.isBuffer(chunk) ? chunk : Buffer.from(chunk);
                  advBytes += buf.length;
                  if (advBytes > MAX_STDOUT_BYTES) {
                    advOverflow = true;
                    try { advancedProcess.kill('SIGTERM'); } catch {}
                    return;
                  }
                  advancedData += advStdoutDecoder.write(buf);
                });

                advancedProcess.stderr.on('data', (chunk) => {
                  const buf = Buffer.isBuffer(chunk) ? chunk : Buffer.from(chunk);
                  const msg = advStderrDecoder.write(buf);
                  if (advancedError.length < 32 * 1024) {
                    advancedError += msg;
                  }
                  console.error(`[Advanced AI ${recording_id}] ${msg.trim()}`);
                });

                await new Promise((resolveAdv) => {
                  let advSettled = false;
                  const finishAdv = () => {
                    if (advSettled) return;
                    advSettled = true;
                    resolveAdv();
                  };
                  advancedProcess.on('error', (advSpawnErr) => {
                    console.error(`Failed to start Advanced AI for ${recording_id}:`, advSpawnErr.message);
                    finishAdv();
                  });
                  advancedProcess.on('close', (advCode) => {
                    advancedData += advStdoutDecoder.end();
                    advancedError += advStderrDecoder.end();
                    if (advCode === 0 && !advOverflow && advancedData) {
                      try {
                        advancedMetrics = parseLastJsonObject(advancedData);
                        console.log(`Advanced AI Analysis Complete for ${recording_id} (${advBytes} stdout bytes).`);
                      } catch (e) {
                        console.error('Failed to parse Advanced AI output:', e.message);
                      }
                    } else {
                      console.error(`Advanced AI failed for ${recording_id} (code=${advCode}, overflow=${advOverflow}):`, advancedError.slice(0, 500));
                    }
                    finishAdv();
                  });
                });
              } catch (advError) {
                console.error('Advanced AI Pipeline Error:', advError.message);
              } finally {
                unlinkIfExists(transcriptPath);
                transcriptPath = null;
              }
            }

            // Compute canonical overall & sub-scores AFTER Phase 2 completes
            const scored = computeScores(results, {
              toneScore,
              advancedMetrics,
            });
            const analysisVersion = scored.analysisVersion || '4.0';

            const feedbackData = {
              recording_id: recording_id,
              overall_score: scored.overallScore,
              clarity_score: scored.clarityScore,
              pace_score: scored.pacingScore,
              tone_score: scored.toneScore,
              confidence_score: scored.confidenceScore,
              energy_score: scored.energyScore,
              structure_score: scored.structureScore,
              advanced_metrics: advancedMetrics,
              filler_words_count: results.filler_count || 0,
              stutter_count: results.stutter_count || 0,
              strengths: scored.strengths,
              improvements: scored.improvements,
              key_insights: {
                clarity: {
                  score: scored.clarityScore,
                  wpm: scored.wpm,
                  filler_word_count: results.filler_count || 0,
                  filler_words_detected: results.filler_words_detected || [],
                },
                pacing: {
                  score: scored.pacingScore,
                  available: scored.paceVarianceAvailable,
                  reliable_bucket_count: results.reliable_wpm_bucket_count ?? null,
                  wpm_std_dev: results.wpm_std_dev ?? null,
                  feedback: !scored.paceVarianceAvailable
                    ? 'Insufficient observations'
                    : scored.pacingScore == null
                    ? 'Unavailable'
                    : (scored.wpm < 120 ? 'Too slow' : (scored.wpm > 160 ? 'Too fast' : 'Perfect')),
                  words_per_minute: scored.wpm,
                  consistency_penalty: scored.consistencyPenalty != null ? Math.round(scored.consistencyPenalty) : null,
                },
                sentiment: {
                  score: sentimentLabel,
                  source: 'text_sentiment',
                  modality: 'text',
                  confidence_level: detectedEmotions[0] ? `${detectedEmotions[0].confidence}%` : 'Unavailable',
                  structure_score: scored.structureScore,
                  experimental_coherence_score: scored.experimentalCoherenceScore ?? null,
                  emotions: detectedEmotions,
                },
                posture: {
                  score: scored.confidenceScore,
                  available: scored.postureAvailable,
                  issues_detected: [],
                  details: scored.postureAvailable
                    ? {
                        alignment_score: scored.alignmentScore != null ? Math.round(scored.alignmentScore) : null,
                        centering_score: scored.centeringScore != null ? Math.round(scored.centeringScore) : null,
                        visibility_score: scored.visibilityRatio != null ? Math.round(scored.visibilityRatio * 100) : null,
                        posture_ratio: results.average_posture_ratio ?? null,
                      }
                    : null,
                },
                scoring_model: {
                  version: analysisVersion,
                  weights: SCORE_WEIGHTS,
                  phase2_integrated: scored.phase2Integrated,
                  pace_variance_available: scored.paceVarianceAvailable,
                  structure_validated: false,
                },
                analysis_version: analysisVersion,
                audio_available: scored.audioAvailable ?? results.audio_available ?? null,
                audio_signal_quality: scored.audioSignalQuality ?? null,
                audio_signal_diagnostics: scored.audioSignalDiagnostics ?? null,
                evidence_coverage: scored.evidenceCoverage ?? null,
                pillar_contributions: scored.pillarContributions ?? null,
                extraction_diagnostics: advancedMetrics?.extraction_diagnostics ?? null,
                media_info: results.media_info ?? null,
                metrics: scored.metrics ?? null,
                units: scored.units ?? null,
                unavailable_reasons: scored.unavailableReasons ?? null,
                audio: scored.audio ?? null,
                speech: scored.speech ?? null,
                video: scored.video ?? null,
                language: scored.language ?? null,
                fusion: scored.fusion ?? advancedMetrics?.fusion ?? null,
                transcript: results.transcript,
                word_timestamps: results.word_timestamps || [],
                timeline: results.timeline || [],
              },
            };

            if (leaseLost) {
              console.warn(`[${workerId}] Skipping write for ${recording_id}: lease lost.`);
              done(resolve);
              return;
            }

            const writeRes = await completeRecordingWithOwnership(recording_id, feedbackData, analysisVersion);
            if (writeRes.completed) {
              console.log(`Processing completed successfully for ${recording_id}.`);
            }
            done(resolve);
          } catch (parseError) {
            console.error(`Error parsing/persisting results for ${recording_id}:`, parseError.message);
            await finalizeRecordingFailure(recording_id, 'Failed to parse or store analysis results.', 'PROCESS_ERROR');
            done(reject, parseError);
          }
        } else {
          console.error(`Worker failed for ${recording_id} with code:`, code);
          await finalizeRecordingFailure(recording_id, `Analysis worker exited with code ${code}.`, 'WORKER_EXITED');
          done(reject, new Error(`Worker failed with code ${code}`));
        }
      });
    });
  } catch (error) {
    console.error(`Processing error for ${recording_id}:`, error.message);
    await finalizeRecordingFailure(recording_id, 'Processing failed before analysis completed.', 'PROCESS_ERROR');
  } finally {
    clearInterval(heartbeatTimer);
    unlinkIfExists(transcriptPath);
    unlinkIfExists(extractedWavPath);
    if (reportedWavPath && reportedWavPath !== extractedWavPath) {
      unlinkIfExists(reportedWavPath);
    }
    unlinkIfExists(localVideoPath);
  }
}

// Worker queue coordination: lease-based atomic claim & stale-job recovery
const workerId = process.env.WORKER_ID || `${os.hostname()}-${process.pid}`;
const workerLeaseMs = Number(process.env.WORKER_LEASE_MS) || 15 * 60 * 1000;
const retentionHours = Number(process.env.VIDEO_RETENTION_HOURS) || 48;
let lastRetentionSweepAt = 0;

async function recoverExpiredLeases() {
  const nowIso = new Date().toISOString();
  const { data: expiredRows, error } = await supabase
    .from('recordings')
    .select('id, processing_attempts, max_processing_attempts, metadata')
    .eq('status', 'processing')
    .lt('processing_lease_until', nowIso);

  if (error) {
    const missingAttempts =
      isMissingColumnError(error, 'processing_attempts') ||
      isMissingColumnError(error, 'max_processing_attempts');
    if (missingAttempts) {
      const legacy = await supabase
        .from('recordings')
        .update({
          status: 'uploaded',
          processing_worker_id: null,
          processing_started_at: null,
          processing_lease_until: null,
          updated_at: nowIso,
        })
        .eq('status', 'processing')
        .lt('processing_lease_until', nowIso);
      if (legacy?.error && !String(legacy.error.message || '').includes('processing_lease_until')) {
        console.error('Error recovering expired leases:', legacy.error);
      }
      return;
    }
    if (!String(error.message || '').includes('processing_lease_until')) {
      console.error('Error recovering expired leases:', error);
    }
    return;
  }

  if (!Array.isArray(expiredRows) || expiredRows.length === 0) {
    return;
  }

  for (const row of expiredRows) {
    const nextAttempts = Number(row.processing_attempts ?? 0) + 1;
    const maxAttempts = Math.max(1, Number(row.max_processing_attempts ?? 3));
    const existingMeta = row.metadata && typeof row.metadata === 'object' ? row.metadata : {};

    let updatePayload;
    if (nextAttempts >= maxAttempts) {
      updatePayload = {
        status: 'failed',
        failure_code: 'MAX_RETRIES_EXCEEDED',
        processing_attempts: nextAttempts,
        processing_worker_id: null,
        processing_started_at: null,
        processing_lease_until: null,
        updated_at: nowIso,
        metadata: {
          ...existingMeta,
          failure_reason: 'Maximum processing attempts exceeded.',
          failure_code: 'MAX_RETRIES_EXCEEDED',
        },
      };
    } else {
      updatePayload = {
        status: 'uploaded',
        processing_attempts: nextAttempts,
        processing_worker_id: null,
        processing_started_at: null,
        processing_lease_until: null,
        updated_at: nowIso,
      };
    }

    let updateRes = await supabase
      .from('recordings')
      .update(updatePayload)
      .eq('id', row.id)
      .eq('status', 'processing')
      .lt('processing_lease_until', nowIso);

    if (
      updateRes?.error &&
      (isMissingColumnError(updateRes.error, 'failure_code') ||
        isMissingColumnError(updateRes.error, 'processing_attempts'))
    ) {
      const fallbackPayload = { ...updatePayload };
      if (isMissingColumnError(updateRes.error, 'failure_code')) delete fallbackPayload.failure_code;
      if (isMissingColumnError(updateRes.error, 'processing_attempts')) delete fallbackPayload.processing_attempts;
      updateRes = await supabase
        .from('recordings')
        .update(fallbackPayload)
        .eq('id', row.id)
        .eq('status', 'processing')
        .lt('processing_lease_until', nowIso);
    }

    if (updateRes?.error) {
      console.error(`Error updating expired lease for ${row.id}:`, updateRes.error.message);
    }
  }
}

async function claimNextJob() {
  await recoverExpiredLeases();

  // 'high' sorts before 'low' alphabetically in ascending order.
  let fetchRes = await supabase
    .from('recordings')
    .select('id, user_id, video_url, priority, metadata, created_at')
    .eq('status', 'uploaded')
    .order('priority', { ascending: true })
    .order('created_at', { ascending: true })
    .limit(1);

  if (fetchRes?.error && isMissingColumnError(fetchRes.error, 'priority')) {
    fetchRes = await supabase
      .from('recordings')
      .select('id, user_id, video_url, metadata, created_at')
      .eq('status', 'uploaded')
      .order('created_at', { ascending: true })
      .limit(1);
  }

  if (fetchRes?.error) {
    console.error('Error fetching job:', fetchRes.error);
    return { job: null, lostRace: false };
  }

  const candidate = Array.isArray(fetchRes?.data) ? fetchRes.data[0] : null;
  if (!candidate) {
    return { job: null, lostRace: false };
  }

  const now = Date.now();
  const nowIso = new Date(now).toISOString();
  const leaseUntilIso = new Date(now + workerLeaseMs).toISOString();

  // Conditional update acts as compare-and-swap on status='uploaded' so multiple workers cannot double-claim.
  const { data: claimed, error: claimError } = await supabase
    .from('recordings')
    .update({
      status: 'processing',
      processing_worker_id: workerId,
      processing_started_at: nowIso,
      processing_lease_until: leaseUntilIso,
      updated_at: nowIso,
    })
    .eq('id', candidate.id)
    .eq('status', 'uploaded')
    .select('id, user_id, video_url, priority, metadata')
    .maybeSingle();

  if (claimError) {
    console.error('Error claiming job:', claimError);
    return { job: null, lostRace: false };
  }

  if (!claimed) {
    return { job: null, lostRace: true };
  }

  return { job: claimed, lostRace: false };
}

function normalizeStorageObjectPath(videoUrl) {
  if (!videoUrl || typeof videoUrl !== 'string') return null;
  if (!videoUrl.startsWith('http')) return videoUrl.replace(/^\/+/, '');
  const marker = '/recordings/';
  const idx = videoUrl.indexOf(marker);
  if (idx === -1) return null;
  return videoUrl.slice(idx + marker.length).split('?')[0];
}

const betaRetentionHours = Number(process.env.BETA_VIDEO_RETENTION_HOURS) || 7 * 24;

async function cleanupExpiredStorageVideos(force = false) {
  const now = Date.now();
  if (!force && now - lastRetentionSweepAt < 30 * 60 * 1000) return { scanned: 0, deleted: 0 };
  lastRetentionSweepAt = now;

  let scanned = 0;
  let deleted = 0;

  try {
    const standardCutoffIso = new Date(now - retentionHours * 60 * 60 * 1000).toISOString();
    const { data: expired, error } = await supabase
      .from('recordings')
      .select('id, user_id, video_url, status, created_at')
      .in('status', ['completed', 'failed'])
      .is('source_deleted_at', null)
      .lt('created_at', standardCutoffIso)
      .limit(20);

    if (error || !Array.isArray(expired) || expired.length === 0) return { scanned: 0, deleted: 0 };

    const userIds = Array.from(new Set(expired.map((r) => r.user_id).filter(Boolean)));
    const betaConsentByUser = new Map();
    if (userIds.length > 0) {
      const { data: profiles } = await supabase
        .from('profiles')
        .select('id, beta_consent')
        .in('id', userIds);
      for (const p of profiles || []) {
        betaConsentByUser.set(p.id, Boolean(p.beta_consent));
      }
    }

    for (const rec of expired) {
      scanned += 1;
      const isBetaUser = betaConsentByUser.get(rec.user_id) === true;
      const userRetentionMs = (isBetaUser ? betaRetentionHours : retentionHours) * 60 * 60 * 1000;
      const createdAtMs = rec.created_at ? new Date(rec.created_at).getTime() : 0;
      if (Number.isFinite(createdAtMs) && now - createdAtMs < userRetentionMs) {
        continue;
      }

      const storagePath = normalizeStorageObjectPath(rec.video_url);
      if (storagePath) {
        const { error: rmError } = await supabase.storage.from('recordings').remove([storagePath]);
        if (rmError) {
          console.error(`Retention delete failed for ${rec.id}:`, rmError.message);
          continue;
        }
      }
      const { error: markError } = await supabase
        .from('recordings')
        .update({ source_deleted_at: new Date().toISOString() })
        .eq('id', rec.id)
        .is('source_deleted_at', null);

      if (!markError) {
        deleted += 1;
      }
    }
  } catch (err) {
    console.error('Retention sweep error:', err);
  }
  return { scanned, deleted };
}

// Polling Loop
let isProcessing = false;
let activeJobId = null;
async function processQueue() {
  if (isProcessing) return;

  try {
    await cleanupExpiredStorageVideos();
    const { job, lostRace } = await claimNextJob();

    if (job) {
      isProcessing = true;
      activeJobId = job.id;
      console.log(`[${workerId}] Claimed job: ${job.id}`);

      try {
        await processRecording(job.id, job.video_url, job.user_id || null, {
          prompt: job.metadata && typeof job.metadata === 'object' ? job.metadata.prompt || null : null,
        });
      } finally {
        activeJobId = null;
        isProcessing = false;
      }
      setImmediate(processQueue);
    } else if (lostRace) {
      setImmediate(processQueue);
    } else {
      setTimeout(processQueue, 5000);
    }
  } catch (err) {
    console.error('Worker loop error:', err);
    activeJobId = null;
    isProcessing = false;
    setTimeout(processQueue, 5000);
  }
}

// Start the worker only when explicitly enabled (prevents duplicate processing).
if (enableQueue) {
  console.log("Starting Background Worker...");
  processQueue();
} else {
  console.log("Background worker disabled (ENABLE_QUEUE is not true).");
}


// ==========================================
// AI COMPANION & HABIT TRACKING LOGIC
// ==========================================

async function assembleUserContext(userId) {
  const context = {
    name: 'User',
    bio: '',
    goals: [],
    anchors: [],
    habits: [],
    habitSummary: 'No habit data recorded yet.',
    recentScores: null,
    memories: []
  };

  if (!userId) return context;

  try {
    const todayStr = new Date().toISOString().split('T')[0];

    const [profileRes, habitsRes, recordingsRes, memoriesRes] = await Promise.all([
      supabase
        .from('profiles')
        .select('full_name, bio, goals, anchors')
        .eq('id', userId)
        .single(),
      supabase
        .from('habits')
        .select('id, name, category, frequency')
        .eq('user_id', userId)
        .eq('archived', false),
      supabase
        .from('recordings')
        .select('id, created_at, feedback (overall_score, clarity_score, pace_score, tone_score, confidence_score, strengths, improvements)')
        .eq('user_id', userId)
        .order('created_at', { ascending: false })
        .limit(1),
      supabase
        .from('reflections_memories')
        .select('title, content, category')
        .eq('user_id', userId)
        .order('created_at', { ascending: false })
        .limit(5),
    ]);

    const profile = profileRes?.data;
    if (profile) {
      context.name = profile.full_name || 'User';
      context.bio = profile.bio || '';
      context.goals = Array.isArray(profile.goals) ? profile.goals : [];
      context.anchors = Array.isArray(profile.anchors) ? profile.anchors : [];
    }

    const habits = habitsRes?.data;
    if (habits && habits.length > 0) {
      context.habits = habits;
      const habitIds = habits.map(h => h.id);

      const { data: todayLogs } = await supabase
        .from('habit_logs')
        .select('habit_id, completed')
        .in('habit_id', habitIds)
        .eq('logged_date', todayStr);

      const completedCount = todayLogs ? todayLogs.filter(l => l.completed).length : 0;
      context.habitSummary = `Tracking ${habits.length} habits. Completed today: ${completedCount}/${habits.length}. Habits: ${habits.map(h => h.name).join(', ')}`;
    }

    const recentRecordings = recordingsRes?.data;
    if (recentRecordings && recentRecordings.length > 0) {
      // PostgREST returns an object for 1:1 relationships (unique index) or an array for 1:many.
      const rawFb = recentRecordings[0].feedback;
      const fb = Array.isArray(rawFb) ? rawFb[0] || null : rawFb || null;
      if (fb) {
        context.recentScores = {
          overall: fb.overall_score ?? null,
          clarity: fb.clarity_score ?? null,
          pace: fb.pace_score ?? null,
          tone: fb.tone_score ?? null,
          confidence: fb.confidence_score ?? null,
          strengths: fb.strengths || [],
          improvements: fb.improvements || [],
        };
      }
    }

    if (memoriesRes?.data) {
      context.memories = memoriesRes.data;
    }
  } catch (err) {
    console.error('Error assembling user context:', err);
  }

  return context;
}

function buildCompanionPrompt(context, task) {
  const goalsSection = context.goals.length > 0
    ? context.goals.map(g => `- ${g}`).join('\n')
    : 'Not yet specified.';
  const anchorsSection = context.anchors.length > 0
    ? context.anchors.map(a => `- ${a}`).join('\n')
    : 'Not yet specified.';
  const memoriesSection = context.memories.length > 0
    ? context.memories.map(m => `• ${m.title}: ${m.content}`).join('\n')
    : 'No prior memories saved.';

  let speechSection = 'No recent video speech recordings analyzed yet.';
  if (context.recentScores) {
    const formatScore = (value) => (value == null ? 'not measured' : `${value}/100`);
    speechSection = `Latest Reflection Scores: Overall: ${formatScore(context.recentScores.overall)}, Clarity: ${formatScore(context.recentScores.clarity)}, Pace: ${formatScore(context.recentScores.pace)}, Confidence: ${formatScore(context.recentScores.confidence)}, Tone: ${formatScore(context.recentScores.tone)}.
Top Strengths: ${(context.recentScores.strengths || []).join(', ') || 'Consistent practice'}
Areas for Growth: ${(context.recentScores.improvements || []).join(', ') || 'Pacing and conscious pauses'}`;
  }

  const taskSection = task
    ? `--- Active Play Task (Bot Task Mode) ---
The user is currently attempting a bot task from the Play quest.

Task Title: ${task.title}
Task Type: ${task.type}
Task Duration: ${task.durationSec} seconds
Task Instruction: ${task.instruction}

You are now the Task Coach for this task. Deliver this task clearly and warmly when asked, keep all guidance focused on helping them complete this task safely and effectively, and stay encouraging.

`
    : '';

  return `You are ${context.name}'s personal AI Diary & Communication Growth Companion on "The Future You" platform.
Your mission is to help ${context.name} reflect on their daily experiences, track their habits, improve speaking and vocal presence, and stay grounded in their core values.

${taskSection}--- User Profile Context ---
Name: ${context.name}
Bio: ${context.bio || 'Growth-minded individual'}

Personal Goals:
${goalsSection}

Grounding Anchors & Core Values:
${anchorsSection}

Habit Status:
${context.habitSummary}

Speech & Communication Profile:
${speechSection}

Key Memories & Reflection Notes:
${memoriesSection}

--- Coaching Guidelines ---
1. Empathy & Encouragement: Be warm, authentic, concise, and empowering.
2. Grounded Connection: When contextually relevant, reference their goals, habits, anchors, or speech metrics naturally.
3. Guided Reflection: Ask 1 concise, thought-provoking question to help them reflect deeper rather than giving long monologues.
4. Actionable Communication Advice: Provide crisp, practical tips on articulation, pause control, energy, and authenticity when they discuss speaking or self-expression.
5. Markdown: Use clean Markdown formatting with bullet points or bold text where appropriate.`;
}

function withTimeout(promise, ms, label) {
  let timer;
  const timeout = new Promise((_, reject) => {
    timer = setTimeout(() => reject(new Error(`${label} timed out after ${ms}ms`)), ms);
  });
  promise.catch(() => {});
  return Promise.race([promise, timeout]).finally(() => clearTimeout(timer));
}

// --- AI COMPANION CHAT ENDPOINT ---
app.post('/api/chat', async (req, res) => {
  try {
    const { message, conversationHistory = [], userId: suppliedUserId, sessionId = 'default', stream = true, task } = req.body;

    if (!message) {
      return res.status(400).json({ error: 'Message is required' });
    }

    const userId = resolveUserId(req, res, suppliedUserId);
    if (!userId) return;

    // Assemble rich context
    const context = await assembleUserContext(userId);
    const systemInstruction = buildCompanionPrompt(context, task);

    // Save user message to Supabase
    supabase.from('companion_messages').insert({
      user_id: userId,
      session_id: sessionId,
      role: 'user',
      content: message
    }).catch(err => console.error('Error saving user message:', err));

    if (geminiAvailable()) {
      try {
        const model = genAI.getGenerativeModel({
          model: 'gemini-2.0-flash',
          systemInstruction: systemInstruction
        });

        const contents = conversationHistory.map(msg => ({
          role: msg.role === 'assistant' || msg.role === 'model' ? 'model' : 'user',
          parts: [{ text: msg.content }]
        }));

        contents.push({
          role: 'user',
          parts: [{ text: message }]
        });

        if (stream) {
          res.setHeader('Content-Type', 'text/event-stream');
          res.setHeader('Cache-Control', 'no-cache');
          res.setHeader('Connection', 'keep-alive');

          let fullResponseText = '';
          const result = await withTimeout(model.generateContentStream({ contents }), 15000, 'Gemini stream');

          for await (const chunk of result.stream) {
            const chunkText = chunk.text();
            fullResponseText += chunkText;
            res.write(`data: ${JSON.stringify({ chunk: chunkText })}\n\n`);
          }

          res.write('data: [DONE]\n\n');
          res.end();

          if (userId && fullResponseText) {
            supabase.from('companion_messages').insert({
              user_id: userId,
              session_id: sessionId,
              role: 'assistant',
              content: fullResponseText
            }).catch(err => console.error('Error saving assistant message:', err));
          }
          return;
        } else {
          const result = await withTimeout(model.generateContent({ contents }), 15000, 'Gemini generate');
          const responseText = result.response.text();

          if (userId) {
            supabase.from('companion_messages').insert({
              user_id: userId,
              session_id: sessionId,
              role: 'assistant',
              content: responseText
            }).catch(err => console.error('Error saving assistant message:', err));
          }

          return res.json({ response: responseText });
        }
      } catch (geminiError) {
        const msg = String(geminiError?.message || geminiError || '');
        if (/API key not valid|API_KEY_INVALID|invalid api key|permission denied|unauthenticated/i.test(msg)) {
          geminiDisabledUntil = Date.now() + GEMINI_BACKOFF_MS;
          console.warn('[Gemini] Backing off rejected key for 10 minutes.');
        } else {
          console.error('Gemini streaming error, falling back:', msg);
        }
        if (res.headersSent && !res.writableEnded) {
          try {
            const fallback = `Thank you for sharing, ${context.name}. I'm here with you. What feels most important to work on right now?`;
            res.write(`data: ${JSON.stringify({ chunk: fallback })}\n\n`);
            res.write('data: [DONE]\n\n');
            res.end();
          } catch {}
          return;
        }
      }
    }

    // Local Fallback Companion Response
    const fallbackResponse = `Thank you for sharing, ${context.name}. Reflecting on what you said: "${message.slice(0, 80)}${message.length > 80 ? '...' : ''}".\n\n` +
      `Keep taking consistent steps towards your goals: ${context.goals.slice(0, 2).join(', ') || 'daily self-growth'}. ` +
      `How do you feel today about your current pace and grounding?`;

    if (stream) {
      res.setHeader('Content-Type', 'text/event-stream');
      res.setHeader('Cache-Control', 'no-cache');
      res.setHeader('Connection', 'keep-alive');
      res.write(`data: ${JSON.stringify({ chunk: fallbackResponse })}\n\n`);
      res.write('data: [DONE]\n\n');
      res.end();
    } else {
      res.json({ response: fallbackResponse });
    }

    if (userId) {
      supabase.from('companion_messages').insert({
        user_id: userId,
        session_id: sessionId,
        role: 'assistant',
        content: fallbackResponse
      }).catch(err => console.error('Error saving fallback message:', err));
    }
  } catch (error) {
    console.error('[API/CHAT ERROR]:', error);
    if (!res.headersSent) {
      res.status(500).json({ error: 'Internal Server Error' });
    }
  }
});

// --- PLAY LEADERBOARD & SCORECARDS API (Supabase source of truth) ---
const PLAY_SCORES_SELECT_FULL = 'id, user_id, level_id, level_number, score, stars, xp, display_name, score_verified, xp_verified, last_session_id, created_at, updated_at';
const PLAY_SCORES_SELECT_DISPLAY = 'id, user_id, level_id, level_number, score, stars, xp, display_name, created_at, updated_at';
const PLAY_SCORES_SELECT_BASE = 'id, user_id, level_id, level_number, score, stars, xp, created_at, updated_at';

// Per-(user, level) async mutex prevents concurrent submissions from double-inserting or racing XP.
const playScoreLocks = new Map();
// Process-local session deduplication fallback when public.play_score_sessions migration is not yet applied.
const claimedPlaySessions = new Set();

async function withPlayScoreLock(lockKey, task) {
  const prev = playScoreLocks.get(lockKey) || Promise.resolve();
  let release;
  const current = new Promise((resolve) => {
    release = resolve;
  });
  playScoreLocks.set(lockKey, prev.then(() => current));
  await prev;
  try {
    return await task();
  } finally {
    release();
    if (playScoreLocks.get(lockKey) === current) {
      playScoreLocks.delete(lockKey);
    }
  }
}

function isMissingRelationError(error, relationName) {
  if (!error) return false;
  const msg = `${error.message || ''} ${error.details || ''} ${error.hint || ''}`;
  return error.code === '42P01' || error.code === 'PGRST205' || msg.includes(relationName);
}

function isUniqueViolationError(error) {
  if (!error) return false;
  const msg = `${error.message || ''} ${error.details || ''}`;
  return error.code === '23505' || msg.toLowerCase().includes('duplicate key');
}

function sanitizeLeaderboardDisplayName(rawName) {
  if (typeof rawName !== 'string') return '';
  const cleaned = rawName.trim().slice(0, 40);
  // Never store or expose email-like strings on community leaderboards.
  if (!cleaned || cleaned.includes('@')) return '';
  return cleaned;
}

function isMissingColumnError(error, columnName) {
  if (!error) return false;
  const msg = `${error.message || ''} ${error.details || ''} ${error.hint || ''}`;
  return error.code === 'PGRST204' || error.code === '42703' || msg.includes(columnName);
}

function stripOptionalPlayScoreColumns(payload, error) {
  const next = { ...payload };
  let stripped = false;
  for (const col of ['score_verified', 'xp_verified', 'last_session_id', 'display_name']) {
    if (Object.prototype.hasOwnProperty.call(next, col) && isMissingColumnError(error, col)) {
      delete next[col];
      stripped = true;
    }
  }
  return stripped ? next : null;
}

async function fetchPlayScoreRowsForLevel(levelId, userIdFilter = null) {
  const buildQuery = (columns) => {
    let q = supabase.from('play_scores').select(columns).eq('level_id', levelId);
    if (userIdFilter) q = q.eq('user_id', userIdFilter);
    return q.order('score', { ascending: false });
  };

  let res = await buildQuery(PLAY_SCORES_SELECT_FULL);
  if (
    res.error &&
    (isMissingColumnError(res.error, 'score_verified') ||
      isMissingColumnError(res.error, 'xp_verified') ||
      isMissingColumnError(res.error, 'last_session_id'))
  ) {
    res = await buildQuery(PLAY_SCORES_SELECT_DISPLAY);
  }
  if (res.error && isMissingColumnError(res.error, 'display_name')) {
    res = await buildQuery(PLAY_SCORES_SELECT_BASE);
  }
  return res;
}

async function claimPlayScoreSession(userId, sessionId, levelId, score, rewardXp) {
  if (!sessionId) return { duplicate: false };
  const memoryKey = `${userId}:${sessionId}`;
  if (claimedPlaySessions.has(memoryKey)) {
    return { duplicate: true };
  }

  try {
    const { error } = await supabase
      .from('play_score_sessions')
      .insert({
        user_id: userId,
        session_id: sessionId,
        level_id: levelId,
        score,
        reward_xp: rewardXp,
        score_verified: false,
        xp_verified: false,
      });
    if (error) {
      if (isUniqueViolationError(error)) {
        claimedPlaySessions.add(memoryKey);
        return { duplicate: true };
      }
      if (!isMissingRelationError(error, 'play_score_sessions')) {
        console.warn('[PLAY SCORE SESSION LEDGER WARNING]:', error.message);
      }
    }
  } catch (err) {
    console.warn('[PLAY SCORE SESSION LEDGER ERROR]:', err.message);
  }

  claimedPlaySessions.add(memoryKey);
  return { duplicate: false };
}

async function hasClaimedPlayScoreSession(userId, sessionId) {
  if (!sessionId) return false;
  const memoryKey = `${userId}:${sessionId}`;
  if (claimedPlaySessions.has(memoryKey)) return true;

  try {
    const { data, error } = await supabase
      .from('play_score_sessions')
      .select('session_id')
      .eq('user_id', userId)
      .eq('session_id', sessionId)
      .maybeSingle();
    if (!error && data) {
      claimedPlaySessions.add(memoryKey);
      return true;
    }
  } catch {
    // Graceful fallback to memory cache if table is not yet migrated.
  }
  return false;
}

function isMissingRpcError(error, fnName) {
  if (!error) return false;
  const msg = `${error.message || ''} ${error.details || ''} ${error.hint || ''}`;
  return (
    error.code === 'PGRST202' ||
    error.code === '42883' ||
    msg.includes(`function ${fnName}`) ||
    msg.includes(`Could not find the function`)
  );
}

app.post('/api/play/score', async (req, res) => {
  try {
    const { userId, displayName } = req.body || {};

    const authedUserId = resolveUserId(req, res, userId);
    if (!authedUserId) return;

    const validated = validatePlayScorePayload(req.body);
    if (!validated.ok) {
      return res.status(validated.status).json({ error: validated.error });
    }

    const cleanLevelId = validated.levelId;
    const safeScore = validated.score;
    const safeStars = validated.stars;
    const safeLevelNum = validated.levelNumber;
    const cleanSessionId = validated.sessionId;
    const cleanName = sanitizeLeaderboardDisplayName(displayName);
    const nowIso = new Date().toISOString();
    const xpCfg = playScoringConfig.xp || {};

    // Primary path: database-level atomic RPC (safe across multiple backend instances + rolls back on error).
    if (typeof supabase.rpc === 'function') {
      const rpcRes = await supabase.rpc('submit_play_score', {
        p_user_id: authedUserId,
        p_level_id: cleanLevelId,
        p_level_number: safeLevelNum,
        p_score: safeScore,
        p_stars: safeStars,
        p_unlock_threshold: Number(validated.level.unlockAfterScore),
        p_base_reward: Math.max(0, Math.round(Number(validated.level.xpReward) || 0)),
        p_star_mult: Number(xpCfg.replayStarImprovementMultiplier ?? 0.2),
        p_score_mult: Number(xpCfg.replayScoreImprovementMultiplier ?? 0.1),
        p_session_id: cleanSessionId,
        p_display_name: cleanName || null,
      });

      if (!rpcRes.error) {
        const row = Array.isArray(rpcRes.data) ? rpcRes.data[0] : rpcRes.data;
        if (!row) {
          return res.status(500).json({ error: 'Atomic play score transaction returned no result' });
        }
        const responseName =
          sanitizeLeaderboardDisplayName(row.display_name) ||
          cleanName ||
          'You';
        return res.status(200).json({
          ok: true,
          atomicMode: 'rpc',
          alreadyClaimed: Boolean(row.already_claimed),
          scoreVerified: Boolean(row.score_verified),
          xpVerified: Boolean(row.xp_verified),
          xpSource: 'canonical_level_rules',
          rewardXp: Math.max(0, Number(row.reward_xp ?? 0)),
          entry: {
            userId: authedUserId,
            name: responseName,
            score: Number(row.score ?? safeScore),
            stars: Number(row.stars ?? safeStars),
            xp: Number(row.xp ?? 0),
            scoreVerified: Boolean(row.score_verified),
            xpVerified: Boolean(row.xp_verified),
            recordedAt: row.recorded_at || nowIso,
          },
        });
      }

      if (isUniqueViolationError(rpcRes.error) || String(rpcRes.error.message || '').includes('already belongs to level')) {
        return res.status(409).json({ error: 'Session ID already belongs to a different level' });
      }
      if (!isMissingRpcError(rpcRes.error, 'submit_play_score')) {
        console.error('[PLAY SCORE RPC ERROR]:', rpcRes.error.message);
        return res.status(500).json({ error: 'Failed to persist play score' });
      }
    }

    // Fail closed in production when the atomic RPC migration is not deployed.
    if (process.env.NODE_ENV === 'production') {
      console.error('[PLAY SCORE RPC MISSING]: refusing non-transactional reward write in production');
      return res.status(503).json({
        error: 'Atomic play score RPC is unavailable',
        atomicMode: 'unavailable',
      });
    }

    // Development/test-only fallback when migration 20261218000003 is not yet applied:
    // persist play_scores BEFORE claiming sessionId so a DB failure never poisons retries.
    const outcome = await withPlayScoreLock(`${authedUserId}:${cleanLevelId}`, async () => {
      const { data: existingRows, error: lookupError } = await fetchPlayScoreRowsForLevel(cleanLevelId, authedUserId);
      if (lookupError) {
        console.error('[PLAY SCORE LOOKUP ERROR]:', lookupError.message);
        return { status: 500, body: { error: 'Failed to load existing play score' } };
      }

      const bestExisting = Array.isArray(existingRows) && existingRows.length > 0
        ? [...existingRows].sort((a, b) => Number(b.score ?? 0) - Number(a.score ?? 0))[0]
        : null;

      if (cleanSessionId && (await hasClaimedPlayScoreSession(authedUserId, cleanSessionId))) {
        const responseName =
          sanitizeLeaderboardDisplayName(bestExisting?.display_name) ||
          cleanName ||
          'You';
        return {
          status: 200,
          body: {
            ok: true,
            atomicMode: 'fallback_non_transactional',
            alreadyClaimed: true,
            scoreVerified: false,
            xpVerified: false,
            xpSource: 'canonical_level_rules',
            rewardXp: 0,
            entry: {
              userId: authedUserId,
              name: responseName,
              score: Number(bestExisting?.score ?? 0),
              stars: Number(bestExisting?.stars ?? 0),
              xp: Number(bestExisting?.xp ?? 0),
              scoreVerified: false,
              xpVerified: false,
              recordedAt: bestExisting?.updated_at || bestExisting?.created_at || nowIso,
            },
          },
        };
      }

      const rewardCalc = computeCanonicalLeaderboardXp({
        level: validated.level,
        score: safeScore,
        stars: safeStars,
        existingRow: bestExisting,
      });

      let persistedRow = bestExisting;
      let rewardXpApplied = 0;

      const writeWithFallback = async (initialPayload, op) => {
        let payload = initialPayload;
        for (let attempt = 0; attempt < 4; attempt++) {
          const resWrite = await op(payload);
          if (!resWrite.error) return resWrite;
          const stripped = stripOptionalPlayScoreColumns(payload, resWrite.error);
          if (!stripped) return resWrite;
          payload = stripped;
        }
        return op(payload);
      };

      if (!bestExisting) {
        const insertPayload = {
          user_id: authedUserId,
          level_id: cleanLevelId,
          level_number: safeLevelNum,
          score: safeScore,
          stars: safeStars,
          xp: rewardCalc.totalXp,
          score_verified: false,
          xp_verified: false,
          updated_at: nowIso,
          ...(cleanSessionId ? { last_session_id: cleanSessionId } : {}),
          ...(cleanName ? { display_name: cleanName } : {}),
        };
        const { data: inserted, error: insertError } = await writeWithFallback(
          insertPayload,
          (payload) => supabase.from('play_scores').insert(payload).select().single()
        );
        if (insertError) {
          console.error('[PLAY SCORE INSERT ERROR]:', insertError.message);
          return { status: 500, body: { error: 'Failed to persist play score' } };
        }
        persistedRow = inserted || insertPayload;
        rewardXpApplied = rewardCalc.rewardXp;
      } else if (safeScore > Number(bestExisting.score ?? 0)) {
        const nextStars = Math.max(Number(bestExisting.stars ?? 0), safeStars);
        const updatePayload = {
          level_number: safeLevelNum,
          score: safeScore,
          stars: nextStars,
          xp: rewardCalc.totalXp,
          score_verified: false,
          xp_verified: false,
          updated_at: nowIso,
          ...(cleanSessionId ? { last_session_id: cleanSessionId } : {}),
          ...(cleanName ? { display_name: cleanName } : {}),
        };
        const { data: updated, error: updateError } = await writeWithFallback(
          updatePayload,
          (payload) => {
            let q = supabase.from('play_scores').update(payload);
            q = bestExisting.id
              ? q.eq('id', bestExisting.id)
              : q.eq('user_id', authedUserId).eq('level_id', cleanLevelId);
            return q.select().single();
          }
        );
        if (updateError) {
          console.error('[PLAY SCORE UPDATE ERROR]:', updateError.message);
          return { status: 500, body: { error: 'Failed to update play score' } };
        }
        persistedRow = updated || { ...bestExisting, ...updatePayload };
        rewardXpApplied = rewardCalc.rewardXp;
      } else if (cleanName && cleanName !== sanitizeLeaderboardDisplayName(bestExisting.display_name)) {
        const nameUpdate = { display_name: cleanName, updated_at: nowIso };
        let q = supabase.from('play_scores').update(nameUpdate);
        q = bestExisting.id
          ? q.eq('id', bestExisting.id)
          : q.eq('user_id', authedUserId).eq('level_id', cleanLevelId);
        const { data: renamed, error: renameError } = await q.select().single();
        if (!renameError && renamed) {
          persistedRow = renamed;
        }
      }

      // Record session claim only after play_scores persistence succeeds.
      if (cleanSessionId) {
        const claim = await claimPlayScoreSession(
          authedUserId,
          cleanSessionId,
          cleanLevelId,
          safeScore,
          rewardXpApplied
        );
        if (claim.duplicate) {
          rewardXpApplied = 0;
        }
      }

      const responseName =
        sanitizeLeaderboardDisplayName(persistedRow?.display_name) ||
        cleanName ||
        'You';

      return {
        status: 200,
        body: {
          ok: true,
          atomicMode: 'fallback_non_transactional',
          alreadyClaimed: false,
          scoreVerified: Boolean(persistedRow?.score_verified),
          xpVerified: Boolean(persistedRow?.xp_verified),
          xpSource: 'canonical_level_rules',
          rewardXp: rewardXpApplied,
          entry: {
            userId: authedUserId,
            name: responseName,
            score: Number(persistedRow?.score ?? safeScore),
            stars: Number(persistedRow?.stars ?? safeStars),
            xp: Number(persistedRow?.xp ?? rewardCalc.totalXp),
            scoreVerified: Boolean(persistedRow?.score_verified),
            xpVerified: Boolean(persistedRow?.xp_verified),
            recordedAt: persistedRow?.updated_at || persistedRow?.created_at || nowIso,
          },
        },
      };
    });

    return res.status(outcome.status).json(outcome.body);
  } catch (error) {
    console.error('[API/PLAY SCORE ERROR]:', error);
    return res.status(500).json({ error: 'Internal Server Error' });
  }
});

app.get('/api/play/rewards/summary', async (req, res) => {
  try {
    const authedUserId = resolveUserId(req, res, req.query?.userId);
    if (!authedUserId) return;

    const { data: rows, error } = await supabase
      .from('server_reward_ledger')
      .select('reward_xp, verified')
      .eq('user_id', authedUserId);

    if (error) {
      if (isMissingRelationError(error, 'server_reward_ledger')) {
        return res.status(503).json({
          error: 'Server reward ledger migration is not applied',
          trustModel: 'unavailable',
        });
      }
      console.error('[PLAY REWARDS SUMMARY ERROR]:', error.message);
      return res.status(500).json({ error: 'Failed to load server reward summary' });
    }

    let serverDerivedXp = 0;
    let verifiedXp = 0;
    for (const row of rows || []) {
      const amount = Math.max(0, Math.round(Number(row?.reward_xp) || 0));
      serverDerivedXp += amount;
      if (row?.verified) verifiedXp += amount;
    }

    return res.json({
      userId: authedUserId,
      serverDerivedXp,
      verifiedXp,
      entriesCount: (rows || []).length,
      clientStateAuthoritative: false,
      trustModel: 'server_ledger_canonical_unverified_scores',
    });
  } catch (error) {
    console.error('[API/PLAY REWARDS SUMMARY ERROR]:', error);
    return res.status(500).json({ error: 'Internal Server Error' });
  }
});

app.get('/api/leaderboard/:levelId', async (req, res) => {
  try {
    const levelId = String(req.params.levelId || '').trim();
    if (!levelId) {
      return res.status(400).json({ error: 'levelId is required' });
    }

    const { data: rows, error } = await fetchPlayScoreRowsForLevel(levelId);
    if (error) {
      console.error('[API/LEADERBOARD QUERY ERROR]:', error.message);
      return res.status(500).json({ error: 'Failed to fetch leaderboard' });
    }

    const bestByUser = new Map();
    for (const row of rows || []) {
      if (!row || typeof row !== 'object' || !row.user_id) continue;
      if (String(row.user_id).startsWith('demo-')) continue;

      const score = Number(row.score ?? 0);
      const prev = bestByUser.get(row.user_id);
      if (!prev) {
        bestByUser.set(row.user_id, row);
        continue;
      }
      const prevScore = Number(prev.score ?? 0);
      if (score > prevScore) {
        bestByUser.set(row.user_id, row);
      } else if (score === prevScore) {
        const curTime = String(row.created_at || row.updated_at || '');
        const prevTime = String(prev.created_at || prev.updated_at || '');
        if (curTime && (!prevTime || curTime < prevTime)) {
          bestByUser.set(row.user_id, row);
        }
      }
    }

    const topRows = Array.from(bestByUser.values())
      .sort((a, b) => {
        const byScore = Number(b.score ?? 0) - Number(a.score ?? 0);
        if (byScore !== 0) return byScore;
        return String(a.created_at || a.updated_at || '').localeCompare(
          String(b.created_at || b.updated_at || '')
        );
      })
      .slice(0, 20);

    // Fetch public display names (full_name only — never select email or private columns).
    const profileNames = new Map();
    const lookupIds = topRows
      .filter((row) => !sanitizeLeaderboardDisplayName(row.display_name))
      .map((row) => row.user_id);

    if (lookupIds.length > 0) {
      const { data: profiles } = await supabase
        .from('profiles')
        .select('id, full_name')
        .in('id', lookupIds);
      for (const profile of profiles || []) {
        const safeFullName = sanitizeLeaderboardDisplayName(profile?.full_name);
        if (safeFullName) {
          profileNames.set(profile.id, safeFullName);
        }
      }
    }

    const entries = topRows.map((row) => ({
      user_id: row.user_id,
      name:
        sanitizeLeaderboardDisplayName(row.display_name) ||
        profileNames.get(row.user_id) ||
        'Member',
      score: Number(row.score ?? 0),
      stars: Number(row.stars ?? 0),
      xp: Number(row.xp ?? 0),
      score_verified: Boolean(row.score_verified),
      xp_verified: Boolean(row.xp_verified),
      xp_source: 'canonical_level_rules',
      recorded_at: row.updated_at || row.created_at || null,
    }));

    return res.json({ levelId, entries });
  } catch (error) {
    console.error('[API/LEADERBOARD ERROR]:', error);
    return res.status(500).json({ error: 'Internal Server Error' });
  }
});

// --- RECORDINGS UPLOAD & ANALYSIS SYNC API (Native Android, Web & Authenticated Clients) ---
const maxUploadBytes = Number(process.env.MAX_UPLOAD_BYTES) || DEFAULT_MAX_UPLOAD_BYTES;
const maxDurationSeconds = Number(process.env.MAX_DURATION_SECONDS) || DEFAULT_MAX_DURATION_SECONDS;
const uploadMiddleware = multer({
  dest: uploadsDir,
  limits: { fileSize: maxUploadBytes, files: 1 },
});

const RECORDINGS_SELECT_FULL = 'id, user_id, title, status, video_url, duration_seconds, file_size_bytes, source_deleted_at, client_recording_id, media_mime_type, processing_attempts, max_processing_attempts, failure_code, analysis_version, created_at, updated_at, metadata';
const RECORDINGS_SELECT_LEGACY = 'id, user_id, title, status, video_url, duration_seconds, file_size_bytes, source_deleted_at, created_at, updated_at, metadata';

function resolveClientPlatform(req) {
  const raw = String(req.body?.source || req.body?.clientPlatform || req.headers['x-client-platform'] || '')
    .trim()
    .toLowerCase();
  if (raw === 'android' || raw === 'web' || raw === 'ios' || raw === 'api') return raw;
  return 'api';
}

function resolveRecordingError(recordingRow) {
  if (!recordingRow || recordingRow.status !== 'failed') return null;
  const meta = recordingRow.metadata && typeof recordingRow.metadata === 'object'
    ? recordingRow.metadata
    : {};
  const raw = meta.error ?? meta.failure_reason ?? null;
  if (typeof raw !== 'string') return null;
  const trimmed = raw.trim();
  return trimmed ? trimmed.slice(0, 500) : null;
}

function formatRecordingSummary(row) {
  const meta = row?.metadata && typeof row.metadata === 'object' ? row.metadata : {};
  const processingState = deriveProcessingState(row);
  const errorCode = row?.status === 'failed'
    ? (row.failure_code || meta.failure_code || null)
    : null;
  return {
    id: row.id,
    status: row.status,
    title: row.title,
    storagePath: row.video_url,
    durationSeconds: row.duration_seconds ?? 0,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
    clientRecordingId: row.client_recording_id ?? meta.client_recording_id ?? null,
    processingState,
    retryable: processingState === 'retryable_failure',
    errorCode,
    analysisVersion: row.analysis_version ?? null,
    attempts: Number(row.processing_attempts ?? 0),
    mimeType: row.media_mime_type ?? meta.mime_type ?? null,
    fileSizeBytes: row.file_size_bytes ?? null,
  };
}

function stripOptionalRecordingColumns(payload, error) {
  const next = { ...payload };
  let stripped = false;
  for (const col of [
    'client_recording_id',
    'media_mime_type',
    'processing_attempts',
    'max_processing_attempts',
    'failure_code',
    'analysis_version',
  ]) {
    if (Object.prototype.hasOwnProperty.call(next, col) && isMissingColumnError(error, col)) {
      delete next[col];
      stripped = true;
    }
  }
  return stripped ? next : null;
}

async function insertRecordingWithFallback(initialPayload) {
  let payload = initialPayload;
  for (let attempt = 0; attempt < 5; attempt++) {
    const res = await supabase
      .from('recordings')
      .insert(payload)
      .select('*')
      .single();
    if (!res.error) return res;
    const stripped = stripOptionalRecordingColumns(payload, res.error);
    if (!stripped) return res;
    payload = stripped;
  }
  return supabase.from('recordings').insert(payload).select('*').single();
}

async function findExistingByClientRecordingId(userId, clientRecordingId) {
  if (!clientRecordingId) return null;
  const primary = await supabase
    .from('recordings')
    .select(RECORDINGS_SELECT_FULL)
    .eq('user_id', userId)
    .eq('client_recording_id', clientRecordingId)
    .maybeSingle();

  if (!primary.error) {
    return primary.data || null;
  }

  if (!isMissingColumnError(primary.error, 'client_recording_id')) {
    console.warn('[IDEMPOTENCY LOOKUP WARNING]:', primary.error.message);
    return null;
  }

  // Fallback for databases where client_recording_id column is not yet migrated.
  const fallback = await supabase
    .from('recordings')
    .select(RECORDINGS_SELECT_LEGACY)
    .eq('user_id', userId)
    .eq('metadata->>client_recording_id', clientRecordingId)
    .maybeSingle();

  if (!fallback.error) {
    return fallback.data || null;
  }
  return null;
}

async function createPlaybackUrl(row) {
  if (!row || row.source_deleted_at || !row.video_url) return null;
  if (!verifyStorageOwnershipPath(row.video_url, row.user_id)) return null;
  const storageBucket = supabase.storage?.from?.('recordings');
  if (!storageBucket || typeof storageBucket.createSignedUrl !== 'function') return null;
  try {
    const { data, error } = await storageBucket.createSignedUrl(row.video_url, 3600);
    if (error || !data?.signedUrl) return null;
    return data.signedUrl;
  } catch {
    return null;
  }
}

async function removeStorageObjectQuietly(storagePath) {
  if (!storagePath) return;
  try {
    const bucket = supabase.storage?.from?.('recordings');
    if (bucket && typeof bucket.remove === 'function') {
      await bucket.remove([storagePath]);
    }
  } catch {}
}

function parseTotalBytesFromHeaders(headers) {
  const contentRange = headers?.get?.('content-range') || '';
  const rangeMatch = contentRange.match(/bytes\s+\d+-\d+\/(\d+)/i);
  if (rangeMatch) {
    return Number(rangeMatch[1]);
  }
  const contentLength = headers?.get?.('content-length');
  if (contentLength != null && contentLength !== '') {
    const parsed = Number(contentLength);
    if (Number.isFinite(parsed) && parsed >= 0) return parsed;
  }
  return null;
}

async function readPrefixBytes(response, maxBytes = 32) {
  if (!response?.body || typeof response.body.getReader !== 'function') {
    if (typeof response?.arrayBuffer === 'function') {
      const buf = Buffer.from(await response.arrayBuffer());
      return buf.subarray(0, maxBytes);
    }
    return Buffer.alloc(0);
  }
  const reader = response.body.getReader();
  const chunks = [];
  let total = 0;
  try {
    while (total < maxBytes) {
      const { done, value } = await reader.read();
      if (done || !value) break;
      const remaining = maxBytes - total;
      const slice = value.byteLength > remaining ? value.subarray(0, remaining) : value;
      chunks.push(Buffer.from(slice));
      total += slice.byteLength;
      if (value.byteLength >= remaining) break;
    }
  } finally {
    try { await reader.cancel(); } catch {}
  }
  return Buffer.concat(chunks, total);
}

function buildRecordingAnalysisPayload(recordingRow, feedbackRow) {
  if (!feedbackRow) return null;
  const insights = feedbackRow.key_insights && typeof feedbackRow.key_insights === 'object'
    ? feedbackRow.key_insights
    : {};
  const unavailableMetrics = [];
  if (feedbackRow.confidence_score == null) unavailableMetrics.push('confidence');
  if (feedbackRow.clarity_score == null) unavailableMetrics.push('clarity');
  if (feedbackRow.pace_score == null) unavailableMetrics.push('pace');
  if (feedbackRow.tone_score == null) unavailableMetrics.push('tone');
  if (feedbackRow.energy_score == null) unavailableMetrics.push('energy');
  if (feedbackRow.structure_score == null) unavailableMetrics.push('structure');

  const transcriptText = typeof insights?.transcript === 'string' ? insights.transcript : '';
  const hasSpeechForCounts = transcriptText.trim().length > 0;
  const rawWpm = insights?.clarity?.wpm ?? insights?.pacing?.words_per_minute ?? null;

  return {
    overallScore: feedbackRow.overall_score ?? null,
    clarityScore: feedbackRow.clarity_score ?? null,
    paceScore: feedbackRow.pace_score ?? null,
    toneScore: feedbackRow.tone_score ?? null,
    confidenceScore: feedbackRow.confidence_score ?? null,
    energyScore: feedbackRow.energy_score ?? null,
    structureScore: feedbackRow.structure_score ?? null,
    experimentalCoherenceScore: insights?.sentiment?.experimental_coherence_score ?? null,
    fillerWordsCount: hasSpeechForCounts ? (feedbackRow.filler_words_count ?? 0) : null,
    stutterCount: hasSpeechForCounts ? (feedbackRow.stutter_count ?? 0) : null,
    wordsPerMinute: rawWpm,
    transcript: transcriptText,
    strengths: Array.isArray(feedbackRow.strengths) ? feedbackRow.strengths : [],
    improvements: Array.isArray(feedbackRow.improvements) ? feedbackRow.improvements : [],
    unavailableMetrics,
    recordingId: recordingRow.id,
    // Additive v3/v4 evidence-backed analysis fields
    analysisVersion:
      recordingRow?.analysis_version ??
      insights?.analysis_version ??
      insights?.scoring_model?.version ??
      null,
    audioSignalQuality: insights?.audio_signal_quality ?? insights?.audio?.audioSignalQuality ?? null,
    audioSignalDiagnostics: insights?.audio_signal_diagnostics ?? null,
    evidenceCoverage: insights?.evidence_coverage ?? null,
    pillarContributions: insights?.pillar_contributions ?? null,
    extractionDiagnostics: insights?.extraction_diagnostics ?? null,
    mediaInfo: insights?.media_info ?? null,
    visualTimeline: Array.isArray(feedbackRow?.advanced_metrics?.kinematic?.frame_samples)
      ? feedbackRow.advanced_metrics.kinematic.frame_samples
      : [],
    wordTimestamps: Array.isArray(insights?.word_timestamps) ? insights.word_timestamps : [],
    timeline: Array.isArray(insights?.timeline) ? insights.timeline : [],
    sentimentLabel:
      typeof insights?.sentiment?.score === 'string'
        ? insights.sentiment.score
        : (typeof insights?.sentiment_label === 'string' ? insights.sentiment_label : null),
    metrics: insights?.metrics ?? null,
    units: insights?.units ?? null,
    unavailableReasons: insights?.unavailable_reasons ?? insights?.unavailableReasons ?? null,
    audio: insights?.audio ?? null,
    speech: insights?.speech ?? null,
    video: insights?.video ?? null,
    language: insights?.language ?? null,
    fusion: insights?.fusion ?? feedbackRow?.advanced_metrics?.fusion ?? null,
  };
}

app.post(
  '/api/recordings/upload',
  (req, res, next) => {
    uploadMiddleware.fields([
      { name: 'media', maxCount: 1 },
      { name: 'video', maxCount: 1 },
      { name: 'audio', maxCount: 1 },
    ])(req, res, (err) => {
      if (err) {
        if (err.code === 'LIMIT_FILE_SIZE') {
          return res.status(413).json({
            error: `File exceeds maximum allowed size of ${maxUploadBytes} bytes`,
            code: 'FILE_TOO_LARGE',
            maxBytes: maxUploadBytes,
          });
        }
        return res.status(400).json({
          error: err.message || 'Invalid multipart upload',
          code: 'INVALID_MULTIPART_UPLOAD',
        });
      }
      return next();
    });
  },
  async (req, res) => {
    const fileGroups = req.files && typeof req.files === 'object' ? Object.values(req.files) : [];
    const allFiles = fileGroups.flat().filter(Boolean);
    const uploadedFile =
      req.files?.media?.[0] ||
      req.files?.video?.[0] ||
      req.files?.audio?.[0] ||
      null;
    let uploadedStoragePath = null;
    let readStream = null;
    try {
      const userId = resolveUserId(req, res, req.body?.userId);
      if (!userId) return;

      if (allFiles.length > 1) {
        return res.status(400).json({
          error: 'Provide only one media file field (media, video, or audio)',
          code: 'MULTIPLE_FILES',
        });
      }

      if (!uploadedFile) {
        return res.status(400).json({
          error: 'A media, video, or audio file field is required',
          code: 'FILE_REQUIRED',
        });
      }

      const metaCheck = validateUploadMetadata({
        fileName: uploadedFile.originalname,
        mimeType: uploadedFile.mimetype,
        fileSizeBytes: uploadedFile.size,
        durationSeconds: req.body?.durationSeconds,
        clientRecordingId: req.body?.clientRecordingId,
        maxUploadBytes,
        maxDurationSeconds,
      });
      if (!metaCheck.ok) {
        return res.status(metaCheck.status).json({
          error: metaCheck.error,
          code: metaCheck.code,
          ...(metaCheck.maxBytes ? { maxBytes: metaCheck.maxBytes } : {}),
        });
      }

      const headerCheck = await validateFileHeader(
        uploadedFile.path,
        metaCheck.normalizedMime,
        metaCheck.normalizedExt
      );
      if (!headerCheck.ok) {
        return res.status(headerCheck.status).json({
          error: headerCheck.error,
          code: headerCheck.code,
        });
      }

      if (metaCheck.clientRecordingId) {
        const existing = await findExistingByClientRecordingId(userId, metaCheck.clientRecordingId);
        if (existing) {
          return res.status(200).json({
            recording: formatRecordingSummary(existing),
            duplicate: true,
            processingState: deriveProcessingState(existing),
          });
        }
      }

      const storagePath = `${userId}/${Date.now()}-${crypto.randomUUID()}${metaCheck.normalizedExt}`;
      if (!verifyStorageOwnershipPath(storagePath, userId)) {
        return res.status(400).json({
          error: 'Invalid storage path',
          code: 'INVALID_STORAGE_PATH',
        });
      }

      readStream = fs.createReadStream(uploadedFile.path);
      readStream.on('error', () => {});

      const { error: uploadError } = await supabase.storage
        .from('recordings')
        .upload(storagePath, readStream, {
          contentType: metaCheck.normalizedMime,
          upsert: false,
          duplex: 'half',
        });

      if (uploadError) {
        console.error('[API/RECORDINGS UPLOAD STORAGE ERROR]:', uploadError.message);
        return res.status(502).json({
          error: `Storage upload failed: ${uploadError.message}`,
          code: 'STORAGE_UPLOAD_FAILED',
        });
      }
      uploadedStoragePath = storagePath;

      const sourcePlatform = resolveClientPlatform(req);
      const cleanPrompt = typeof req.body?.prompt === 'string' ? req.body.prompt.trim().slice(0, 500) : '';
      const cleanTitle = typeof req.body?.title === 'string' && req.body.title.trim()
        ? req.body.title.trim().slice(0, 120)
        : (cleanPrompt ? cleanPrompt.slice(0, 80) : `Reflection ${new Date().toISOString().slice(0, 10)}`);

      const { data: inserted, error: insertError } = await insertRecordingWithFallback({
        user_id: userId,
        title: cleanTitle,
        video_url: storagePath,
        duration_seconds: metaCheck.durationSeconds,
        file_size_bytes: uploadedFile.size,
        status: 'uploaded',
        client_recording_id: metaCheck.clientRecordingId,
        media_mime_type: metaCheck.normalizedMime,
        processing_attempts: 0,
        max_processing_attempts: 3,
        metadata: {
          source: sourcePlatform,
          prompt: cleanPrompt || null,
          prompt_category: typeof req.body?.promptCategory === 'string' ? req.body.promptCategory.trim() : 'general',
          client_recording_id: metaCheck.clientRecordingId,
          mime_type: metaCheck.normalizedMime,
        },
      });

      if (insertError) {
        await removeStorageObjectQuietly(uploadedStoragePath);
        uploadedStoragePath = null;

        if (metaCheck.clientRecordingId && isUniqueViolationError(insertError)) {
          const existing = await findExistingByClientRecordingId(userId, metaCheck.clientRecordingId);
          if (existing) {
            return res.status(200).json({
              recording: formatRecordingSummary(existing),
              duplicate: true,
              processingState: deriveProcessingState(existing),
            });
          }
          return res.status(409).json({
            error: 'A recording with this clientRecordingId already exists',
            code: 'DUPLICATE_CLIENT_RECORDING_ID',
          });
        }

        console.error('[API/RECORDINGS UPLOAD DB ERROR]:', insertError.message);
        return res.status(500).json({
          error: `Failed to create recording job: ${insertError.message}`,
          code: 'RECORDING_CREATE_FAILED',
        });
      }

      return res.status(201).json({
        recording: formatRecordingSummary(inserted),
        duplicate: false,
        processingState: deriveProcessingState(inserted),
      });
    } catch (error) {
      if (uploadedStoragePath) {
        await removeStorageObjectQuietly(uploadedStoragePath);
      }
      console.error('[API/RECORDINGS UPLOAD ERROR]:', error);
      return res.status(500).json({ error: error.message || 'Internal Server Error' });
    } finally {
      if (readStream && !readStream.destroyed) {
        try { readStream.destroy(); } catch {}
      }
      for (const f of allFiles) {
        unlinkIfExists(f?.path);
      }
    }
  }
);

app.post('/api/recordings/upload/prepare', async (req, res) => {
  try {
    const userId = resolveUserId(req, res, req.body?.userId);
    if (!userId) return;

    const metaCheck = validateUploadMetadata({
      fileName: req.body?.fileName,
      mimeType: req.body?.mimeType,
      fileSizeBytes: req.body?.fileSizeBytes,
      durationSeconds: req.body?.durationSeconds,
      clientRecordingId: req.body?.clientRecordingId,
      maxUploadBytes,
      maxDurationSeconds,
    });
    if (!metaCheck.ok) {
      return res.status(metaCheck.status).json({
        error: metaCheck.error,
        code: metaCheck.code,
        ...(metaCheck.maxBytes ? { maxBytes: metaCheck.maxBytes } : {}),
      });
    }

    if (metaCheck.clientRecordingId) {
      const existing = await findExistingByClientRecordingId(userId, metaCheck.clientRecordingId);
      if (existing) {
        if (existing.status === 'pending_upload' && verifyStorageOwnershipPath(existing.video_url, userId)) {
          const { data: refreshed, error: refreshErr } = await supabase.storage
            .from('recordings')
            .createSignedUploadUrl(existing.video_url);
          if (refreshErr || !refreshed?.signedUrl) {
            return res.status(502).json({
              error: 'Failed to issue signed upload URL',
              code: 'SIGNED_UPLOAD_FAILED',
            });
          }
          return res.status(200).json({
            recording: formatRecordingSummary(existing),
            duplicate: true,
            processingState: 'awaiting_upload',
            upload: {
              signedUrl: refreshed.signedUrl,
              token: refreshed.token,
              path: refreshed.path || existing.video_url,
              method: 'PUT',
              contentType: existing.media_mime_type || metaCheck.normalizedMime,
            },
          });
        }

        return res.status(200).json({
          recording: formatRecordingSummary(existing),
          duplicate: true,
          processingState: deriveProcessingState(existing),
          upload: null,
        });
      }
    }

    const storagePath = `${userId}/${Date.now()}-${crypto.randomUUID()}${metaCheck.normalizedExt}`;
    const sourcePlatform = resolveClientPlatform(req);
    const cleanPrompt = typeof req.body?.prompt === 'string' ? req.body.prompt.trim().slice(0, 500) : '';
    const cleanTitle = typeof req.body?.title === 'string' && req.body.title.trim()
      ? req.body.title.trim().slice(0, 120)
      : (cleanPrompt ? cleanPrompt.slice(0, 80) : `Reflection ${new Date().toISOString().slice(0, 10)}`);

    const { data: inserted, error: insertError } = await insertRecordingWithFallback({
      user_id: userId,
      title: cleanTitle,
      video_url: storagePath,
      duration_seconds: metaCheck.durationSeconds,
      file_size_bytes: Math.round(Number(req.body.fileSizeBytes)),
      status: 'pending_upload',
      client_recording_id: metaCheck.clientRecordingId,
      media_mime_type: metaCheck.normalizedMime,
      processing_attempts: 0,
      max_processing_attempts: 3,
      metadata: {
        source: sourcePlatform,
        prompt: cleanPrompt || null,
        prompt_category: typeof req.body?.promptCategory === 'string' ? req.body.promptCategory.trim() : 'general',
        client_recording_id: metaCheck.clientRecordingId,
        mime_type: metaCheck.normalizedMime,
      },
    });

    if (insertError) {
      if (metaCheck.clientRecordingId && isUniqueViolationError(insertError)) {
        const existing = await findExistingByClientRecordingId(userId, metaCheck.clientRecordingId);
        if (existing) {
          return res.status(200).json({
            recording: formatRecordingSummary(existing),
            duplicate: true,
            processingState: deriveProcessingState(existing),
            upload: null,
          });
        }
        return res.status(409).json({
          error: 'A recording with this clientRecordingId already exists',
          code: 'DUPLICATE_CLIENT_RECORDING_ID',
        });
      }
      console.error('[API/RECORDINGS PREPARE DB ERROR]:', insertError.message);
      return res.status(500).json({
        error: `Failed to prepare recording upload: ${insertError.message}`,
        code: 'RECORDING_CREATE_FAILED',
      });
    }

    const { data: signedData, error: signedError } = await supabase.storage
      .from('recordings')
      .createSignedUploadUrl(storagePath);

    if (signedError || !signedData?.signedUrl) {
      await supabase.from('recordings').delete().eq('id', inserted.id).eq('user_id', userId);
      console.error('[API/RECORDINGS PREPARE STORAGE ERROR]:', signedError?.message || 'missing URL');
      return res.status(502).json({
        error: 'Failed to create signed upload URL',
        code: 'SIGNED_UPLOAD_FAILED',
      });
    }

    return res.status(201).json({
      recording: formatRecordingSummary(inserted),
      duplicate: false,
      processingState: 'awaiting_upload',
      upload: {
        signedUrl: signedData.signedUrl,
        token: signedData.token,
        path: signedData.path || storagePath,
        method: 'PUT',
        contentType: metaCheck.normalizedMime,
      },
    });
  } catch (error) {
    console.error('[API/RECORDINGS PREPARE ERROR]:', error);
    return res.status(500).json({ error: error.message || 'Internal Server Error' });
  }
});

app.post('/api/recordings/:id/complete', async (req, res) => {
  try {
    const { id } = req.params;
    if (!validateUuid(id)) {
      return res.status(400).json({
        error: 'Invalid recording ID',
        code: 'INVALID_RECORDING_ID',
      });
    }

    let recRes = await supabase
      .from('recordings')
      .select(RECORDINGS_SELECT_FULL)
      .eq('id', id)
      .eq('user_id', req.user.id)
      .maybeSingle();

    if (recRes.error && isMissingColumnError(recRes.error, 'client_recording_id')) {
      recRes = await supabase
        .from('recordings')
        .select(RECORDINGS_SELECT_LEGACY)
        .eq('id', id)
        .eq('user_id', req.user.id)
        .maybeSingle();
    }

    if (recRes.error) throw recRes.error;
    const rec = recRes.data;
    if (!rec) {
      return res.status(404).json({ error: 'Recording not found', code: 'NOT_FOUND' });
    }

    if (rec.status !== 'pending_upload') {
      return res.status(200).json({
        recording: formatRecordingSummary(rec),
        duplicate: true,
        processingState: deriveProcessingState(rec),
      });
    }

    if (!verifyStorageOwnershipPath(rec.video_url, req.user.id)) {
      return res.status(403).json({
        error: 'Invalid storage path',
        code: 'INVALID_STORAGE_PATH',
      });
    }

    const { data: signedUrlData, error: signedUrlError } = await supabase.storage
      .from('recordings')
      .createSignedUrl(rec.video_url, 60);

    if (signedUrlError || !signedUrlData?.signedUrl) {
      return res.status(400).json({
        error: 'Uploaded media object not found in storage',
        code: 'UPLOAD_OBJECT_MISSING',
      });
    }

    const rangeRes = await fetch(signedUrlData.signedUrl, {
      method: 'GET',
      headers: { Range: 'bytes=0-31' },
    });

    if (rangeRes.status === 404 || rangeRes.status === 400) {
      return res.status(400).json({
        error: 'Uploaded media object not found in storage',
        code: 'UPLOAD_OBJECT_MISSING',
      });
    }
    if (!rangeRes.ok) {
      return res.status(502).json({
        error: `Failed to verify uploaded object: ${rangeRes.statusText || rangeRes.status}`,
        code: 'STORAGE_VERIFICATION_FAILED',
      });
    }

    const headerBytes = await readPrefixBytes(rangeRes, 32);
    const totalBytes = parseTotalBytesFromHeaders(rangeRes.headers);

    if (totalBytes === null || !Number.isFinite(totalBytes)) {
      return res.status(502).json({
        error: 'Storage did not report object size for verification',
        code: 'STORAGE_VERIFICATION_FAILED',
      });
    }
    if (totalBytes <= 0 || headerBytes.length === 0) {
      await removeStorageObjectQuietly(rec.video_url);
      return res.status(400).json({
        error: 'Uploaded media object is empty',
        code: 'EMPTY_FILE',
      });
    }
    if (totalBytes > maxUploadBytes) {
      await removeStorageObjectQuietly(rec.video_url);
      return res.status(413).json({
        error: `File exceeds maximum allowed size of ${maxUploadBytes} bytes`,
        code: 'FILE_TOO_LARGE',
        maxBytes: maxUploadBytes,
      });
    }

    const meta = rec.metadata && typeof rec.metadata === 'object' ? rec.metadata : {};
    const declaredMime = rec.media_mime_type || meta.mime_type || '';
    const ext = path.extname(String(rec.video_url || '').split('?')[0]).toLowerCase();
    const headerCheck = validateHeaderBytes(headerBytes, declaredMime, ext);
    if (!headerCheck.ok) {
      await removeStorageObjectQuietly(rec.video_url);
      return res.status(headerCheck.status).json({
        error: headerCheck.error,
        code: headerCheck.code,
      });
    }

    const { data: updated, error: updateError } = await supabase
      .from('recordings')
      .update({
        status: 'uploaded',
        file_size_bytes: totalBytes,
        updated_at: new Date().toISOString(),
      })
      .eq('id', rec.id)
      .eq('user_id', req.user.id)
      .eq('status', 'pending_upload')
      .select('*')
      .maybeSingle();

    if (updateError) throw updateError;
    if (!updated) {
      const { data: fresh } = await supabase
        .from('recordings')
        .select('*')
        .eq('id', rec.id)
        .eq('user_id', req.user.id)
        .maybeSingle();
      if (!fresh) {
        return res.status(404).json({ error: 'Recording not found', code: 'NOT_FOUND' });
      }
      return res.status(200).json({
        recording: formatRecordingSummary(fresh),
        duplicate: true,
        processingState: deriveProcessingState(fresh),
      });
    }

    return res.status(200).json({
      recording: formatRecordingSummary(updated),
      duplicate: false,
      processingState: deriveProcessingState(updated),
    });
  } catch (error) {
    console.error('[API/RECORDINGS COMPLETE ERROR]:', error);
    return res.status(500).json({ error: error.message || 'Internal Server Error' });
  }
});

app.get('/api/recordings', async (req, res) => {
  try {
    const userId = resolveUserId(req, res, req.query.userId);
    if (!userId) return;

    let queryRes = await supabase
      .from('recordings')
      .select(`${RECORDINGS_SELECT_FULL}, feedback (*)`)
      .eq('user_id', userId)
      .order('created_at', { ascending: false })
      .limit(30);

    if (
      queryRes.error &&
      (isMissingColumnError(queryRes.error, 'client_recording_id') ||
        isMissingColumnError(queryRes.error, 'analysis_version'))
    ) {
      queryRes = await supabase
        .from('recordings')
        .select(`${RECORDINGS_SELECT_LEGACY}, feedback (*)`)
        .eq('user_id', userId)
        .order('created_at', { ascending: false })
        .limit(30);
    }

    if (queryRes.error) throw queryRes.error;

    const items = await Promise.all((queryRes.data || []).map(async (row) => {
      const fb = Array.isArray(row.feedback) ? row.feedback[0] || null : row.feedback || null;
      const summary = formatRecordingSummary(row);
      const playbackUrl = await createPlaybackUrl(row);
      return {
        id: row.id,
        title: row.title,
        status: row.status,
        durationSeconds: row.duration_seconds ?? 0,
        createdAt: row.created_at,
        updatedAt: row.updated_at,
        error: resolveRecordingError(row),
        analysis: buildRecordingAnalysisPayload(row, fb),
        clientRecordingId: summary.clientRecordingId,
        processingState: summary.processingState,
        retryable: summary.retryable,
        errorCode: summary.errorCode,
        analysisVersion: summary.analysisVersion,
        attempts: summary.attempts,
        mimeType: summary.mimeType,
        fileSizeBytes: summary.fileSizeBytes,
        playbackUrl,
      };
    }));

    return res.json({ recordings: items });
  } catch (error) {
    console.error('[API/RECORDINGS LIST ERROR]:', error);
    return res.status(500).json({ error: error.message || 'Internal Server Error' });
  }
});

app.get('/api/recordings/:id', async (req, res) => {
  try {
    const { id } = req.params;
    if (!validateUuid(id)) {
      return res.status(400).json({
        error: 'Invalid recording ID',
        code: 'INVALID_RECORDING_ID',
      });
    }

    let recRes = await supabase
      .from('recordings')
      .select(RECORDINGS_SELECT_FULL)
      .eq('id', id)
      .eq('user_id', req.user.id)
      .maybeSingle();

    if (
      recRes.error &&
      (isMissingColumnError(recRes.error, 'client_recording_id') ||
        isMissingColumnError(recRes.error, 'analysis_version'))
    ) {
      recRes = await supabase
        .from('recordings')
        .select(RECORDINGS_SELECT_LEGACY)
        .eq('id', id)
        .eq('user_id', req.user.id)
        .maybeSingle();
    }

    if (recRes.error) throw recRes.error;
    const rec = recRes.data;
    if (!rec) {
      return res.status(404).json({ error: 'Recording not found' });
    }

    const { data: fb, error: fbError } = await supabase
      .from('feedback')
      .select('*')
      .eq('recording_id', rec.id)
      .maybeSingle();

    if (fbError) throw fbError;

    const summary = formatRecordingSummary(rec);
    const playbackUrl = await createPlaybackUrl(rec);

    return res.json({
      id: rec.id,
      title: rec.title,
      status: rec.status,
      durationSeconds: rec.duration_seconds ?? 0,
      createdAt: rec.created_at,
      updatedAt: rec.updated_at,
      error: resolveRecordingError(rec),
      analysis: buildRecordingAnalysisPayload(rec, fb),
      clientRecordingId: summary.clientRecordingId,
      processingState: summary.processingState,
      retryable: summary.retryable,
      errorCode: summary.errorCode,
      analysisVersion: summary.analysisVersion,
      attempts: summary.attempts,
      mimeType: summary.mimeType,
      fileSizeBytes: summary.fileSizeBytes,
      playbackUrl,
    });
  } catch (error) {
    console.error('[API/RECORDINGS GET ERROR]:', error);
    return res.status(500).json({ error: error.message || 'Internal Server Error' });
  }
});

// --- HABITS API ENDPOINTS ---
app.get('/api/habits', async (req, res) => {
  try {
    const userId = resolveUserId(req, res, req.query.userId);
    if (!userId) return;

    const { data: habits, error: habitsError } = await supabase
      .from('habits')
      .select('*')
      .eq('user_id', userId)
      .eq('archived', false)
      .order('created_at', { ascending: true });

    if (habitsError) throw habitsError;

    // Fetch past 14 days of logs
    const fourteenDaysAgo = new Date();
    fourteenDaysAgo.setDate(fourteenDaysAgo.getDate() - 14);
    const startDateStr = fourteenDaysAgo.toISOString().split('T')[0];

    const habitIds = (habits || []).map(h => h.id);
    let logs = [];

    if (habitIds.length > 0) {
      const { data: logsData, error: logsError } = await supabase
        .from('habit_logs')
        .select('*')
        .in('habit_id', habitIds)
        .gte('logged_date', startDateStr)
        .order('logged_date', { ascending: false });

      if (!logsError && logsData) {
        logs = logsData;
      }
    }

    // Compute streaks and stats
    const todayStr = new Date().toISOString().split('T')[0];
    const habitStats = {};

    (habits || []).forEach(habit => {
      const habitLogs = logs.filter(l => l.habit_id === habit.id && l.completed);
      const isCompletedToday = habitLogs.some(l => l.logged_date === todayStr);
      
      // Calculate current streak
      let streak = 0;
      let checkDate = new Date();
      // If not completed today, start checking from yesterday
      if (!isCompletedToday) {
        checkDate.setDate(checkDate.getDate() - 1);
      }

      for (let i = 0; i < 30; i++) {
        const dStr = checkDate.toISOString().split('T')[0];
        const log = habitLogs.find(l => l.logged_date === dStr);
        if (log && log.completed) {
          streak++;
          checkDate.setDate(checkDate.getDate() - 1);
        } else {
          break;
        }
      }

      habitStats[habit.id] = {
        streak,
        completedToday: isCompletedToday,
        totalCompletions: habitLogs.length
      };
    });

    res.json({ habits: habits || [], logs, stats: habitStats });
  } catch (error) {
    console.error('[API/HABITS GET ERROR]:', error);
    res.status(500).json({ error: error.message || 'Internal Server Error' });
  }
});

app.post('/api/habits', async (req, res) => {
  try {
    const { userId: suppliedUserId, name, description = '', category = 'growth', frequency = 'daily', target_days = 7, color = '#10B981', icon = 'CheckCircle' } = req.body;

    if (!name) {
      return res.status(400).json({ error: 'name is required' });
    }

    const userId = resolveUserId(req, res, suppliedUserId);
    if (!userId) return;

    const { data, error } = await supabase
      .from('habits')
      .insert({
        user_id: userId,
        name,
        description,
        category,
        frequency,
        target_days,
        color,
        icon,
        archived: false
      })
      .select()
      .single();

    if (error) throw error;
    res.status(201).json(data);
  } catch (error) {
    console.error('[API/HABITS POST ERROR]:', error);
    res.status(500).json({ error: error.message || 'Internal Server Error' });
  }
});

app.put('/api/habits/:id', async (req, res) => {
  try {
    const { id } = req.params;
    const { name, description, category, color, icon, archived } = req.body;

    const updates = { updated_at: new Date().toISOString() };
    if (name !== undefined) updates.name = name;
    if (description !== undefined) updates.description = description;
    if (category !== undefined) updates.category = category;
    if (color !== undefined) updates.color = color;
    if (icon !== undefined) updates.icon = icon;
    if (archived !== undefined) updates.archived = archived;

    const { data, error } = await supabase
      .from('habits')
      .update(updates)
      .eq('id', id)
      .eq('user_id', req.user.id)
      .select()
      .single();

    if (error) {
      if (error.code === 'PGRST116') {
        return res.status(404).json({ error: 'Habit not found' });
      }
      throw error;
    }
    res.json(data);
  } catch (error) {
    console.error('[API/HABITS PUT ERROR]:', error);
    res.status(500).json({ error: error.message || 'Internal Server Error' });
  }
});

app.post('/api/habits/log', async (req, res) => {
  try {
    const { userId: suppliedUserId, habitId, completed = true, note = '', loggedDate } = req.body;

    if (!habitId) {
      return res.status(400).json({ error: 'habitId is required' });
    }

    const userId = resolveUserId(req, res, suppliedUserId);
    if (!userId) return;

    // Confirm the habit belongs to the authenticated user before writing a log row.
    const { data: habit, error: habitError } = await supabase
      .from('habits')
      .select('id')
      .eq('id', habitId)
      .eq('user_id', userId)
      .maybeSingle();

    if (habitError) throw habitError;
    if (!habit) {
      return res.status(404).json({ error: 'Habit not found' });
    }

    const targetDate = loggedDate || new Date().toISOString().split('T')[0];

    const { data, error } = await supabase
      .from('habit_logs')
      .upsert({
        user_id: userId,
        habit_id: habitId,
        completed,
        note,
        logged_date: targetDate
      }, {
        onConflict: 'habit_id,logged_date'
      })
      .select()
      .single();

    if (error) throw error;
    res.json(data);
  } catch (error) {
    console.error('[API/HABITS/LOG ERROR]:', error);
    res.status(500).json({ error: error.message || 'Internal Server Error' });
  }
});

// --- INSIGHTS API ENDPOINT ---
app.get('/api/insights', async (req, res) => {
  try {
    const userId = resolveUserId(req, res, req.query.userId);
    if (!userId) return;

    const context = await assembleUserContext(userId);

    const insights = {
      greeting: `Welcome back, ${context.name}!`,
      habitSummary: context.habitSummary,
      speechScores: context.recentScores,
      goals: context.goals,
      anchors: context.anchors,
      dailyNudge: context.recentScores?.clarity != null
        ? `In your last session, your vocal clarity was ${context.recentScores.clarity}/100. Practice a 60-second reflection video today!`
        : "Record a quick 60-second video reflection today to track your vocal presence and authenticity.",
      reflectionPrompt: "What is one key victory or lesson from today that aligns with your core goals?"
    };

    res.json(insights);
  } catch (error) {
    console.error('[API/INSIGHTS ERROR]:', error);
    res.status(500).json({ error: error.message || 'Internal Server Error' });
  }
});

// --- PROFILE CONTEXT API ENDPOINTS ---
app.get('/api/profile/context', async (req, res) => {
  try {
    const userId = resolveUserId(req, res, req.query.userId);
    if (!userId) return;

    const { data: profile, error } = await supabase
      .from('profiles')
      .select('id, full_name, bio, goals, anchors, avatar_url')
      .eq('id', userId)
      .single();

    if (error) throw error;
    res.json(profile);
  } catch (error) {
    console.error('[API/PROFILE/CONTEXT GET ERROR]:', error);
    res.status(500).json({ error: error.message || 'Internal Server Error' });
  }
});

app.post('/api/profile/context', async (req, res) => {
  try {
    const { userId: suppliedUserId, goals, anchors, bio, full_name } = req.body;
    const userId = resolveUserId(req, res, suppliedUserId);
    if (!userId) return;

    const updates = { updated_at: new Date().toISOString() };
    if (goals !== undefined) updates.goals = goals;
    if (anchors !== undefined) updates.anchors = anchors;
    if (bio !== undefined) updates.bio = bio;
    if (full_name !== undefined) updates.full_name = full_name;

    const { data, error } = await supabase
      .from('profiles')
      .update(updates)
      .eq('id', userId)
      .select()
      .single();

    if (error) throw error;
    res.json(data);
  } catch (error) {
    console.error('[API/PROFILE/CONTEXT POST ERROR]:', error);
    res.status(500).json({ error: error.message || 'Internal Server Error' });
  }
});

// --- REFLECTION MEMORIES API ENDPOINTS ---
app.get('/api/memories', async (req, res) => {
  try {
    const userId = resolveUserId(req, res, req.query.userId);
    if (!userId) return;

    const { data, error } = await supabase
      .from('reflections_memories')
      .select('*')
      .eq('user_id', userId)
      .order('created_at', { ascending: false });

    if (error) throw error;
    res.json(data || []);
  } catch (error) {
    console.error('[API/MEMORIES GET ERROR]:', error);
    res.status(500).json({ error: error.message || 'Internal Server Error' });
  }
});

app.post('/api/memories', async (req, res) => {
  try {
    const { userId: suppliedUserId, title, content, category = 'reflection', tags = [] } = req.body;
    if (!title || !content) {
      return res.status(400).json({ error: 'title and content are required' });
    }

    const userId = resolveUserId(req, res, suppliedUserId);
    if (!userId) return;

    const { data, error } = await supabase
      .from('reflections_memories')
      .insert({
        user_id: userId,
        title,
        content,
        category,
        tags
      })
      .select()
      .single();

    if (error) throw error;
    res.status(201).json(data);
  } catch (error) {
    console.error('[API/MEMORIES POST ERROR]:', error);
    res.status(500).json({ error: error.message || 'Internal Server Error' });
  }
});

app.delete('/api/memories/:id', async (req, res) => {
  try {
    const { id } = req.params;
    const { data, error } = await supabase
      .from('reflections_memories')
      .delete()
      .eq('id', id)
      .eq('user_id', req.user.id)
      .select('id');

    if (error) throw error;
    if (!data || data.length === 0) {
      return res.status(404).json({ error: 'Memory not found' });
    }
    res.json({ success: true, message: 'Memory deleted' });
  } catch (error) {
    console.error('[API/MEMORIES DELETE ERROR]:', error);
    res.status(500).json({ error: error.message || 'Internal Server Error' });
  }
});

let server = null;

if (require.main === module) {
  
// Anam avatar session token (server-side only; never expose ANAM_API_KEY to client)
app.post('/api/anam/session-token', async (req, res) => {
  const apiKey = process.env.ANAM_API_KEY;
  if (!apiKey) {
    return res.status(500).json({ error: 'ANAM_API_KEY is not configured on the server' });
  }

  try {
    const response = await fetch('https://api.anam.ai/v1/auth/session-token', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${apiKey}`,
      },
      body: JSON.stringify({
        personaConfig: {
          personaId: process.env.ANAM_PERSONA_ID || '6104f21d-60da-4823-a425-c7f0c6584eb9',
        },
      }),
    });

    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
      console.error('Anam session token error:', response.status, data?.message || data?.error || data);
      return res.status(response.status).json({
        error: data?.message || data?.error || 'Failed to create Anam session token',
      });
    }

    return res.json({ sessionToken: data.sessionToken });
  } catch (error) {
    console.error('Anam session token request failed:', error);
    return res.status(500).json({ error: 'Failed to create Anam session token' });
  }
});

server = app.listen(port, host, () => {
    console.log(`Local processor listening at http://${host}:${port}`);
    console.log(`Environment: ${process.env.NODE_ENV || 'development'}`);
    console.log(`Background queue: ${enableQueue ? 'enabled' : 'disabled'}`);
  });

  server.on('error', (err) => {
    if (err.code === 'EADDRINUSE') {
      console.error(`Port ${port} is already in use. Set PORT to a free port.`);
    } else {
      console.error('Server failed to start:', err);
    }
    process.exit(1);
  });

  process.on('SIGINT', () => shutdown('SIGINT'));
  process.on('SIGTERM', () => shutdown('SIGTERM'));
}

async function shutdown(signal) {
  console.log(`${signal} received, shutting down.`);
  for (const child of activeChildren) {
    try { child.kill('SIGTERM'); } catch (e) {}
  }
  if (activeJobId) {
    try {
      await supabase
        .from('recordings')
        .update({
          status: 'uploaded',
          processing_worker_id: null,
          processing_started_at: null,
          processing_lease_until: null,
          updated_at: new Date().toISOString(),
        })
        .eq('id', activeJobId)
        .eq('processing_worker_id', workerId)
        .eq('status', 'processing');
    } catch {}
  }
  if (!server) return;
  server.close(() => process.exit(0));
  setTimeout(() => process.exit(1), 10000).unref();
}

// Exported for tests; the server only listens when this file is run directly.
module.exports = {
  app,
  setSupabaseClient: (client) => {
    supabase = client;
    authCache.clear();
    claimedPlaySessions.clear();
  },
  getWorkerId: () => workerId,
  claimNextJob,
  recoverExpiredLeases,
  renewLease,
  verifyWorkerOwnership,
  completeRecordingWithOwnership,
  finalizeRecordingFailure,
  cleanupExpiredStorageVideos,
  normalizeStorageObjectPath,
  parseLastJsonObject,
  analyzeTextSentiment,
  assembleUserContext,
  buildCompanionPrompt,
  buildRecordingAnalysisPayload,
  processRecording,
  shutdown,
  setActiveJobIdForTest: (id) => { activeJobId = id; },
  clearAuthCacheForTest: () => authCache.clear(),
  getAuthCacheKeysForTest: () => Array.from(authCache.keys()),
  setAuthCacheTtlMsForTest: (ms) => {
    authCacheTtlMs = Math.max(0, Math.min(MAX_AUTH_CACHE_TTL_MS, Math.trunc(Number(ms) || 0)));
    authCache.clear();
  },
  AUTH_CACHE_TTL_DEFAULT_MS: 15 * 1000,
};
