import { describe, expect, it } from 'vitest';

process.env.SUPABASE_URL = process.env.SUPABASE_URL || 'http://127.0.0.1:54321';
process.env.SUPABASE_SERVICE_ROLE_KEY = process.env.SUPABASE_SERVICE_ROLE_KEY || 'test-service-role-key';
process.env.ENABLE_QUEUE = 'false';

const { calculateEnergyScore, computeScores } = await import('../scoring.js');
const { default: serverModule } = await import('../server.js');
const {
  claimNextJob,
  recoverExpiredLeases,
  renewLease,
  completeRecordingWithOwnership,
  finalizeRecordingFailure,
  cleanupExpiredStorageVideos,
  getWorkerId,
  normalizeStorageObjectPath,
  processRecording,
  shutdown,
  setActiveJobIdForTest,
  setSupabaseClient,
} = serverModule;

describe('AI scoring calibration & real-shaped Phase 2 contracts', () => {
  it('normalizes 16-bit PCM RMS via dBFS instead of saturating speech at 100', () => {
    expect(calculateEnergyScore(0)).toBe(0);
    const quiet = calculateEnergyScore(250);
    const conversational = calculateEnergyScore(2500);
    const loud = calculateEnergyScore(12000);
    expect(quiet).toBeGreaterThan(20);
    expect(quiet).toBeLessThan(conversational);
    expect(conversational).toBeGreaterThan(60);
    expect(conversational).toBeLessThan(95);
    expect(loud).toBeGreaterThanOrEqual(80);
  });

  it('does not invent posture, tone, or structure when models fail or only 1 sentence exists', () => {
    const scored = computeScores(
      {
        duration: 30,
        transcript: 'Hello world testing clarity and pace.',
        filler_count: 1,
        posture_available: false,
        posture_score: null,
        average_rms: 2200,
        wpm_std_dev: 4,
      },
      {
        toneScore: null,
        phase1StructureScore: null,
        advancedMetrics: {
          vocal: { error: 'Audio extraction failed' },
          kinematic: { error: 'No poses detected in video' },
          coherence: { flow_score: 1.0, coherence_timeline: [], sentence_count: 1, note: 'Not enough sentences' },
          fusion: { error: 'Insufficient modalities for fusion' },
        },
      }
    );

    expect(scored.postureAvailable).toBe(false);
    expect(scored.confidenceScore).toBeNull();
    expect(scored.toneScore).toBeNull();
    expect(scored.structureScore).toBeNull();
    expect(scored.phase2Integrated).toBe(false);
    expect(scored.overallScore).toBeGreaterThan(40);
  });

  it('returns null structureScore when SentenceTransformer errors with flow_score 0', () => {
    const scored = computeScores(
      {
        duration: 45,
        transcript: 'First sentence here. Second sentence follows cleanly.',
        filler_count: 0,
        posture_available: false,
        average_rms: 2400,
        wpm_std_dev: 2,
      },
      {
        toneScore: 76,
        phase1StructureScore: null,
        advancedMetrics: {
          coherence: {
            flow_score: 0.0,
            coherence_timeline: [],
            sentence_count: 0,
            error: "No module named 'sentence_transformers'",
          },
          fusion: { error: 'Insufficient modalities for fusion' },
        },
      }
    );

    expect(scored.structureScore).toBeNull();
    expect(scored.phase2Integrated).toBe(false);
  });

  it('preserves raw flow scale honestly for cohesive vs unrelated coherence outputs and rejects single-sentence notes', () => {
    const base = {
      duration: 20,
      transcript: 'First sentence. Second sentence. Third sentence.',
      filler_count: 0,
      posture_available: false,
      average_rms: 2500,
      wpm_std_dev: 3,
    };

    const cohesive = computeScores(base, {
      toneScore: 70,
      advancedMetrics: {
        coherence: { flow_score: 0.3356, coherence_timeline: [0.3701, 0.3011], sentence_count: 3 },
      },
    });
    const unrelated = computeScores(base, {
      toneScore: 70,
      advancedMetrics: {
        coherence: { flow_score: 0.0692, coherence_timeline: [0.0662, 0.0722], sentence_count: 3 },
      },
    });
    const unpunctuated = computeScores(base, {
      toneScore: 70,
      advancedMetrics: {
        coherence: {
          flow_score: 1.0,
          coherence_timeline: [],
          sentence_count: 1,
          note: 'Not enough sentences for coherence analysis',
        },
      },
    });

    expect(cohesive.experimentalCoherenceScore).toBe(34);
    expect(unrelated.experimentalCoherenceScore).toBe(7);
    expect(cohesive.experimentalCoherenceScore).toBeGreaterThan(unrelated.experimentalCoherenceScore);
    expect(cohesive.structureScore).toBeNull();
    expect(unrelated.structureScore).toBeNull();
    expect(unpunctuated.experimentalCoherenceScore).toBeNull();
    expect(unpunctuated.structureScore).toBeNull();

    const validatedStructure = computeScores(base, { toneScore: 70, validatedStructureScore: 0 });
    expect(validatedStructure.structureScore).toBe(0);
  });

  it('marks pacing unavailable when wpm_std_dev has insufficient observations instead of coercing null to zero', () => {
    const insufficient = computeScores(
      {
        duration: 5,
        transcript: 'Short speech sample with no filler words.',
        filler_count: 0,
        posture_available: false,
        average_rms: 2800,
        wpm_std_dev: null,
        pace_variance_available: false,
      },
      { toneScore: 80 }
    );

    expect(insufficient.paceVarianceAvailable).toBe(false);
    expect(insufficient.consistencyPenalty).toBeNull();
    expect(insufficient.pacingScore).toBeNull();
    expect(insufficient.clarityScore).toBe(100);
    expect(insufficient.overallScore).toBeGreaterThan(75);

    const genuineZeroStd = computeScores(
      {
        duration: 10,
        transcript: Array(24).fill('steady').join(' '),
        filler_count: 0,
        posture_available: false,
        average_rms: 2800,
        wpm_std_dev: 0,
        pace_variance_available: true,
      },
      { toneScore: 80 }
    );
    expect(genuineZeroStd.paceVarianceAvailable).toBe(true);
    expect(genuineZeroStd.consistencyPenalty).toBe(0);
    expect(genuineZeroStd.pacingScore).toBeGreaterThanOrEqual(90);
  });

  it('does not penalize confidenceScore for legacy incongruence_index/authenticity_warning and leaves visibilityRatio null when unmeasured', () => {
    const baseResults = {
      duration: 60,
      transcript: 'Structured reflection builds clarity over time. Practicing daily creates momentum.',
      filler_count: 0,
      posture_available: true,
      posture_score: 0.9,
      average_shoulder_slope: 0.01,
      average_centering_offset: 0.02,
      average_rms: 3000,
      wpm_std_dev: 2,
    };

    const withoutPhase2 = computeScores(baseResults, {
      toneScore: 75,
      phase1StructureScore: 65,
      advancedMetrics: null,
    });

    // Legacy fusion payload shape (incongruence_index/authenticity_warning) alongside kinematic and coherence outputs
    const realPhase2Output = {
      vocal: {
        pitch_var: 24.5,
        hnr_mean: 18.2,
        pause_ratio: 0.16,
        pitch_timeline: [142.1, 149.8],
      },
      kinematic: {
        posture_index: 0.78,
        raw_posture_ratio: 0.351,
        gesture_energy: 1.4,
        frames_processed: 45,
        total_frames: 225,
        gesture_timeline: [0.03, 0.04],
      },
      coherence: {
        flow_score: 0.84,
        coherence_timeline: [0.84],
        sentence_count: 2,
      },
      fusion: {
        incongruence_index: 0.14,
        authenticity_warning: true,
        signal_spread: 0.65,
        strongest_signal: 'text_sentiment',
        weakest_signal: 'pitch_stability',
        normalized_scores: {
          pitch_stability: 0.59,
          voice_quality: 0.61,
          text_sentiment: 0.75,
          body_openness: 0.78,
        },
      },
    };

    const withPhase2 = computeScores(baseResults, {
      toneScore: 75,
      phase1StructureScore: 65,
      advancedMetrics: realPhase2Output,
    });

    expect(withPhase2.phase2Integrated).toBe(true);
    expect(withPhase2.experimentalCoherenceScore).toBe(84);
    expect(withPhase2.structureScore).toBeNull();
    // v3.0 explainable contract: confidence derives strictly from visual posture/alignment/centering
    // and is NOT penalized by experimental incongruence_index / authenticity_warning.
    expect(withPhase2.confidenceScore).toBe(withoutPhase2.confidenceScore);
    expect(withPhase2.confidenceScore).toBe(85);
    expect(withPhase2.fusion.multimodalConsistency).toBeNull();
    // body_visibility_ratio was not provided, so visibilityRatio must stay null (never derived from posture_score).
    expect(withoutPhase2.visibilityRatio).toBeNull();
    expect(withPhase2.visibilityRatio).toBeNull();
    expect(withPhase2.metrics.bodyVisibilityPercent.status).toBe('unavailable');
  });

  it('returns null scores instead of zeros when transcript and audio energy are empty', () => {
    const scored = computeScores(
      {
        duration: 5,
        transcript: '',
        filler_count: 0,
        posture_available: false,
        posture_score: null,
        average_rms: 0,
        wpm_std_dev: 0,
      },
      {
        toneScore: null,
        phase1StructureScore: null,
        advancedMetrics: null,
      }
    );

    expect(scored.clarityScore).toBeNull();
    expect(scored.pacingScore).toBeNull();
    expect(scored.energyScore).toBeNull();
    expect(scored.confidenceScore).toBeNull();
    expect(scored.toneScore).toBeNull();
    expect(scored.overallScore).toBeNull();
  });

  it('ignores unvalidated phase1StructureScore and re-normalizes overallScore across measured metrics', () => {
    const baseResults = {
      duration: 30,
      transcript: 'Clear steady speaking sample with zero filler words today.',
      filler_count: 0,
      posture_available: false,
      posture_score: null,
      average_rms: 2500,
      wpm_std_dev: 3,
      pace_variance_available: true,
    };

    const withoutLegacyOption = computeScores(baseResults, { toneScore: 80 });
    const withLegacyOption = computeScores(baseResults, {
      toneScore: 80,
      phase1StructureScore: 88,
    });

    expect(withLegacyOption.structureScore).toBeNull();
    expect(withLegacyOption.overallScore).toBe(withoutLegacyOption.overallScore);
    expect(withLegacyOption.overallScore).not.toBeNull();
  });
});

