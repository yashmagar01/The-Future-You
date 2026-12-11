# Phase 4.1 Report: Scoring Reliability and Metric Availability

- **Branch**: `fix/scoring-reliability-availability` (branched from `fix/recording-and-ai-calibration` at `67b13488622a7389074233f63cc736ee0555141c`)
- **Database / Deployments**: Zero database mutations, zero Supabase migrations run, historical records preserved as-is; `main` and `Regain` untouched.

---

## 1. Objective & Evidence Requirements

Phase 4.1 resolves two scoring integrity issues exposed by Phase 4 without inventing calibration curves or altering scores for display convenience:

1. **Insufficient WPM Variance Observations (`< 2` reliable buckets)**:
   - Minimum evidence required before WPM consistency (`wpm_std_dev`) and composite `pacingScore` can be evaluated: **at least 2 reliable buckets (`MIN_RELIABLE_BUCKETS_FOR_STD_DEV = 2`), where each reliable bucket has `actual_duration >= 4.0s` (`MIN_RELIABLE_BUCKET_SEC = 4.0`, 80% of a 5-second window)** — e.g., `>= 9.0s` of speech with valid audio windows.
   - `3s`, `5s`, and `8.9s` clips yield `< 2` reliable buckets and now emit `wpm_std_dev = null` and `pace_variance_available = false`. Genuine `0.0` variance is preserved **only** when `>= 2` reliable buckets actually exhibit equal WPM (verified on `9.0s` and `10.0s`).
   - `scoring.js` no longer coerces `null` via `Number(wpm_std_dev) || 0`. When `paceVarianceAvailable` is `false`, `consistencyPenalty` and `pacingScore` stay `null` (neither penalized for short recording length nor rewarded with fake consistency), and `clarityScore` falls back to measured `fluencyScore` rather than averaging `(fluency + null) / 2`.
2. **Experimental Sentence Similarity Not Presented as Validated Structure**:
   - `scoring.js` retains adjacent `all-MiniLM-L6-v2` cosine similarity under `experimentalCoherenceScore`, while keeping validated `structureScore = null` unless an explicit `options.validatedStructureScore` is provided.
   - `server.js` stops writing unvalidated `phase1StructureScore` / cosine scores into `feedback.structure_score` on newly processed recordings, storing `null` for `feedback.structure_score`, `experimental_coherence_score` inside `key_insights.sentiment`, and `structure_validated: false` under `key_insights.scoring_model`.
   - `buildRecordingAnalysisPayload(...)` preserves historical DB `feedback.structure_score` values untouched (distinguishing explicit `0` from `null`).
   - `AnalysisResults.tsx` removes the frontend fallback that computed `structureScore` from `advanced_metrics.coherence.flow_score * 100`.
   - `CoherenceGraph.tsx` displays `Sentence Similarity (Experimental)` with raw cosine average (e.g., `0.34`, not `/100`), `StructureAnalysis.tsx` explicitly explains that validated structure analysis is unavailable, and `ExportReport.tsx` displays `Pacing · Unavailable` and `Clarity · Unavailable` cleanly when `null`.
3. **Trailing Unreliable Timeline Buckets (`< 4.0s`)**:
   - In `worker_whisper.py`, unmuted buckets shorter than `4.0s` (e.g., trailing `0.53s` in `10.53s`, `3.35s` in `13.35s`, `3.56s` in `18.56s`, or short clips `< 4.0s` such as `3.0s`) now emit `"wpm": null`, `"wpm_reliable": false`, and `"wpm_unavailable_reason": "insufficient_window_duration"` instead of displaying 5-second-scaled numbers.
   - Genuine silence detection is preserved: muted buckets (`avg_rms < 500`) still emit `"wpm": 0` (with `"wpm_reliable"` set by window duration).
   - `PacingGraph.tsx` configures `connectNulls={false}` and renders `Unavailable (Window too short < 4s)` in tooltips when `wpm == null`.

---

## 2. Requirements for a Future Validated Structure Metric

Introducing a validated `structure_score` in a future phase will require:
1. **Structural / Discourse Features**: Explicit detection of opening framing, thesis/topic anchoring, transition markers, idea progression across beginning/middle/end segments, and redundancy penalties (rather than raw adjacent cosine similarity, which scores exact repetition `1.000`).
2. **Human-Labeled Corpus**: Consented human recordings independently rated for organizational structure across varied topics, durations, accents, and speaking styles.
3. **Empirical Validation & Calibration**: Correlation and error analysis against human ratings prior to enabling `scoring_model.structure_validated = true` and populating `feedback.structure_score`.

