"""
Ground-Truth Evaluation Harness for The Future You Reflections AI Pipeline (v4.0).

Computes objective extraction metrics, video visibility/landmark/posture agreement,
subjective score correlation/calibration with inter-rater agreement (ICC), and
enforces the silent-audio regression gate.
"""

from __future__ import annotations

import argparse
import json
import math
import re
from pathlib import Path
from typing import Any, Dict, List, Optional, Sequence, Tuple


def _normalize_words(text: str) -> List[str]:
    if not text:
        return []
    cleaned = re.sub(r"[^a-z0-9'\s]+", " ", text.lower())
    return [w for w in cleaned.split() if w]


def word_error_rate(reference: str, hypothesis: str) -> float:
    """Standard Levenshtein Word Error Rate (0.0 = exact match)."""
    ref = _normalize_words(reference)
    hyp = _normalize_words(hypothesis)
    if not ref:
        return 0.0 if not hyp else 1.0
    dp = [[0] * (len(hyp) + 1) for _ in range(len(ref) + 1)]
    for i in range(len(ref) + 1):
        dp[i][0] = i
    for j in range(len(hyp) + 1):
        dp[0][j] = j
    for i in range(1, len(ref) + 1):
        for j in range(1, len(hyp) + 1):
            cost = 0 if ref[i - 1] == hyp[j - 1] else 1
            dp[i][j] = min(
                dp[i - 1][j] + 1,
                dp[i][j - 1] + 1,
                dp[i - 1][j - 1] + cost,
            )
    return round(dp[len(ref)][len(hyp)] / float(len(ref)), 4)


def word_timing_mae(
    ref_words: Sequence[Dict[str, Any]],
    hyp_words: Sequence[Dict[str, Any]],
) -> Optional[float]:
    """Mean absolute start/end timing error for sequentially matched words."""
    if not ref_words or not hyp_words:
        return None
    errors: List[float] = []
    j = 0
    for rw in ref_words:
        rw_tok = _normalize_words(str(rw.get("word", "")))
        if not rw_tok:
            continue
        target = rw_tok[0]
        match_idx = None
        for k in range(j, min(len(hyp_words), j + 6)):
            hw_tok = _normalize_words(str(hyp_words[k].get("word", "")))
            if hw_tok and hw_tok[0] == target:
                match_idx = k
                break
        if match_idx is not None:
            hw = hyp_words[match_idx]
            errors.append(abs(float(rw["start"]) - float(hw["start"])))
            errors.append(abs(float(rw["end"]) - float(hw["end"])))
            j = match_idx + 1
    if not errors:
        return None
    return round(sum(errors) / float(len(errors)), 4)


def precision_recall_f1(tp: int, fp: int, fn: int) -> Dict[str, Optional[float]]:
    precision = tp / float(tp + fp) if (tp + fp) > 0 else None
    recall = tp / float(tp + fn) if (tp + fn) > 0 else None
    if precision is not None and recall is not None and (precision + recall) > 0:
        f1 = 2.0 * precision * recall / (precision + recall)
    elif (tp + fp + fn) == 0:
        precision, recall, f1 = 1.0, 1.0, 1.0
    else:
        f1 = 0.0
    return {
        "precision": round(precision, 4) if precision is not None else None,
        "recall": round(recall, 4) if recall is not None else None,
        "f1": round(f1, 4) if f1 is not None else None,
        "tp": tp,
        "fp": fp,
        "fn": fn,
    }


def event_prf1(
    ref_events: Sequence[Dict[str, Any]],
    hyp_events: Sequence[Dict[str, Any]],
    tolerance_sec: float = 0.5,
) -> Dict[str, Optional[float]]:
    """Greedy 1-to-1 matching of timed events (fillers/stutters)."""
    used_hyp = set()
    tp = 0
    for r in ref_events:
        rt = float(r.get("time_sec", 0.0))
        best_idx = None
        best_diff = tolerance_sec + 1.0
        for i, h in enumerate(hyp_events):
            if i in used_hyp:
                continue
            ht = float(h.get("time_sec", 0.0))
            diff = abs(rt - ht)
            if diff <= tolerance_sec and diff < best_diff:
                best_diff = diff
                best_idx = i
        if best_idx is not None:
            used_hyp.add(best_idx)
            tp += 1
    fp = len(hyp_events) - tp
    fn = len(ref_events) - tp
    return precision_recall_f1(tp, fp, fn)