describe('Worker queue atomic claiming, lease renewal, ownership guards & retention', () => {
  it('normalizes both raw storage paths and Supabase URLs', () => {
    expect(normalizeStorageObjectPath('user-1/rec-1/video.mp4')).toBe('user-1/rec-1/video.mp4');
    expect(
      normalizeStorageObjectPath('https://proj.supabase.co/storage/v1/object/public/recordings/user-1/rec-1/video.mp4?t=123')
    ).toBe('user-1/rec-1/video.mp4');
  });

  it('loses race gracefully when another worker already claimed the row', async () => {
    const fakeClient = {
      from: () => {
        let isUpdate = false;
        const chain = {
          select: () => chain,
          update: () => {
            isUpdate = true;
            return chain;
          },
          eq: () => chain,
          lt: () => Promise.resolve({ error: null }),
          order: () => chain,
          limit: () =>
            isUpdate
              ? chain
              : Promise.resolve({ data: [{ id: 'rec-1', video_url: 'user-1/rec-1.mp4' }], error: null }),
          maybeSingle: () => Promise.resolve({ data: null, error: null }),
        };
        return chain;
      },
    };
    setSupabaseClient(fakeClient);
    const res = await claimNextJob();
    expect(res.job).toBeNull();
    expect(res.lostRace).toBe(true);
  });

  it('renews lease when owned and rejects stale worker completion/failure writes', async () => {
    const myWorkerId = getWorkerId();
    const state = {
      recordings: [
        {
          id: 'rec-owned',
          status: 'processing',
          processing_worker_id: myWorkerId,
          processing_lease_until: '2026-01-01T00:00:00.000Z',
        },
        {
          id: 'rec-stolen',
          status: 'completed',
          processing_worker_id: 'other-worker-99',
          processing_lease_until: '2099-01-01T00:00:00.000Z',
        },
      ],
      feedback: [],
    };

    const fakeClient = {
      from: (table) => {
        const filters = [];
        let op = 'select';
        let payload = null;
        const applyFilters = (rows) =>
          rows.filter((r) => filters.every(([c, v]) => r[c] === v));

        const chain = {
          select: () => chain,
          update: (p) => {
            op = 'update';
            payload = p;
            return chain;
          },
          upsert: (p) => {
            op = 'upsert';
            payload = p;
            return chain;
          },
          eq: (c, v) => {
            filters.push([c, v]);
            return chain;
          },
          maybeSingle: async () => {
            const matched = applyFilters(state[table]);
            if (op === 'update') {
              matched.forEach((r) => Object.assign(r, payload));
              return { data: matched[0] || null, error: null };
            }
            return { data: matched[0] || null, error: null };
          },
          then: (resolve) => {
            if (op === 'upsert') {
              state[table].push(payload);
              resolve({ data: [payload], error: null });
              return;
            }
            const matched = applyFilters(state[table]);
            if (op === 'update') {
              matched.forEach((r) => Object.assign(r, payload));
            }
            resolve({ data: matched, error: null });
          },
        };
        return chain;
      },
    };
    setSupabaseClient(fakeClient);

    expect(await renewLease('rec-owned')).toBe(true);
    expect(state.recordings[0].processing_lease_until).not.toBe('2026-01-01T00:00:00.000Z');
    expect(await renewLease('rec-stolen')).toBe(false);

    const staleWrite = await completeRecordingWithOwnership('rec-stolen', { recording_id: 'rec-stolen', overall_score: 50 });
    expect(staleWrite).toEqual({ completed: false, stale: true });
    expect(state.feedback).toHaveLength(0);

    await finalizeRecordingFailure('rec-stolen');
    expect(state.recordings[1].status).toBe('completed');
  });

  it('sweeps both completed and failed expired videos while honoring beta_consent 7-day window', async () => {
    const now = Date.now();
    const hoursAgo = (h) => new Date(now - h * 60 * 60 * 1000).toISOString();
    const removedPaths = [];
    const state = {
      recordings: [
        { id: 'rec-std-ok', user_id: 'u-std', video_url: 'u-std/1.webm', status: 'completed', source_deleted_at: null, created_at: hoursAgo(60) },
        { id: 'rec-std-fail', user_id: 'u-std', video_url: 'u-std/2.webm', status: 'failed', source_deleted_at: null, created_at: hoursAgo(60) },
        { id: 'rec-beta-wait', user_id: 'u-beta', video_url: 'u-beta/3.webm', status: 'completed', source_deleted_at: null, created_at: hoursAgo(72) },
      ],
      profiles: [
        { id: 'u-std', beta_consent: false },
        { id: 'u-beta', beta_consent: true },
      ],
    };

    const fakeClient = {
      storage: {
        from: () => ({
          remove: async (paths) => {
            removedPaths.push(...paths);
            return { error: null };
          },
        }),
      },
      from: (table) => {
        const filters = [];
        let op = 'select';
        let payload = null;
        const match = (row) =>
          filters.every(([type, col, val]) => {
            if (type === 'eq') return row[col] === val;
            if (type === 'in') return val.includes(row[col]);
            if (type === 'is') return row[col] === val;
            if (type === 'lt') return String(row[col]) < String(val);
            return true;
          });
        const chain = {
          select: () => chain,
          update: (p) => {
            op = 'update';
            payload = p;
            return chain;
          },
          eq: (c, v) => { filters.push(['eq', c, v]); return chain; },
          in: (c, v) => { filters.push(['in', c, v]); return chain; },
          is: (c, v) => { filters.push(['is', c, v]); return chain; },
          lt: (c, v) => { filters.push(['lt', c, v]); return chain; },
          limit: () => chain,
          then: (resolve) => {
            const matched = state[table].filter(match);
            if (op === 'update') {
              matched.forEach((r) => Object.assign(r, payload));
            }
            resolve({ data: matched, error: null });
          },
        };
        return chain;
      },
    };
    setSupabaseClient(fakeClient);

    const summary = await cleanupExpiredStorageVideos(true);
    expect(summary).toEqual({ scanned: 3, deleted: 2 });
    expect(removedPaths).toEqual(['u-std/1.webm', 'u-std/2.webm']);
    expect(state.recordings[0].source_deleted_at).toBeTruthy();
    expect(state.recordings[1].source_deleted_at).toBeTruthy();
    expect(state.recordings[2].source_deleted_at).toBeNull();
  });

  it('recovers expired leases without resetting active unexpired leases and allows only one concurrent claimer', async () => {
    const pastIso = new Date(Date.now() - 60_000).toISOString();
    const futureIso = new Date(Date.now() + 300_000).toISOString();
    const state = {
      recordings: [
        { id: 'rec-expired', video_url: 'u/expired.mp4', status: 'processing', processing_worker_id: 'dead-worker', processing_lease_until: pastIso, created_at: '2026-01-01T00:00:00Z' },
        { id: 'rec-active', video_url: 'u/active.mp4', status: 'processing', processing_worker_id: 'live-worker', processing_lease_until: futureIso, created_at: '2026-01-01T00:01:00Z' },
      ],
    };

    const fakeClient = {
      from: (table) => {
        const filters = [];
        let op = 'select';
        let payload = null;
        let lim = null;
        const match = (row) =>
          filters.every(([type, col, val]) => (type === 'eq' ? row[col] === val : String(row[col]) < String(val)));

        const chain = {
          select: () => chain,
          update: (p) => { op = 'update'; payload = p; return chain; },
          eq: (c, v) => { filters.push(['eq', c, v]); return chain; },
          lt: (c, v) => { filters.push(['lt', c, v]); return chain; },
          order: () => chain,
          limit: (n) => { lim = n; return chain; },
          maybeSingle: async () => {
            const matched = state[table].filter(match);
            if (op === 'update') {
              const target = matched[0] || null;
              if (target) Object.assign(target, payload);
              return { data: target, error: null };
            }
            return { data: matched[0] || null, error: null };
          },
          then: (resolve) => {
            let matched = state[table].filter(match);
            if (op === 'update') {
              matched.forEach((r) => Object.assign(r, payload));
            }
            if (lim) matched = matched.slice(0, lim);
            resolve({ data: matched, error: null });
          },
        };
        return chain;
      },
    };
    setSupabaseClient(fakeClient);

    await recoverExpiredLeases();
    expect(state.recordings[0].status).toBe('uploaded');
    expect(state.recordings[0].processing_worker_id).toBeNull();
    expect(state.recordings[1].status).toBe('processing');
    expect(state.recordings[1].processing_worker_id).toBe('live-worker');

    const [firstClaim, secondClaim] = await Promise.all([claimNextJob(), claimNextJob()]);
    const claimedCount = [firstClaim, secondClaim].filter((r) => r.job !== null).length;
    const lostCount = [firstClaim, secondClaim].filter((r) => r.lostRace).length;
    expect(claimedCount).toBe(1);
    expect(lostCount).toBe(1);
  });

  it('prevents duplicate feedback rows via onConflict upsert and releases active job on graceful shutdown', async () => {
    const myWorkerId = getWorkerId();
    const state = {
      recordings: [
        {
          id: 'rec-dup',
          status: 'processing',
          processing_worker_id: myWorkerId,
          processing_lease_until: '2099-01-01T00:00:00.000Z',
        },
        {
          id: 'rec-shutdown',
          status: 'processing',
          processing_worker_id: myWorkerId,
          processing_lease_until: '2099-01-01T00:00:00.000Z',
        },
      ],
      feedback: [
        { recording_id: 'rec-dup', overall_score: 70 },
      ],
    };

    const fakeClient = {
      from: (table) => {
        const filters = [];
        let op = 'select';
        let payload = null;
        let conflictCol = null;
        const match = (row) => filters.every(([c, v]) => row[c] === v);
        const chain = {
          select: () => chain,
          update: (p) => { op = 'update'; payload = p; return chain; },
          upsert: (p, opts) => { op = 'upsert'; payload = p; conflictCol = opts?.onConflict; return chain; },
          eq: (c, v) => { filters.push([c, v]); return chain; },
          maybeSingle: async () => {
            const matched = state[table].filter(match);
            if (op === 'update') matched.forEach((r) => Object.assign(r, payload));
            return { data: matched[0] || null, error: null };
          },
          then: (resolve) => {
            if (op === 'upsert') {
              const existing = conflictCol
                ? state[table].find((r) => r[conflictCol] === payload[conflictCol])
                : null;
              if (existing) Object.assign(existing, payload);
              else state[table].push(payload);
              resolve({ data: [payload], error: null });
              return;
            }
            const matched = state[table].filter(match);
            if (op === 'update') matched.forEach((r) => Object.assign(r, payload));
            resolve({ data: matched, error: null });
          },
        };
        return chain;
      },
    };
    setSupabaseClient(fakeClient);

    const writeRes = await completeRecordingWithOwnership('rec-dup', {
      recording_id: 'rec-dup',
      overall_score: 88,
    });
    expect(writeRes).toEqual({ completed: true, stale: false });
    expect(state.feedback).toHaveLength(1);
    expect(state.feedback[0].overall_score).toBe(88);

    setActiveJobIdForTest('rec-shutdown');
    await shutdown('SIGTERM');
    setActiveJobIdForTest(null);
    expect(state.recordings[1].status).toBe('uploaded');
    expect(state.recordings[1].processing_worker_id).toBeNull();
    expect(state.recordings[1].processing_lease_until).toBeNull();
  });

  it('persists failure_reason inside metadata while preserving existing keys and guarding ownership', async () => {
    const myWorkerId = getWorkerId();
    const state = {
      recordings: [
        {
          id: 'rec-fail-owned',
          status: 'processing',
          processing_worker_id: myWorkerId,
          processing_lease_until: '2099-01-01T00:00:00.000Z',
          metadata: { source: 'android', client_recording_id: 'local-42' },
        },
        {
          id: 'rec-fail-stolen',
          status: 'processing',
          processing_worker_id: 'other-worker-99',
          processing_lease_until: '2099-01-01T00:00:00.000Z',
          metadata: { source: 'android' },
        },
      ],
    };

    const fakeClient = {
      from: (table) => {
        const filters = [];
        let op = 'select';
        let payload = null;
        const match = (row) => filters.every(([c, v]) => row[c] === v);
        const chain = {
          select: () => chain,
          update: (p) => { op = 'update'; payload = p; return chain; },
          eq: (c, v) => { filters.push([c, v]); return chain; },
          maybeSingle: async () => ({ data: state[table].find(match) || null, error: null }),
          then: (resolve) => {
            const matched = state[table].filter(match);
            if (op === 'update') matched.forEach((r) => Object.assign(r, payload));
            resolve({ data: matched, error: null });
          },
        };
        return chain;
      },
    };
    setSupabaseClient(fakeClient);

    await finalizeRecordingFailure('rec-fail-owned', 'Analysis worker exited with code 1.');
    await finalizeRecordingFailure('rec-fail-stolen', 'Should not overwrite.');

    expect(state.recordings[0].status).toBe('failed');
    expect(state.recordings[0].processing_worker_id).toBeNull();
    expect(state.recordings[0].metadata).toEqual({
      source: 'android',
      client_recording_id: 'local-42',
      failure_reason: 'Analysis worker exited with code 1.',
    });
    expect(state.recordings[1].status).toBe('processing');
    expect(state.recordings[1].metadata).toEqual({ source: 'android' });
  });

  it('claims high-priority jobs before older low-priority jobs and dead-letters after max_processing_attempts', async () => {
    const pastIso = new Date(Date.now() - 60_000).toISOString();
    const state = {
      recordings: [
        {
          id: 'rec-low-old',
          user_id: 'user-a',
          video_url: 'user-a/low.mp4',
          status: 'uploaded',
          priority: 'low',
          processing_attempts: 0,
          max_processing_attempts: 3,
          created_at: '2026-01-01T00:00:00Z',
        },
        {
          id: 'rec-high-new',
          user_id: 'user-b',
          video_url: 'user-b/high.mp4',
          status: 'uploaded',
          priority: 'high',
          processing_attempts: 0,
          max_processing_attempts: 3,
          created_at: '2026-01-02T00:00:00Z',
        },
        {
          id: 'rec-dead-letter',
          user_id: 'user-c',
          video_url: 'user-c/dead.mp4',
          status: 'processing',
          priority: 'low',
          processing_worker_id: 'dead-worker',
          processing_lease_until: pastIso,
          processing_attempts: 2,
          max_processing_attempts: 3,
          metadata: { source: 'web' },
          created_at: '2026-01-01T00:05:00Z',
        },
      ],
    };

    const fakeClient = {
      from: (table) => {
        const filters = [];
        const orders = [];
        let op = 'select';
        let payload = null;
        let lim = null;
        const match = (row) =>
          filters.every(([type, col, val]) => (type === 'eq' ? row[col] === val : String(row[col]) < String(val)));
        const sortRows = (rows) =>
          [...rows].sort((a, b) => {
            for (const [col, asc] of orders) {
              const cmp = String(a[col] ?? '').localeCompare(String(b[col] ?? ''));
              if (cmp !== 0) return asc ? cmp : -cmp;
            }
            return 0;
          });
        const chain = {
          select: () => chain,
          update: (p) => { op = 'update'; payload = p; return chain; },
          eq: (c, v) => { filters.push(['eq', c, v]); return chain; },
          lt: (c, v) => { filters.push(['lt', c, v]); return chain; },
          order: (c, opts) => { orders.push([c, opts?.ascending !== false]); return chain; },
          limit: (n) => { lim = n; return chain; },
          maybeSingle: async () => {
            const matched = sortRows(state[table].filter(match));
            const target = matched[0] || null;
            if (op === 'update' && target) Object.assign(target, payload);
            return { data: target, error: null };
          },
          then: (resolve) => {
            let matched = sortRows(state[table].filter(match));
            if (op === 'update') matched.forEach((r) => Object.assign(r, payload));
            if (lim) matched = matched.slice(0, lim);
            resolve({ data: matched, error: null });
          },
        };
        return chain;
      },
    };
    setSupabaseClient(fakeClient);

    const claim = await claimNextJob();
    expect(claim.job?.id).toBe('rec-high-new');
    expect(state.recordings[2].status).toBe('failed');
    expect(state.recordings[2].failure_code).toBe('MAX_RETRIES_EXCEEDED');
    expect(state.recordings[2].processing_attempts).toBe(3);
  });

  it('prefers atomic complete_recording_analysis RPC and rejects invalid storage paths in processRecording', async () => {
    const myWorkerId = getWorkerId();
    const rpcCalls = [];
    const signedUrlCalls = [];
    const state = {
      recordings: [
        {
          id: 'rec-invalid-path',
          user_id: 'user-a',
          status: 'processing',
          processing_worker_id: myWorkerId,
          processing_lease_until: '2099-01-01T00:00:00.000Z',
          metadata: {},
        },
      ],
    };

    const fakeClient = {
      rpc: async (fnName, params) => {
        rpcCalls.push({ fnName, params });
        if (fnName === 'complete_recording_analysis') {
          return { data: params.p_recording_id === 'rec-rpc-ok', error: null };
        }
        return { data: null, error: { code: 'PGRST202', message: 'missing' } };
      },
      storage: {
        from: () => ({
          createSignedUrl: async (p) => {
            signedUrlCalls.push(p);
            return { data: { signedUrl: 'https://unused.test' }, error: null };
          },
        }),
      },
      from: (table) => {
        const filters = [];
        let op = 'select';
        let payload = null;
        const match = (row) => filters.every(([c, v]) => row[c] === v);
        const chain = {
          select: () => chain,
          update: (p) => { op = 'update'; payload = p; return chain; },
          eq: (c, v) => { filters.push([c, v]); return chain; },
          maybeSingle: async () => ({ data: state[table].find(match) || null, error: null }),
          then: (resolve) => {
            const matched = state[table].filter(match);
            if (op === 'update') matched.forEach((r) => Object.assign(r, payload));
            resolve({ data: matched, error: null });
          },
        };
        return chain;
      },
    };
    setSupabaseClient(fakeClient);

    expect(await completeRecordingWithOwnership('rec-rpc-ok', { overall_score: 90 }, '3.0')).toEqual({
      completed: true,
      stale: false,
    });
    expect(await completeRecordingWithOwnership('rec-rpc-stale', { overall_score: 90 }, '3.0')).toEqual({
      completed: false,
      stale: true,
    });
    expect(rpcCalls).toHaveLength(2);
    expect(rpcCalls[0].params.p_analysis_version).toBe('3.0');

    await processRecording('rec-invalid-path', 'user-b/../secret.mp4', 'user-a');
    expect(signedUrlCalls).toHaveLength(0);
    expect(state.recordings[0].status).toBe('failed');
    expect(state.recordings[0].failure_code).toBe('INVALID_STORAGE_PATH');
  });
});
