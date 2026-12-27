// Canonical v4.0 evidence-backed 4-pillar scoring calibration
// (clarity 0.35, visualPresence/confidence 0.25, tone 0.20, energy 0.20)
// Explicit audio-signal-quality gating, evidence coverage, pillar contributions,
// units, unavailable reasons, and zero fabricated baselines.

const ANALYSIS_SCHEMA_VERSION = '4.0';
const SCORING_MODEL_VERSION = 'v4.0-evidence-backed';
const WPM_TARGET_MIN = 120;
const WPM_TARGET_MAX = 160;
const WPM_BRISK_MAX = 180;
const WPM_TARGET_CENTER = 140;
const WPM_PACING_SIGMA = 45;

const SCORE_WEIGHTS = {
  clarity: 0.35,
  confidence: 0.25,
  tone: 0.20,
  energy: 0.20,
};

const UNITS = {
  wordsPerMinute: 'WPM',
  pitchMeanHz: 'Hz',
  pitchMedianHz: 'Hz',
  pitchStdHz: 'Hz',
  pitchRangeHz: 'Hz',
  hnrDb: 'dB',
  pauseRatioPercent: '%',
  avgPauseDurationSec: 's',
  maxPauseDurationSec: 's',
  rmsDbfs: 'dBFS',
  speechRmsDbfs: 'dBFS',
  noiseFloorDbfs: 'dBFS',
  snrDb: 'dB',
  fillerPerMinute: 'occurrences/min',
  bodyVisibilityPercent: '%',
  faceVisibilityPercent: '%',
  gestureActivity: 'shoulder_widths/s',
  framingScore: 'score_0_100',
  landmarkConfidence: 'ratio_0_1',
  lightingMeanLuma: 'luma_0_255',
  lexicalDiversityTtr: 'ratio_0_1',
};

const NON_USABLE_AUDIO_QUALITIES = new Set(['no_stream', 'silent', 'noise_floor']);

const ENERGY_GAIN_NOTE =
  'Digital loudness is measured in dBFS (relative to full scale), which depends on microphone gain and automatic gain control (AGC). It is not dB SPL.';

function isFiniteNumber(value) {
  return typeof value === 'number' && Number.isFinite(value);
}

function clampScore(value) {
  return Math.max(0, Math.min(100, Math.round(value)));
}

function rmsToDbfs(rms) {
  if (!isFiniteNumber(rms) || rms <= 0) return null;
  const normalized = Math.min(1, Math.max(1e-6, rms / 32768));
  return Number((20 * Math.log10(normalized)).toFixed(2));
}

function pickFinite(...values) {
  for (const val of values) {
    if (isFiniteNumber(val)) return val;
  }
  return null;
}

/**
 * Calibrate energy score from 16-bit signed PCM RMS amplitude (0..32768).
 * Uses normalized digital dBFS so normal speech (-35..-12 dBFS) avoids saturating at 100.
 * Note: dBFS is microphone-gain/AGC dependent and must never be labeled dB SPL.
 */
function calculateEnergyScore(rms) {
  if (!isFiniteNumber(rms) || rms <= 0) return 0;
  const dbfs = rmsToDbfs(rms);
  if (dbfs == null) return 0;

  if (dbfs < -45) {
    return clampScore(((dbfs + 70) / 25) * 40);
  }
  if (dbfs <= -12) {
    return clampScore(40 + ((dbfs + 45) / 33) * 60);
  }
  // Gentle clipping penalty above -12 dBFS
  return Math.max(70, clampScore(100 - (dbfs + 12) * 2.5));
}

function buildMetricEntry(value, unit, reason = null) {
  const measured = value !== null && value !== undefined && (typeof value !== 'number' || Number.isFinite(value));
  return {
    value: measured ? value : null,
    unit: unit || null,
    status: measured ? 'measured' : 'unavailable',
    reason: measured ? null : (reason || 'Metric unavailable'),
  };
}

