// Authentication and per-user isolation tests for server.js.
// The Supabase client is mocked; no real project, users or rows are touched.
import crypto from 'crypto';
import fs from 'fs';
import path from 'path';
import { afterAll, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';

// Dummy credentials so server.js can create its (immediately replaced) client.
process.env.SUPABASE_URL = process.env.SUPABASE_URL || 'http://127.0.0.1:54321';
process.env.SUPABASE_SERVICE_ROLE_KEY = process.env.SUPABASE_SERVICE_ROLE_KEY || 'test-service-role-key';
process.env.GEMINI_API_KEY = '';
process.env.ENABLE_QUEUE = 'false';

// Imported after the env is set so the server never loads real credentials.
const { default: serverModule } = await import('../server.js');
const {
  app,
  setSupabaseClient,
  clearAuthCacheForTest,
  getAuthCacheKeysForTest,
  setAuthCacheTtlMsForTest,
  parseLastJsonObject,
  analyzeTextSentiment,
  assembleUserContext,
  buildCompanionPrompt,
  buildRecordingAnalysisPayload,
} = serverModule;

const VALID_MP4_BYTES = new Uint8Array([
  0x00, 0x00, 0x00, 0x18, 0x66, 0x74, 0x79, 0x70,
  0x6d, 0x70, 0x34, 0x32, 0x00, 0x00, 0x00, 0x00,
  ...new Array(48).fill(0x07),
]);
const VALID_WEBM_BYTES = new Uint8Array([
  0x1a, 0x45, 0xdf, 0xa3, 0x9f, 0x42, 0x86, 0x81,
  ...new Array(40).fill(0x01),
]);
const UPLOADS_DIR = path.resolve(process.cwd(), 'uploads');

const TOKENS = {
  'token-a': { id: 'user-a', email: 'a@example.test' },
  'token-b': { id: 'user-b', email: 'b@example.test' },
  'token-c': { id: 'user-c', email: 'c@example.test' },
};

function seed() {
  return {
    profiles: [
      { id: 'user-a', full_name: 'Alice', email: 'a@example.test', bio: 'Private A bio', goals: ['A goal'], anchors: ['A anchor'], avatar_url: null },
      { id: 'user-b', full_name: 'Bob', email: 'b@example.test', bio: 'Private B bio', goals: ['B goal'], anchors: ['B anchor'], avatar_url: null },
      { id: 'user-c', full_name: 'c@example.test', email: 'c@example.test', bio: 'Private C bio', goals: ['C goal'], anchors: ['C anchor'], avatar_url: null },
    ],
    habits: [
      { id: 'habit-a', user_id: 'user-a', name: 'A habit', archived: false, created_at: '2026-01-01' },
      { id: 'habit-b', user_id: 'user-b', name: 'B habit', archived: false, created_at: '2026-01-02' },
    ],
    habit_logs: [],
    reflections_memories: [
      { id: 'memory-a', user_id: 'user-a', title: 'A memory', content: 'A content', category: 'reflection', tags: [], created_at: '2026-01-01' },
      { id: 'memory-b', user_id: 'user-b', title: 'B memory', content: 'B content', category: 'reflection', tags: [], created_at: '2026-01-02' },
    ],
    recordings: [],
    feedback: [],
    storageUploads: [],
    companion_messages: [],
    play_scores: [],
    play_score_sessions: [],
    server_reward_ledger: [],
  };
}

let mockDbFlags = {
  failNextPlayScoreInsert: false,
  failNextRpc: false,
  rpcMissing: false,
  failNextRecordingInsert: false,
  simulateRecordingUniqueViolation: false,
};

let db = seed();
let mock;
let server;
let baseUrl;

// Minimal chainable PostgREST-style mock covering the queries server.js uses.
function createMockSupabase() {
  return {
    auth: {
      getUser: async (token) => {
        const user = TOKENS[token];
        return user
          ? { data: { user }, error: null }
          : { data: { user: null }, error: { message: 'invalid token' } };
      },
    },
    storage: {
      from: (bucket) => ({
        upload: async (storagePath, body, options) => {
          let byteCount = 0;
          if (body && typeof body.on === 'function') {
            const chunks = [];
            await new Promise((resolve, reject) => {
              body.on('data', (chunk) => chunks.push(Buffer.from(chunk)));
              body.on('end', resolve);
              body.on('error', reject);
            });
            byteCount = Buffer.concat(chunks).length;
          } else {
            byteCount = body?.length || 0;
          }
          db.storageUploads.push({
            bucket,
            storagePath,
            bytes: byteCount,
            contentType: options?.contentType,
            duplex: options?.duplex,
          });
          return { data: { path: storagePath }, error: null };
        },
        createSignedUploadUrl: async (storagePath) => ({
          data: {
            signedUrl: `https://storage.test/upload/sign/recordings/${storagePath}?token=mock-token`,
            token: 'mock-token',
            path: storagePath,
          },
          error: null,
        }),
        createSignedUrl: async (storagePath, expiresIn) => ({
          data: {
            signedUrl: `https://storage.test/object/sign/recordings/${storagePath}?exp=${expiresIn}`,
          },
          error: null,
        }),
        remove: async (paths) => {
          db.storageRemoved = db.storageRemoved || [];
          db.storageRemoved.push(...paths);
          return { data: paths, error: null };
        },
      }),
    },
    rpc: async (fnName, params) => {
      if (fnName !== 'submit_play_score') {
        return { data: null, error: { code: 'PGRST202', message: `Could not find the function ${fnName}` } };
      }
      if (mockDbFlags.rpcMissing) {
        return { data: null, error: { code: 'PGRST202', message: 'Could not find the function submit_play_score' } };
      }
      // Simulate PostgreSQL advisory lock + ACID rollback semantics for unit/integration tests.
      const snapScores = structuredClone(db.play_scores);
      const snapSessions = structuredClone(db.play_score_sessions);
      const snapLedger = structuredClone(db.server_reward_ledger);
      try {
        const nowIso = new Date().toISOString();
        const userId = params.p_user_id;
        const levelId = params.p_level_id;
        const score = params.p_score;
        const stars = params.p_stars;
        const threshold = params.p_unlock_threshold;
        const baseReward = params.p_base_reward;
        const starMult = params.p_star_mult;
        const scoreMult = params.p_score_mult;
        const sessionId = params.p_session_id || null;
        const displayName = params.p_display_name || null;

        const existing = db.play_scores
          .filter((r) => r.user_id === userId && r.level_id === levelId)
          .sort((a, b) => Number(b.score ?? 0) - Number(a.score ?? 0))[0] || null;

        const existingSession = sessionId
          ? db.play_score_sessions.find((s) => s.user_id === userId && s.session_id === sessionId)
          : null;
        if (existingSession) {
          if (existingSession.level_id !== levelId) {
            return {
              data: null,
              error: { code: '23505', message: `Session ID ${sessionId} already belongs to level ${existingSession.level_id}` },
            };
          }
          return {
            data: [{
              already_claimed: true,
              reward_xp: 0,
              score: Number(existing?.score ?? 0),
              stars: Number(existing?.stars ?? 0),
              xp: Number(existing?.xp ?? 0),
              display_name: existing?.display_name ?? null,
              score_verified: Boolean(existing?.score_verified),
              xp_verified: Boolean(existing?.xp_verified),
              recorded_at: existing?.updated_at || existing?.created_at || nowIso,
            }],
            error: null,
          };
        }

        const cleared = score >= threshold;
        const prevScore = existing ? Number(existing.score ?? 0) : -1;
        const prevStars = existing ? Number(existing.stars ?? 0) : 0;
        const prevXp = existing ? Math.max(0, Number(existing.xp ?? 0)) : 0;
        const prevCleared = Boolean(existing) && prevScore >= threshold;

        let rewardXp = 0;
        let row = existing;

        if (mockDbFlags.failNextRpc) {
          mockDbFlags.failNextRpc = false;
          throw new Error('simulated database write failure inside transaction');
        }

        if (!existing) {
          rewardXp = cleared ? Math.max(0, baseReward) : 0;
          row = {
            id: `play_scores-${db.play_scores.length + 1}`,
            user_id: userId,
            level_id: levelId,
            level_number: params.p_level_number,
            score,
            stars,
            xp: rewardXp,
            display_name: displayName,
            score_verified: false,
            xp_verified: false,
            last_session_id: sessionId,
            created_at: nowIso,
            updated_at: nowIso,
          };
          db.play_scores.push(row);
        } else if (score > prevScore) {
          const nextStars = Math.max(prevStars, stars);
          if (cleared) {
            if (!prevCleared) rewardXp = Math.max(0, baseReward);
            else if (nextStars > prevStars) rewardXp = Math.max(0, Math.round(baseReward * starMult * (nextStars - prevStars)));
            else rewardXp = Math.max(0, Math.round(baseReward * scoreMult));
          }
          Object.assign(existing, {
            level_number: params.p_level_number,
            score,
            stars: nextStars,
            xp: prevXp + rewardXp,
            display_name: displayName || existing.display_name,
            score_verified: false,
            xp_verified: false,
            last_session_id: sessionId || existing.last_session_id,
            updated_at: nowIso,
          });
          row = existing;
        } else if (displayName && displayName !== existing.display_name) {
          Object.assign(existing, { display_name: displayName, updated_at: nowIso });
          row = existing;
        }

        if (sessionId) {
          db.play_score_sessions.push({
            user_id: userId,
            session_id: sessionId,
            level_id: levelId,
            score,
            reward_xp: rewardXp,
            score_verified: false,
            xp_verified: false,
            created_at: nowIso,
          });
          db.server_reward_ledger.push({
            user_id: userId,
            session_id: sessionId,
            source: 'play_score_canonical',
            level_id: levelId,
            reward_xp: rewardXp,
            verified: false,
            created_at: nowIso,
          });
        }

        return {
          data: [{
            already_claimed: false,
            reward_xp: rewardXp,
            score: Number(row.score),
            stars: Number(row.stars),
            xp: Number(row.xp),
            display_name: row.display_name ?? null,
            score_verified: false,
            xp_verified: false,
            recorded_at: row.updated_at || row.created_at || nowIso,
          }],
          error: null,
        };
      } catch (err) {
        db.play_scores = snapScores;
        db.play_score_sessions = snapSessions;
        db.server_reward_ledger = snapLedger;
        return { data: null, error: { code: 'XX000', message: err.message } };
      }
    },
    from(table) {
      const run = (op, payload, options) => {
        const filters = [];
        const q = {
          _op: op,
          _payload: payload,
          _options: options,
          _select: null,
          _in: null,
          _gte: null,
          _order: null,
          _limit: null,
          _single: false,
          _maybe: false,
          select(cols) { if (cols) q._select = cols; return q; },
          eq(col, value) { filters.push([col, value]); return q; },
          in(col, values) { q._in = [col, values]; return q; },
          gte(col, value) { q._gte = [col, value]; return q; },
          order(col, opts) { q._order = [col, opts && opts.ascending === false]; return q; },
          limit(n) { q._limit = n; return q; },
          single() { q._single = true; return q; },
          maybeSingle() { q._maybe = true; return q; },
          then(resolve, reject) {
            try { resolve(execute(table, q, filters)); } catch (err) { reject(err); }
          },
          catch(onRejected) {
            return Promise.resolve().then(() => execute(table, q, filters)).catch(onRejected);
          },
        };
        return q;
      };

      return {
        select: () => run('select'),
        insert: (row) => run('insert', row),
        update: (row) => run('update', row),
        upsert: (row, options) => run('upsert', row, options),
        delete: () => run('delete'),
      };
    },
  };
}

function matches(row, q, filters) {
  for (const [col, value] of filters) {
    if (row[col] !== value) return false;
  }
  if (q._in && !q._in[1].includes(row[q._in[0]])) return false;
  if (q._gte && String(row[q._gte[0]] || '') < String(q._gte[1])) return false;
  return true;
}

function execute(table, q, filters) {
  const rows = db[table] || (db[table] = []);

  if (q._op === 'insert' || q._op === 'upsert') {
    const nowIso = new Date().toISOString();
    const generatedId = table === 'recordings' ? crypto.randomUUID() : `${table}-${rows.length + 1}`;
    let row = {
      id: q._payload.id || generatedId,
      created_at: q._payload.created_at || nowIso,
      updated_at: q._payload.updated_at || nowIso,
      ...q._payload,
    };
    if (table === 'recordings' && q._op === 'insert') {
      if (mockDbFlags.failNextRecordingInsert) {
        mockDbFlags.failNextRecordingInsert = false;
        return { data: null, error: { code: 'XX000', message: 'simulated recordings insert failure' } };
      }
      if (mockDbFlags.simulateRecordingUniqueViolation) {
        mockDbFlags.simulateRecordingUniqueViolation = false;
        return { data: null, error: { code: '23505', message: 'duplicate key value violates unique constraint idx_recordings_user_client_id' } };
      }
      if (row.client_recording_id) {
        const dup = rows.find((r) => r.user_id === row.user_id && r.client_recording_id === row.client_recording_id);
        if (dup) {
          return { data: null, error: { code: '23505', message: 'duplicate key value violates unique constraint idx_recordings_user_client_id' } };
        }
      }
    }
    if (table === 'play_scores' && q._op === 'insert' && mockDbFlags.failNextPlayScoreInsert) {
      mockDbFlags.failNextPlayScoreInsert = false;
      return { data: null, error: { code: 'XX000', message: 'simulated play_scores insert failure' } };
    }
    if (table === 'play_score_sessions' && q._op === 'insert') {
      const dup = rows.find((r) => r.user_id === row.user_id && r.session_id === row.session_id);
      if (dup) {
        return { data: null, error: { code: '23505', message: 'duplicate key value violates unique constraint' } };
      }
    }
    if (q._op === 'upsert' && q._options && q._options.onConflict) {
      const keys = q._options.onConflict.split(',');
      const existing = rows.find((r) => keys.every((k) => r[k] === row[k]));
      if (existing) {
        Object.assign(existing, row);
        row = existing;
        return { data: q._single ? row : [row], error: null };
      }
    }
    rows.push(row);
    return { data: q._single ? row : [row], error: null };
  }

  const matched = rows.filter((r) => matches(r, q, filters));

  if (q._op === 'update') {
    if (matched.length === 0) {
      if (q._maybe) return { data: null, error: null };
      return { data: null, error: { code: 'PGRST116', message: 'no rows updated' } };
    }
    matched.forEach((r) => Object.assign(r, q._payload));
    return { data: (q._single || q._maybe) ? matched[0] : matched, error: null };
  }

  if (q._op === 'delete') {
    matched.forEach((r) => {
      const index = rows.indexOf(r);
      if (index >= 0) rows.splice(index, 1);
    });
    return { data: matched.map((r) => ({ id: r.id })), error: null };
  }

  let result = matched;
  if (q._order) {
    const [col, descending] = q._order;
    result = [...result].sort((a, b) => {
      const va = a[col];
      const vb = b[col];
      if (typeof va === 'number' && typeof vb === 'number') {
        return (va - vb) * (descending ? -1 : 1);
      }
      return String(va).localeCompare(String(vb)) * (descending ? -1 : 1);
    });
  }
  if (q._limit) result = result.slice(0, q._limit);
  if (q._select && q._select !== '*' && !q._select.includes('(')) {
    const allowedCols = q._select.split(',').map((c) => c.trim()).filter(Boolean);
    result = result.map((row) => {
      const projected = {};
      for (const col of allowedCols) {
        if (col in row) projected[col] = row[col];
      }
      return projected;
    });
  } else if (q._select && q._select.includes('feedback (*)')) {
    result = result.map((row) => ({
      ...row,
      feedback: (db.feedback || []).filter((f) => f.recording_id === row.id),
    }));
  }
  if (q._single) {
    if (result.length === 0) {
      return { data: null, error: { code: 'PGRST116', message: 'no rows returned' } };
    }
    return { data: result[0], error: null };
  }
  if (q._maybe) return { data: result[0] || null, error: null };
  return { data: result, error: null };
}

async function request(path, { method = 'GET', token, body } = {}) {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  const response = await fetch(`${baseUrl}${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = await response.text();
  let json = null;
  try { json = JSON.parse(text); } catch { /* plain text / SSE */ }
  return { status: response.status, json, text };
}

beforeAll(async () => {
  mock = createMockSupabase();
  setSupabaseClient(mock);
  await new Promise((resolve) => {
    server = app.listen(0, '127.0.0.1', resolve);
  });
  baseUrl = `http://127.0.0.1:${server.address().port}`;
});

afterAll(async () => {
  await new Promise((resolve) => server.close(resolve));
});

beforeEach(() => {
  db = seed();
  mockDbFlags.failNextPlayScoreInsert = false;
  mockDbFlags.failNextRpc = false;
  mockDbFlags.rpcMissing = false;
  mockDbFlags.failNextRecordingInsert = false;
  mockDbFlags.simulateRecordingUniqueViolation = false;
  setSupabaseClient(mock);
});

describe('authentication', () => {
  it('rejects a request with no token (401)', async () => {
    const res = await request('/api/habits');
    expect(res.status).toBe(401);
    expect(res.json.error).toBeTruthy();
  });

  it('rejects an invalid token (401)', async () => {
    const res = await request('/api/habits', { token: 'not-a-real-token' });
    expect(res.status).toBe(401);
  });

  it('keeps the health endpoint public', async () => {
    const res = await request('/');
    expect(res.status).toBe(200);
    expect(res.text).toContain('Local Processor is running');
  });

  it('lets a valid token reach a protected route', async () => {
    const res = await request('/api/habits', { token: 'token-a' });
    expect(res.status).toBe(200);
    expect(res.json.habits.every((h) => h.user_id === 'user-a')).toBe(true);
  });

  it('hashes authCache keys with SHA-256 and never caches raw JWTs', async () => {
    clearAuthCacheForTest();
    setAuthCacheTtlMsForTest(15_000);
    const res = await request('/api/habits', { token: 'token-a' });
    expect(res.status).toBe(200);
    const keys = getAuthCacheKeysForTest();
    expect(keys.length).toBe(1);
    expect(keys[0]).not.toContain('token-a');
    expect(keys[0]).toMatch(/^[0-9a-f]{64}$/);
  });

  it('rejects JWTs immediately once signed exp has passed even inside authCache TTL', async () => {
    const makeJwt = (expSeconds) => {
      const h = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
      const p = Buffer.from(JSON.stringify({ sub: 'user-a', exp: expSeconds })).toString('base64url');
      return `${h}.${p}.sig`;
    };
    const alreadyExpired = makeJwt(Math.floor(Date.now() / 1000) - 5);
    TOKENS[alreadyExpired] = { id: 'user-a', email: 'a@example.test' };
    try {
      setAuthCacheTtlMsForTest(15_000);
      const resExpired = await request('/api/habits', { token: alreadyExpired });
      expect(resExpired.status).toBe(401);

      const expSec = Math.floor(Date.now() / 1000) + 1;
      const expiringToken = makeJwt(expSec);
      TOKENS[expiringToken] = { id: 'user-a', email: 'a@example.test' };
      try {
        expect((await request('/api/habits', { token: expiringToken })).status).toBe(200);
        const waitMs = Math.max(0, expSec * 1000 - Date.now() + 50);
        await new Promise((resolve) => setTimeout(resolve, waitMs));
        // Still well inside the 15s TTL, yet rejected immediately because JWT exp elapsed.
        expect((await request('/api/habits', { token: expiringToken })).status).toBe(401);
      } finally {
        delete TOKENS[expiringToken];
      }
    } finally {
      delete TOKENS[alreadyExpired];
    }
  });

  it('bypasses authCache on sensitive score/reward/DELETE routes and evicts revoked tokens after TTL', async () => {
    const revocable = 'token-revocable-test';
    TOKENS[revocable] = { id: 'user-a', email: 'a@example.test' };
    try {
      setAuthCacheTtlMsForTest(15_000);
      // Warm cache on standard read route.
      expect((await request('/api/habits', { token: revocable })).status).toBe(200);

      // Revoke token server-side.
      delete TOKENS[revocable];

      // Sensitive routes bypass authCache, reject immediately (401), and evict the stale entry.
      expect((await request('/api/play/rewards/summary', { token: revocable })).status).toBe(401);
      expect(getAuthCacheKeysForTest()).toHaveLength(0);
      expect((await request('/api/play/score', {
        method: 'POST',
        token: revocable,
        body: { levelId: 'level-calm-grounded', score: 80, sessionId: 'rev-1' },
      })).status).toBe(401);
      expect((await request('/api/memories/memory-a', { method: 'DELETE', token: revocable })).status).toBe(401);

      // Non-sensitive route also rejects immediately when TTL is 0.
      TOKENS[revocable] = { id: 'user-a', email: 'a@example.test' };
      setAuthCacheTtlMsForTest(60);
      expect((await request('/api/habits', { token: revocable })).status).toBe(200);
      delete TOKENS[revocable];
      await new Promise((resolve) => setTimeout(resolve, 90));
      expect((await request('/api/habits', { token: revocable })).status).toBe(401);
    } finally {
      delete TOKENS[revocable];
      setAuthCacheTtlMsForTest(15_000);
    }
  });
});

describe('per-user isolation', () => {
  it('scopes habits to the verified user and rejects another userId', async () => {
    const own = await request('/api/habits', { token: 'token-a' });
    expect(own.status).toBe(200);
    expect(own.json.habits.map((h) => h.id)).toEqual(['habit-a']);

    const other = await request('/api/habits?userId=user-b', { token: 'token-a' });
    expect(other.status).toBe(403);
  });

  it("prevents reading another user's profile", async () => {
    const res = await request('/api/profile/context?userId=user-b', { token: 'token-a' });
    expect(res.status).toBe(403);

    const own = await request('/api/profile/context', { token: 'token-a' });
    expect(own.status).toBe(200);
    expect(own.json.id).toBe('user-a');
  });

  it("prevents reading another user's memories", async () => {
    const res = await request('/api/memories?userId=user-b', { token: 'token-a' });
    expect(res.status).toBe(403);

    const own = await request('/api/memories', { token: 'token-a' });
    expect(own.status).toBe(200);
    expect(own.json.map((m) => m.id)).toEqual(['memory-a']);
  });

  it("prevents reading another user's insights", async () => {
    const res = await request('/api/insights?userId=user-b', { token: 'token-a' });
    expect(res.status).toBe(403);

    const own = await request('/api/insights', { token: 'token-a' });
    expect(own.status).toBe(200);
    expect(own.json.goals).toEqual(['A goal']);
  });

  it("prevents updating another user's habit", async () => {
    const res = await request('/api/habits/habit-b', {
      method: 'PUT',
      token: 'token-a',
      body: { name: 'hijacked' },
    });
    expect(res.status).toBe(404);
    expect(db.habits.find((h) => h.id === 'habit-b').name).toBe('B habit');
  });

  it("prevents logging another user's habit", async () => {
    const res = await request('/api/habits/log', {
      method: 'POST',
      token: 'token-a',
      body: { habitId: 'habit-b' },
    });
    expect(res.status).toBe(404);
    expect(db.habit_logs).toHaveLength(0);
  });

  it("prevents deleting another user's memory", async () => {
    const res = await request('/api/memories/memory-b', { method: 'DELETE', token: 'token-a' });
    expect(res.status).toBe(404);
    expect(db.reflections_memories.find((m) => m.id === 'memory-b')).toBeTruthy();
  });

  it('cannot override the verified identity with a client-supplied userId', async () => {
    const res = await request('/api/habits', {
      method: 'POST',
      token: 'token-a',
      body: { userId: 'user-b', name: 'Injected habit' },
    });
    expect(res.status).toBe(403);
    expect(db.habits).toHaveLength(2);

    const memory = await request('/api/memories', {
      method: 'POST',
      token: 'token-a',
      body: { userId: 'user-b', title: 'Injected', content: 'x' },
    });
    expect(memory.status).toBe(403);
    expect(db.reflections_memories).toHaveLength(2);
  });

  it('writes new rows under the verified user even without a userId', async () => {
    const res = await request('/api/habits', {
      method: 'POST',
      token: 'token-a',
      body: { name: 'New habit' },
    });
    expect(res.status).toBe(201);
    expect(res.json.user_id).toBe('user-a');
  });
});

describe('play leaderboard & score persistence', () => {
  it('requires authentication for play score submission and leaderboard', async () => {
    const postRes = await request('/api/play/score', {
      method: 'POST',
      body: { levelId: 'level-1', score: 85 },
    });
    expect(postRes.status).toBe(401);

    const getRes = await request('/api/leaderboard/level-1');
    expect(getRes.status).toBe(401);
  });

  it('rejects submitting a play score for another userId (403)', async () => {
    const res = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { userId: 'user-b', levelId: 'level-1', score: 92 },
    });
    expect(res.status).toBe(403);
    expect(db.play_scores).toHaveLength(0);
  });

  it('ranks multiple users from Supabase, keeps best score, highlights user_id, and never exposes emails/private profile data', async () => {
    const first = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-2', score: 78, stars: 2, xp: 60, sessionId: 'lb-a-1', displayName: 'Alice' },
    });
    expect(first.status).toBe(200);
    expect(first.json.ok).toBe(true);

    // Lower replay score should not overwrite best score
    const replay = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-2', score: 65, stars: 1, xp: 20, sessionId: 'lb-a-2' },
    });
    expect(replay.status).toBe(200);
    expect(replay.json.entry.score).toBe(78);

    // Second and third users submit scores; User C attempts email displayName + has email full_name in profile
    await request('/api/play/score', {
      method: 'POST',
      token: 'token-b',
      body: { levelId: 'level-2', score: 91, stars: 3, xp: 100, sessionId: 'lb-b-1', displayName: 'Bob' },
    });
    await request('/api/play/score', {
      method: 'POST',
      token: 'token-c',
      body: { levelId: 'level-2', score: 100, stars: 3, xp: 120, sessionId: 'lb-c-1', displayName: 'c@example.test' },
    });

    // Higher replay score for user-a upgrades their persisted Supabase score
    await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-2', score: 95, stars: 3, xp: 110, sessionId: 'lb-a-3', displayName: 'Alice' },
    });

    const board = await request('/api/leaderboard/level-2', { token: 'token-a' });
    expect(board.status).toBe(200);
    expect(board.json.entries).toHaveLength(3);
    expect(board.json.entries.map((e) => [e.user_id, e.score, e.name])).toEqual([
      ['user-c', 100, 'Member'],
      ['user-a', 95, 'Alice'],
      ['user-b', 91, 'Bob'],
    ]);
    // Preserves authenticated user_id for highlighting without exposing emails or private fields
    const serialized = JSON.stringify(board.json);
    expect(serialized).not.toContain('@example.test');
    expect(serialized).not.toContain('Private');
    expect(board.json.entries[0].email).toBeUndefined();
    expect(db.play_scores.some((row) => row.level_number === 4)).toBe(true);
  });

  it('validates canonical levelId, score/xp bounds, stars derivation, and identical-score replay idempotency', async () => {
    const unknownLevel = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-does-not-exist', score: 80, xp: 40, sessionId: 'val-1' },
    });
    expect(unknownLevel.status).toBe(400);

    const missingSession = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-2', score: 80, xp: 40 },
    });
    expect(missingSession.status).toBe(400);

    const outOfRangeScore = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-2', score: 150, xp: 40, sessionId: 'val-2' },
    });
    expect(outOfRangeScore.status).toBe(400);

    const stringScore = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-2', score: '90', xp: 40, sessionId: 'val-3' },
    });
    expect(stringScore.status).toBe(400);

    const negativeXp = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-2', score: 80, xp: -5, sessionId: 'val-4' },
    });
    expect(negativeXp.status).toBe(400);

    const excessiveXp = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-2', score: 80, xp: 999999, sessionId: 'val-5' },
    });
    expect(excessiveXp.status).toBe(400);

    // Client attempts to spoof stars=3, levelNumber=99, and xp=180 for level-calm-grounded (level 1, threshold 60, xpReward 40)
    const first = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-calm-grounded', levelNumber: 99, score: 62, stars: 3, xp: 180, sessionId: 'sess-a-1', displayName: 'Alice' },
    });
    expect(first.status).toBe(200);
    expect(first.json.scoreVerified).toBe(false);
    expect(first.json.xpVerified).toBe(false);
    expect(first.json.xpSource).toBe('canonical_level_rules');
    expect(first.json.alreadyClaimed).toBe(false);
    expect(first.json.rewardXp).toBe(40);
    expect(first.json.entry.stars).toBe(1);
    expect(first.json.entry.xp).toBe(40);
    expect(first.json.entry.xpVerified).toBe(false);
    const createdRow = db.play_scores.find((r) => r.level_id === 'level-calm-grounded');
    expect(createdRow.level_number).toBe(1);
    expect(createdRow.xp).toBe(40);
    const originalRecordedAt = first.json.entry.recordedAt;

    // Duplicate sessionId retry must be idempotent even if score/xp are inflated
    const dupSession = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-calm-grounded', score: 99, stars: 3, xp: 180, sessionId: 'sess-a-1' },
    });
    expect(dupSession.status).toBe(200);
    expect(dupSession.json.alreadyClaimed).toBe(true);
    expect(dupSession.json.rewardXp).toBe(0);
    expect(dupSession.json.entry.score).toBe(62);
    expect(dupSession.json.entry.xp).toBe(40);
    expect(dupSession.json.entry.recordedAt).toBe(originalRecordedAt);

    // Different sessionId with identical score must not overwrite stored xp/stars/timestamp
    const sameScoreReplay = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-calm-grounded', score: 62, stars: 3, xp: 180, sessionId: 'sess-a-2' },
    });
    expect(sameScoreReplay.status).toBe(200);
    expect(sameScoreReplay.json.alreadyClaimed).toBe(false);
    expect(sameScoreReplay.json.rewardXp).toBe(0);
    expect(sameScoreReplay.json.entry.xp).toBe(40);
    expect(sameScoreReplay.json.entry.recordedAt).toBe(originalRecordedAt);

    // Lower score replay must not reduce best score, stars, or xp
    const lowerReplay = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-calm-grounded', score: 30, stars: 0, xp: 10, sessionId: 'sess-a-3' },
    });
    expect(lowerReplay.status).toBe(200);
    expect(lowerReplay.json.rewardXp).toBe(0);
    expect(lowerReplay.json.entry.score).toBe(62);
    expect(lowerReplay.json.entry.stars).toBe(1);
    expect(lowerReplay.json.entry.xp).toBe(40);

    // Higher replay (+1 star: 1 -> 2) awards only canonical star-improvement XP: round(40 * 0.2 * 1) = 8
    const starUpgrade = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-calm-grounded', score: 70, xp: 180, sessionId: 'sess-a-4' },
    });
    expect(starUpgrade.status).toBe(200);
    expect(starUpgrade.json.rewardXp).toBe(8);
    expect(starUpgrade.json.entry.stars).toBe(2);
    expect(starUpgrade.json.entry.xp).toBe(48);

    // Higher replay (same stars: 2 -> 2) awards only canonical score-improvement XP: round(40 * 0.1) = 4
    const scoreUpgrade = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-calm-grounded', score: 71, xp: 180, sessionId: 'sess-a-5' },
    });
    expect(scoreUpgrade.status).toBe(200);
    expect(scoreUpgrade.json.rewardXp).toBe(4);
    expect(scoreUpgrade.json.entry.stars).toBe(2);
    expect(scoreUpgrade.json.entry.xp).toBe(52);

    // Cross-user isolation: user-b can reuse sessionId 'sess-a-1' independently
    const otherUserSameSession = await request('/api/play/score', {
      method: 'POST',
      token: 'token-b',
      body: { levelId: 'level-calm-grounded', score: 20, xp: 40, sessionId: 'sess-a-1' },
    });
    expect(otherUserSameSession.status).toBe(200);
    expect(otherUserSameSession.json.alreadyClaimed).toBe(false);
    // Failed score below unlockAfterScore (60) earns 0 XP even when client submits xp: 40
    expect(otherUserSameSession.json.rewardXp).toBe(0);
    expect(otherUserSameSession.json.entry.stars).toBe(0);
    expect(otherUserSameSession.json.entry.xp).toBe(0);

    // Cross-level reuse of the same sessionId must be rejected (409) instead of returning another level's score
    const crossLevelReuse = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-2', score: 90, sessionId: 'sess-a-1' },
    });
    expect(crossLevelReuse.status).toBe(409);

    // Invalid sessionId types/lengths are rejected (400)
    const emptySession = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-calm-grounded', score: 80, sessionId: '   ' },
    });
    expect(emptySession.status).toBe(400);
    const hugeSession = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-calm-grounded', score: 80, sessionId: 'x'.repeat(129) },
    });
    expect(hugeSession.status).toBe(400);
  });

  it('rolls back session claim on atomic RPC failure, writes server_reward_ledger, and handles cross-instance concurrency', async () => {
    // 1. Force DB failure inside submit_play_score: must leave zero play_scores, sessions, or ledger rows.
    mockDbFlags.failNextRpc = true;
    const failed = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-calm-grounded', score: 68, xp: 180, sessionId: 'tx-retry-1' },
    });
    expect(failed.status).toBe(500);
    expect(db.play_scores).toHaveLength(0);
    expect(db.play_score_sessions).toHaveLength(0);
    expect(db.server_reward_ledger).toHaveLength(0);

    // 2. Retry with the SAME sessionId must succeed cleanly and record exactly one ledger row.
    const retried = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-calm-grounded', score: 68, xp: 180, sessionId: 'tx-retry-1' },
    });
    expect(retried.status).toBe(200);
    expect(retried.json.atomicMode).toBe('rpc');
    expect(retried.json.alreadyClaimed).toBe(false);
    expect(retried.json.rewardXp).toBe(40);
    expect(db.play_scores).toHaveLength(1);
    expect(db.play_score_sessions).toHaveLength(1);
    expect(db.server_reward_ledger).toHaveLength(1);
    expect(db.server_reward_ledger[0]).toMatchObject({
      user_id: 'user-a',
      session_id: 'tx-retry-1',
      source: 'play_score_canonical',
      level_id: 'level-calm-grounded',
      reward_xp: 40,
      verified: false,
    });

    // 3. Two separate backend instances submitting concurrently against the shared DB stay atomic.
    vi.resetModules();
    const { default: secondModule } = await import('../server.js');
    secondModule.setSupabaseClient(createMockSupabase());
    const secondServer = await new Promise((resolve) => {
      const s = secondModule.app.listen(0, '127.0.0.1', () => resolve(s));
    });
    try {
      const secondUrl = `http://127.0.0.1:${secondServer.address().port}`;
      const [a, b] = await Promise.all([
        fetch(`${baseUrl}/api/play/score`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', Authorization: 'Bearer token-b' },
          body: JSON.stringify({ levelId: 'level-calm-grounded', score: 65, xp: 180, sessionId: 'multi-1' }),
        }).then((r) => r.json()),
        fetch(`${secondUrl}/api/play/score`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', Authorization: 'Bearer token-b' },
          body: JSON.stringify({ levelId: 'level-calm-grounded', score: 65, xp: 180, sessionId: 'multi-2' }),
        }).then((r) => r.json()),
      ]);
      expect(a.atomicMode).toBe('rpc');
      expect(b.atomicMode).toBe('rpc');
      expect(db.play_scores.filter((r) => r.user_id === 'user-b')).toHaveLength(1);
      expect(a.rewardXp + b.rewardXp).toBe(40);
    } finally {
      await new Promise((resolve) => secondServer.close(resolve));
    }
  });

  it('fallback path does not poison sessionId when play_scores insert fails before session claim', async () => {
    mockDbFlags.rpcMissing = true;
    mockDbFlags.failNextPlayScoreInsert = true;
    try {
      const failed = await request('/api/play/score', {
        method: 'POST',
        token: 'token-a',
        body: { levelId: 'level-calm-grounded', score: 65, sessionId: 'fb-retry-1' },
      });
      expect(failed.status).toBe(500);
      expect(db.play_scores).toHaveLength(0);
      expect(db.play_score_sessions).toHaveLength(0);

      const retried = await request('/api/play/score', {
        method: 'POST',
        token: 'token-a',
        body: { levelId: 'level-calm-grounded', score: 65, sessionId: 'fb-retry-1' },
      });
      expect(retried.status).toBe(200);
      expect(retried.json.atomicMode).toBe('fallback_non_transactional');
      expect(retried.json.alreadyClaimed).toBe(false);
      expect(retried.json.rewardXp).toBe(40);
      expect(db.play_score_sessions).toHaveLength(1);
    } finally {
      mockDbFlags.rpcMissing = false;
      mockDbFlags.failNextPlayScoreInsert = false;
    }
  });

  it('serializes concurrent duplicate submissions without creating duplicate rows or double XP', async () => {
    const levelId = 'level-calm-grounded';
    const [r1, r2, r3] = await Promise.all([
      request('/api/play/score', {
        method: 'POST',
        token: 'token-c',
        body: { levelId, score: 65, xp: 180, sessionId: 'race-1' },
      }),
      request('/api/play/score', {
        method: 'POST',
        token: 'token-c',
        body: { levelId, score: 65, xp: 180, sessionId: 'race-1' },
      }),
      request('/api/play/score', {
        method: 'POST',
        token: 'token-c',
        body: { levelId, score: 65, xp: 180, sessionId: 'race-2' },
      }),
    ]);

    expect([r1.status, r2.status, r3.status]).toEqual([200, 200, 200]);
    const userRows = db.play_scores.filter((r) => r.user_id === 'user-c' && r.level_id === levelId);
    expect(userRows).toHaveLength(1);
    expect(userRows[0].xp).toBe(40);
    const totalAwarded = r1.json.rewardXp + r2.json.rewardXp + r3.json.rewardXp;
    expect(totalAwarded).toBe(40);
  });

  it('fails closed in production when submit_play_score RPC is missing and exposes owner-only reward summary', async () => {
    const prevEnv = process.env.NODE_ENV;
    process.env.NODE_ENV = 'production';
    mockDbFlags.rpcMissing = true;
    try {
      const blocked = await request('/api/play/score', {
        method: 'POST',
        token: 'token-a',
        body: { levelId: 'level-calm-grounded', score: 80, sessionId: 'prod-block-1' },
      });
      expect(blocked.status).toBe(503);
      expect(blocked.json.atomicMode).toBe('unavailable');
      expect(db.play_scores).toHaveLength(0);
      expect(db.server_reward_ledger).toHaveLength(0);
    } finally {
      process.env.NODE_ENV = prevEnv;
      mockDbFlags.rpcMissing = false;
    }

    // With RPC available, record a score then verify /api/play/rewards/summary enforces auth + ownership.
    const saved = await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-calm-grounded', score: 70, xp: 180, sessionId: 'sum-a-1' },
    });
    expect(saved.status).toBe(200);

    const unauth = await request('/api/play/rewards/summary');
    expect(unauth.status).toBe(401);

    const crossUser = await request('/api/play/rewards/summary?userId=user-b', { token: 'token-a' });
    expect(crossUser.status).toBe(403);

    const own = await request('/api/play/rewards/summary', { token: 'token-a' });
    expect(own.status).toBe(200);
    expect(own.json).toEqual({
      userId: 'user-a',
      serverDerivedXp: 40,
      verifiedXp: 0,
      entriesCount: 1,
      clientStateAuthoritative: false,
      trustModel: 'server_ledger_canonical_unverified_scores',
    });
  });

  it('persists multi-user leaderboard across server restarts using Supabase instead of local JSON', async () => {
    await request('/api/play/score', {
      method: 'POST',
      token: 'token-a',
      body: { levelId: 'level-5', score: 84, stars: 2, xp: 75, sessionId: 'rst-a-1', displayName: 'Alice' },
    });
    await request('/api/play/score', {
      method: 'POST',
      token: 'token-b',
      body: { levelId: 'level-5', score: 96, stars: 3, xp: 115, sessionId: 'rst-b-1' }, // tests profiles.full_name fallback
    });

    // Simulate full backend restart by resetting module registry and re-importing server.js
    vi.resetModules();
    const { default: restartedModule } = await import('../server.js');
    const restartedMock = createMockSupabase();
    restartedModule.setSupabaseClient(restartedMock);

    const restartedServer = await new Promise((resolve) => {
      const s = restartedModule.app.listen(0, '127.0.0.1', () => resolve(s));
    });
    try {
      const restartedPort = restartedServer.address().port;
      const res = await fetch(`http://127.0.0.1:${restartedPort}/api/leaderboard/level-5`, {
        headers: { Authorization: 'Bearer token-a' },
      });
      expect(res.status).toBe(200);
      const body = await res.json();
      expect(body.entries).toHaveLength(2);
      expect(body.entries[0]).toMatchObject({
        user_id: 'user-b',
        name: 'Bob',
        score: 96,
        stars: 3,
        xp: 70,
        score_verified: false,
        xp_verified: false,
        xp_source: 'canonical_level_rules',
      });
      expect(body.entries[1]).toMatchObject({
        user_id: 'user-a',
        name: 'Alice',
        score: 84,
        stars: 3,
        xp: 70,
        score_verified: false,
        xp_verified: false,
        xp_source: 'canonical_level_rules',
      });
    } finally {
      await new Promise((resolve) => restartedServer.close(resolve));
    }
  });
});

