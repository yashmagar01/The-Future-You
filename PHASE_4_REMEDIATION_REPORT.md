# Phase 4 Remediation Report: Recording Reliability & AI Scoring Calibration

- **Branch**: `fix/recording-and-ai-calibration` (branched from `regain/next-phase` at `0fa375802b8783ba19b91354c10bc3ec2dd77400`)
- **Database / Deployments**: No Supabase migrations run; no production data modified; `main` and `Regain` untouched.

---

## 1. Original Issues & Root Causes

### Task 1 — `VideoRecorder` Unmanaged Object URLs
- **Original Issue**: During live browser Web E2E testing on `/record`, Chromium logged `blob:... -> net::ERR_ABORTED` network errors while reviewing recorded video.
- **Root Cause**: `frontend/src/components/VideoRecorder.tsx` called `URL.createObjectURL(recordedBlob)` inline inside JSX render (`<video src={URL.createObjectURL(recordedBlob)} ... />`). Every timer tick, audio-level update, or prop change allocated a brand-new `blob:` URL without ever revoking previous URLs, causing browser aborts and memory leaks.

### Task 2 — Partial-Tail Pace Variability Distortion
- **Original Issue**: Short trailing slices after a 5-second boundary (for example, `10.53s` leaving a `0.53s` final window) caused steady speech to lose up to 48 pacing points (`paceScore = 22–40` vs `60–71`).
- **Root Cause**: `worker_whisper.py` split audio into fixed `5.0s` buckets, normalized every bucket with a constant `* 12` (`60 / 5.0`), and applied the RMS `< 500` silence gate to incomplete tail buckets. That assigned `0 WPM` to trailing `0.5s–0.8s` fade-outs (raising `wpm_std_dev` above `50`), while shorter `< 4.0s` tails with late syllables amplified small denominators (e.g., `28` words in `3.35s` scaling to `501 WPM`). Combined with `scoring.js`'s `wpm < 130` penalty subtraction, steady speakers suffered steep false consistency penalties.

### Task 3 — Structure Score Behavior & Calibration Investigation
- **Original Issue**: Cohesive multi-sentence prose scored `18–35` (`structureScore`) while clearly organized problem -> cause -> fix prose scored `11`.
- **Root Cause**: `backend/ai_engine/text_analysis.py` computes adjacent sentence cosine similarity with `sentence-transformers/all-MiniLM-L6-v2` and `scoring.js` linearly scales `round(flow_score * 100)`.
  1. **Contract**: `calculate_coherence(transcript)` returns `{ flow_score, coherence_timeline, sentence_count }` (plus `note` when empty or `sentence_count < 2`, or `error` on exception). `scoring.js` maps missing/`note`/`error`/`sentence_count < 2` to `structureScore = null`, and otherwise `clampScore(flow_score * 100)`.
  2. **Sentence Segmentation**: `re.split(r'(?<=[.!?])\s+', ...)` drops fragments `<= 5` chars (`"Hi."`) and collapses unpunctuated Whisper transcripts to `sentence_count = 1` -> `note` -> `structureScore = null` (never fabricated).
  3. **Coherence vs Structure**: Empirical `all-MiniLM-L6-v2` checks across prose archetypes demonstrated what adjacent cosine actually measures:
     - **Repetitive** (`"I want to communicate clearly every day."` x3): `flow_score = 1.0000` (`[1.0, 1.0]`, linear score `100`) — saturates even though repetition is poor structure.
     - **Cohesive** (same topic across 3 sentences): `flow_score = 0.3356` (`[0.3701, 0.3011]`, linear score `34`).
     - **Logically Progressive** (problem -> root cause -> fix): `flow_score = 0.1140` (`[0.0683, 0.1596]`, linear score `11`) — vocabulary transitions across stages lower adjacent cosine despite good structure.
     - **Unrelated** (random topic jumps): `flow_score = 0.0692` (`[0.0662, 0.0722]`, linear score `7`).
     - **Unpunctuated** (single run-on sentence): `sentence_count = 1`, `note = "Not enough sentences for coherence analysis"` (`structureScore = null`).
  4. **Decision**: Adding a constant boost or linear rescale would still rank identical repetition (`1.0`) above logical progression (`0.114`), and no human-labeled coaching dataset exists yet to fit a validated curve. The existing score scale is left unchanged and documented honestly.