def interval_iou(a: Tuple[float, float], b: Tuple[float, float]) -> float:
    inter = max(0.0, min(a[1], b[1]) - max(a[0], b[0]))
    union = max(a[1], b[1]) - min(a[0], b[0])
    return (inter / union) if union > 0 else 0.0


def pause_prf1(
    ref_pauses: Sequence[Dict[str, Any]],
    hyp_pauses: Sequence[Dict[str, Any]],
    iou_threshold: float = 0.3,
) -> Dict[str, Optional[float]]:
    used_hyp = set()
    tp = 0
    for r in ref_pauses:
        ra = (float(r["start"]), float(r["end"]))
        best_idx = None
        best_iou = iou_threshold
        for i, h in enumerate(hyp_pauses):
            if i in used_hyp:
                continue
            ha = (float(h["start"]), float(h["end"]))
            val = interval_iou(ra, ha)
            if val >= best_iou:
                best_iou = val
                best_idx = i
        if best_idx is not None:
            used_hyp.add(best_idx)
            tp += 1
    fp = len(hyp_pauses) - tp
    fn = len(ref_pauses) - tp
    return precision_recall_f1(tp, fp, fn)


def binary_prf1(ref_flags: Sequence[bool], hyp_flags: Sequence[bool]) -> Dict[str, Optional[float]]:
    n = min(len(ref_flags), len(hyp_flags))
    tp = fp = fn = 0
    for i in range(n):
        r, h = bool(ref_flags[i]), bool(hyp_flags[i])
        if r and h:
            tp += 1
        elif (not r) and h:
            fp += 1
        elif r and (not h):
            fn += 1
    return precision_recall_f1(tp, fp, fn)


def mean_absolute_error(pairs: Sequence[Tuple[float, float]]) -> Optional[float]:
    if not pairs:
        return None
    return round(sum(abs(a - b) for a, b in pairs) / float(len(pairs)), 4)


def _ranks(values: Sequence[float]) -> List[float]:
    order = sorted(range(len(values)), key=lambda i: values[i])
    ranks = [0.0] * len(values)
    i = 0
    while i < len(values):
        j = i
        while j + 1 < len(values) and values[order[j + 1]] == values[order[i]]:
            j += 1
        avg_rank = (i + j) / 2.0 + 1.0
        for k in range(i, j + 1):
            ranks[order[k]] = avg_rank
        i = j + 1
    return ranks


def spearman_correlation(xs: Sequence[float], ys: Sequence[float]) -> Optional[float]:
    if len(xs) < 2 or len(xs) != len(ys):
        return None
    rx = _ranks(xs)
    ry = _ranks(ys)
    mx = sum(rx) / float(len(rx))
    my = sum(ry) / float(len(ry))
    num = sum((a - mx) * (b - my) for a, b in zip(rx, ry))
    dx = math.sqrt(sum((a - mx) ** 2 for a in rx))
    dy = math.sqrt(sum((b - my) ** 2 for b in ry))
    if dx == 0.0 or dy == 0.0:
        return None
    return round(num / (dx * dy), 4)