describe('mobile recording upload and analysis synchronization', () => {
  it('requires authentication and rejects spoofed userId on /api/recordings/upload', async () => {
    const form = new FormData();
    form.append('audio', new Blob([new Uint8Array([1, 2, 3, 4])], { type: 'audio/mp4' }), 'sample.m4a');
    form.append('durationSeconds', '18');
    form.append('userId', 'user-b');

    const unauth = await fetch(`${baseUrl}/api/recordings/upload`, { method: 'POST', body: form });
    expect(unauth.status).toBe(401);

    const spoofed = await fetch(`${baseUrl}/api/recordings/upload`, {
      method: 'POST',
      headers: { Authorization: 'Bearer token-a' },
      body: form,
    });
    expect(spoofed.status).toBe(403);
    expect(db.recordings).toHaveLength(0);
  });

  it('uploads audio to private storage, creates uploaded job, enforces ownership, and exposes honest unavailableMetrics', async () => {
    const form = new FormData();
    form.append('audio', new Blob([VALID_MP4_BYTES], { type: 'audio/mp4' }), 'reflection.m4a');
    form.append('prompt', 'Explain a project you are proud of');
    form.append('promptCategory', 'career');
    form.append('durationSeconds', '25');
    form.append('clientRecordingId', 'local-android-1');

    const uploadRes = await fetch(`${baseUrl}/api/recordings/upload`, {
      method: 'POST',
      headers: { Authorization: 'Bearer token-a' },
      body: form,
    });
    expect(uploadRes.status).toBe(201);
    const uploadJson = await uploadRes.json();
    expect(uploadJson.duplicate).toBe(false);
    expect(uploadJson.processingState).toBe('queued');
    expect(uploadJson.recording.status).toBe('uploaded');
    expect(uploadJson.recording.storagePath.startsWith('user-a/')).toBe(true);
    expect(db.storageUploads).toHaveLength(1);
    expect(db.storageUploads[0].bucket).toBe('recordings');
    expect(db.storageUploads[0].bytes).toBe(VALID_MP4_BYTES.length);
    expect(db.recordings[0].metadata.source).toBe('api');

    const recId = uploadJson.recording.id;

    // Cross-user access must be denied (404)
    const otherRes = await request(`/api/recordings/${recId}`, { token: 'token-b' });
    expect(otherRes.status).toBe(404);

    // Simulate worker completion with audio-only null posture & tone
    const row = db.recordings.find((r) => r.id === recId);
    row.status = 'completed';
    db.feedback.push({
      id: 'fb-1',
      recording_id: recId,
      overall_score: 81,
      clarity_score: 84,
      pace_score: 78,
      tone_score: null,
      confidence_score: null,
      energy_score: 79,
      structure_score: 82,
      filler_words_count: 1,
      stutter_count: 0,
      strengths: ['Well-balanced speaking pace at 142 WPM'],
      improvements: ['Keep practicing consistently'],
      key_insights: {
        clarity: { wpm: 142 },
        transcript: 'I led the backend migration cleanly. It shipped on schedule.',
      },
    });

    const ownerRes = await request(`/api/recordings/${recId}`, { token: 'token-a' });
    expect(ownerRes.status).toBe(200);
    expect(ownerRes.json.status).toBe('completed');
    expect(ownerRes.json.processingState).toBe('completed');
    expect(ownerRes.json.playbackUrl).toContain('https://storage.test/object/sign/recordings/');
    expect(ownerRes.json.analysis.overallScore).toBe(81);
    expect(ownerRes.json.analysis.confidenceScore).toBeNull();
    expect(ownerRes.json.analysis.toneScore).toBeNull();
    expect(ownerRes.json.analysis.unavailableMetrics).toEqual(['confidence', 'tone']);
  });

  it('exposes additive error on failed recordings and null error on non-failed recordings', async () => {
    const idFailReason = '11111111-1111-4111-8111-111111111111';
    const idFailExplicit = '22222222-2222-4222-8222-222222222222';
    const idHealthy = '33333333-3333-4333-8333-333333333333';

    db.recordings.push(
      {
        id: idFailReason,
        user_id: 'user-a',
        title: 'Failed via worker',
        video_url: 'user-a/fail-1.mp4',
        status: 'failed',
        failure_code: 'WORKER_EXITED',
        processing_attempts: 1,
        max_processing_attempts: 3,
        duration_seconds: 12,
        created_at: '2026-01-01T00:00:00Z',
        updated_at: '2026-01-01T00:01:00Z',
        metadata: { source: 'android', failure_reason: 'Analysis worker exited with code 2.' },
      },
      {
        id: idFailExplicit,
        user_id: 'user-a',
        title: 'Failed via explicit error',
        video_url: 'user-a/fail-2.mp4',
        source_deleted_at: '2026-01-05T00:00:00Z',
        status: 'failed',
        failure_code: 'NO_SPEECH_DETECTED',
        duration_seconds: 8,
        created_at: '2026-01-02T00:00:00Z',
        updated_at: '2026-01-02T00:01:00Z',
        metadata: { error: 'No speech detected', failure_reason: 'Fallback reason' },
      },
      {
        id: idHealthy,
        user_id: 'user-a',
        title: 'Healthy row',
        video_url: 'user-a/ok.mp4',
        status: 'uploaded',
        duration_seconds: 15,
        created_at: '2026-01-03T00:00:00Z',
        updated_at: '2026-01-03T00:01:00Z',
        metadata: { error: 'stale diagnostic should be ignored' },
      }
    );

    const invalidUuid = await request('/api/recordings/not-a-uuid', { token: 'token-a' });
    expect(invalidUuid.status).toBe(400);
    expect(invalidUuid.json.code).toBe('INVALID_RECORDING_ID');

    const detailFail = await request(`/api/recordings/${idFailReason}`, { token: 'token-a' });
    expect(detailFail.status).toBe(200);
    expect(detailFail.json.error).toBe('Analysis worker exited with code 2.');
    expect(detailFail.json.processingState).toBe('retryable_failure');
    expect(detailFail.json.retryable).toBe(true);
    expect(detailFail.json.errorCode).toBe('WORKER_EXITED');

    const detailExplicit = await request(`/api/recordings/${idFailExplicit}`, { token: 'token-a' });
    expect(detailExplicit.status).toBe(200);
    expect(detailExplicit.json.error).toBe('No speech detected');
    expect(detailExplicit.json.processingState).toBe('permanent_failure');
    expect(detailExplicit.json.retryable).toBe(false);
    expect(detailExplicit.json.playbackUrl).toBeNull();

    const detailOk = await request(`/api/recordings/${idHealthy}`, { token: 'token-a' });
    expect(detailOk.status).toBe(200);
    expect(detailOk.json.error).toBeNull();
    expect(detailOk.json.processingState).toBe('queued');

    const listRes = await request('/api/recordings', { token: 'token-a' });
    expect(listRes.status).toBe(200);
    const byId = Object.fromEntries(listRes.json.recordings.map((r) => [r.id, r]));
    expect(byId[idFailReason].error).toBe('Analysis worker exited with code 2.');
    expect(byId[idFailExplicit].error).toBe('No speech detected');
    expect(byId[idHealthy].error).toBeNull();
  });

  it('supports media/video fields, enforces magic-byte/idempotency/orphan cleanup, and cleans temp files', async () => {
    const beforeFiles = fs.existsSync(UPLOADS_DIR) ? fs.readdirSync(UPLOADS_DIR).length : 0;

    // Fake bytes pretending to be MP4 must be rejected with 415
    const fakeForm = new FormData();
    fakeForm.append('video', new Blob([new Uint8Array(64).fill(7)], { type: 'video/mp4' }), 'fake.mp4');
    const fakeRes = await fetch(`${baseUrl}/api/recordings/upload`, {
      method: 'POST',
      headers: { Authorization: 'Bearer token-a' },
      body: fakeForm,
    });
    expect(fakeRes.status).toBe(415);
    expect((await fakeRes.json()).code).toBe('INVALID_MEDIA_SIGNATURE');
    expect(db.storageUploads).toHaveLength(0);

    // Unknown extension must NOT be silently renamed to .m4a
    const badExtForm = new FormData();
    badExtForm.append('media', new Blob([VALID_WEBM_BYTES], { type: 'video/webm' }), 'clip.exe');
    const badExtRes = await fetch(`${baseUrl}/api/recordings/upload`, {
      method: 'POST',
      headers: { Authorization: 'Bearer token-a' },
      body: badExtForm,
    });
    expect(badExtRes.status).toBe(415);
    expect((await badExtRes.json()).code).toBe('UNSUPPORTED_MEDIA_TYPE');

    // Valid video upload using multipart field 'media' and explicit source='web'
    const mediaForm = new FormData();
    mediaForm.append('media', new Blob([VALID_WEBM_BYTES], { type: 'video/webm' }), 'pitch.webm');
    mediaForm.append('clientRecordingId', 'web-clip-1');
    mediaForm.append('source', 'web');
    const okRes = await fetch(`${baseUrl}/api/recordings/upload`, {
      method: 'POST',
      headers: { Authorization: 'Bearer token-a' },
      body: mediaForm,
    });
    expect(okRes.status).toBe(201);
    const okJson = await okRes.json();
    expect(okJson.recording.clientRecordingId).toBe('web-clip-1');
    expect(db.recordings[0].metadata.source).toBe('web');

    // Duplicate clientRecordingId returns 200 without re-uploading to Storage
    const dupForm = new FormData();
    dupForm.append('media', new Blob([VALID_WEBM_BYTES], { type: 'video/webm' }), 'pitch.webm');
    dupForm.append('clientRecordingId', 'web-clip-1');
    const dupRes = await fetch(`${baseUrl}/api/recordings/upload`, {
      method: 'POST',
      headers: { Authorization: 'Bearer token-a' },
      body: dupForm,
    });
    expect(dupRes.status).toBe(200);
    const dupJson = await dupRes.json();
    expect(dupJson.duplicate).toBe(true);
    expect(dupJson.recording.id).toBe(okJson.recording.id);
    expect(db.storageUploads).toHaveLength(1);

    // Failed DB insert cleans up the orphaned Storage object
    mockDbFlags.failNextRecordingInsert = true;
    const orphanForm = new FormData();
    orphanForm.append('video', new Blob([VALID_MP4_BYTES], { type: 'video/mp4' }), 'orphan.mp4');
    const orphanRes = await fetch(`${baseUrl}/api/recordings/upload`, {
      method: 'POST',
      headers: { Authorization: 'Bearer token-a' },
      body: orphanForm,
    });
    expect(orphanRes.status).toBe(500);
    expect(db.storageRemoved).toHaveLength(1);

    const afterFiles = fs.existsSync(UPLOADS_DIR) ? fs.readdirSync(UPLOADS_DIR).length : 0;
    expect(afterFiles).toBe(beforeFiles);
  });

  it('supports direct signed upload prepare & complete with header verification and idempotency', async () => {
    const prep = await request('/api/recordings/upload/prepare', {
      method: 'POST',
      token: 'token-a',
      body: {
        fileName: 'session.webm',
        mimeType: 'video/webm',
        fileSizeBytes: VALID_WEBM_BYTES.length,
        durationSeconds: 30,
        clientRecordingId: 'prep-1',
        source: 'android',
      },
    });
    expect(prep.status).toBe(201);
    expect(prep.json.duplicate).toBe(false);
    expect(prep.json.processingState).toBe('awaiting_upload');
    expect(prep.json.upload.method).toBe('PUT');
    expect(prep.json.upload.signedUrl).toContain('mock-token');
    const recId = prep.json.recording.id;

    // Invalid UUID rejected on /complete
    const badId = await request('/api/recordings/bad-id/complete', { method: 'POST', token: 'token-a' });
    expect(badId.status).toBe(400);
    expect(badId.json.code).toBe('INVALID_RECORDING_ID');

    // Cross-user /complete denied
    const cross = await request(`/api/recordings/${recId}/complete`, { method: 'POST', token: 'token-b' });
    expect(cross.status).toBe(404);

    // Invalid uploaded signature triggers cleanup and 415
    const originalFetch = globalThis.fetch;
    globalThis.fetch = async (url, init) => {
      if (String(url).startsWith('https://storage.test/')) {
        return new Response(new Uint8Array(32).fill(0x55), {
          status: 206,
          headers: { 'content-range': 'bytes 0-31/32' },
        });
      }
      return originalFetch(url, init);
    };
    try {
      const badSig = await request(`/api/recordings/${recId}/complete`, { method: 'POST', token: 'token-a' });
      expect(badSig.status).toBe(415);
      expect(badSig.json.code).toBe('INVALID_MEDIA_SIGNATURE');
      expect(db.storageRemoved).toHaveLength(1);
    } finally {
      globalThis.fetch = originalFetch;
    }

    // Valid WebM header transitions pending_upload -> uploaded
    globalThis.fetch = async (url, init) => {
      if (String(url).startsWith('https://storage.test/')) {
        return new Response(VALID_WEBM_BYTES.subarray(0, 32), {
          status: 206,
          headers: { 'content-range': `bytes 0-31/${VALID_WEBM_BYTES.length}` },
        });
      }
      return originalFetch(url, init);
    };
    try {
      const done = await request(`/api/recordings/${recId}/complete`, { method: 'POST', token: 'token-a' });
      expect(done.status).toBe(200);
      expect(done.json.duplicate).toBe(false);
      expect(done.json.recording.status).toBe('uploaded');
      expect(done.json.processingState).toBe('queued');

      // Repeating /complete is idempotent
      const repeat = await request(`/api/recordings/${recId}/complete`, { method: 'POST', token: 'token-a' });
      expect(repeat.status).toBe(200);
      expect(repeat.json.duplicate).toBe(true);
    } finally {
      globalThis.fetch = originalFetch;
    }
  });

  it('handles v3 payload pass-through, chunked text_sentiment, object feedback context, and noisy worker JSON', async () => {
    expect(parseLastJsonObject('MediaPipe INFO\n{"ok":true,"value":42}\n')).toEqual({ ok: true, value: 42 });

    const seenOpts = [];
    const mockClassifier = async (text, opts) => {
      seenOpts.push(opts);
      return text.includes('calm')
        ? [{ label: 'neutral', score: 0.8 }, { label: 'joy', score: 0.2 }]
        : [{ label: 'anger', score: 0.9 }, { label: 'neutral', score: 0.1 }];
    };
    const longTranscript = `${'calm '.repeat(350)}${'upset '.repeat(100)}`;
    const sentiment = await analyzeTextSentiment(longTranscript, mockClassifier);
    expect(sentiment.chunkCount).toBeGreaterThanOrEqual(2);
    expect(sentiment.source).toBe('text_sentiment');
    expect(seenOpts.every((o) => o && o.topk === null)).toBe(true);
    expect(sentiment.toneScore).toBeGreaterThan(0);
    expect(sentiment.toneScore).toBeLessThan(70);

    // Pure anger scores near 10 (no legacy [50..100] floor)
    const angry = await analyzeTextSentiment('terrible upset', mockClassifier);
    expect(angry.toneScore).toBeLessThan(25);

    // assembleUserContext supports 1:1 object feedback and buildCompanionPrompt avoids "null/100"
    db.recordings.push({
      id: '44444444-4444-4444-8444-444444444444',
      user_id: 'user-a',
      created_at: '2026-02-01T00:00:00Z',
      feedback: {
        overall_score: 78,
        clarity_score: 80,
        pace_score: null,
        tone_score: null,
        confidence_score: 75,
        strengths: ['Steady delivery'],
        improvements: ['Add pauses'],
      },
    });
    const ctx = await assembleUserContext('user-a');
    expect(ctx.recentScores?.overall).toBe(78);
    const prompt = buildCompanionPrompt(ctx, null);
    expect(prompt).not.toContain('null/100');
    expect(prompt).toContain('not measured');

    const legacyPayload = buildRecordingAnalysisPayload(
      { id: 'r1' },
      { overall_score: 70, key_insights: { transcript: 'hi' } }
    );
    expect(legacyPayload.analysisVersion).toBeNull();
    expect(legacyPayload.metrics).toBeNull();
    expect(legacyPayload.fusion).toBeNull();

    const v3Payload = buildRecordingAnalysisPayload(
      { id: 'r2', analysis_version: '3.0' },
      {
        overall_score: 82,
        key_insights: {
          metrics: { pitch_cv: 0.14 },
          units: { pitch_cv: 'ratio' },
          unavailable_reasons: { posture: 'audio_only' },
          audio: { snr_db: 18 },
          speech: { wpm: 140 },
          video: null,
          language: { filler_rate: 0.02 },
          fusion: { incongruence_index: 0.05 },
        },
      }
    );
    expect(v3Payload.analysisVersion).toBe('3.0');
    expect(v3Payload.metrics).toEqual({ pitch_cv: 0.14 });
    expect(v3Payload.unavailableReasons).toEqual({ posture: 'audio_only' });
    expect(v3Payload.fusion).toEqual({ incongruence_index: 0.05 });
  });

  it('keeps /api/chat SSE default for web while returning JSON when stream=false', async () => {
    const sseRes = await fetch(`${baseUrl}/api/chat`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer token-a',
      },
      body: JSON.stringify({ message: 'How can I pace myself better?' }),
    });
    expect(sseRes.status).toBe(200);
    expect(sseRes.headers.get('content-type')).toContain('text/event-stream');
    const sseBody = await sseRes.text();
    expect(sseBody).toContain('data: ');
    expect(sseBody).toContain('data: [DONE]');

    const jsonRes = await request('/api/chat', {
      method: 'POST',
      token: 'token-a',
      body: { message: 'How can I pace myself better?', stream: false },
    });
    expect(jsonRes.status).toBe(200);
    expect(typeof jsonRes.json.response).toBe('string');
    expect(jsonRes.json.response.length).toBeGreaterThan(0);
  });
});