### Task 4 — `faster-whisper` Network Dependency on Initialization
- **Original Issue**: Every invocation of `worker_whisper.py` queried `huggingface.co` on initialization even when `tiny.en` weights were already cached locally.
- **Root Cause**: `WhisperModel(model_name, device="cpu", compute_type="int8")` did not try `local_files_only=True` first or support an explicit offline guard.

---

## 2. Implementation Details

### `frontend/src/components/VideoRecorder.tsx`
- Added `recordedUrl` state managed by a dedicated `useEffect([recordedBlob])` hook:
  - Allocates `URL.createObjectURL(recordedBlob)` only when `recordedBlob` changes cleanly (reused across all re-renders).
  - Revokes the prior URL in the effect cleanup on blob replacement, recording discard (`recordedBlob = null`), and component unmount.
  - Review player renders `<video src={recordedUrl} ... />` while preserving camera preview, discard (`Retake`), and `Save Recording` (`onRecordingComplete(recordedBlob, recordingTime)`).

### `backend/local-processor/worker_whisper.py`
- **`compute_wpm_timeline_and_std_dev(all_words, timeline_entries, audio_duration, ...)`**:
  - Uses `BUCKET_SIZE_SEC = 5.0`, `MIN_RELIABLE_BUCKET_SEC = 4.0` (80% of a 5-second window), and `SILENCE_THRESHOLD_RMS = 500`.
  - For each bucket `b`:
    - `actual_duration = max(0.0, min(audio_duration, (b + 1) * 5.0) - b * 5.0)`
    - If `avg_rms < 500`, sets `current_wpm = 0` (preserving genuine pause detection).
    - Else if `actual_duration >= 4.0` (full or substantial final bucket such as `9.9s` -> `4.9s`, `14.9s` -> `4.9s`, or single `< 5s` bucket), normalizes `current_wpm = round(word_count * (60.0 / actual_duration))`.
    - Else (multi-bucket trailing sliver `< 4.0s`, e.g., `10.1s` -> `0.1s`, `10.53s` -> `0.53s`, `13.35s` -> `3.35s`), keeps display WPM conservative (`round(word_count * 12)`) and excludes it from `reliable_wpm_series`.
  - Computes `wpm_std_dev = float(np.std(reliable_wpm_series))` when `len(reliable_wpm_series) >= 2`, otherwise `0.0` (so recordings shorter than ~`9s` / 2 substantial windows report `0.0` instead of undefined single-window noise).
- **`load_whisper_model(model_name=None, offline=None)`**:
  - Resolves `WHISPER_MODEL` (default `tiny.en`), `WHISPER_OFFLINE` / `HF_HUB_OFFLINE`, and optional `WHISPER_DOWNLOAD_ROOT`.
  - Attempts `WhisperModel(..., local_files_only=True)` first.
  - In offline mode (`WHISPER_OFFLINE` or `HF_HUB_OFFLINE` truthy), raises `RuntimeError` immediately if uncached instead of making network calls.
  - Otherwise falls back to `local_files_only=False` and raises an explicit `RuntimeError` if both cache and Hub fail.

---

## 3. Files Changed & Tests Added

### Changed Files
- [frontend/src/components/VideoRecorder.tsx](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/frontend/src/components/VideoRecorder.tsx)
- [backend/local-processor/worker_whisper.py](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/backend/local-processor/worker_whisper.py)
- [PHASE_4_REMEDIATION_REPORT.md](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/PHASE_4_REMEDIATION_REPORT.md)

