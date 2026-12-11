// Canonical 4-metric scoring calibration (clarity 0.35, confidence 0.25, tone 0.20, energy 0.20)
// with Phase 2 multimodal integration and explicit unavailable-metric handling.

const SCORE_WEIGHTS = {
  clarity: 0.35,
  confidence: 0.25,
  tone: 0.20,
  energy: 0.20,
};

function clampScore(value) {
  return Math.max(0, Math.min(100, Math.round(value)));
}

/**
 * Calibrate energy score from 16-bit signed PCM RMS amplitude (0..32768).
 * Uses normalized dBFS so normal speech (-35..-12 dBFS) avoids saturating at 100.
 */
function calculateEnergyScore(rms) {
  if (rms == null || !Number.isFinite(rms) || rms <= 0) return 0;
  const normalized = Math.min(1, Math.max(1e-6, rms / 32768));
  const dbfs = 20 * Math.log10(normalized);

  if (dbfs < -45) {
    return clampScore(((dbfs + 70) / 25) * 40);
  }
  if (dbfs <= -12) {
    return clampScore(40 + ((dbfs + 45) / 33) * 60);
  }
  // Gentle clipping penalty above -12 dBFS
  return Math.max(70, clampScore(100 - (dbfs + 12) * 2.5));
}

function deriveFeedbackHighlights({ clarityScore, pacingScore, wpm, fillerCount, confidenceScore, energyScore, structureScore, postureAvailable }) {
  const strengths = [];
  const improvements = [];

  if (clarityScore != null && clarityScore >= 80) strengths.push(`Clear vocal delivery (${wpm} WPM, ${fillerCount} fillers)`);
  else if (fillerCount > 4) improvements.push(`Reduce filler words (${fillerCount} detected) by pausing silently between thoughts`);

  if (pacingScore != null && pacingScore >= 80) strengths.push(`Well-balanced speaking pace at ${wpm} WPM`);
  else if (wpm > 170) improvements.push(`Slow down slightly from ${wpm} WPM toward the 130-160 WPM conversational target`);
  else if (wpm > 0 && wpm < 115) improvements.push(`Pick up your pace slightly from ${wpm} WPM to keep momentum steady`);
  else if (clarityScore == null) improvements.push('No clear speech detected—check microphone input and speak near the mic');

  if (postureAvailable && confidenceScore != null) {
    if (confidenceScore >= 80) strengths.push('Strong posture alignment and camera presence');
    else if (confidenceScore < 65) improvements.push('Center yourself in frame and keep shoulders level for stronger presence');
  }

  if (energyScore != null) {
    if (energyScore >= 75) strengths.push('Engaging vocal energy and volume control');
    else if (energyScore < 55) improvements.push('Project your voice slightly more to improve vocal energy');
  }

  if (structureScore != null) {
    if (structureScore >= 80) strengths.push('Coherent flow between ideas');
    else if (structureScore < 65) improvements.push('Connect adjacent sentences with clearer transitions');
  }

  if (strengths.length === 0) strengths.push('Completed reflection session');
  if (improvements.length === 0) improvements.push('Keep practicing consistently to maintain vocal steadiness');

  return { strengths, improvements };
}

