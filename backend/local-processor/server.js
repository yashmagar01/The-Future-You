const crypto = require('crypto');
const express = require('express');
const { createClient } = require('@supabase/supabase-js');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn } = require('child_process');
// const fetch = require('node-fetch'); // Native fetch is available in Node 18+
const cors = require('cors');
const multer = require('multer');
const { SCORE_WEIGHTS, computeScores } = require('./scoring');
const { computeCanonicalLeaderboardXp, validatePlayScorePayload } = require('./playValidation');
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
const corsOrigins = (process.env.CORS_ORIGINS || '')
  .split(',')
  .map(origin => origin.trim())
  .filter(Boolean);

// Middleware
app.use(corsOrigins.length > 0 ? cors({ origin: corsOrigins }) : cors());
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

async function completeRecordingWithOwnership(recordingId, feedbackData) {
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

  const { data: updatedRow, error: statusError } = await supabase
    .from('recordings')
    .update({
      status: 'completed',
      processing_worker_id: null,
      processing_lease_until: null,
      updated_at: new Date().toISOString(),
    })
    .eq('id', recordingId)
    .eq('processing_worker_id', workerId)
    .eq('status', 'processing')
    .select('id')
    .maybeSingle();

  if (statusError) {
    throw new Error(`Failed to mark recording completed: ${statusError.message}`);
  }
  if (!updatedRow) {
    console.warn(`[${workerId}] Lost ownership before completion status update for ${recordingId}.`);
    return { completed: false, stale: true };
  }
  return { completed: true, stale: false };
}

async function finalizeRecordingFailure(recordingId, failureReason = null) {
  const cleanReason =
    typeof failureReason === 'string' && failureReason.trim()
      ? failureReason.trim().slice(0, 300)
      : null;
  const updatePayload = {
    status: 'failed',
    processing_worker_id: null,
    processing_lease_until: null,
    updated_at: new Date().toISOString(),
  };

  if (cleanReason) {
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
        failure_reason: cleanReason,
      };
    }
  }

  const { error } = await supabase
    .from('recordings')
    .update(updatePayload)
    .eq('id', recordingId)
    .eq('processing_worker_id', workerId)
    .eq('status', 'processing');

  if (error) {
    console.error(`[${workerId}] Failed to mark ${recordingId} failed:`, error.message);
  }
}