### Added / Updated Tests
- [frontend/src/components/VideoRecorder.test.tsx](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/frontend/src/components/VideoRecorder.test.tsx) (3 tests: URL reuse across renders + preview availability before save; URL revocation on discard + blob replacement; URL revocation on unmount)
- [backend/local-processor/tests/worker_test.py](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/backend/local-processor/tests/worker_test.py) (added partial-tail boundary tests across `3.2s`, `9.9s`, `10.0s`, `10.1s`, `10.53s`, `13.35s`, `14.9s`, `15.0s`, `15.1s`, `18.56s` with slow/normal/fast speech & genuine pause retention, plus cached/offline/online-fallback/missing `load_whisper_model` tests)
- [backend/ai_engine/tests/__init__.py](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/backend/ai_engine/tests/__init__.py) and [backend/ai_engine/tests/test_text_analysis.py](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/backend/ai_engine/tests/test_text_analysis.py) (3 tests covering empty/unpunctuated notes, fragment filtering, and cohesive vs repetitive vs unrelated vs progressive transcripts)
- [backend/local-processor/tests/scoring.test.js](file:///C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/backend/local-processor/tests/scoring.test.js) (added coherence scale & single-sentence note honesty regression test)

---

## 4. Verification Results

| Check | Command | Exit Code | Result |
|---|---|---|---|
| Python worker suite | `backend/ai_engine/venv/Scripts/python.exe -m unittest -v backend/local-processor/tests/worker_test.py` | 0 | 5 passed |
| AI engine text tests | `backend/ai_engine/venv/Scripts/python.exe -m unittest -v backend/ai_engine/tests/test_text_analysis.py` | 0 | 3 passed |
| Backend Vitest suite | `cd backend/local-processor && npm test` | 0 | 3 files, 32 passed |
| Frontend Vitest suite | `cd frontend && npx vitest run` | 0 | 5 files, 31 passed |
| Frontend TypeScript | `cd frontend && npx tsc --noEmit` | 0 | 0 errors |
| Frontend ESLint | `cd frontend && npm run lint` | 0 | 0 errors (pre-existing warnings only) |
| Frontend production build | `cd frontend && npm run build` | 0 | Built cleanly |

---

## 5. Before / After Synthetic 5-Clip Benchmark Comparison

Note: Generated locally with Windows `System.Speech` TTS (`.wav`, audio-only); useful for deterministic regression comparison only, not human speech accuracy validation.

| Clip Pattern | Dur | WPM | StdDev Before -> After | Pace Before -> After | Energy | Structure | Overall Before -> After |
|---|---|---|---|---|---|---|---|
| `clip1-short-baseline` (normal, 3 sentences) | 10.53s | 108 | 54.0 -> 6.0 | 22 -> 70 | 81 -> 81 | 18 -> 18 | 68 -> 84 |
| `clip2-balanced-steady` (25s cohesive) | 25.75s | 123 | 50.6 -> 19.5 | 40 -> 71 | 82 -> 82 | 23 -> 23 | 74 -> 85 |
| `clip3-slow-paused` (slow `Rate -4`) | 18.56s | 107 | 23.0 -> 15.0 | 52 -> 60 | 82 -> 82 | 44 -> 44 | 78 -> 81 |
| `clip4-fast-energetic` (fast `Rate +4`) | 13.35s | 279 | 59.6 -> 6.0 | 0 -> 0 | 83 -> 83 | 27 -> 27 | 62 -> 62 |
| `clip5-fillers-disjoint` (5 fillers, disjoint) | 19.24s | 103 | 9.9 -> 9.0 | 60 -> 61 | 82 -> 82 | 0 -> 0 | 53 -> 53 |

Energy and structure scores were completely untouched across every clip, while `wpm_std_dev` no longer suffers phantom trailing-bucket inflation on `10.53s`, `13.35s`, `18.56s`, or `25.75s` clips, and zero HuggingFace Hub requests occurred during cached runs.

---

## 6. Known Limitations & Deferred Work Requiring Real Human Recordings
1. **Structure Metric Calibration**: Adjacent `all-MiniLM-L6-v2` cosine similarity rewards lexical overlap/repetition and under-scores progressive narrative transitions; calibrated structure scoring requires discourse-level features and a human-labeled coaching dataset.
2. **Pacing Step Cliff**: `scoring.js` still applies `consistencyPenalty = 0` inside `[130, 170]` WPM and subtracts raw `wpm_std_dev` outside that band; smoothing the transition and capping/normalizing variance should be evaluated on real speaker cadence samples.
3. **Human Audio & Video Diversity**: All 5 benchmark clips used synthetic TTS audio (`tiny.en`) without human accents, background noise, breathing pauses, or live camera posture. Real consented human recordings (both web `.webm` and native Android `.m4a`) are still needed for end-to-end calibration.