function deriveFeedbackHighlights({
  clarityScore,
  pacingScore,
  wpm,
  fillerCount,
  confidenceScore,
  energyScore,
  structureScore,
  postureAvailable,
  occlusionWarning,
  lightingWarning,
}) {
  const strengths = [];
  const improvements = [];

  if (clarityScore != null && clarityScore >= 80 && wpm != null) {
    strengths.push(`Clear vocal delivery (${wpm} WPM, ${fillerCount} fillers)`);
  } else if (fillerCount > 4) {
    improvements.push(`Reduce filler words (${fillerCount} detected) by pausing silently between thoughts`);
  }

  if (pacingScore != null && pacingScore >= 80 && wpm != null) {
    strengths.push(`Well-balanced speaking pace at ${wpm} WPM`);
  } else if (wpm != null && wpm > WPM_BRISK_MAX) {
    improvements.push(`Slow down from ${wpm} WPM toward the ${WPM_TARGET_MIN}-${WPM_TARGET_MAX} WPM conversational range`);
  } else if (wpm != null && wpm > WPM_TARGET_MAX) {
    improvements.push(`Ease back slightly from a brisk ${wpm} WPM toward ${WPM_TARGET_MIN}-${WPM_TARGET_MAX} WPM`);
  } else if (wpm != null && wpm < WPM_TARGET_MIN) {
    improvements.push(`Pick up your pace slightly from ${wpm} WPM toward ${WPM_TARGET_MIN}-${WPM_TARGET_MAX} WPM to keep momentum steady`);
  } else if (clarityScore == null) {
    improvements.push('No clear speech detected—check microphone input and speak near the mic');
  }

  if (postureAvailable && confidenceScore != null) {
    if (confidenceScore >= 80) strengths.push('Strong posture alignment and camera presence');
    else if (confidenceScore < 65) improvements.push('Center yourself in frame and keep shoulders level for stronger presence');
  }
  if (occlusionWarning === true) {
    improvements.push('Keep your face and shoulders consistently visible in frame');
  }
  if (lightingWarning === 'low_light') {
    improvements.push('Add soft front lighting so facial framing is easier to detect');
  } else if (lightingWarning === 'overexposed') {
    improvements.push('Reduce bright backlighting or glare for clearer framing');
  }

  if (energyScore != null) {
    if (energyScore >= 75) strengths.push('Steady digital loudness level (dBFS)');
    else if (energyScore < 55) improvements.push('Check microphone distance or speak slightly louder for a stronger signal level');
  }

  if (structureScore != null) {
    if (structureScore >= 80) strengths.push('Strong validated structure score');
    else if (structureScore < 65) improvements.push('Connect adjacent points with clearer transitions');
  }

  if (strengths.length === 0) strengths.push('Completed reflection session');
  if (improvements.length === 0) improvements.push('Keep practicing consistently to maintain vocal steadiness');

  return { strengths, improvements };
}

