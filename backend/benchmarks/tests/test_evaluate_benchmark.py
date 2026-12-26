import sys
from pathlib import Path

BENCH_DIR = Path(__file__).resolve().parents[1]
if str(BENCH_DIR) not in sys.path:
    sys.path.insert(0, str(BENCH_DIR))

from evaluate_benchmark import (  # noqa: E402
    binary_prf1,
    evaluate_dataset,
    evaluate_silent_regression_gate,
    event_prf1,
    inter_rater_agreement_icc,
    landmark_normalized_error,
    pause_prf1,
    spearman_correlation,
    weighted_cohens_kappa,
    word_error_rate,
    word_timing_mae,
)


def test_word_error_rate_and_timing():
    assert word_error_rate("hello world today", "hello world today") == 0.0
    assert word_error_rate("hello world today", "hello word today") == round(1 / 3, 4)
    mae = word_timing_mae(
        [{"word": "hello", "start": 0.0, "end": 0.5}, {"word": "world", "start": 0.6, "end": 1.0}],
        [{"word": "hello", "start": 0.1, "end": 0.5}, {"word": "world", "start": 0.5, "end": 1.1}],
    )
    assert mae == 0.075


def test_events_pauses_and_visibility_metrics():
    ev = event_prf1(
        [{"token": "um", "time_sec": 1.2}, {"token": "uh", "time_sec": 4.0}],
        [{"token": "um", "time_sec": 1.4}, {"token": "like", "time_sec": 9.0}],
    )
    assert ev["tp"] == 1 and ev["fp"] == 1 and ev["fn"] == 1

    ps = pause_prf1(
        [{"start": 2.0, "end": 3.0}],
        [{"start": 2.1, "end": 2.9}],
    )
    assert ps["f1"] == 1.0

    vis = binary_prf1([True, True, False], [True, False, False])
    assert vis["tp"] == 1 and vis["fp"] == 0 and vis["fn"] == 1


def test_landmark_kappa_spearman_and_icc():
    err = landmark_normalized_error(
        {"left_shoulder": (0.2, 0.5), "right_shoulder": (0.6, 0.5), "nose": (0.4, 0.3)},
        {"left_shoulder": (0.2, 0.5), "right_shoulder": (0.6, 0.5), "nose": (0.4, 0.34)},
    )
    assert err == round((0.04 / 0.4) / 3.0, 4)

    assert weighted_cohens_kappa([1, 2, 3, 4, 5], [1, 2, 3, 4, 5]) == 1.0
    assert spearman_correlation([50, 60, 70, 80], [45, 62, 71, 88]) == 1.0
    icc = inter_rater_agreement_icc([[40, 42], [60, 58], [80, 82]])
    assert icc is not None and icc > 0.9


def test_silent_regression_gate():
    ex = {
        "id": "silent_1",
        "annotations": {"expect_audio_usable": False},
    }
    passing = evaluate_silent_regression_gate(
        ex,
        {
            "overallScore": None,
            "energyScore": None,
            "pitch_mean_hz": None,
            "hnr_db": None,
            "audio_signal_quality": "noise_floor",
        },
    )
    assert passing["passed"] is True

    failing = evaluate_silent_regression_gate(
        ex,
        {
            "overallScore": 44,
            "energyScore": 0,
            "pitch_mean_hz": 333.5,
            "hnr_db": -2.6,
            "audio_signal_quality": "usable",
        },
    )
    assert failing["passed"] is False
    assert len(failing["violations"]) == 5


def test_evaluate_dataset_end_to_end():
    manifest = {
        "examples": [
            {
                "id": "ex_silent",
                "annotations": {
                    "expect_audio_usable": False,
                    "frame_labels": [{"timestamp_sec": 1.0, "face_visible": True, "body_visible": True}],
                },
                "ratings": [],
            },
            {
                "id": "ex_good",
                "annotations": {
                    "expect_audio_usable": True,
                    "transcript": "clear calm speech",
                    "wpm": 130.0,
                    "pitch_mean_hz": 160.0,
                    "hnr_db": 18.0,
                },
                "ratings": [{"rater_id": "r1", "overall": 80}, {"rater_id": "r2", "overall": 82}],
            },
        ]
    }
    preds = {
        "ex_silent": {
            "overallScore": None,
            "energyScore": None,
            "pitch_mean_hz": None,
            "hnr_db": None,
            "audio_signal_quality": "noise_floor",
            "frame_samples": [{"timestamp_sec": 1.0, "face_visible": True, "body_visible": True}],
        },
        "ex_good": {
            "transcript": "clear calm speech",
            "wpm": 134.0,
            "pitch_mean_hz": 158.0,
            "hnr_db": 17.5,
            "overallScore": 79.0,
        },
    }
    report = evaluate_dataset(manifest, preds)
    assert report["all_silent_gates_passed"] is True
    assert report["transcription"]["wer_mean"] == 0.0
    assert report["speech"]["wpm_mae"] == 4.0
    assert report["overall_score"]["mae"] == 2.0
    assert report["video"]["face_visibility"]["f1"] == 1.0
