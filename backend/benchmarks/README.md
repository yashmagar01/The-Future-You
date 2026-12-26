# Reflections AI Ground-Truth Evaluation Framework

This directory provides a privacy-preserving, reproducible benchmark harness for evaluating The Future You Reflections AI pipeline (`v4.0`).

## Privacy Rule

- **Never commit real user recordings or private transcripts.**
- Place local benchmark media under `backend/benchmarks/private/` (gitignored).
- Only schemas, rubrics, synthetic fixtures, and anonymized template manifests belong in Git.

## Structure

- `schema/benchmark-example.schema.json` — JSON Schema for annotated benchmark items.
- `examples/manifest.example.json` — Anonymized template manifest including a silent-capture regression item.
- `RUBRIC.md` — Independent human-rater anchors (0–100) and annotation rules.
- `evaluate_benchmark.py` — Pure-Python evaluator computing:
  - Transcription: Word Error Rate (WER), word timing MAE.
  - Speech: WPM MAE, filler P/R/F1, stutter P/R/F1, pause IoU P/R/F1, pitch MAE, HNR mean absolute difference.
  - Video: face/body visibility P/R/F1, landmark normalized error, posture agreement (weighted Cohen's kappa).
  - Final score: Spearman rank correlation, MAE vs calibrated mean human rating, calibration bins, and inter-rater agreement (ICC(2,1) / pairwise mean r).
  - Technical regression gate: silent/noise-floor clips must **not** receive fabricated `overallScore`, `energyScore`, or `pitch_mean_hz`.
- `tests/test_evaluate_benchmark.py` — Unit tests verifying every metric and regression gate.

## Usage

```bash
python backend/benchmarks/evaluate_benchmark.py \
  --manifest backend/benchmarks/examples/manifest.example.json \
  --predictions path/to/predictions.json
```

Run tests:

```bash
python -m pytest backend/benchmarks/tests/ -v
```
