import assert from 'node:assert/strict';
import { execFile, execFileSync } from 'node:child_process';
import crypto from 'node:crypto';
import { createRequire } from 'node:module';
import path from 'node:path';
import test, { after, before, describe } from 'node:test';
import { promisify } from 'node:util';
import { fileURLToPath } from 'node:url';

const execFileAsync = promisify(execFile);
const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const REPO_ROOT = path.resolve(__dirname, '..', '..');
const SUPABASE_WORKDIR = path.join(REPO_ROOT, 'supabase-organized');

const DB_CONTAINER = execFileSync(
  'docker',
  ['ps', '--format', '{{.Names}}'],
  { encoding: 'utf8' }
)
  .split(/\r?\n/)
  .map((s) => s.trim())
  .find((name) => name.startsWith('supabase_db_'));

if (!DB_CONTAINER) {
  throw new Error('Local Supabase PostgreSQL container (supabase_db_*) is not running. Run `npx supabase start`.');
}

function getLocalSupabaseEnv() {
  const raw = execFileSync(
    process.platform === 'win32' ? 'cmd.exe' : 'npx',
    process.platform === 'win32'
      ? ['/c', 'npx', '--yes', 'supabase@2.118.0', '--workdir', SUPABASE_WORKDIR, 'status', '--output', 'json']
      : ['--yes', 'supabase@2.118.0', '--workdir', SUPABASE_WORKDIR, 'status', '--output', 'json'],
    { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] }
  );
  const start = raw.indexOf('{');
  const end = raw.lastIndexOf('}');
  if (start === -1 || end <= start) {
    throw new Error('Failed to parse local `supabase status --output json` output.');
  }
  return JSON.parse(raw.slice(start, end + 1));
}

const LOCAL_ENV = getLocalSupabaseEnv();

async function psql(sql, { role = 'postgres', expectError = false } = {}) {
  const wrapped = role === 'postgres' ? sql : `SET ROLE ${role}; ${sql}`;
  return new Promise((resolve, reject) => {
    const child = execFile(
      'docker',
      [
        'exec',
        '-i',
        DB_CONTAINER,
        'psql',
        '-U',
        'postgres',
        '-d',
        'postgres',
        '-X',
        '-A',
        '-t',
        '-q',
        '-v',
        'ON_ERROR_STOP=1',
      ],
      { maxBuffer: 4 * 1024 * 1024 },
      (err, stdout, stderr) => {
        if (err) {
          if (expectError) {
            resolve({ ok: false, stdout: stdout.trim(), stderr: stderr.trim() || err.message });
          } else {
            reject(new Error(`psql failed: ${stderr.trim() || err.message}\nSQL: ${sql}`));
          }
          return;
        }
        resolve({ ok: true, stdout: stdout.trim(), stderr: stderr.trim() });
      }
    );
    child.stdin.write(wrapped);
    child.stdin.end();
  });
}

function sqlLit(str) {
  if (str === null || str === undefined) return 'NULL';
  return `'${String(str).replace(/'/g, "''")}'`;
}

function callRpcSql({
  userId,
  levelId = 'level-calm-grounded',
  levelNumber = 1,
  score = 70,
  stars = 2,
  unlockThreshold = 60,
  baseReward = 40,
  starMult = 0.2,
  scoreMult = 0.1,
  sessionId = `sess-${crypto.randomUUID()}`,
  displayName = 'Tester',
}) {
  return `SELECT row_to_json(r) FROM public.submit_play_score(
    ${userId ? sqlLit(userId) + '::uuid' : 'NULL::uuid'},
    ${levelId === null ? 'NULL::text' : sqlLit(levelId)},
    ${levelNumber === null ? 'NULL::int' : Number(levelNumber)},
    ${score === null ? 'NULL::int' : Number(score)},
    ${stars === null ? 'NULL::int' : Number(stars)},
    ${unlockThreshold === null ? 'NULL::int' : Number(unlockThreshold)},
    ${baseReward === null ? 'NULL::int' : Number(baseReward)},
    ${starMult === null ? 'NULL::numeric' : Number(starMult)},
    ${scoreMult === null ? 'NULL::numeric' : Number(scoreMult)},
    ${sessionId === null ? 'NULL::text' : sqlLit(sessionId)},
    ${displayName === null ? 'NULL::text' : sqlLit(displayName)}
  ) AS r;`;
}

