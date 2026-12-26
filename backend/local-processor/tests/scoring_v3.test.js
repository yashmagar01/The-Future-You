import { describe, expect, it } from 'vitest';

const {
  ANALYSIS_SCHEMA_VERSION,
  SCORING_MODEL_VERSION,
  UNITS,
  WPM_TARGET_MIN,
  WPM_TARGET_MAX,
  calculateEnergyScore,
  computeScores,
} = await import('../scoring.js');

describe('scoring.js v3.0 explainable measurement contract', () => {
  it('exposes v3 metadata, units map, and unified 120-160 WPM target band', () => {
    expect(ANALYSIS_SCHEMA_VERSION).toBe('4.0');
    expect(SCORING_MODEL_VERSION).toBe('v4.0-evidence-backed');
    expect(WPM_TARGET_MIN).toBe(120);
    expect(WPM_TARGET_MAX).toBe(160);
    expect(UNITS.rmsDbfs).toBe('dBFS');
    expect(UNITS.fillerPerMinute).toBe('occurrences/min');
    expect(UNITS.bodyVisibilityPercent).toBe('%');
    expect(UNITS.faceVisibilityPercent).toBe('%');
  });

  it('returns null WPM for empty transcripts and durations under 1.0s (never clamps to 1s)', () => {
    const tooShort = computeScores({
      duration: 0.6,
      transcript: 'Quick hello world test',
      filler_count: 0,
      average_rms: 2400,
      posture_available: false,
    });
    expect(tooShort.wpm).toBeNull();
    expect(tooShort.wordsPerMinute).toBeNull();
    expect(tooShort.clarityScore).toBeNull();
    expect(tooShort.pacingScore).toBeNull();
    expect(tooShort.unavailableReasons.wordsPerMinute).toMatch(/too short/i);
    // Only energyScore is measured -> overallScore MUST be null!
    expect(tooShort.energyScore).toBeGreaterThan(0);
    expect(tooShort.overallScore).toBeNull();

    const emptyTranscript = computeScores({
      duration: 20,
      transcript: '',
      filler_count: 0,
      average_rms: 2500,
      posture_available: false,
    });
    expect(emptyTranscript.wpm).toBeNull();
    expect(emptyTranscript.clarityScore).toBeNull();
    expect(emptyTranscript.overallScore).toBeNull();
  });

  it('subtracts filler_token_count (not occurrence count) when computing WPM', () => {
    const scored = computeScores({
      duration: 60,
      // 10 tokens total: "you know" (2) + "i mean" (2) + 6 real words
      transcript: 'you know i mean clear steady voice builds real trust',
      filler_count: 2,
      filler_token_count: 4,
      average_rms: 2500,
      posture_available: false,
    });
    expect(scored.wpm).toBe(6);
    expect(scored.fillerWordsCount).toBe(2);
    expect(scored.speech.fillerTokenCount).toBe(4);
    expect(scored.speech.fillerPerMinute).toBe(2);
  });

  it('applies bounded CV consistency penalty even inside the 120-160 WPM band', () => {
    const baseWords = Array(140).fill('word').join(' '); // 140 WPM over 60s
    const steady = computeScores({
      duration: 60,
      transcript: baseWords,
      filler_count: 0,
      wpm_std_dev: 10,
      reliable_wpm_bucket_count: 4,
      pace_variance_available: true,
      average_rms: 2500,
      posture_available: false,
    });
    const erratic = computeScores({
      duration: 60,
      transcript: baseWords,
      filler_count: 0,
      wpm_std_dev: 70, // CV = 0.5 -> (0.5 - 0.15) * 40 = 14
      reliable_wpm_bucket_count: 4,
      pace_variance_available: true,
      average_rms: 2500,
      posture_available: false,
    });
    expect(steady.consistencyPenalty).toBe(0);
    expect(erratic.consistencyPenalty).toBe(14);
    expect(erratic.pacingScore).toBeLessThan(steady.pacingScore);

    const extreme = computeScores({
      duration: 60,
      transcript: baseWords,
      filler_count: 0,
      wpm_std_dev: 300,
      reliable_wpm_bucket_count: 4,
      pace_variance_available: true,
      average_rms: 2500,
      posture_available: false,
    });
    expect(extreme.consistencyPenalty).toBe(20); // bounded cap
  });

  it('never defaults missing slope/offset to 0 and separates body visibility from posture score', () => {
    const missingDetails = computeScores({
      duration: 30,
      transcript: Array(65).fill('steady').join(' '),
      filler_count: 0,
      posture_available: true,
      posture_score: 0.85,
      body_visibility_ratio: 0.62,
      face_visibility_ratio: 0.91,
      average_shoulder_slope: null,
      average_centering_offset: null,
      average_rms: 2500,
    });
    expect(missingDetails.alignmentScore).toBeNull();
    expect(missingDetails.centeringScore).toBeNull();
    expect(missingDetails.visibilityRatio).toBe(0.62);
    expect(missingDetails.metrics.bodyVisibilityPercent.value).toBe(62);
    expect(missingDetails.metrics.faceVisibilityPercent.value).toBe(91);
    expect(missingDetails.confidenceScore).toBe(85);
    expect(missingDetails.unavailableReasons.alignmentScore).toBeTruthy();
    expect(missingDetails.unavailableReasons.centeringScore).toBeTruthy();
  });

  it('does NOT penalize confidenceScore using multimodal fusion signals', () => {
    const base = {
      duration: 60,
      transcript: Array(140).fill('clear').join(' '),
      filler_count: 0,
      posture_available: true,
      posture_score: 0.9,
      body_visibility_ratio: 1.0,
      average_shoulder_slope: 0.01,
      average_centering_offset: 0.02,
      average_rms: 2800,
      wpm_std_dev: 5,
      reliable_wpm_bucket_count: 6,
      pace_variance_available: true,
    };

    const withoutFusion = computeScores(base, { toneScore: 75 });
    const withFusion = computeScores(base, {
      toneScore: 75,
      advancedMetrics: {
        fusion: {
          multimodal_consistency: 0.25,
          signal_spread: 0.72,
          signal_variance: 0.14,
          available_modalities: { vocal: true, text: true, visual: true },
          modality_coverage_percent: 100,
          experimental: true,
        },
        vocal: {
          pitch_mean_hz: 165,
          pitch_std_hz: 32,
          hnr_db: 18.5,
          pause_ratio_percent: 14.2,
          avg_pause_duration_sec: 0.7,
          rms_dbfs: -21.4,
        },
      },
    });

    expect(withFusion.confidenceScore).toBe(withoutFusion.confidenceScore);
    expect(withFusion.phase2Integrated).toBe(true);
    expect(withFusion.fusion.multimodalConsistency).toBe(0.25);
    expect(withFusion.fusion.experimental).toBe(true);
    expect(withFusion.scoring_model.version).toBe('v4.0-evidence-backed');
    expect(withFusion.audio.gainNote).toMatch(/dBFS/i);
    expect(withFusion.audio.gainNote).toMatch(/not dB SPL/i);
  });

  it('requires clarity or >= 2 measured pillars for overallScore and never labels dBFS as dB SPL', () => {
    const energyOnly = computeScores({
      duration: 20,
      transcript: '',
      average_rms: 3000,
      posture_available: false,
    });
    expect(energyOnly.energyScore).toBe(calculateEnergyScore(3000));
    expect(energyOnly.overallScore).toBeNull();

    const postureAndEnergy = computeScores({
      duration: 20,
      transcript: '',
      average_rms: 3000,
      posture_available: true,
      posture_score: 0.8,
      body_visibility_ratio: 0.9,
      average_shoulder_slope: 0.02,
      average_centering_offset: 0.03,
    });
    expect(postureAndEnergy.clarityScore).toBeNull();
    expect(postureAndEnergy.overallScore).not.toBeNull();

    const serialized = JSON.stringify(postureAndEnergy);
    expect(serialized).not.toContain('authenticity_warning');
    expect(serialized).not.toMatch(/fake emotion/i);
  });

  it('populates structured metrics map with status=measured|unavailable and reasons', () => {
    const scored = computeScores(
      {
        duration: 30,
        transcript: 'Clear practice session. Building strong speaking habits daily.',
        filler_count: 1,
        posture_available: false,
        average_rms: 2600,
        wpm_std_dev: 4,
        reliable_wpm_bucket_count: 2,
      },
      {
        toneScore: 78,
        advancedMetrics: {
          coherence: {
            flow_score: 0.72,
            coherence_timeline: [0.72],
            sentence_count: 2,
            lexical_diversity_ttr: 0.88,
            avg_sentence_length_words: 4.5,
          },
        },
      }
    );
    expect(scored.metrics.wordsPerMinute.status).toBe('measured');
    expect(scored.metrics.wordsPerMinute.unit).toBe('WPM');
    expect(scored.metrics.pitchMeanHz.status).toBe('unavailable');
    expect(scored.metrics.pitchMeanHz.value).toBeNull();
    expect(scored.metrics.pitchMeanHz.reason).toBeTruthy();
    expect(scored.unavailableMetrics).toContain('pitchMeanHz');
    expect(scored.language.lexicalDiversityTtr).toBe(0.88);
    expect(scored.language.experimentalCoherenceScore).toBe(72);
  });
});