function computeScores(results, options = {}) {
  const unavailableReasons = {};
  const rawDuration = isFiniteNumber(results?.duration) ? Number(results.duration) : null;
  const hasValidDuration = rawDuration != null && rawDuration >= 1.0;

  const transcript = String(results?.transcript || '').trim();
  const wordList = transcript ? transcript.split(/\s+/).filter(Boolean) : [];
  const hasSpeech = wordList.length > 0;

  const fillerCount = isFiniteNumber(results?.filler_count) && results.filler_count >= 0
    ? Number(results.filler_count)
    : 0;
  const fillerTokenCount = isFiniteNumber(results?.filler_token_count) && results.filler_token_count >= 0
    ? Number(results.filler_token_count)
    : fillerCount;
  const stutterCount = isFiniteNumber(results?.stutter_count) && results.stutter_count >= 0
    ? Number(results.stutter_count)
    : 0;
  const fillerWordsDetected = Array.isArray(results?.filler_words_detected)
    ? results.filler_words_detected
    : [];
  const stutterEvents = Array.isArray(results?.stutter_events)
    ? results.stutter_events
    : [];

  let wpm = null;
  if (!hasSpeech) {
    unavailableReasons.wordsPerMinute = 'No spoken words transcribed';
  } else if (!hasValidDuration) {
    unavailableReasons.wordsPerMinute = 'Recording too short for reliable speaking-rate estimate';
  } else {
    const effectiveWords = Math.max(0, wordList.length - fillerTokenCount);
    wpm = Math.round(effectiveWords / (rawDuration / 60));
  }

  const durationMin = hasValidDuration ? rawDuration / 60 : null;
  const fillerPerMinute = hasSpeech && durationMin != null && durationMin > 0
    ? Number((fillerCount / durationMin).toFixed(2))
    : null;
  if (fillerPerMinute == null) {
    unavailableReasons.fillerPerMinute = unavailableReasons.wordsPerMinute || 'Unavailable';
  }

  const fluencyScore = hasSpeech && durationMin != null
    ? clampScore(100 * Math.exp(-0.15 * Math.max(0, (fillerCount / durationMin) - 1)))
    : null;

  const rawPacingScore =
    wpm != null
      ? 100 * Math.exp(-Math.pow(wpm - WPM_TARGET_CENTER, 2) / (2 * Math.pow(WPM_PACING_SIGMA, 2)))
      : null;

  const reliableBucketCount = isFiniteNumber(results?.reliable_wpm_bucket_count)
    ? Number(results.reliable_wpm_bucket_count)
    : null;
  const hasPaceVariance =
    hasSpeech &&
    hasValidDuration &&
    wpm != null &&
    isFiniteNumber(results?.wpm_std_dev) &&
    Number(results.wpm_std_dev) >= 0 &&
    results?.pace_variance_available !== false &&
    (reliableBucketCount == null || reliableBucketCount >= 2);

  let consistencyPenalty = null;
  let pacingScore = null;
  if (hasPaceVariance) {
    // Bounded normalized coefficient-of-variation penalty (no bypass inside target band)
    if (wpm > 0) {
      const cv = Number(results.wpm_std_dev) / wpm;
      consistencyPenalty = Math.round(Math.min(20, Math.max(0, (cv - 0.15) * 40)));
    } else {
      consistencyPenalty = 0;
    }
    pacingScore = Math.max(0, Math.min(100, Math.round(rawPacingScore - consistencyPenalty)));
  } else {
    unavailableReasons.pacingScore = !hasSpeech
      ? 'No spoken words transcribed'
      : !hasValidDuration
      ? 'Recording too short for reliable speaking-rate estimate'
      : 'At least 2 reliable 4s+ speech windows are required to measure pace consistency';
  }

  const clarityScore = hasSpeech && hasValidDuration
    ? (pacingScore != null ? Math.round((fluencyScore + pacingScore) / 2) : fluencyScore)
    : null;
  if (clarityScore == null) {
    unavailableReasons.clarityScore = unavailableReasons.wordsPerMinute || 'Speech clarity unavailable';
  }

  // Advanced Phase 2 outputs
  const adv = options.advancedMetrics && !options.advancedMetrics.error ? options.advancedMetrics : null;
  const vocal = adv?.vocal && !adv.vocal.error ? adv.vocal : null;
  const kinematic = adv?.kinematic && !adv.kinematic.error ? adv.kinematic : null;
  const coherence = adv?.coherence && !adv.coherence.error ? adv.coherence : null;
  const fusion = adv?.fusion && !adv.fusion.error ? adv.fusion : null;

  // Phase 1 posture (never default missing slope/offset to 0!)
  const hasPhase1Posture =
    results?.posture_available !== false &&
    isFiniteNumber(results?.posture_score);

  const slope = isFiniteNumber(results?.average_shoulder_slope) ? results.average_shoulder_slope : null;
  const offset = isFiniteNumber(results?.average_centering_offset) ? results.average_centering_offset : null;

  const alignmentScore = hasPhase1Posture && slope != null
    ? Math.max(0, Math.min(50, 50 * (1 - slope / 0.2)))
    : null;
  const centeringScore = hasPhase1Posture && offset != null
    ? Math.max(0, Math.min(50, 50 * (1 - offset / 0.3)))
    : null;

  if (hasPhase1Posture && alignmentScore == null) {
    unavailableReasons.alignmentScore = 'Shoulder slope measurement unavailable';
  }
  if (hasPhase1Posture && centeringScore == null) {
    unavailableReasons.centeringScore = 'Head centering offset unavailable';
  }

  let phase1Confidence = null;
  if (hasPhase1Posture) {
    if (alignmentScore != null && centeringScore != null) {
      phase1Confidence = clampScore(results.posture_score * (alignmentScore + centeringScore));
    } else if (alignmentScore != null) {
      phase1Confidence = clampScore(results.posture_score * alignmentScore * 2);
    } else if (centeringScore != null) {
      phase1Confidence = clampScore(results.posture_score * centeringScore * 2);
    } else {
      phase1Confidence = clampScore(results.posture_score * 100);
    }
  }

  const hasKinematic =
    kinematic != null &&
    isFiniteNumber(kinematic.posture_index) &&
    (kinematic.frames_processed == null || kinematic.frames_processed > 0);
  const kinematicPosture = hasKinematic
    ? clampScore(kinematic.posture_index <= 1 ? kinematic.posture_index * 100 : kinematic.posture_index)
    : null;

  // Confidence derives strictly from measured visual posture/alignment/centering (no fusion penalty/cliff)
  const confidenceScore = phase1Confidence != null ? phase1Confidence : kinematicPosture;
  const postureAvailable = confidenceScore != null;
  if (!postureAvailable) {
    unavailableReasons.confidenceScore =
      results?.video_error ||
      results?.unavailable_reasons?.posture ||
      kinematic?.unavailable_reasons?.posture ||
      'Insufficient visible upper-body frames for visual posture measurement';
  }

  // True body & face visibility ratios (never substitute posture_score!)
  const bodyVisibilityRatio = isFiniteNumber(results?.body_visibility_ratio)
    ? Number(results.body_visibility_ratio)
    : (isFiniteNumber(kinematic?.body_visibility_percent)
      ? Number((kinematic.body_visibility_percent / 100).toFixed(4))
      : null);
  const bodyVisibilityPercent = isFiniteNumber(kinematic?.body_visibility_percent)
    ? Number(kinematic.body_visibility_percent)
    : (bodyVisibilityRatio != null ? Number((bodyVisibilityRatio * 100).toFixed(2)) : null);
  if (bodyVisibilityPercent == null) {
    unavailableReasons.bodyVisibilityPercent = 'Body visibility was not measured';
  }

  const faceVisibilityRatio = isFiniteNumber(results?.face_visibility_ratio)
    ? Number(results.face_visibility_ratio)
    : (isFiniteNumber(kinematic?.face_visibility_percent)
      ? Number((kinematic.face_visibility_percent / 100).toFixed(4))
      : null);
  const faceVisibilityPercent = isFiniteNumber(kinematic?.face_visibility_percent)
    ? Number(kinematic.face_visibility_percent)
    : (faceVisibilityRatio != null ? Number((faceVisibilityRatio * 100).toFixed(2)) : null);
  if (faceVisibilityPercent == null) {
    unavailableReasons.faceVisibilityPercent = 'Face visibility was not measured';
  }

  // Tone stays null when emotion model failed/unavailable
  const toneScore = isFiniteNumber(options.toneScore)
    ? clampScore(options.toneScore)
    : null;
  if (toneScore == null) {
    unavailableReasons.toneScore = hasSpeech
      ? 'Text tone/emotion model unavailable'
      : 'No spoken words available for tone analysis';
  }

  // Energy strictly from measured usable audio signal in dBFS (never noise floor, never dB SPL)
  const rawRmsDbfs = pickFinite(results?.rms_dbfs, vocal?.rms_dbfs, isFiniteNumber(results?.average_rms) && results.average_rms > 0 ? rmsToDbfs(results.average_rms) : null);
  const rawPeakDbfs = pickFinite(results?.peak_dbfs, vocal?.peak_dbfs, results?.audio_signal_diagnostics?.peak_dbfs, vocal?.audio_signal_diagnostics?.peak_dbfs);
  const noiseFloorDbfs = pickFinite(results?.noise_floor_dbfs, vocal?.noise_floor_dbfs, results?.audio_signal_diagnostics?.noise_floor_dbfs, vocal?.audio_signal_diagnostics?.noise_floor_dbfs);
  const speechRmsDbfs = pickFinite(results?.speech_rms_dbfs, vocal?.speech_rms_dbfs);
  const snrDb = pickFinite(results?.snr_db, vocal?.snr_db, results?.audio_signal_diagnostics?.snr_db, vocal?.audio_signal_diagnostics?.snr_db);

  const declaredAudioQuality = results?.audio_signal_quality || vocal?.audio_signal_quality || null;
  const inferredAudioQuality = (() => {
    if (declaredAudioQuality) return declaredAudioQuality;
    if (results?.audio_available === false) return 'no_stream';
    if (rawRmsDbfs == null && !(isFiniteNumber(results?.average_rms) && results.average_rms > 0)) return 'silent';
    if (rawPeakDbfs != null && rawPeakDbfs < -50) return 'noise_floor';
    if (rawRmsDbfs != null && rawRmsDbfs < -55 && speechRmsDbfs == null) return 'noise_floor';
    if (speechRmsDbfs == null && !hasSpeech && rawRmsDbfs != null && rawRmsDbfs < -45) return 'noise_floor';
    return 'usable_speech';
  })();
  const isAudioUsable = !NON_USABLE_AUDIO_QUALITIES.has(inferredAudioQuality);
  const audioSignalDiagnostics =
    results?.audio_signal_diagnostics ||
    vocal?.audio_signal_diagnostics || {
      has_audio_stream: inferredAudioQuality !== 'no_stream',
      rms_dbfs: rawRmsDbfs,
      peak_dbfs: rawPeakDbfs,
      noise_floor_dbfs: noiseFloorDbfs,
      speech_rms_dbfs: speechRmsDbfs,
      snr_db: snrDb,
    };

  const hasAudioSignal = isAudioUsable && isFiniteNumber(results?.average_rms) && results.average_rms > 0;
  const energyScore = hasAudioSignal ? calculateEnergyScore(results.average_rms) : null;
  const rmsDbfs = rawRmsDbfs;
  if (energyScore == null) {
    unavailableReasons.energyScore = !isAudioUsable
      ? `Audio contains only ${inferredAudioQuality.replace('_', ' ')} (${rawRmsDbfs ?? 'N/A'} dBFS mean${rawPeakDbfs != null ? `, ${rawPeakDbfs} dBFS peak` : ''}); check microphone input.`
      : 'No non-silent audio signal available for digital loudness estimate';
  }
  if (rmsDbfs == null) {
    unavailableReasons.rmsDbfs = 'Audio signal level (dBFS) unavailable';
  }

  // Vocal acoustics (strictly gated on usable audio; explicit units, null when unavailable)
  const pitchMeanHz = isAudioUsable ? pickFinite(vocal?.pitch_mean_hz) : null;
  const pitchMedianHz = isAudioUsable ? pickFinite(vocal?.pitch_median_hz) : null;
  const pitchStdHz = isAudioUsable ? pickFinite(vocal?.pitch_std_hz, vocal?.pitch_var) : null;
  const pitchRangeHz = isAudioUsable ? pickFinite(vocal?.pitch_range_hz) : null;
  const pitchTimelineHz = isAudioUsable
    ? (Array.isArray(vocal?.pitch_timeline_hz)
      ? vocal.pitch_timeline_hz
      : (Array.isArray(vocal?.pitch_timeline) ? vocal.pitch_timeline : []))
    : [];
  const hnrDb = isAudioUsable ? pickFinite(vocal?.hnr_db, vocal?.hnr_mean) : null;

  if (pitchMeanHz == null) {
    unavailableReasons.pitchMeanHz = vocal?.unavailable_reasons?.pitch || 'No voiced pitch frames detected';
  }
  if (pitchStdHz == null) {
    unavailableReasons.pitchStdHz = vocal?.unavailable_reasons?.pitch || 'No voiced pitch frames detected';
  }
  if (hnrDb == null) {
    unavailableReasons.hnrDb = vocal?.unavailable_reasons?.hnr || 'No valid harmonic frames detected above noise floor';
  }

  // Pauses
  const pauseCount = pickFinite(results?.pause_count, vocal?.pause_count);
  const pauseRatioPercent = pickFinite(
    results?.pause_ratio_percent,
    vocal?.pause_ratio_percent,
    isFiniteNumber(vocal?.pause_ratio) ? Number((vocal.pause_ratio * 100).toFixed(2)) : null
  );
  const avgPauseDurationSec = pickFinite(results?.avg_pause_duration_seconds, vocal?.avg_pause_duration_sec);
  const maxPauseDurationSec = pickFinite(results?.max_pause_duration_seconds, vocal?.max_pause_duration_sec);

  if (pauseRatioPercent == null) {
    unavailableReasons.pauseRatioPercent =
      results?.unavailable_reasons?.pauses ||
      vocal?.unavailable_reasons?.pauses ||
      'Insufficient observations to measure pause ratio';
  }
  if (avgPauseDurationSec == null) {
    unavailableReasons.avgPauseDurationSec = unavailableReasons.pauseRatioPercent || 'Pause duration unavailable';
  }

  // Experimental sentence-similarity signal (adjacent cosine in [-1, 1])
  const hasRealCoherence =
    coherence != null &&
    !coherence.note &&
    !coherence.unavailable_reason &&
    isFiniteNumber(coherence.flow_score) &&
    (coherence.sentence_count == null || coherence.sentence_count >= 2) &&
    Array.isArray(coherence.coherence_timeline) &&
    coherence.coherence_timeline.length > 0;

  let experimentalCoherenceScore = null;
  if (hasRealCoherence) {
    const rawFlow = Number(coherence.flow_score);
    experimentalCoherenceScore = clampScore(rawFlow <= 1 ? Math.max(0, rawFlow) * 100 : rawFlow);
  } else {
    unavailableReasons.experimentalCoherenceScore =
      coherence?.unavailable_reason ||
      coherence?.note ||
      'At least 2 sentences and a loaded coherence model are required';
  }

  const structureScore = isFiniteNumber(options.validatedStructureScore)
    ? clampScore(options.validatedStructureScore)
    : null;
  if (structureScore == null) {
    unavailableReasons.structureScore = 'Validated discourse structure rubric is not enabled';
  }

  // Experimental multimodal consistency summary (v3 non-diagnostic fields)
  const hasRealFusion =
    fusion != null &&
    !fusion.unavailable_reason &&
    isFiniteNumber(fusion.multimodal_consistency);

  const phase2Integrated = Boolean(hasRealCoherence || hasRealFusion || hasKinematic);

  // Overall score gating + evidence coverage contract (never publish a score from noise floor or single pillar!)
  const pillarDefs = [
    {
      key: 'clarity',
      label: 'Speech Clarity & Pacing',
      score: clarityScore,
      weight: SCORE_WEIGHTS.clarity,
      source: 'faster-whisper transcript + filler/pacing calibration',
      reason: unavailableReasons.clarityScore || null,
    },
    {
      key: 'visualPresence',
      label: 'Visual Presence & Posture',
      score: confidenceScore,
      weight: SCORE_WEIGHTS.confidence,
      source: 'MediaPipe Pose upper-body alignment & framing (not psychological confidence)',
      reason: unavailableReasons.confidenceScore || null,
    },
    {
      key: 'tone',
      label: 'Text Sentiment (Transcript)',
      score: toneScore,
      weight: SCORE_WEIGHTS.tone,
      source: 'Transcript emotion classifier (text only, not vocal tone)',
      reason: unavailableReasons.toneScore || null,
    },
    {
      key: 'energy',
      label: 'Digital Signal Level (dBFS)',
      score: energyScore,
      weight: SCORE_WEIGHTS.energy,
      source: 'Digital PCM RMS level (microphone gain/AGC dependent, not dB SPL)',
      reason: unavailableReasons.energyScore || null,
    },
  ];

  const activeComponents = pillarDefs.filter((item) => isFiniteNumber(item.score));
  const hasEnoughForOverall = clarityScore != null || activeComponents.length >= 2;
  const totalWeight = activeComponents.reduce((sum, item) => sum + item.weight, 0);
  const overallScore = hasEnoughForOverall && totalWeight > 0
    ? clampScore(activeComponents.reduce((sum, item) => sum + item.score * item.weight, 0) / totalWeight)
    : null;
  if (overallScore == null) {
    unavailableReasons.overallScore = !isAudioUsable
      ? 'Insufficient usable audio/speech evidence to compute an overall coaching score. Visual presence metrics are still shown below.'
      : 'Insufficient speech or multimodal metrics to compute overall score (requires clarity or at least 2 pillars)';
  }

  const coveragePercent = Math.round(totalWeight * 100);
  const activePillars = activeComponents.map((p) => p.key);
  const missingPillars = pillarDefs.filter((p) => !isFiniteNumber(p.score)).map((p) => p.key);
  const coverageLevel =
    overallScore == null || clarityScore == null || activeComponents.length < 2
      ? 'insufficient'
      : totalWeight >= 0.95
        ? 'high'
        : totalWeight >= 0.70
          ? 'good'
          : 'partial';

  const evidenceCoverage = {
    measuredPillarCount: activeComponents.length,
    totalPillarCount: pillarDefs.length,
    measuredWeightRatio: Number(totalWeight.toFixed(3)),
    coveragePercent,
    level: coverageLevel,
    activePillars,
    missingPillars,
    note:
      overallScore == null
        ? 'Overall score withheld because evidence coverage is insufficient.'
        : `Based on ${activeComponents.length} of ${pillarDefs.length} scored pillars (${coveragePercent}% weight): ${activePillars.join(', ')}.`,
  };

  const pillarContributions = {};
  for (const p of pillarDefs) {
    const measured = isFiniteNumber(p.score);
    pillarContributions[p.key] = {
      key: p.key,
      label: p.label,
      score: measured ? p.score : null,
      weight: p.weight,
      effectiveWeight: measured && totalWeight > 0 && overallScore != null
        ? Number((p.weight / totalWeight).toFixed(3))
        : 0,
      status: measured ? 'measured' : 'unavailable',
      source: p.source,
      reason: measured ? null : p.reason,
    };
  }
  pillarContributions.structure = {
    key: 'structure',
    label: 'Discourse Structure (Unvalidated)',
    score: structureScore,
    weight: 0,
    effectiveWeight: 0,
    status: structureScore != null ? 'measured' : 'unavailable',
    source: 'Validated rubric (currently disabled)',
    reason: structureScore != null ? null : unavailableReasons.structureScore,
  };

  const headPosition = results?.head_position || kinematic?.head_position || null;
  const framingScore = pickFinite(
    kinematic?.framing_score,
    isFiniteNumber(results?.framing_score) ? Number((results.framing_score * 100).toFixed(2)) : null
  );
  const landmarkConfidence = pickFinite(results?.landmark_confidence, kinematic?.landmark_confidence);
  const lightingMeanLuma = pickFinite(results?.lighting_mean_luma, kinematic?.lighting_mean_luma);
  const lightingWarning = results?.lighting_warning || kinematic?.lighting_warning || null;
  const occlusionWarning =
    typeof results?.occlusion_warning === 'boolean'
      ? results.occlusion_warning
      : (typeof kinematic?.occlusion_warning === 'boolean' ? kinematic.occlusion_warning : null);

  const { strengths, improvements } = deriveFeedbackHighlights({
    clarityScore,
    pacingScore,
    wpm,
    fillerCount,
    confidenceScore,
    energyScore,
    structureScore,
    postureAvailable,
    occlusionWarning,
    lightingWarning,
  });

  const metrics = {
    wordsPerMinute: buildMetricEntry(wpm, UNITS.wordsPerMinute, unavailableReasons.wordsPerMinute),
    fillerPerMinute: buildMetricEntry(fillerPerMinute, UNITS.fillerPerMinute, unavailableReasons.fillerPerMinute),
    pitchMeanHz: buildMetricEntry(pitchMeanHz, UNITS.pitchMeanHz, unavailableReasons.pitchMeanHz),
    pitchStdHz: buildMetricEntry(pitchStdHz, UNITS.pitchStdHz, unavailableReasons.pitchStdHz),
    hnrDb: buildMetricEntry(hnrDb, UNITS.hnrDb, unavailableReasons.hnrDb),
    pauseRatioPercent: buildMetricEntry(pauseRatioPercent, UNITS.pauseRatioPercent, unavailableReasons.pauseRatioPercent),
    avgPauseDurationSec: buildMetricEntry(avgPauseDurationSec, UNITS.avgPauseDurationSec, unavailableReasons.avgPauseDurationSec),
    rmsDbfs: buildMetricEntry(rmsDbfs, UNITS.rmsDbfs, unavailableReasons.rmsDbfs),
    bodyVisibilityPercent: buildMetricEntry(bodyVisibilityPercent, UNITS.bodyVisibilityPercent, unavailableReasons.bodyVisibilityPercent),
    faceVisibilityPercent: buildMetricEntry(faceVisibilityPercent, UNITS.faceVisibilityPercent, unavailableReasons.faceVisibilityPercent),
    clarityScore: buildMetricEntry(clarityScore, 'score_0_100', unavailableReasons.clarityScore),
    pacingScore: buildMetricEntry(pacingScore, 'score_0_100', unavailableReasons.pacingScore),
    confidenceScore: buildMetricEntry(confidenceScore, 'score_0_100', unavailableReasons.confidenceScore),
    toneScore: buildMetricEntry(toneScore, 'score_0_100', unavailableReasons.toneScore),
    energyScore: buildMetricEntry(energyScore, 'score_0_100', unavailableReasons.energyScore),
    overallScore: buildMetricEntry(overallScore, 'score_0_100', unavailableReasons.overallScore),
    structureScore: buildMetricEntry(structureScore, 'score_0_100', unavailableReasons.structureScore),
  };

  const unavailableMetrics = Object.keys(metrics).filter((key) => metrics[key].status === 'unavailable');

  return {
    analysisVersion: ANALYSIS_SCHEMA_VERSION,
    // Preserved flat keys
    wpm,
    wordsPerMinute: wpm,
    fluencyScore,
    pacingScore,
    paceScore: pacingScore,
    paceVarianceAvailable: hasPaceVariance,
    consistencyPenalty,
    clarityScore,
    confidenceScore,
    toneScore,
    energyScore,
    structureScore,
    experimentalCoherenceScore,
    overallScore,
    alignmentScore,
    centeringScore,
    postureAvailable,
    visibilityRatio: bodyVisibilityRatio,
    phase2Integrated,
    fillerWordsCount: fillerCount,
    stutterCount,
    transcript,
    strengths,
    improvements,
    unavailableMetrics,
    // New v4 evidence-backed structured contract
    audioAvailable: isAudioUsable,
    audioSignalQuality: inferredAudioQuality,
    audioSignalDiagnostics,
    evidenceCoverage,
    pillarContributions,
    units: { ...UNITS },
    unavailableReasons,
    metrics,
    audio: {
      audioAvailable: isAudioUsable,
      audioSignalQuality: inferredAudioQuality,
      rmsDbfs,
      peakDbfs: rawPeakDbfs,
      noiseFloorDbfs,
      speechRmsDbfs,
      snrDb,
      pitchMeanHz,
      pitchMedianHz,
      pitchStdHz,
      pitchRangeHz,
      pitchTimelineHz,
      hnrDb,
      pauseCount,
      pauseRatioPercent,
      avgPauseDurationSec,
      maxPauseDurationSec,
      gainNote: ENERGY_GAIN_NOTE,
    },
    speech: {
      transcript,
      language: results?.language || null,
      languageProbability: isFiniteNumber(results?.language_probability) ? results.language_probability : null,
      wordsPerMinute: wpm,
      wordCount: wordList.length,
      durationSec: rawDuration,
      fillerWordsCount: fillerCount,
      fillerTokenCount,
      fillerPerMinute,
      fillerWordsDetected,
      stutterCount,
      stutterEvents,
      paceVarianceAvailable: hasPaceVariance,
      wpmStdDev: hasPaceVariance ? Number(results.wpm_std_dev) : null,
      reliableWpmBucketCount: reliableBucketCount,
      pauseCount,
      pauseRatioPercent,
      avgPauseDurationSec,
      maxPauseDurationSec,
    },
    video: {
      postureAvailable,
      bodyVisibilityRatio,
      bodyVisibilityPercent,
      faceVisibilityRatio,
      faceVisibilityPercent,
      postureScore: hasPhase1Posture ? Number(results.posture_score) : null,
      postureRatio: pickFinite(results?.average_posture_ratio, kinematic?.raw_posture_ratio),
      shoulderAlignmentScore: pickFinite(kinematic?.shoulder_alignment_score),
      alignmentScore,
      centeringScore,
      headPosition,
      framingScore,
      landmarkConfidence,
      lightingMeanLuma,
      lightingWarning,
      occlusionWarning,
      gestureActivity: pickFinite(kinematic?.gesture_activity),
      gestureTimeline: Array.isArray(kinematic?.gesture_timeline) ? kinematic.gesture_timeline : [],
    },
    language: {
      sentenceCount: isFiniteNumber(coherence?.sentence_count) ? coherence.sentence_count : null,
      avgSentenceLengthWords: pickFinite(coherence?.avg_sentence_length_words),
      lexicalDiversityTtr: pickFinite(coherence?.lexical_diversity_ttr),
      experimentalCoherenceScore,
      flowScore: hasRealCoherence ? Number(coherence.flow_score) : null,
      responseRelevance: pickFinite(coherence?.response_relevance),
      coherenceTimeline: Array.isArray(coherence?.coherence_timeline) ? coherence.coherence_timeline : [],
      metricNote:
        coherence?.coherence_metric_note ||
        'flow_score is mean adjacent-sentence cosine similarity ([-1, 1]), reflecting topical similarity rather than proven logical flow.',
    },
    fusion: {
      multimodalConsistency: hasRealFusion ? Number(fusion.multimodal_consistency) : null,
      signalSpread: pickFinite(fusion?.signal_spread),
      signalVariance: pickFinite(fusion?.signal_variance),
      strongestSignal: fusion?.strongest_signal || null,
      weakestSignal: fusion?.weakest_signal || null,
      availableModalities: fusion?.available_modalities || { vocal: false, text: false, visual: false },
      modalityCoveragePercent: pickFinite(fusion?.modality_coverage_percent),
      experimental: true,
      observationNote:
        fusion?.observation_note ||
        'Experimental, non-diagnostic indicator of cross-modality dispersion; not a measure of authenticity or psychological state.',
    },
    scoring_model: {
      version: SCORING_MODEL_VERSION,
      weights: SCORE_WEIGHTS,
      wpm_target_band: [WPM_TARGET_MIN, WPM_TARGET_MAX],
      phase2_integrated: phase2Integrated,
      pace_variance_available: hasPaceVariance,
      structure_validated: structureScore != null,
      notes: [
        ENERGY_GAIN_NOTE,
        'WPM pacing target band is unified to 120-160 WPM.',
        'Multimodal consistency is experimental and non-diagnostic; it does not penalize confidence.',
      ],
    },
  };
}

module.exports = {
  ANALYSIS_SCHEMA_VERSION,
  SCORING_MODEL_VERSION,
  SCORE_WEIGHTS,
  UNITS,
  WPM_TARGET_MIN,
  WPM_TARGET_MAX,
  calculateEnergyScore,
  rmsToDbfs,
  computeScores,
};