def weighted_cohens_kappa(ref: Sequence[int], hyp: Sequence[int], min_rating: int = 1, max_rating: int = 5) -> Optional[float]:
    """Quadratic weighted Cohen's kappa for ordinal posture ratings."""
    if not ref or len(ref) != len(hyp):
        return None
    n = len(ref)
    k = max_rating - min_rating + 1
    if k <= 1:
        return None
    obs = [[0.0] * k for _ in range(k)]
    for r, h in zip(ref, hyp):
        ri = max(0, min(k - 1, int(r) - min_rating))
        hi = max(0, min(k - 1, int(h) - min_rating))
        obs[ri][hi] += 1.0
    row_sums = [sum(obs[i]) for i in range(k)]
    col_sums = [sum(obs[i][j] for i in range(k)) for j in range(k)]
    num = 0.0
    den = 0.0
    for i in range(k):
        for j in range(k):
            w = ((i - j) ** 2) / float((k - 1) ** 2)
            expected = (row_sums[i] * col_sums[j]) / float(n)
            num += w * obs[i][j]
            den += w * expected
    if den == 0.0:
        return None
    return round(1.0 - (num / den), 4)


def landmark_normalized_error(
    ref_landmarks: Dict[str, Tuple[float, float]],
    hyp_landmarks: Dict[str, Tuple[float, float]],
) -> Optional[float]:
    """Mean Euclidean error normalized by reference inter-shoulder distance."""
    ls = ref_landmarks.get("left_shoulder")
    rs = ref_landmarks.get("right_shoulder")
    if ls is None or rs is None:
        return None
    norm = math.hypot(ls[0] - rs[0], ls[1] - rs[1])
    if norm <= 1e-6:
        return None
    dists: List[float] = []
    for name, rp in ref_landmarks.items():
        hp = hyp_landmarks.get(name)
        if hp is None:
            continue
        dists.append(math.hypot(rp[0] - hp[0], rp[1] - hp[1]) / norm)
    if not dists:
        return None
    return round(sum(dists) / float(len(dists)), 4)


def inter_rater_agreement_icc(matrix: Sequence[Sequence[float]]) -> Optional[float]:
    """
    Two-way random-effects ICC(2,1) approximation across items x raters.
    Each row must have the same number of raters (>= 2), with at least 2 items.
    """
    if len(matrix) < 2:
        return None
    k = len(matrix[0])
    if k < 2 or any(len(row) != k for row in matrix):
        return None
    n = len(matrix)
    grand_mean = sum(sum(row) for row in matrix) / float(n * k)
    row_means = [sum(row) / float(k) for row in matrix]
    col_means = [sum(matrix[i][j] for i in range(n)) / float(n) for j in range(k)]

    ss_rows = k * sum((rm - grand_mean) ** 2 for rm in row_means)
    ss_cols = n * sum((cm - grand_mean) ** 2 for cm in col_means)
    ss_total = sum((matrix[i][j] - grand_mean) ** 2 for i in range(n) for j in range(k))
    ss_err = max(0.0, ss_total - ss_rows - ss_cols)

    ms_rows = ss_rows / float(n - 1)
    ms_cols = ss_cols / float(k - 1)
    ms_err = ss_err / float((n - 1) * (k - 1)) if (n - 1) * (k - 1) > 0 else 0.0

    denom = ms_rows + (k - 1) * ms_err + (k * (ms_cols - ms_err)) / float(n)
    if denom <= 1e-9:
        return None
    return round((ms_rows - ms_err) / denom, 4)


def evaluate_silent_regression_gate(example: Dict[str, Any], pred: Dict[str, Any]) -> Dict[str, Any]:
    """Verify silent/noise-floor clips do not emit fabricated scores or pitch/energy."""
    violations: List[str] = []
    if pred.get("overallScore") is not None:
        violations.append(f"Expected overallScore=None, got {pred.get('overallScore')}")
    if pred.get("energyScore") is not None:
        violations.append(f"Expected energyScore=None, got {pred.get('energyScore')}")
    if pred.get("pitch_mean_hz") is not None:
        violations.append(f"Expected pitch_mean_hz=None, got {pred.get('pitch_mean_hz')}")
    if pred.get("hnr_db") is not None:
        violations.append(f"Expected hnr_db=None, got {pred.get('hnr_db')}")
    quality = pred.get("audio_signal_quality")
    if quality not in ("silent", "noise_floor", "no_stream", "missing_audio"):
        violations.append(f"Expected non-usable audio_signal_quality, got {quality}")
    return {
        "id": example.get("id"),
        "passed": len(violations) == 0,
        "violations": violations,
    }