async function processRecording(recording_id, video_path) {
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
  try {
    // 1. Download video/audio from Supabase preserving source extension
    console.log(`Downloading media from: ${video_path}`);
    const storagePath = normalizeStorageObjectPath(video_path) || String(video_path || '');
    const rawExt = path.extname(storagePath.split('?')[0] || '').toLowerCase();
    const safeExt = /^\.[a-z0-9]{2,5}$/.test(rawExt) ? rawExt : '.mp4';

    // Create a signed URL for downloading (valid for 60 seconds)
    const { data: signedUrlData, error: signedUrlError } = await supabase
      .storage
      .from('recordings')
      .createSignedUrl(storagePath, 60);

    if (signedUrlError) {
      throw new Error(`Failed to create signed URL: ${signedUrlError.message}`);
    }

    const videoUrl = signedUrlData.signedUrl;
    localVideoPath = path.join(tmpDir, `${recording_id}${safeExt}`);

    const response = await fetch(videoUrl);
    if (!response.ok) {
        throw new Error(`Failed to download video: ${response.statusText}`);
    }
    
    const fileStream = fs.createWriteStream(localVideoPath);
    const { Readable } = require('stream');
    // @ts-ignore
    const nodeStream = Readable.fromWeb(response.body);

    await new Promise((resolve, reject) => {
        nodeStream.pipe(fileStream);
        nodeStream.on('error', reject);
        fileStream.on('finish', resolve);
    });

    console.log(`Video saved to: ${localVideoPath}`);

    // 2. Spawn Python worker
    console.log('Spawning Python worker...');

    // UPDATED: Using worker_whisper.py
    const pythonProcess = spawnPython([path.join(__dirname, 'worker_whisper.py'), localVideoPath, String(recording_id)]);
    activeChildProcess = pythonProcess;

    let pythonData = '';
    let pythonError = '';

    pythonProcess.stdout.on('data', (data) => {
      console.log(`Python stdout: ${data}`);
      pythonData += data.toString();
    });

    pythonProcess.stderr.on('data', (data) => {
      console.error(`Python stderr: ${data}`);
      pythonError += data.toString();
    });

    await new Promise((resolve, reject) => {
        pythonProcess.on('close', async (code) => {
          console.log(`Python worker exited with code ${code}`);
          
          // Cleanup deferred to after detailed analysis


          if (code === 0) {
            try {
              const results = JSON.parse(pythonData);
              console.log('Analysis results parsed successfully.');

              // Tone Analysis (null when unmeasured; structure stays gated in scoring.js)
              let toneScore = null;
              let sentimentLabel = "Unavailable";
              let detectedEmotions = []; // Store all detected emotions for frontend

              try {
                if (results.transcript && results.transcript.trim().length > 0) {
                    const emotionClassifier = await getEmotionModel();

                    // Multi-Emotion Analysis (replaced binary sentiment)
                    const textToAnalyze = results.transcript.substring(0, 1500);
                    const emotionOutput = await emotionClassifier(textToAnalyze);

                    if (emotionOutput && emotionOutput.length > 0) {
                        const emotionWeights = {
                            'joy': 1.0,
                            'love': 0.9,
                            'optimism': 0.8,
                            'trust': 0.7,
                            'anticipation': 0.6,
                            'surprise': 0.5,
                            'sadness': 0.3,
                            'fear': 0.25,
                            'pessimism': 0.2,
                            'disgust': 0.15,
                            'anger': 0.1
                        };

                        let weightedSum = 0;
                        let totalWeight = 0;

                        for (const emotion of emotionOutput) {
                            const weight = emotionWeights[emotion.label] || 0.5;
                            if (emotion.score > 0.1) {
                                detectedEmotions.push({ label: emotion.label, confidence: Math.round(emotion.score * 100) });
                                weightedSum += emotion.score * weight;
                                totalWeight += emotion.score;
                            }
                        }

                        if (totalWeight > 0) {
                            const normalizedScore = weightedSum / totalWeight;
                            toneScore = Math.round(50 + (normalizedScore * 50));
                        }

                        const dominant = emotionOutput[0];
                        sentimentLabel = dominant.label.charAt(0).toUpperCase() + dominant.label.slice(1);

                        if (detectedEmotions.length > 0) {
                            console.log(`Detected emotions: ${detectedEmotions.map(e => `${e.label}(${e.confidence}%)`).join(', ')}`);
                        }
                    }
                }
              } catch (sentimentError) {
                console.error("Emotion Analysis Failed:", sentimentError);
              }

              // ==========================================
              // PHASE 2: ADVANCED AI ENGINE (v1.6.5)
              // ==========================================
              let advancedMetrics = null;
              if (!leaseLost) {
                const transcriptPath = path.join(tmpDir, `${recording_id}_transcript.txt`);
                
                try {
                    console.log("Starting Phase 2 Advanced Analysis...");
                    
                    // 1. Save transcript to temp file
                    fs.writeFileSync(transcriptPath, results.transcript || "");
                    
                    // 2. Spawn Advanced Python Engine
                    const advancedArgs = [
                        path.join(__dirname, '..', 'ai_engine', 'main.py'),
                        '--video', localVideoPath,
                        '--transcript-file', transcriptPath,
                    ];
                    if (toneScore != null) {
                        advancedArgs.push('--sentiment', String(toneScore));
                    }
                    const advancedProcess = spawnPython(advancedArgs);
                    activeChildProcess = advancedProcess;

                    let advancedData = '';
                    let advancedError = '';

                    advancedProcess.stdout.on('data', (data) => { advancedData += data.toString(); });
                    
                    // Stream stderr to console for real-time feedback
                    advancedProcess.stderr.on('data', (data) => { 
                        const msg = data.toString();
                        advancedError += msg;
                        console.error(`[Advanced AI] ${msg.trim()}`); 
                    });

                    await new Promise((resolve) => {
                        advancedProcess.on('close', (code) => {
                            if (code === 0 && advancedData) {
                                try {
                                    advancedMetrics = JSON.parse(advancedData);
                                    console.log("Advanced AI Analysis Complete.");
                                } catch (e) {
                                    console.error("Failed to parse Advanced AI output:", e);
                                }
                            } else {
                                console.error("Advanced AI failed:", advancedError);
                            }
                            resolve();
                        });
                    });

                } catch (advError) {
                    console.error("Advanced AI Pipeline Error:", advError);
                    // Non-blocking: we proceed with Phase 1 metrics if this fails
                } finally {
                    // Cleanup transcript file
                    try { if (fs.existsSync(transcriptPath)) fs.unlinkSync(transcriptPath); } catch (e) {}
                }
              }

              // Compute canonical 4-metric overall & sub-scores AFTER Phase 2 completes
              const scored = computeScores(results, {
                toneScore,
                advancedMetrics,
              });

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
                      ? "Insufficient observations"
                      : scored.pacingScore == null
                      ? "Unavailable"
                      : (scored.wpm < 120 ? "Too slow" : (scored.wpm > 160 ? "Too fast" : "Perfect")),
                    words_per_minute: scored.wpm,
                    consistency_penalty: scored.consistencyPenalty != null ? Math.round(scored.consistencyPenalty) : null,
                  },
                  sentiment: {
                    score: sentimentLabel,
                    confidence_level: detectedEmotions[0] ? `${detectedEmotions[0].confidence}%` : "Unavailable",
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
                    version: 'v2.1-4metric',
                    weights: SCORE_WEIGHTS,
                    phase2_integrated: scored.phase2Integrated,
                    pace_variance_available: scored.paceVarianceAvailable,
                    structure_validated: false,
                  },
                  transcript: results.transcript,
                  word_timestamps: results.word_timestamps || [],
                  timeline: results.timeline || [],
                },
              };

              if (leaseLost) {
                console.warn(`[${workerId}] Skipping write for ${recording_id}: lease lost.`);
                try { if (fs.existsSync(localVideoPath)) fs.unlinkSync(localVideoPath); } catch (e) {}
                resolve();
                return;
              }

              const writeRes = await completeRecordingWithOwnership(recording_id, feedbackData);
              if (writeRes.completed) {
                console.log('Processing completed successfully.');
              }
              
              // SUCCESS CLEANUP
              try { if (fs.existsSync(localVideoPath)) fs.unlinkSync(localVideoPath); } catch (e) {}

              resolve();


            } catch (parseError) {
              console.error('Error parsing/persisting results:', parseError);
              await finalizeRecordingFailure(recording_id, 'Failed to parse or store analysis results.');
              // ERROR CLEANUP 1
              try { if (fs.existsSync(localVideoPath)) fs.unlinkSync(localVideoPath); } catch (e) {}
              reject(parseError);
            }
          } else {
            console.error('Worker failed with code:', code);
            await finalizeRecordingFailure(recording_id, `Analysis worker exited with code ${code}.`);
            // ERROR CLEANUP 2
            try { if (fs.existsSync(localVideoPath)) fs.unlinkSync(localVideoPath); } catch (e) {}
            reject(new Error(`Worker failed with code ${code}: ${pythonError}`));
          }
        });
    });

  } catch (error) {
    console.error('Processing error:', error);
    await finalizeRecordingFailure(recording_id, 'Processing failed before analysis completed.');
  } finally {
    clearInterval(heartbeatTimer);
  }
}