function computeScores(results, options = {}) {
  const duration = Math.max(Number(results?.duration) || 1, 1);
  const transcript = String(results?.transcript || '').trim();
  const wordList = transcript ? transcript.split(/\s+/).filter(Boolean) : [];
  const fillerCount = Number(results?.filler_count) || 0;
  const effectiveWords = Math.max(0, wordList.length - fillerCount);
  const wpm = wordList.length > 0 ? Math.round(effectiveWords / (duration / 60)) : 0;

  const durationMin = Math.max(duration / 60, 0.01);
  const hasSpeech = wordList.length > 0;
  const dfm = fillerCount / durationMin;
  const fluencyScore = hasSpeech ? clampScore(100 * Math.exp(-0.15 * Math.max(0, dfm - 1))) : null;

  const rawPacingScore = hasSpeech ? 100 * Math.exp(-Math.pow(wpm - 145, 2) / (2 * Math.pow(50, 2))) : 0;
  const hasPaceVariance =
    hasSpeech &&
    results?.wpm_std_dev !== null &&
    results?.wpm_std_dev !== undefined &&
    Number.isFinite(Number(results.wpm_std_dev)) &&
    results?.pace_variance_available !== false;

  let consistencyPenalty = null;
  let pacingScore = null;
  if (hasPaceVariance) {
    consistencyPenalty = Number(results.wpm_std_dev);
    if (wpm >= 130 && wpm <= 170) consistencyPenalty = 0;
    pacingScore = Math.max(0, Math.round(rawPacingScore - consistencyPenalty));
  }

  // When pace variance is unavailable (< 2 reliable buckets), keep clarity grounded on measured fluency
  // rather than averaging with null->0 or fabricating zero consistency penalty.
  const clarityScore = hasSpeech
    ? (pacingScore != null ? Math.round((fluencyScore + pacingScore) / 2) : fluencyScore)
    : null;

  // Phase 1 posture (only trust when posture_available is not explicitly false and score is numeric)
  const hasPhase1Posture =
    results?.posture_available !== false &&
    typeof results?.posture_score === 'number' &&
    Number.isFinite(results.posture_score);

  const slope = typeof results?.average_shoulder_slope === 'number' ? results.average_shoulder_slope : 0;
  const offset = typeof results?.average_centering_offset === 'number' ? results.average_centering_offset : 0;
  const alignmentScore = hasPhase1Posture ? Math.max(0, 50 * (1 - slope / 0.2)) : null;
  const centeringScore = hasPhase1Posture ? Math.max(0, 50 * (1 - offset / 0.3)) : null;
  const phase1Confidence = hasPhase1Posture
    ? clampScore(results.posture_score * (alignmentScore + centeringScore))
    : null;

  // Phase 2 integration (use actual fusion.py fields: incongruence_index, authenticity_warning, signal_spread)
  const adv = options.advancedMetrics && !options.advancedMetrics.error ? options.advancedMetrics : null;
  const hasRealFusion =
    adv?.fusion &&
    !adv.fusion.error &&
    !adv.fusion.note &&
    typeof adv.fusion.incongruence_index === 'number' &&
    Number.isFinite(adv.fusion.incongruence_index);

  // Convert variance-based incongruence_index (0 = aligned, >=0.1 = authenticity warning) to a 0-100 alignment score
  const fusionAlignment = hasRealFusion
    ? clampScore(
        (1 - Math.min(1, Math.sqrt(Math.max(0, adv.fusion.incongruence_index)) / 0.5)) * 100 -
          (adv.fusion.authenticity_warning ? 10 : 0)
      )
    : null;

  const hasKinematic =
    adv?.kinematic &&
    !adv.kinematic.error &&
    typeof adv.kinematic.posture_index === 'number' &&
    Number.isFinite(adv.kinematic.posture_index) &&
    (adv.kinematic.frames_processed == null || adv.kinematic.frames_processed > 0);
  const kinematicPosture = hasKinematic
    ? clampScore(adv.kinematic.posture_index <= 1 ? adv.kinematic.posture_index * 100 : adv.kinematic.posture_index)
    : null;

  let confidenceScore = phase1Confidence;
  if (confidenceScore != null && fusionAlignment != null) {
    confidenceScore = clampScore(confidenceScore * 0.7 + fusionAlignment * 0.3);
  } else if (confidenceScore == null && kinematicPosture != null) {
    confidenceScore = fusionAlignment != null
      ? clampScore(kinematicPosture * 0.7 + fusionAlignment * 0.3)
      : kinematicPosture;
  }

  // Tone stays null when emotion model failed/unavailable rather than inventing a 60 score.
  const toneScore =
    typeof options.toneScore === 'number' && Number.isFinite(options.toneScore)
      ? clampScore(options.toneScore)
      : null;
  const hasAudioSignal = typeof results?.average_rms === 'number' && Number.isFinite(results.average_rms) && results.average_rms > 0;
  const energyScore = hasAudioSignal ? calculateEnergyScore(results.average_rms) : null;

  // Experimental sentence-similarity signal (adjacent cosine via all-MiniLM-L6-v2).
  // Retained strictly as an experimental coherence metric, NOT reported as a validated structure score.
  const hasRealCoherence =
    adv?.coherence &&
    !adv.coherence.error &&
    !adv.coherence.note &&
    typeof adv.coherence.flow_score === 'number' &&
    Number.isFinite(adv.coherence.flow_score) &&
    (adv.coherence.sentence_count == null || adv.coherence.sentence_count >= 2) &&
    Array.isArray(adv.coherence.coherence_timeline) &&
    adv.coherence.coherence_timeline.length > 0;

  let experimentalCoherenceScore = null;
  if (hasRealCoherence) {
    const rawFlow = adv.coherence.flow_score;
    experimentalCoherenceScore = clampScore(rawFlow <= 1 ? rawFlow * 100 : rawFlow);
  }

  const structureScore =
    typeof options.validatedStructureScore === 'number' && Number.isFinite(options.validatedStructureScore)
      ? clampScore(options.validatedStructureScore)
      : null;

  // Canonical 4-metric weighted overall score; re-normalize weights across genuinely measured components.
  const activeComponents = [
    { key: 'clarity', score: clarityScore, weight: SCORE_WEIGHTS.clarity },
    { key: 'confidence', score: confidenceScore, weight: SCORE_WEIGHTS.confidence },
    { key: 'tone', score: toneScore, weight: SCORE_WEIGHTS.tone },
    { key: 'energy', score: energyScore, weight: SCORE_WEIGHTS.energy },
  ].filter((item) => item.score != null && Number.isFinite(item.score));

  const totalWeight = activeComponents.reduce((sum, item) => sum + item.weight, 0);
  const overallScore = totalWeight > 0
    ? clampScore(activeComponents.reduce((sum, item) => sum + item.score * item.weight, 0) / totalWeight)
    : null;

  const { strengths, improvements } = deriveFeedbackHighlights({
    clarityScore,
    pacingScore,
    wpm,
    fillerCount,
    confidenceScore,
    energyScore,
    structureScore,
    postureAvailable: hasPhase1Posture || kinematicPosture != null,
  });

  return {
    wpm,
    fluencyScore,
    pacingScore,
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
    postureAvailable: hasPhase1Posture || kinematicPosture != null,
    visibilityRatio: hasPhase1Posture ? results.posture_score : null,
    phase2Integrated: Boolean(hasRealCoherence || hasRealFusion || hasKinematic),
    strengths,
    improvements,
  };
}

module.exports = {
  SCORE_WEIGHTS,
  calculateEnergyScore,
  computeScores,
};
