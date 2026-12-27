import { describe, expect, it } from 'vitest';

const {
  ANALYSIS_SCHEMA_VERSION,
  SCORING_MODEL_VERSION,
  computeScores,
} = await import('../scoring.js');

describe('scoring.js v4.0 silent-video & evidence coverage contract', () => {
  it('withholds overallScore and energyScore on Vivo V2065 CAMCORDER noise-floor audio', () => {
    const result = computeScores({
      duration: 42.86,
      transcript: '',
      filler_count: 0,
      stutter_count: 0,
      average_rms: 3.17,
      audio_signal_quality: 'noise_floor',
      posture_available: true,
      posture_score: 1.0,
      body_visibility_ratio: 1.0,
      face_visibility_ratio: 1.0,
      average_shoulder_slope: 0.02,
      average_centering_offset: 0.03,
    }, {
      advancedMetrics: {
        vocal: {
          audio_available: false,
          audio_signal_quality: 'noise_floor',
          pitch_mean_hz: null,
          pitch_median_hz: null,
          pitch_std_hz: null,
          hnr_db: null,
          rms_dbfs: -80.3,
          peak_dbfs: -65.2,
          noise_floor_dbfs: -80.3,
          snr_db: 1.2,
        },
      },
    });

    expect(ANALYSIS_SCHEMA_VERSION).toBe('4.0');
    expect(result.analysisVersion).toBe('4.0');
    expect(result.scoring_model.version).toBe(SCORING_MODEL_VERSION);
    expect(result.energyScore).toBeNull();
    expect(result.overallScore).toBeNull();
    expect(result.audioSignalQuality).toBe('noise_floor');
    expect(result.audio.pitchMeanHz).toBeNull();
    expect(result.audio.hnrDb).toBeNull();
    expect(result.evidenceCoverage).toBeTruthy();
    expect(result.evidenceCoverage.level).toBe('insufficient');
    expect(typeof result.pillarContributions).toBe('object');
    expect(result.pillarContributions.energy.status).toBe('unavailable');
    expect(result.pillarContributions.energy.score).toBeNull();
  });

  it('computes overallScore with evidenceCoverage and pillarContributions on normal speech + video', () => {
    const result = computeScores({
      duration: 24.0,
      transcript: 'Today I want to share how our team improved reliability across our mobile app by adding automated checks and clear monitoring.',
      filler_count: 1,
      stutter_count: 0,
      average_rms: 2800,
      audio_signal_quality: 'usable',
      posture_available: true,
      posture_score: 0.92,
      body_visibility_ratio: 0.95,
      face_visibility_ratio: 0.98,
      average_shoulder_slope: 0.015,
      average_centering_offset: 0.02,
    }, {
      toneScore: 76,
      advancedMetrics: {
        vocal: {
          audio_available: true,
          audio_signal_quality: 'usable',
          pitch_mean_hz: 165.4,
          pitch_median_hz: 162.1,
          pitch_std_hz: 24.3,
          pitch_range_hz: 98.0,
          hnr_db: 17.5,
          rms_dbfs: -21.4,
          speech_rms_dbfs: -18.2,
          peak_dbfs: -4.1,
          noise_floor_dbfs: -52.0,
          snr_db: 30.6,
        },
      },
    });

    expect(result.analysisVersion).toBe('4.0');
    expect(typeof result.overallScore).toBe('number');
    expect(result.overallScore).toBeGreaterThanOrEqual(50);
    expect(result.overallScore).toBeLessThanOrEqual(100);
    expect(typeof result.energyScore).toBe('number');
    expect(result.evidenceCoverage).toBeTruthy();
    expect(result.evidenceCoverage.measuredPillarCount).toBeGreaterThanOrEqual(4);
    expect(typeof result.pillarContributions).toBe('object');
    expect(Object.keys(result.pillarContributions).length).toBeGreaterThanOrEqual(5);
    expect(result.pillarContributions.clarity.status).toBe('measured');
  });
});