---

## 3. Files Changed & Tests Updated

- **Backend**:
  - [backend/local-processor/worker_whisper.py](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/backend/local-processor/worker_whisper.py)
  - [backend/local-processor/scoring.js](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/backend/local-processor/scoring.js)
  - [backend/local-processor/server.js](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/backend/local-processor/server.js)
- **Frontend**:
  - [frontend/src/components/AnalysisResults.tsx](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/frontend/src/components/AnalysisResults.tsx)
  - [frontend/src/components/CoherenceGraph.tsx](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/frontend/src/components/CoherenceGraph.tsx)
  - [frontend/src/components/StructureAnalysis.tsx](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/frontend/src/components/StructureAnalysis.tsx)
  - [frontend/src/components/PacingGraph.tsx](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/frontend/src/components/PacingGraph.tsx)
  - [frontend/src/components/ConfidenceGauge.tsx](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/frontend/src/components/ConfidenceGauge.tsx)
  - [frontend/src/components/ExportReport.tsx](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/frontend/src/components/ExportReport.tsx)
- **Tests & Docs**:
  - [backend/local-processor/tests/worker_test.py](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/backend/local-processor/tests/worker_test.py)
  - [backend/local-processor/tests/scoring.test.js](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/backend/local-processor/tests/scoring.test.js)
  - [frontend/src/components/AnalysisResults.test.tsx](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/frontend/src/components/AnalysisResults.test.tsx)
  - [frontend/src/components/ExportReport.test.tsx](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/frontend/src/components/ExportReport.test.tsx)
  - [PHASE_4_1_SCORING_RELIABILITY_REPORT.md](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/PHASE_4_1_SCORING_RELIABILITY_REPORT.md)

---

## 4. Test Results

| Check | Command | Exit Code | Result |
|---|---|---|---|
| Python worker tests | `backend/ai_engine/venv/Scripts/python.exe -m unittest -v backend/local-processor/tests/worker_test.py` | 0 | 5 passed |
| AI engine tests | `backend/ai_engine/venv/Scripts/python.exe -m unittest -v backend/ai_engine/tests/test_text_analysis.py` | 0 | 3 passed |
| Backend Vitest | `cd backend/local-processor && npm test` | 0 | 3 files, 33 passed |
| Frontend Vitest | `cd frontend && npx vitest run` | 0 | 5 files, 33 passed |
| TypeScript | `cd frontend && npx tsc --noEmit` | 0 | 0 errors |
| ESLint | `cd frontend && npm run lint` | 0 | 0 errors (pre-existing warnings only) |
| Production build | `cd frontend && npm run build` | 0 | Built cleanly |

---

## 5. Synthetic 5-Clip Availability Table (Phase 4.1)

Generated with Windows `System.Speech` TTS (`.wav`, audio-only); verifies contract behavior and availability semantics, not human coaching accuracy.

| Clip Pattern | Avg WPM | Reliable Buckets | WPM StdDev | Pace Availability | Tail Bucket (`wpm` / reliable) | Structure Availability | Experimental Similarity | Overall Availability |
|---|---|---|---|---|---|---|---|---|
| `clip1-short-baseline` (10.53s) | 108 | 2 / 3 | 6.0 | Available (70) | 0 (muted) / false | Unavailable | 18 | Available (84) |
| `clip2-balanced-steady` (25.75s) | 123 | 5 / 6 | 19.5 | Available (71) | 0 (muted) / false | Unavailable | 23 | Available (85) |
| `clip3-slow-paused` (18.56s) | 107 | 3 / 4 | 15.0 | Available (60) | Unavailable (`null`) / false | Unavailable | 44 | Available (81) |
| `clip4-fast-energetic` (13.35s) | 279 | 2 / 3 | 6.0 | Available (0) | Unavailable (`null`) / false | Unavailable | 27 | Available (62) |
| `clip5-fillers-disjoint` (19.24s) | 103 | 4 / 4 | 9.0 | Available (61) | 127 / true | Unavailable | 0 | Available (53) |

---

## 6. Remaining Limitations

1. **No Real Human Speech Validation**: Metrics and availability thresholds have only been verified on unit tests and synthetic TTS clips; real human microphones, accents, breathing pauses, and video framing remain unmeasured.
2. **Audio/Video Physical Android Flow Pending**: Device-level capture, upload, processing, and Room sync on a physical Android phone remain pending physical hardware connection.
3. **Historical Database Rows Unmodified**: Legacy `feedback` rows recorded prior to Phase 4.1 still retain their original numeric `structure_score` values by design (no backfill or deletion performed).
