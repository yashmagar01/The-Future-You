"""
Vocal Acoustic Analysis Engine for The Future You (v3.0)
Extracts F0 pitch statistics, harmonics-to-noise ratio (HNR), digital RMS (dBFS),
and adaptive pause metrics. Missing, unvoiced, or silent observations are returned
as None with explicit unavailable_reasons — never coerced to 0.0.
"""

import json
import logging
import math
import sys
from typing import Any, Dict, List, Optional

import numpy as np

try:
    import librosa
except Exception:  # pragma: no cover - optional runtime dependency
    librosa = None

try:
    import parselmouth
except Exception:  # pragma: no cover - optional runtime dependency
    parselmouth = None

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(levelname)s - %(message)s",
    stream=sys.stderr,
)

SAMPLE_RATE = 16000
PAUSE_MIN_DURATION_SEC = 0.4
PITCH_BIN_SEC = 0.5
HNR_MIN_VALID_DB = -20.0
MIN_SPEECH_FLOOR_DBFS = -45.0
MAX_SPEECH_FLOOR_DBFS = -25.0
SPEECH_FLOOR_BELOW_P90_DB = 20.0

UNITS = {
    "pitch_mean_hz": "Hz",
    "pitch_median_hz": "Hz",
    "pitch_std_hz": "Hz",
    "pitch_range_hz": "Hz",
    "pitch_timeline_hz": "Hz",
    "hnr_db": "dB",
    "pause_ratio_percent": "%",
    "avg_pause_duration_sec": "s",
    "max_pause_duration_sec": "s",
    "rms_dbfs": "dBFS",
    "speech_rms_dbfs": "dBFS",
}


def _rms_to_dbfs(rms: Optional[float]) -> Optional[float]:
    if rms is None or not math.isfinite(rms) or rms <= 0.0:
        return None
    clamped = min(1.0, max(1e-6, float(rms)))
    return round(20.0 * math.log10(clamped), 2)


def compute_pause_and_energy_metrics(
    y: np.ndarray,
    sr: int,
    frame_length: int = 512,
    hop_length: int = 160,
    pause_min_duration_sec: float = PAUSE_MIN_DURATION_SEC,
) -> Dict[str, Any]:
    """
    Compute true digital RMS (dBFS), speech-active RMS (dBFS), and pause statistics
    using a p90-relative threshold clamped to [-45, -25] dBFS so a single loud clap
    cannot distort silence detection.
    """
    unavailable_reasons: Dict[str, str] = {}
    if y is None or len(y) == 0 or sr <= 0:
        unavailable_reasons["energy"] = "Audio buffer is empty"
        unavailable_reasons["pauses"] = "Audio buffer is empty"
        return {
            "duration_sec": 0.0,
            "rms_dbfs": None,
            "speech_rms_dbfs": None,
            "speech_threshold_dbfs": None,
            "pause_count": None,
            "pause_ratio_percent": None,
            "avg_pause_duration_sec": None,
            "max_pause_duration_sec": None,
            "unavailable_reasons": unavailable_reasons,
        }

    samples = np.asarray(y, dtype=np.float64)
    duration_sec = float(len(samples)) / float(sr)
    overall_rms = float(np.sqrt(np.mean(samples ** 2)))
    rms_dbfs = _rms_to_dbfs(overall_rms)
    if rms_dbfs is None:
        unavailable_reasons["energy"] = "Audio signal is completely silent"

    eff_frame = min(frame_length, len(samples))
    eff_hop = max(1, min(hop_length, eff_frame))
    frame_rms_list: List[float] = []
    for start in range(0, max(1, len(samples) - eff_frame + 1), eff_hop):
        chunk = samples[start : start + eff_frame]
        if len(chunk) > 0:
            frame_rms_list.append(float(np.sqrt(np.mean(chunk ** 2))))

    if not frame_rms_list:
        frame_rms_list = [overall_rms]

    frame_rms = np.asarray(frame_rms_list, dtype=np.float64)
    frame_dbfs = np.where(
        frame_rms > 0.0,
        20.0 * np.log10(np.clip(frame_rms, 1e-6, 1.0)),
        -120.0,
    )
    p90_dbfs = float(np.percentile(frame_dbfs, 90))
    threshold_dbfs = max(
        MIN_SPEECH_FLOOR_DBFS,
        min(MAX_SPEECH_FLOOR_DBFS, p90_dbfs - SPEECH_FLOOR_BELOW_P90_DB),
    )

    speech_mask = frame_dbfs >= threshold_dbfs
    if not np.any(speech_mask):
        unavailable_reasons["speech_energy"] = (
            f"No audio frames exceeded speech floor ({round(threshold_dbfs, 1)} dBFS)"
        )
        unavailable_reasons["pauses"] = (
            "No speech-active audio detected above noise floor"
        )
        return {
            "duration_sec": round(duration_sec, 4),
            "rms_dbfs": rms_dbfs,
            "speech_rms_dbfs": None,
            "speech_threshold_dbfs": round(threshold_dbfs, 2),
            "pause_count": None,
            "pause_ratio_percent": None,
            "avg_pause_duration_sec": None,
            "max_pause_duration_sec": None,
            "unavailable_reasons": unavailable_reasons,
        }

    speech_rms = float(np.sqrt(np.mean(frame_rms[speech_mask] ** 2)))
    speech_rms_dbfs = _rms_to_dbfs(speech_rms)

    hop_sec = float(eff_hop) / float(sr)
    pause_durations: List[float] = []
    run_len = 0
    for is_speech in speech_mask:
        if not is_speech:
            run_len += 1
        elif run_len > 0:
            dur = run_len * hop_sec
            if dur >= pause_min_duration_sec:
                pause_durations.append(dur)
            run_len = 0
    if run_len > 0:
        dur = run_len * hop_sec
        if dur >= pause_min_duration_sec:
            pause_durations.append(dur)

    total_pause_sec = float(sum(pause_durations))
    pause_ratio_percent = round(min(100.0, max(0.0, (total_pause_sec / duration_sec) * 100.0)), 2)
    pause_count = len(pause_durations)
    avg_pause = round(total_pause_sec / pause_count, 3) if pause_count > 0 else 0.0
    max_pause = round(max(pause_durations), 3) if pause_count > 0 else 0.0

    return {
        "duration_sec": round(duration_sec, 4),
        "rms_dbfs": rms_dbfs,
        "speech_rms_dbfs": speech_rms_dbfs,
        "speech_threshold_dbfs": round(threshold_dbfs, 2),
        "pause_count": pause_count,
        "pause_ratio_percent": pause_ratio_percent,
        "avg_pause_duration_sec": avg_pause,
        "max_pause_duration_sec": max_pause,
        "unavailable_reasons": unavailable_reasons,
    }