// Worker queue coordination: lease-based atomic claim & stale-job recovery
const workerId = process.env.WORKER_ID || `${os.hostname()}-${process.pid}`;
const workerLeaseMs = Number(process.env.WORKER_LEASE_MS) || 15 * 60 * 1000;
const retentionHours = Number(process.env.VIDEO_RETENTION_HOURS) || 48;
let lastRetentionSweepAt = 0;

async function recoverExpiredLeases() {
  const nowIso = new Date().toISOString();
  const { error } = await supabase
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

  if (error && !String(error.message || '').includes('processing_lease_until')) {
    console.error('Error recovering expired leases:', error);
  }
}

async function claimNextJob() {
  await recoverExpiredLeases();

  const { data: candidates, error } = await supabase
    .from('recordings')
    .select('id, video_url')
    .eq('status', 'uploaded')
    .order('created_at', { ascending: true })
    .limit(1);

  if (error) {
    console.error('Error fetching job:', error);
    return { job: null, lostRace: false };
  }

  const candidate = Array.isArray(candidates) ? candidates[0] : null;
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
    .select('id, video_url')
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
        await processRecording(job.id, job.video_url);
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
    if (recentRecordings && recentRecordings.length > 0 && recentRecordings[0].feedback && recentRecordings[0].feedback.length > 0) {
      const fb = recentRecordings[0].feedback[0];
      context.recentScores = {
        overall: fb.overall_score,
        clarity: fb.clarity_score,
        pace: fb.pace_score,
        tone: fb.tone_score,
        confidence: fb.confidence_score,
        strengths: fb.strengths || [],
        improvements: fb.improvements || []
      };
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
    speechSection = `Latest Reflection Scores: Overall: ${context.recentScores.overall}/100, Clarity: ${context.recentScores.clarity}/100, Pace: ${context.recentScores.pace}/100, Confidence: ${context.recentScores.confidence}/100, Tone: ${context.recentScores.tone}/100.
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

// --- RECORDINGS UPLOAD & ANALYSIS SYNC API (Native Android & Authenticated Clients) ---
const ALLOWED_AUDIO_VIDEO_EXTS = new Set(['.m4a', '.mp4', '.aac', '.wav', '.3gp', '.ogg', '.webm', '.mov']);
const uploadMiddleware = multer({
  dest: uploadsDir,
  limits: { fileSize: 100 * 1024 * 1024 },
});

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

  return {
    overallScore: feedbackRow.overall_score ?? null,
    clarityScore: feedbackRow.clarity_score ?? null,
    paceScore: feedbackRow.pace_score ?? null,
    toneScore: feedbackRow.tone_score ?? null,
    confidenceScore: feedbackRow.confidence_score ?? null,
    energyScore: feedbackRow.energy_score ?? null,
    structureScore: feedbackRow.structure_score ?? null,
    experimentalCoherenceScore: insights?.sentiment?.experimental_coherence_score ?? null,
    fillerWordsCount: feedbackRow.filler_words_count ?? 0,
    stutterCount: feedbackRow.stutter_count ?? 0,
    wordsPerMinute: insights?.clarity?.wpm ?? insights?.pacing?.words_per_minute ?? 0,
    transcript: typeof insights?.transcript === 'string' ? insights.transcript : '',
    strengths: Array.isArray(feedbackRow.strengths) ? feedbackRow.strengths : [],
    improvements: Array.isArray(feedbackRow.improvements) ? feedbackRow.improvements : [],
    unavailableMetrics,
    recordingId: recordingRow.id,
  };
}

app.post(
  '/api/recordings/upload',
  (req, res, next) => {
    uploadMiddleware.single('audio')(req, res, (err) => {
      if (err) {
        return res.status(400).json({ error: err.message || 'Invalid multipart upload' });
      }
      return next();
    });
  },
  async (req, res) => {
    const uploadedFile = req.file;
    try {
      const userId = resolveUserId(req, res, req.body?.userId);
      if (!userId) return;

      if (!uploadedFile) {
        return res.status(400).json({ error: 'audio file field is required' });
      }

      const rawExt = path.extname(uploadedFile.originalname || '').toLowerCase();
      const ext = ALLOWED_AUDIO_VIDEO_EXTS.has(rawExt) ? rawExt : '.m4a';
      const storagePath = `${userId}/${Date.now()}-${path.basename(uploadedFile.filename)}${ext}`;
      const fileBuffer = fs.readFileSync(uploadedFile.path);

      const { error: uploadError } = await supabase.storage
        .from('recordings')
        .upload(storagePath, fileBuffer, {
          contentType: uploadedFile.mimetype || 'audio/mp4',
          upsert: false,
        });

      if (uploadError) {
        console.error('[API/RECORDINGS UPLOAD STORAGE ERROR]:', uploadError.message);
        return res.status(502).json({ error: `Storage upload failed: ${uploadError.message}` });
      }

      const parsedDuration = Math.max(0, Math.round(Number(req.body?.durationSeconds) || 0));
      const cleanPrompt = typeof req.body?.prompt === 'string' ? req.body.prompt.trim().slice(0, 500) : '';
      const cleanTitle = typeof req.body?.title === 'string' && req.body.title.trim()
        ? req.body.title.trim().slice(0, 120)
        : (cleanPrompt ? cleanPrompt.slice(0, 80) : `Mobile Reflection ${new Date().toISOString().slice(0, 10)}`);

      const { data: inserted, error: insertError } = await supabase
        .from('recordings')
        .insert({
          user_id: userId,
          title: cleanTitle,
          video_url: storagePath,
          duration_seconds: parsedDuration,
          file_size_bytes: uploadedFile.size || fileBuffer.length,
          status: 'uploaded',
          metadata: {
            source: 'android',
            prompt: cleanPrompt || null,
            prompt_category: typeof req.body?.promptCategory === 'string' ? req.body.promptCategory.trim() : 'general',
            client_recording_id: typeof req.body?.clientRecordingId === 'string' ? req.body.clientRecordingId.trim() : null,
            mime_type: uploadedFile.mimetype || 'audio/mp4',
          },
        })
        .select('id, status, title, video_url, duration_seconds, created_at')
        .single();

      if (insertError) {
        console.error('[API/RECORDINGS UPLOAD DB ERROR]:', insertError.message);
        return res.status(500).json({ error: `Failed to create recording job: ${insertError.message}` });
      }

      return res.status(201).json({
        recording: {
          id: inserted.id,
          status: inserted.status,
          title: inserted.title,
          storagePath: inserted.video_url,
          durationSeconds: inserted.duration_seconds ?? parsedDuration,
          createdAt: inserted.created_at,
        },
      });
    } catch (error) {
      console.error('[API/RECORDINGS UPLOAD ERROR]:', error);
      return res.status(500).json({ error: error.message || 'Internal Server Error' });
    } finally {
      if (uploadedFile?.path && fs.existsSync(uploadedFile.path)) {
        try { fs.unlinkSync(uploadedFile.path); } catch {}
      }
    }
  }
);

app.get('/api/recordings', async (req, res) => {
  try {
    const userId = resolveUserId(req, res, req.query.userId);
    if (!userId) return;

    const { data, error } = await supabase
      .from('recordings')
      .select('id, title, status, duration_seconds, created_at, updated_at, metadata, feedback (*)')
      .eq('user_id', userId)
      .order('created_at', { ascending: false })
      .limit(30);

    if (error) throw error;

    const items = (data || []).map((row) => {
      const fb = Array.isArray(row.feedback) ? row.feedback[0] || null : row.feedback || null;
      return {
        id: row.id,
        title: row.title,
        status: row.status,
        durationSeconds: row.duration_seconds ?? 0,
        createdAt: row.created_at,
        updatedAt: row.updated_at,
        error: resolveRecordingError(row),
        analysis: buildRecordingAnalysisPayload(row, fb),
      };
    });

    return res.json({ recordings: items });
  } catch (error) {
    console.error('[API/RECORDINGS LIST ERROR]:', error);
    return res.status(500).json({ error: error.message || 'Internal Server Error' });
  }
});

app.get('/api/recordings/:id', async (req, res) => {
  try {
    const { id } = req.params;
    const { data: rec, error: recError } = await supabase
      .from('recordings')
      .select('id, user_id, title, status, duration_seconds, created_at, updated_at, metadata')
      .eq('id', id)
      .eq('user_id', req.user.id)
      .maybeSingle();

    if (recError) throw recError;
    if (!rec) {
      return res.status(404).json({ error: 'Recording not found' });
    }

    const { data: fb, error: fbError } = await supabase
      .from('feedback')
      .select('*')
      .eq('recording_id', rec.id)
      .maybeSingle();

    if (fbError) throw fbError;

    return res.json({
      id: rec.id,
      title: rec.title,
      status: rec.status,
      durationSeconds: rec.duration_seconds ?? 0,
      createdAt: rec.created_at,
      updatedAt: rec.updated_at,
      error: resolveRecordingError(rec),
      analysis: buildRecordingAnalysisPayload(rec, fb),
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
      dailyNudge: context.recentScores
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