def evaluate_dataset(manifest: Dict[str, Any], predictions_by_id: Dict[str, Dict[str, Any]]) -> Dict[str, Any]:
    wers: List[float] = []
    timing_errors: List[float] = []
    wpm_pairs: List[Tuple[float, float]] = []
    pitch_pairs: List[Tuple[float, float]] = []
    hnr_pairs: List[Tuple[float, float]] = []
    score_pairs: List[Tuple[float, float]] = []
    rating_matrix: List[List[float]] = []

    filler_tp = filler_fp = filler_fn = 0
    stutter_tp = stutter_fp = stutter_fn = 0
    pause_tp = pause_fp = pause_fn = 0
    face_ref: List[bool] = []
    face_hyp: List[bool] = []
    body_ref: List[bool] = []
    body_hyp: List[bool] = []
    posture_ref: List[int] = []
    posture_hyp: List[int] = []
    landmark_errors: List[float] = []
    silent_gates: List[Dict[str, Any]] = []

    for ex in manifest.get("examples", []):
        ex_id = ex["id"]
        pred = predictions_by_id.get(ex_id)
        if pred is None:
            continue
        ann = ex.get("annotations", {})

        if ann.get("expect_audio_usable") is False:
            silent_gates.append(evaluate_silent_regression_gate(ex, pred))
        else:
            if ann.get("transcript") is not None and pred.get("transcript") is not None:
                wers.append(word_error_rate(ann["transcript"], pred["transcript"]))
            if ann.get("word_timestamps") and pred.get("word_timestamps"):
                te = word_timing_mae(ann["word_timestamps"], pred["word_timestamps"])
                if te is not None:
                    timing_errors.append(te)
            if ann.get("wpm") is not None and pred.get("wpm") is not None:
                wpm_pairs.append((float(ann["wpm"]), float(pred["wpm"])))
            if ann.get("pitch_mean_hz") is not None and pred.get("pitch_mean_hz") is not None:
                pitch_pairs.append((float(ann["pitch_mean_hz"]), float(pred["pitch_mean_hz"])))
            if ann.get("hnr_db") is not None and pred.get("hnr_db") is not None:
                hnr_pairs.append((float(ann["hnr_db"]), float(pred["hnr_db"])))

            if "fillers" in ann and "fillers" in pred:
                r = event_prf1(ann["fillers"], pred["fillers"])
                filler_tp += int(r["tp"] or 0)
                filler_fp += int(r["fp"] or 0)
                filler_fn += int(r["fn"] or 0)
            if "stutters" in ann and "stutters" in pred:
                r = event_prf1(ann["stutters"], pred["stutters"])
                stutter_tp += int(r["tp"] or 0)
                stutter_fp += int(r["fp"] or 0)
                stutter_fn += int(r["fn"] or 0)
            if "pauses" in ann and "pauses" in pred:
                r = pause_prf1(ann["pauses"], pred["pauses"])
                pause_tp += int(r["tp"] or 0)
                pause_fp += int(r["fp"] or 0)
                pause_fn += int(r["fn"] or 0)

        # Frame-level video evaluation
        pred_frames = pred.get("frame_samples") or []
        for rf in ann.get("frame_labels", []):
            if not pred_frames:
                break
            rt = float(rf["timestamp_sec"])
            closest = min(pred_frames, key=lambda pf: abs(float(pf["timestamp_sec"]) - rt))
            if abs(float(closest["timestamp_sec"]) - rt) > 0.6:
                continue
            face_ref.append(bool(rf["face_visible"]))
            face_hyp.append(bool(closest.get("face_visible", False)))
            body_ref.append(bool(rf["body_visible"]))
            body_hyp.append(bool(closest.get("body_visible", False)))
            if rf.get("posture_rating") is not None and closest.get("posture_rating") is not None:
                posture_ref.append(int(rf["posture_rating"]))
                posture_hyp.append(int(closest["posture_rating"]))
            if rf.get("landmarks_norm") and closest.get("landmarks_norm"):
                le = landmark_normalized_error(rf["landmarks_norm"], closest["landmarks_norm"])
                if le is not None:
                    landmark_errors.append(le)

        # Subjective ratings
        ratings = ex.get("ratings") or []
        if ratings and pred.get("overallScore") is not None:
            overalls = [float(r["overall"]) for r in ratings if r.get("overall") is not None]
            if overalls:
                score_pairs.append((sum(overalls) / float(len(overalls)), float(pred["overallScore"])))
                if len(overalls) >= 2:
                    rating_matrix.append(overalls)

    # Calibration bins (0-49, 50-69, 70-84, 85-100)
    bins = [(0, 49, "0-49"), (50, 69, "50-69"), (70, 84, "70-84"), (85, 100, "85-100")]
    calibration: Dict[str, Any] = {}
    for lo, hi, label in bins:
        bucket = [(h, p) for h, p in score_pairs if lo <= p <= hi]
        if bucket:
            calibration[label] = {
                "count": len(bucket),
                "mean_human": round(sum(h for h, _ in bucket) / float(len(bucket)), 2),
                "mean_pred": round(sum(p for _, p in bucket) / float(len(bucket)), 2),
                "mae": mean_absolute_error(bucket),
            }

    return {
        "transcription": {
            "wer_mean": round(sum(wers) / float(len(wers)), 4) if wers else None,
            "timing_mae_sec": round(sum(timing_errors) / float(len(timing_errors)), 4) if timing_errors else None,
            "count": len(wers),
        },
        "speech": {
            "wpm_mae": mean_absolute_error(wpm_pairs),
            "pitch_mae_hz": mean_absolute_error(pitch_pairs),
            "hnr_mae_db": mean_absolute_error(hnr_pairs),
            "fillers": precision_recall_f1(filler_tp, filler_fp, filler_fn) if (filler_tp + filler_fp + filler_fn) > 0 else None,
            "stutters": precision_recall_f1(stutter_tp, stutter_fp, stutter_fn) if (stutter_tp + stutter_fp + stutter_fn) > 0 else None,
            "pauses": precision_recall_f1(pause_tp, pause_fp, pause_fn) if (pause_tp + pause_fp + pause_fn) > 0 else None,
        },
        "video": {
            "face_visibility": binary_prf1(face_ref, face_hyp) if face_ref else None,
            "body_visibility": binary_prf1(body_ref, body_hyp) if body_ref else None,
            "landmark_normalized_error": round(sum(landmark_errors) / float(len(landmark_errors)), 4) if landmark_errors else None,
            "posture_quadratic_kappa": weighted_cohens_kappa(posture_ref, posture_hyp) if posture_ref else None,
        },
        "overall_score": {
            "count": len(score_pairs),
            "spearman_rho": spearman_correlation([h for h, _ in score_pairs], [p for _, p in score_pairs]),
            "mae": mean_absolute_error(score_pairs),
            "calibration_bins": calibration,
            "inter_rater_icc": inter_rater_agreement_icc(rating_matrix) if rating_matrix else None,
        },
        "silent_regression_gates": silent_gates,
        "all_silent_gates_passed": all(g["passed"] for g in silent_gates),
    }


def main() -> None:
    parser = argparse.ArgumentParser(description="Evaluate Reflections AI predictions against a benchmark manifest.")
    parser.add_argument("--manifest", required=True, help="Path to benchmark manifest JSON.")
    parser.add_argument("--predictions", required=True, help="Path to predictions JSON keyed by example ID.")
    args = parser.parse_args()

    manifest = json.loads(Path(args.manifest).read_text(encoding="utf-8"))
    predictions = json.loads(Path(args.predictions).read_text(encoding="utf-8"))
    report = evaluate_dataset(manifest, predictions)
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