def build_pitch_timeline(
    times: np.ndarray,
    f0_values: np.ndarray,
    total_duration_sec: float,
    bin_sec: float = PITCH_BIN_SEC,
) -> List[Optional[float]]:
    """Aggregate F0 into real fixed-width time bins (default 0.5s); unvoiced bins are None."""
    if total_duration_sec <= 0 or bin_sec <= 0:
        return []
    num_bins = max(1, int(math.ceil(total_duration_sec / bin_sec)))
    bins: List[List[float]] = [[] for _ in range(num_bins)]
    for t, f0 in zip(times, f0_values):
        if f0 is None or not math.isfinite(float(f0)) or float(f0) <= 0.0:
            continue
        idx = int(float(t) // bin_sec)
        if 0 <= idx < num_bins:
            bins[idx].append(float(f0))
    return [round(float(np.mean(vals)), 1) if vals else None for vals in bins]


def extract_pitch_and_hnr_metrics(
    f0_times: np.ndarray,
    f0_values: np.ndarray,
    hnr_values: np.ndarray,
    total_duration_sec: float,
) -> Dict[str, Any]:
    """Filter unvoiced F0 and Praat -200 / noise-floor HNR frames cleanly."""
    unavailable_reasons: Dict[str, str] = {}
    f0_arr = np.asarray(f0_values, dtype=np.float64) if f0_values is not None else np.array([], dtype=np.float64)
    times_arr = np.asarray(f0_times, dtype=np.float64) if f0_times is not None else np.array([], dtype=np.float64)
    voiced_f0 = f0_arr[np.isfinite(f0_arr) & (f0_arr > 0.0)]

    if len(voiced_f0) > 0:
        pitch_mean_hz: Optional[float] = round(float(np.mean(voiced_f0)), 2)
        pitch_median_hz: Optional[float] = round(float(np.median(voiced_f0)), 2)
        pitch_std_hz: Optional[float] = round(float(np.std(voiced_f0)), 2)
        pitch_range_hz: Optional[float] = round(float(np.max(voiced_f0) - np.min(voiced_f0)), 2)
    else:
        pitch_mean_hz = None
        pitch_median_hz = None
        pitch_std_hz = None
        pitch_range_hz = None
        unavailable_reasons["pitch"] = "No voiced pitch frames detected"

    pitch_timeline_hz = (
        build_pitch_timeline(times_arr, f0_arr, total_duration_sec, PITCH_BIN_SEC)
        if len(times_arr) > 0 and len(f0_arr) > 0 and total_duration_sec > 0
        else []
    )

    hnr_arr = np.asarray(hnr_values, dtype=np.float64) if hnr_values is not None else np.array([], dtype=np.float64)
    # Exclude Praat -200 dB sentinel and noise/silence frames below -20 dB
    valid_hnr = hnr_arr[np.isfinite(hnr_arr) & (hnr_arr > HNR_MIN_VALID_DB)]
    if len(valid_hnr) > 0:
        hnr_db: Optional[float] = round(float(np.mean(valid_hnr)), 2)
    else:
        hnr_db = None
        unavailable_reasons["hnr"] = "No valid harmonic frames detected above noise floor (-20 dB)"

    return {
        "pitch_mean_hz": pitch_mean_hz,
        "pitch_median_hz": pitch_median_hz,
        "pitch_std_hz": pitch_std_hz,
        "pitch_range_hz": pitch_range_hz,
        "pitch_timeline_hz": pitch_timeline_hz,
        "hnr_db": hnr_db,
        "unavailable_reasons": unavailable_reasons,
    }


def _empty_error_payload(error_msg: str, reason_key: str = "audio") -> Dict[str, Any]:
    return {
        "audio_available": False,
        "error": error_msg,
        "pitch_mean_hz": None,
        "pitch_median_hz": None,
        "pitch_std_hz": None,
        "pitch_range_hz": None,
        "pitch_var": None,
        "pitch_timeline_hz": [],
        "pitch_timeline": [],
        "hnr_db": None,
        "hnr_mean": None,
        "hnr_note": "Acoustic harmonics-to-noise ratio (periodicity/noise measure in dB); not a measure of speaker confidence.",
        "rms_dbfs": None,
        "speech_rms_dbfs": None,
        "pause_count": None,
        "pause_ratio_percent": None,
        "pause_ratio": None,
        "avg_pause_duration_sec": None,
        "max_pause_duration_sec": None,
        "units": dict(UNITS),
        "unavailable_reasons": {reason_key: error_msg},
    }


def analyze_audio(audio_path: str) -> Dict[str, Any]:
    """
    Performs vocal acoustic analysis on the given audio file.
    Returns explicit None values and unavailable_reasons whenever audio is silent,
    unvoiced, empty, or dependencies fail.
    """
    if librosa is None or parselmouth is None:
        missing = []
        if librosa is None:
            missing.append("librosa")
        if parselmouth is None:
            missing.append("parselmouth")
        return _empty_error_payload(f"Missing audio analysis dependency: {', '.join(missing)}")

    try:
        y, sr = librosa.load(audio_path, sr=SAMPLE_RATE, mono=True)
        if y is None or len(y) == 0 or sr <= 0:
            return _empty_error_payload("Audio file contains no samples")

        energy_and_pause = compute_pause_and_energy_metrics(y, sr)
        total_duration = float(len(y)) / float(sr)

        sound = parselmouth.Sound(audio_path)
        pitch = sound.to_pitch()
        f0_values = pitch.selected_array["frequency"]
        f0_times = pitch.xs()

        harmonicity = sound.to_harmonicity()
        hnr_values = harmonicity.values

        voiced_metrics = extract_pitch_and_hnr_metrics(
            f0_times=f0_times,
            f0_values=f0_values,
            hnr_values=hnr_values,
            total_duration_sec=total_duration,
        )

        unavailable_reasons: Dict[str, str] = {}
        unavailable_reasons.update(energy_and_pause.get("unavailable_reasons", {}))
        unavailable_reasons.update(voiced_metrics.get("unavailable_reasons", {}))

        pause_ratio_pct = energy_and_pause["pause_ratio_percent"]

        return {
            "audio_available": True,
            "duration_sec": energy_and_pause["duration_sec"],
            "pitch_mean_hz": voiced_metrics["pitch_mean_hz"],
            "pitch_median_hz": voiced_metrics["pitch_median_hz"],
            "pitch_std_hz": voiced_metrics["pitch_std_hz"],
            "pitch_range_hz": voiced_metrics["pitch_range_hz"],
            # Backward-compatible aliases
            "pitch_var": voiced_metrics["pitch_std_hz"],
            "pitch_timeline_hz": voiced_metrics["pitch_timeline_hz"],
            "pitch_timeline": voiced_metrics["pitch_timeline_hz"],
            "hnr_db": voiced_metrics["hnr_db"],
            "hnr_mean": voiced_metrics["hnr_db"],
            "hnr_note": (
                "Acoustic harmonics-to-noise ratio (periodicity/noise measure in dB); "
                "not a measure of speaker confidence."
            ),
            "rms_dbfs": energy_and_pause["rms_dbfs"],
            "speech_rms_dbfs": energy_and_pause["speech_rms_dbfs"],
            "speech_threshold_dbfs": energy_and_pause["speech_threshold_dbfs"],
            "pause_count": energy_and_pause["pause_count"],
            "pause_ratio_percent": pause_ratio_pct,
            "pause_ratio": round(pause_ratio_pct / 100.0, 4) if pause_ratio_pct is not None else None,
            "avg_pause_duration_sec": energy_and_pause["avg_pause_duration_sec"],
            "max_pause_duration_sec": energy_and_pause["max_pause_duration_sec"],
            "gain_note": "Digital dBFS depends on microphone gain and automatic gain control (AGC); it is not dB SPL.",
            "units": dict(UNITS),
            "unavailable_reasons": unavailable_reasons,
        }

    except Exception as e:
        logging.error("Error in audio analysis: %s", e)
        return _empty_error_payload(str(e))


if __name__ == "__main__":
    if len(sys.argv) < 2:
        print(json.dumps(_empty_error_payload("No audio path provided")))
        sys.exit(1)

    audio_file = sys.argv[1]
    result = analyze_audio(audio_file)
    print(json.dumps(result))