const USER_A = crypto.randomUUID();
const USER_B = crypto.randomUUID();
const EMAIL_A = `stage3-a-${USER_A.slice(0, 8)}@example.test`;
const EMAIL_B = `stage3-b-${USER_B.slice(0, 8)}@example.test`;
const TEST_PASS = 'Stage3TestPass!2026';

let tokenA = '';
let tokenB = '';
let expressServer = null;
let backendBaseUrl = '';

async function createAuthUserViaGoTrue(id, email) {
  const res = await fetch(`${LOCAL_ENV.API_URL}/auth/v1/admin/users`, {
    method: 'POST',
    headers: {
      apikey: LOCAL_ENV.SERVICE_ROLE_KEY,
      Authorization: `Bearer ${LOCAL_ENV.SERVICE_ROLE_KEY}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      id,
      email,
      password: TEST_PASS,
      email_confirm: true,
      user_metadata: { full_name: email.split('@')[0] },
    }),
  });
  if (res.status !== 200) {
    throw new Error(`Failed creating GoTrue user ${email} (${res.status}): ${await res.text()}`);
  }

  const tokRes = await fetch(`${LOCAL_ENV.API_URL}/auth/v1/token?grant_type=password`, {
    method: 'POST',
    headers: {
      apikey: LOCAL_ENV.ANON_KEY,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({ email, password: TEST_PASS }),
  });
  if (tokRes.status !== 200) {
    throw new Error(`Failed signing in ${email} (${tokRes.status}): ${await tokRes.text()}`);
  }
  const tokJson = await tokRes.json();
  return tokJson.access_token;
}

async function deleteAuthUser(id) {
  await fetch(`${LOCAL_ENV.API_URL}/auth/v1/admin/users/${id}`, {
    method: 'DELETE',
    headers: {
      apikey: LOCAL_ENV.SERVICE_ROLE_KEY,
      Authorization: `Bearer ${LOCAL_ENV.SERVICE_ROLE_KEY}`,
    },
  }).catch(() => {});
}

describe('Stage 3 real PostgreSQL & local Supabase acceptance', () => {
  before(async () => {
    tokenA = await createAuthUserViaGoTrue(USER_A, EMAIL_A);
    tokenB = await createAuthUserViaGoTrue(USER_B, EMAIL_B);

    // Mount Express backend directly against the local Supabase instance (no mocks).
    process.env.SUPABASE_URL = LOCAL_ENV.API_URL;
    process.env.SUPABASE_SERVICE_ROLE_KEY = LOCAL_ENV.SERVICE_ROLE_KEY;
    process.env.GEMINI_API_KEY = '';
    process.env.ENABLE_QUEUE = 'false';

    const require = createRequire(import.meta.url);
    const serverPath = path.join(REPO_ROOT, 'backend', 'local-processor', 'server.js');
    const serverModule = require(serverPath);
    await new Promise((resolve) => {
      expressServer = serverModule.app.listen(0, '127.0.0.1', resolve);
    });
    backendBaseUrl = `http://127.0.0.1:${expressServer.address().port}`;
  });

  after(async () => {
    if (expressServer) {
      await new Promise((resolve) => expressServer.close(resolve));
    }
    await deleteAuthUser(USER_A);
    await deleteAuthUser(USER_B);
  });

  test('Phase 3A-3D: first clear, duplicate retry, cross-level reuse rejection (23505), and replay progression', async () => {
    const firstSess = `pg-first-${crypto.randomUUID()}`;
    const res1 = await psql(
      callRpcSql({ userId: USER_A, levelId: 'level-calm-grounded', score: 62, stars: 1, sessionId: firstSess }),
      { role: 'service_role' }
    );
    const row1 = JSON.parse(res1.stdout);
    assert.equal(row1.already_claimed, false);
    assert.equal(row1.reward_xp, 40);
    assert.equal(row1.xp, 40);
    assert.equal(row1.score_verified, false);
    assert.equal(row1.xp_verified, false);

    // Duplicate same (user, session, level) returns original persisted result without awarding extra XP.
    const dup = await psql(
      callRpcSql({ userId: USER_A, levelId: 'level-calm-grounded', score: 99, stars: 3, sessionId: firstSess }),
      { role: 'service_role' }
    );
    const dupRow = JSON.parse(dup.stdout);
    assert.equal(dupRow.already_claimed, true);
    assert.equal(dupRow.reward_xp, 0);
    assert.equal(Number(dupRow.score), 62);
    assert.equal(dupRow.xp, 40);

    // Reusing firstSess for a DIFFERENT level must be explicitly rejected (SQLSTATE 23505).
    const crossLevel = await psql(
      callRpcSql({
        userId: USER_A,
        levelId: 'level-build-confidence',
        levelNumber: 2,
        score: 85,
        stars: 3,
        unlockThreshold: 55,
        baseReward: 50,
        sessionId: firstSess,
      }),
      { role: 'service_role', expectError: true }
    );
    assert.equal(crossLevel.ok, false);
    assert.match(crossLevel.stderr, /already belongs to level level-calm-grounded/i);

    // Replay lower & equal scores award 0 XP.
    const lowerRes = JSON.parse(
      (await psql(
        callRpcSql({ userId: USER_A, levelId: 'level-calm-grounded', score: 50, stars: 0, sessionId: `pg-low-${crypto.randomUUID()}` }),
        { role: 'service_role' }
      )).stdout
    );
    assert.equal(lowerRes.reward_xp, 0);
    assert.equal(Number(lowerRes.score), 62);
    assert.equal(lowerRes.xp, 40);

    // Replay same-star score bump (62 -> 64) awards 4 XP (round(40 * 0.1)).
    const sameStarBump = JSON.parse(
      (await psql(
        callRpcSql({ userId: USER_A, levelId: 'level-calm-grounded', score: 64, stars: 1, sessionId: `pg-bump-${crypto.randomUUID()}` }),
        { role: 'service_role' }
      )).stdout
    );
    assert.equal(sameStarBump.reward_xp, 4);
    assert.equal(sameStarBump.xp, 44);

    // Replay star improvement (64 -> 76, +2 stars 1->3) awards 16 XP (round(40 * 0.2 * 2)).
    const starBump = JSON.parse(
      (await psql(
        callRpcSql({ userId: USER_A, levelId: 'level-calm-grounded', score: 76, stars: 3, sessionId: `pg-star-${crypto.randomUUID()}` }),
        { role: 'service_role' }
      )).stdout
    );
    assert.equal(starBump.reward_xp, 16);
    assert.equal(starBump.stars, 3);
    assert.equal(starBump.xp, 60);

    // Verify score below unlock threshold on new level creates 0 XP & 0 stars, then clearing awards full baseReward.
    const failRes = JSON.parse(
      (await psql(
        callRpcSql({
          userId: USER_A,
          levelId: 'level-1',
          levelNumber: 3,
          score: 40,
          stars: 0,
          unlockThreshold: 58,
          baseReward: 50,
          sessionId: `pg-fail-${crypto.randomUUID()}`,
        }),
        { role: 'service_role' }
      )).stdout
    );
    assert.equal(failRes.reward_xp, 0);
    assert.equal(failRes.xp, 0);

    const laterClear = JSON.parse(
      (await psql(
        callRpcSql({
          userId: USER_A,
          levelId: 'level-1',
          levelNumber: 3,
          score: 70,
          stars: 2,
          unlockThreshold: 58,
          baseReward: 50,
          sessionId: `pg-clear-${crypto.randomUUID()}`,
        }),
        { role: 'service_role' }
      )).stdout
    );
    assert.equal(laterClear.reward_xp, 50);
    assert.equal(laterClear.xp, 50);
  });

  test('Phase 3E: real PostgreSQL transaction rollback leaves zero partial state and retry succeeds', async () => {
    const rbSession = `pg-rb-${crypto.randomUUID()}`;
    const abortRes = await psql(
      `BEGIN;
       SELECT * FROM public.submit_play_score(
         ${sqlLit(USER_A)}::uuid, 'level-2', 4, 80, 3, 60, 55, 0.2, 0.1, ${sqlLit(rbSession)}, 'Alice'
       );
       DO $$
       BEGIN
         IF NOT EXISTS (SELECT 1 FROM public.play_score_sessions WHERE user_id = ${sqlLit(USER_A)}::uuid AND session_id = ${sqlLit(rbSession)}) THEN
           RAISE EXCEPTION 'expected session row inside uncommitted tx';
         END IF;
         IF NOT EXISTS (SELECT 1 FROM public.server_reward_ledger WHERE user_id = ${sqlLit(USER_A)}::uuid AND session_id = ${sqlLit(rbSession)}) THEN
           RAISE EXCEPTION 'expected ledger row inside uncommitted tx';
         END IF;
         RAISE EXCEPTION 'forced_rollback_after_rpc';
       END $$;
       COMMIT;`,
      { role: 'service_role', expectError: true }
    );
    assert.equal(abortRes.ok, false);
    assert.match(abortRes.stderr, /forced_rollback_after_rpc/);

    // Verify ZERO rows committed across all three tables.
    const counts = await psql(
      `SELECT (SELECT count(*) FROM public.play_scores WHERE user_id = ${sqlLit(USER_A)} AND level_id = 'level-2')
            || ',' || (SELECT count(*) FROM public.play_score_sessions WHERE user_id = ${sqlLit(USER_A)} AND session_id = ${sqlLit(rbSession)})
            || ',' || (SELECT count(*) FROM public.server_reward_ledger WHERE user_id = ${sqlLit(USER_A)} AND session_id = ${sqlLit(rbSession)});`
    );
    assert.equal(counts.stdout, '0,0,0');

    // Retry with the exact same sessionId commits cleanly.
    const retryRow = JSON.parse(
      (await psql(
        callRpcSql({
          userId: USER_A,
          levelId: 'level-2',
          levelNumber: 4,
          score: 80,
          stars: 3,
          unlockThreshold: 60,
          baseReward: 55,
          sessionId: rbSession,
        }),
        { role: 'service_role' }
      )).stdout
    );
    assert.equal(retryRow.already_claimed, false);
    assert.equal(retryRow.reward_xp, 55);
  });

  test('Phase 3F: real concurrent PostgreSQL connections stay serialized without deadlocks or double awards', async () => {
    // 1. Same user, same session, same level across 2 parallel connections.
    const sameSess = `pg-conc-same-${crypto.randomUUID()}`;
    const [s1, s2] = await Promise.all([
      psql(callRpcSql({ userId: USER_B, levelId: 'level-calm-grounded', score: 65, stars: 1, sessionId: sameSess }), { role: 'service_role' }),
      psql(callRpcSql({ userId: USER_B, levelId: 'level-calm-grounded', score: 65, stars: 1, sessionId: sameSess }), { role: 'service_role' }),
    ]);
    const r1 = JSON.parse(s1.stdout);
    const r2 = JSON.parse(s2.stdout);
    assert.equal(r1.reward_xp + r2.reward_xp, 40);
    assert.equal([r1.already_claimed, r2.already_claimed].filter(Boolean).length, 1);

    // 2. Same user, same session across two DIFFERENT levels concurrently -> one succeeds, one raises 23505.
    const crossSess = `pg-conc-cross-${crypto.randomUUID()}`;
    const [c1, c2] = await Promise.all([
      psql(callRpcSql({ userId: USER_B, levelId: 'level-1', levelNumber: 3, score: 70, stars: 2, unlockThreshold: 58, baseReward: 50, sessionId: crossSess }), { role: 'service_role', expectError: true }),
      psql(callRpcSql({ userId: USER_B, levelId: 'level-2', levelNumber: 4, score: 70, stars: 2, unlockThreshold: 60, baseReward: 55, sessionId: crossSess }), { role: 'service_role', expectError: true }),
    ]);
    assert.equal([c1.ok, c2.ok].filter(Boolean).length, 1);

    // 3. Same user, 5 distinct sessions hitting the same level concurrently -> zero deadlocks, ledger == row.xp.
    const multiSessions = Array.from({ length: 5 }, (_, i) => `pg-conc-multi-${i}-${crypto.randomUUID()}`);
    const multiResults = await Promise.all(
      multiSessions.map((sid, idx) =>
        psql(
          callRpcSql({
            userId: USER_B,
            levelId: 'level-3',
            levelNumber: 5,
            score: 60 + idx * 5, // 60, 65, 70, 75, 80
            stars: idx >= 3 ? 3 : idx >= 1 ? 2 : 1,
            unlockThreshold: 55,
            baseReward: 60,
            sessionId: sid,
          }),
          { role: 'service_role' }
        )
      )
    );
    const parsedMulti = multiResults.map((m) => JSON.parse(m.stdout));
    const sumConcRewards = parsedMulti.reduce((sum, x) => sum + x.reward_xp, 0);

    const checkSum = await psql(
      `SELECT (SELECT xp FROM public.play_scores WHERE user_id = ${sqlLit(USER_B)} AND level_id = 'level-3')
            || '=' || (SELECT COALESCE(sum(reward_xp), 0) FROM public.server_reward_ledger WHERE user_id = ${sqlLit(USER_B)} AND level_id = 'level-3');`
    );
    const [rowXp, ledgerXp] = checkSum.stdout.split('=').map(Number);
    assert.equal(rowXp, sumConcRewards);
    assert.equal(ledgerXp, sumConcRewards);

    // 4. Different users reusing the exact same sessionId concurrently both succeed cleanly.
    const sharedSid = `pg-shared-sid-${crypto.randomUUID()}`;
    const [uA, uB] = await Promise.all([
      psql(callRpcSql({ userId: USER_A, levelId: 'level-4', levelNumber: 6, score: 70, stars: 2, unlockThreshold: 58, baseReward: 65, sessionId: sharedSid }), { role: 'service_role' }),
      psql(callRpcSql({ userId: USER_B, levelId: 'level-4', levelNumber: 6, score: 70, stars: 2, unlockThreshold: 58, baseReward: 65, sessionId: sharedSid }), { role: 'service_role' }),
    ]);
    assert.equal(JSON.parse(uA.stdout).reward_xp, 65);
    assert.equal(JSON.parse(uB.stdout).reward_xp, 65);
  });

  test('Phase 3G: RPC input validation rejects unsafe parameters and bounds', async () => {
    const invalidCases = [
      { userId: null },
      { userId: USER_A, levelId: '' },
      { userId: USER_A, levelNumber: 0 },
      { userId: USER_A, levelNumber: 1001 },
      { userId: USER_A, score: -1 },
      { userId: USER_A, score: 101 },
      { userId: USER_A, stars: -1 },
      { userId: USER_A, stars: 4 },
      { userId: USER_A, unlockThreshold: -1 },
      { userId: USER_A, unlockThreshold: 101 },
      { userId: USER_A, baseReward: -1 },
      { userId: USER_A, baseReward: 501 },
      { userId: USER_A, starMult: -0.1 },
      { userId: USER_A, starMult: 2.1 },
      { userId: USER_A, scoreMult: -0.1 },
      { userId: USER_A, scoreMult: 2.1 },
      { userId: USER_A, sessionId: '' },
      { userId: USER_A, sessionId: 'x'.repeat(129) },
    ];

    for (const c of invalidCases) {
      const res = await psql(callRpcSql(c), { role: 'service_role', expectError: true });
      assert.equal(res.ok, false, `Expected failure for invalid RPC args: ${JSON.stringify(c)}`);
    }
  });

  test('Phase 4A-4D: real PostgreSQL RLS, table grants, and RPC execution privileges', async () => {
    const asUserA = (innerSql) =>
      `SET LOCAL ROLE authenticated;
       SELECT set_config('request.jwt.claim.sub', ${sqlLit(USER_A)}, true);
       SELECT set_config('request.jwt.claim.role', 'authenticated', true);
       ${innerSql}`;
    const asUserB = (innerSql) =>
      `SET LOCAL ROLE authenticated;
       SELECT set_config('request.jwt.claim.sub', ${sqlLit(USER_B)}, true);
       SELECT set_config('request.jwt.claim.role', 'authenticated', true);
       ${innerSql}`;

    // Progress tables: User A owns CRUD, User B cannot see or mutate User A rows, anon is rejected.
    await psql(
      `BEGIN; ${asUserA(`
        INSERT INTO public.learn_progress (user_id, lesson_id, done, stars, xp) VALUES (${sqlLit(USER_A)}, 'lesson-1', true, 3, 20);
        INSERT INTO public.play_level_progress (user_id, level_id, best_score, stars, attempts, status) VALUES (${sqlLit(USER_A)}, 'level-calm-grounded', 76, 3, 1, 'completed');
        INSERT INTO public.play_user_state (user_id, xp, legacy_base_xp) VALUES (${sqlLit(USER_A)}, 60, 0)
          ON CONFLICT (user_id) DO UPDATE SET xp = EXCLUDED.xp;
      `)} COMMIT;`
    );

    const bSeesA = await psql(
      `BEGIN; ${asUserB(`
        SELECT (SELECT count(*) FROM public.learn_progress WHERE user_id = ${sqlLit(USER_A)})
            + (SELECT count(*) FROM public.play_level_progress WHERE user_id = ${sqlLit(USER_A)})
            + (SELECT count(*) FROM public.play_user_state WHERE user_id = ${sqlLit(USER_A)})
            + (SELECT count(*) FROM public.play_score_sessions WHERE user_id = ${sqlLit(USER_A)})
            + (SELECT count(*) FROM public.server_reward_ledger WHERE user_id = ${sqlLit(USER_A)})
            + (SELECT count(*) FROM public.play_scores WHERE user_id = ${sqlLit(USER_A)});
      `)} COMMIT;`
    );
    assert.equal(Number(bSeesA.stdout.split(/\r?\n/).pop()), 0);

    // User B cannot UPDATE or DELETE User A's progress rows, and cannot INSERT under User A's user_id.
    const bMutateA = await psql(
      `BEGIN; ${asUserB(`
        UPDATE public.play_user_state SET xp = 9999 WHERE user_id = ${sqlLit(USER_A)};
        DELETE FROM public.learn_progress WHERE user_id = ${sqlLit(USER_A)};
      `)} COMMIT;`
    );
    assert.equal(bMutateA.ok, true);
    const aIntact = await psql(
      `SELECT (SELECT xp FROM public.play_user_state WHERE user_id = ${sqlLit(USER_A)})
            || ',' || (SELECT count(*) FROM public.learn_progress WHERE user_id = ${sqlLit(USER_A)});`
    );
    assert.equal(aIntact.stdout, '60,1');

    const bSpoofInsert = await psql(
      `BEGIN; ${asUserB(`
        INSERT INTO public.play_level_progress (user_id, level_id, best_score, stars, attempts, status)
        VALUES (${sqlLit(USER_A)}, 'level-full-command', 100, 3, 1, 'completed');
      `)} COMMIT;`,
      { expectError: true }
    );
    assert.equal(bSpoofInsert.ok, false);
    assert.match(bSpoofInsert.stderr, /row-level security policy/i);

    // Anon cannot read any progress, session, or ledger table.
    for (const tbl of ['learn_progress', 'play_level_progress', 'play_user_state', 'play_scores', 'play_score_sessions', 'server_reward_ledger']) {
      const anonRead = await psql(`BEGIN; SET LOCAL ROLE anon; SELECT count(*) FROM public.${tbl}; COMMIT;`, { expectError: true });
      assert.equal(anonRead.ok, false, `anon unexpectedly permitted on ${tbl}`);
      assert.match(anonRead.stderr, /permission denied/i);
    }

    // Authenticated client CANNOT write server_reward_ledger, play_score_sessions, or play_scores (42501 permission denied).
    const forgeLedger = await psql(
      `BEGIN; ${asUserA(`
        INSERT INTO public.server_reward_ledger (user_id, session_id, level_id, reward_xp, verified)
        VALUES (${sqlLit(USER_A)}, 'forged-1', 'level-1', 9999, true);
      `)} COMMIT;`,
      { expectError: true }
    );
    assert.equal(forgeLedger.ok, false);
    assert.match(forgeLedger.stderr, /permission denied/i);

    const forgeSession = await psql(
      `BEGIN; ${asUserA(`
        INSERT INTO public.play_score_sessions (user_id, session_id, level_id, score, reward_xp)
        VALUES (${sqlLit(USER_A)}, 'forged-2', 'level-1', 100, 999);
      `)} COMMIT;`,
      { expectError: true }
    );
    assert.equal(forgeSession.ok, false);
    assert.match(forgeSession.stderr, /permission denied/i);

    const forgeScore = await psql(
      `BEGIN; ${asUserA(`
        INSERT INTO public.play_scores (user_id, level_id, level_number, score, stars, xp, xp_verified)
        VALUES (${sqlLit(USER_A)}, 'level-full-command', 18, 100, 3, 9999, true);
      `)} COMMIT;`,
      { expectError: true }
    );
    assert.equal(forgeScore.ok, false);
    assert.match(forgeScore.stderr, /permission denied/i);

    // RPC execution denied to PUBLIC, anon, and authenticated; permitted to service_role only.
    for (const r of ['anon', 'authenticated']) {
      const rpcDeny = await psql(
        `BEGIN; SET LOCAL ROLE ${r}; ${callRpcSql({ userId: USER_A, sessionId: `deny-${r}-${crypto.randomUUID()}` })} COMMIT;`,
        { expectError: true }
      );
      assert.equal(rpcDeny.ok, false, `${r} unexpectedly executed submit_play_score`);
      assert.match(rpcDeny.stderr, /permission denied/i);
    }
  });

  test('Phase 5: Express backend end-to-end against local Supabase HTTP + GoTrue + PostgreSQL', async () => {
    const cleanUser = crypto.randomUUID();
    const cleanEmail = `stage3-http-${cleanUser.slice(0, 8)}@example.test`;
    const cleanTok = await createAuthUserViaGoTrue(cleanUser, cleanEmail);

    try {
      // 1. Missing / invalid auth -> 401
      const noAuth = await fetch(`${backendBaseUrl}/api/play/rewards/summary`);
      assert.equal(noAuth.status, 401);
      const badAuth = await fetch(`${backendBaseUrl}/api/play/rewards/summary`, {
        headers: { Authorization: 'Bearer expired.invalid.jwt' },
      });
      assert.equal(badAuth.status, 401);

      // 2. Empty ledger -> 0 serverDerivedXp, 0 verifiedXp, 0 entriesCount
      const emptySum = await fetch(`${backendBaseUrl}/api/play/rewards/summary`, {
        headers: { Authorization: `Bearer ${cleanTok}` },
      });
      assert.equal(emptySum.status, 200);
      assert.deepEqual(await emptySum.json(), {
        userId: cleanUser,
        serverDerivedXp: 0,
        verifiedXp: 0,
        entriesCount: 0,
        clientStateAuthoritative: false,
        trustModel: 'server_ledger_canonical_unverified_scores',
      });

      // 3. Cross-user userId query -> 403
      const crossUser = await fetch(`${backendBaseUrl}/api/play/rewards/summary?userId=${USER_A}`, {
        headers: { Authorization: `Bearer ${cleanTok}` },
      });
      assert.equal(crossUser.status, 403);

      // 4. Submit spoofed XP over HTTP -> backend runs real submit_play_score RPC, stores canonical 40 XP.
      const sid1 = `http-1-${crypto.randomUUID()}`;
      const post1 = await fetch(`${backendBaseUrl}/api/play/score`, {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${cleanTok}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          levelId: 'level-calm-grounded',
          score: 75,
          xp: 180,
          sessionId: sid1,
          displayName: 'HTTP Tester',
        }),
      });
      assert.equal(post1.status, 200);
      const p1Json = await post1.json();
      assert.equal(p1Json.atomicMode, 'rpc');
      assert.equal(p1Json.rewardXp, 40);
      assert.equal(p1Json.xpVerified, false);
      assert.equal(p1Json.scoreVerified, false);

      // 5. Cross-level reuse of sid1 returns 409 Conflict.
      const postCross = await fetch(`${backendBaseUrl}/api/play/score`, {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${cleanTok}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          levelId: 'level-build-confidence',
          score: 80,
          sessionId: sid1,
        }),
      });
      assert.equal(postCross.status, 409);

      // 6. Second valid level commits +50 XP -> summary totals 90 canonical unverified XP.
      const post2 = await fetch(`${backendBaseUrl}/api/play/score`, {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${cleanTok}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          levelId: 'level-build-confidence',
          score: 85,
          sessionId: `http-2-${crypto.randomUUID()}`,
        }),
      });
      assert.equal(post2.status, 200);
      assert.equal((await post2.json()).rewardXp, 50);

      const filledSum = await fetch(`${backendBaseUrl}/api/play/rewards/summary`, {
        headers: { Authorization: `Bearer ${cleanTok}` },
      });
      assert.equal(filledSum.status, 200);
      const sumJson = await filledSum.json();
      assert.deepEqual(sumJson, {
        userId: cleanUser,
        serverDerivedXp: 90,
        verifiedXp: 0,
        entriesCount: 2,
        clientStateAuthoritative: false,
        trustModel: 'server_ledger_canonical_unverified_scores',
      });
      // Ensure response never leaks service role credentials or Postgres URLs.
      const serialized = JSON.stringify(sumJson) + JSON.stringify(p1Json);
      assert.ok(!serialized.includes('postgres://'));
      assert.ok(!serialized.includes(LOCAL_ENV.SERVICE_ROLE_KEY));
    } finally {
      await deleteAuthUser(cleanUser);
    }
  });
});
