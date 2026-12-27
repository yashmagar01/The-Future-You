"""
Vocal Acoustic Analysis Engine for The Future You (v4.0)
Classifies audio signal quality BEFORE running Praat pitch/HNR analysis so
silent or electrical noise-floor tracks (e.g., -80.3 dBFS) never produce
hallucinated F0 pitch, HNR, or vocal modality scores.
"""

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
HNR_MIN_VALID_DB = -5.0
SILENT_PEAK_DBFS = -90.0
NOISE_FLOOR_PEAK_DBFS = -50.0
NOISE_FLOOR_RMS_DBFS = -55.0
MIN_SPEECH_FLOOR_DBFS = -45.0
MAX_SPEECH_FLOOR_DBFS = -25.0
SPEECH_FLOOR_BELOW_P90_DB = 20.0
CLIPPING_SAMPLE_ABS = 32700.0 / 32768.0
CLIPPING_RATIO_THRESHOLD = 0.01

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
    "peak_dbfs": "dBFS",
    "noise_floor_dbfs": "dBFS",
    "snr_db": "dB",
    "speech_ratio_percent": "%",
}


def _rms_to_dbfs(rms: Optional[float]) -> Optional[float]:
    if rms is None or not math.isfinite(rms) or rms <= 0.0:
        return None
    clamped = min(1.0, max(1e-6, float(rms)))
    return round(20.0 * math.log10(clamped), 2)


def classify_audio_signal_quality(
    has_audio_stream: bool,
    rms_dbfs: Optional[float],
    peak_dbfs: Optional[float],
    speech_rms_dbfs: Optional[float],
    clipping_ratio: Optional[float] = None,
) -> str:
    """Canonical audio quality classification shared across worker, AI engine, and scoring."""
    if not has_audio_stream:
        return "no_stream"
    if rms_dbfs is None or peak_dbfs is None or peak_dbfs <= SILENT_PEAK_DBFS:
        return "silent"
    if peak_dbfs < NOISE_FLOOR_PEAK_DBFS or (
        rms_dbfs < NOISE_FLOOR_RMS_DBFS and speech_rms_dbfs is None
    ):
        return "noise_floor"
    if speech_rms_dbfs is None:
        return "low_level"
    if clipping_ratio is not None and clipping_ratio >= CLIPPING_RATIO_THRESHOLD:
        return "clipping"
    return "usable_speech"


def compute_pause_and_energy_metrics(
    y: np.ndarray,
    sr: int,
    frame_length: int = 512,
    hop_length: int = 160,
    pause_min_duration_sec: float = PAUSE_MIN_DURATION_SEC,
) -> Dict[str, Any]:
    """
    Compute digital RMS (dBFS), peak (dBFS), noise floor (10th percentile),
    speech-active RMS (dBFS), SNR estimate, clipping ratio, and pause statistics.
    """
    unavailable_reasons: Dict[str, str] = {}
    if y is None or len(y) == 0 or sr <= 0:
        unavailable_reasons["energy"] = "Audio buffer is empty"
        unavailable_reasons["pauses"] = "Audio buffer is empty"
        return {
            "duration_sec": 0.0,
            "rms_dbfs": None,
            "peak_dbfs": None,
            "noise_floor_dbfs": None,
            "speech_rms_dbfs": None,
            "snr_db": None,
            "clipping_ratio": None,
            "speech_duration_sec": 0.0,
            "speech_ratio_percent": 0.0,
            "speech_threshold_dbfs": None,
            "audio_signal_quality": "silent",
            "frame_dbfs": np.array([], dtype=np.float64),
            "frame_times_sec": np.array([], dtype=np.float64),
            "speech_mask": np.array([], dtype=bool),
            "pause_count": None,
            "pause_ratio_percent": None,
            "avg_pause_duration_sec": None,
            "max_pause_duration_sec": None,
            "unavailable_reasons": unavailable_reasons,
        }

    samples = np.asarray(y, dtype=np.float64)
    duration_sec = float(len(samples)) / float(sr)
    overall_rms = float(np.sqrt(np.mean(samples ** 2)))
    peak_amp = float(np.max(np.abs(samples)))
    rms_dbfs = _rms_to_dbfs(overall_rms)
    peak_dbfs = _rms_to_dbfs(peak_amp)
    clipping_ratio = round(float(np.mean(np.abs(samples) >= CLIPPING_SAMPLE_ABS)), 5)

    if rms_dbfs is None:
        unavailable_reasons["energy"] = "Audio signal is completely silent"

    eff_frame = min(frame_length, len(samples))
    eff_hop = max(1, min(hop_length, eff_frame))
    frame_rms_list: List[float] = []
    frame_times_list: List[float] = []
    for start in range(0, max(1, len(samples) - eff_frame + 1), eff_hop):
        chunk = samples[start : start + eff_frame]
        if len(chunk) > 0:
            frame_rms_list.append(float(np.sqrt(np.mean(chunk ** 2))))
            frame_times_list.append((start + eff_frame / 2.0) / float(sr))

    if not frame_rms_list:
        frame_rms_list = [overall_rms]
        frame_times_list = [duration_sec / 2.0]

    frame_rms = np.asarray(frame_rms_list, dtype=np.float64)
    frame_times = np.asarray(frame_times_list, dtype=np.float64)
    frame_dbfs = np.where(
        frame_rms > 0.0,
        20.0 * np.log10(np.clip(frame_rms, 1e-6, 1.0)),
        -120.0,
    )
    noise_floor_dbfs = round(float(np.percentile(frame_dbfs, 10)), 2)
    p90_dbfs = float(np.percentile(frame_dbfs, 90))
    threshold_dbfs = max(
        MIN_SPEECH_FLOOR_DBFS,
        min(MAX_SPEECH_FLOOR_DBFS, p90_dbfs - SPEECH_FLOOR_BELOW_P90_DB),
    )

    speech_mask = frame_dbfs >= threshold_dbfs
    hop_sec = float(eff_hop) / float(sr)
    speech_duration_sec = round(float(np.sum(speech_mask)) * hop_sec, 3)
    speech_ratio_percent = round(min(100.0, max(0.0, (speech_duration_sec / max(duration_sec, 1e-6)) * 100.0)), 2)

    if not np.any(speech_mask):
        quality = classify_audio_signal_quality(
            has_audio_stream=True,
            rms_dbfs=rms_dbfs,
            peak_dbfs=peak_dbfs,
            speech_rms_dbfs=None,
            clipping_ratio=clipping_ratio,
        )
        unavailable_reasons["speech_energy"] = (
            f"No audio frames exceeded speech floor ({round(threshold_dbfs, 1)} dBFS)"
        )
        unavailable_reasons["pauses"] = (
            "No speech-active audio detected above noise floor"
        )
        return {
            "duration_sec": round(duration_sec, 4),
            "rms_dbfs": rms_dbfs,
            "peak_dbfs": peak_dbfs,
            "noise_floor_dbfs": noise_floor_dbfs,
            "speech_rms_dbfs": None,
            "snr_db": None,
            "clipping_ratio": clipping_ratio,
            "speech_duration_sec": 0.0,
            "speech_ratio_percent": 0.0,
            "speech_threshold_dbfs": round(threshold_dbfs, 2),
            "audio_signal_quality": quality,
            "frame_dbfs": frame_dbfs,
            "frame_times_sec": frame_times,
            "speech_mask": speech_mask,
            "pause_count": None,
            "pause_ratio_percent": None,
            "avg_pause_duration_sec": None,
            "max_pause_duration_sec": None,
            "unavailable_reasons": unavailable_reasons,
        }

    speech_rms = float(np.sqrt(np.mean(frame_rms[speech_mask] ** 2)))
    speech_rms_dbfs = _rms_to_dbfs(speech_rms)
    snr_db = (
        round(float(speech_rms_dbfs - noise_floor_dbfs), 2)
        if speech_rms_dbfs is not None and noise_floor_dbfs is not None
        else None
    )
    quality = classify_audio_signal_quality(
        has_audio_stream=True,
        rms_dbfs=rms_dbfs,
        peak_dbfs=peak_dbfs,
        speech_rms_dbfs=speech_rms_dbfs,
        clipping_ratio=clipping_ratio,
    )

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
        "peak_dbfs": peak_dbfs,
        "noise_floor_dbfs": noise_floor_dbfs,
        "speech_rms_dbfs": speech_rms_dbfs,
        "snr_db": snr_db,
        "clipping_ratio": clipping_ratio,
        "speech_duration_sec": speech_duration_sec,
        "speech_ratio_percent": speech_ratio_percent,
        "speech_threshold_dbfs": round(threshold_dbfs, 2),
        "audio_signal_quality": quality,
        "frame_dbfs": frame_dbfs,
        "frame_times_sec": frame_times,
        "speech_mask": speech_mask,
        "pause_count": pause_count,
        "pause_ratio_percent": pause_ratio_percent,
        "avg_pause_duration_sec": avg_pause,
        "max_pause_duration_sec": max_pause,
        "unavailable_reasons": unavailable_reasons,
    }


def _energy_mask_for_times(
    times: np.ndarray,
    frame_times_sec: Optional[np.ndarray],
    frame_dbfs: Optional[np.ndarray],
    min_dbfs: float = MIN_SPEECH_FLOOR_DBFS,
) -> Optional[np.ndarray]:
    if (
        frame_times_sec is None
        or frame_dbfs is None
        or len(frame_times_sec) == 0
        or len(frame_dbfs) == 0
        or len(times) == 0
    ):
        return None
    interpolated = np.interp(times, frame_times_sec, frame_dbfs, left=-120.0, right=-120.0)
    return interpolated >= min_dbfs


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
    hnr_times: Optional[np.ndarray] = None,
    frame_times_sec: Optional[np.ndarray] = None,
    frame_dbfs: Optional[np.ndarray] = None,
) -> Dict[str, Any]:
    """
    Filter unvoiced F0, Praat -200 sentinel, and low-energy noise-floor frames so
    electrical hum can never leak into pitch or HNR metrics.
    """
    unavailable_reasons: Dict[str, str] = {}
    f0_arr = np.asarray(f0_values, dtype=np.float64) if f0_values is not None else np.array([], dtype=np.float64)
    times_arr = np.asarray(f0_times, dtype=np.float64) if f0_times is not None else np.array([], dtype=np.float64)

    f0_energy_ok = _energy_mask_for_times(times_arr, frame_times_sec, frame_dbfs, MIN_SPEECH_FLOOR_DBFS)
    if f0_energy_ok is not None and len(f0_energy_ok) == len(f0_arr):
        gated_f0 = np.where(f0_energy_ok, f0_arr, np.nan)
    else:
        gated_f0 = f0_arr

    voiced_f0 = gated_f0[np.isfinite(gated_f0) & (gated_f0 > 0.0)]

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
        unavailable_reasons["pitch"] = "No voiced speech pitch frames detected above energy floor"

    pitch_timeline_hz = (
        build_pitch_timeline(times_arr, gated_f0, total_duration_sec, PITCH_BIN_SEC)
        if len(times_arr) > 0 and len(gated_f0) > 0 and total_duration_sec > 0
        else []
    )

    hnr_arr = np.asarray(hnr_values, dtype=np.float64).ravel() if hnr_values is not None else np.array([], dtype=np.float64)
    if hnr_times is not None and len(hnr_times) == len(hnr_arr):
        hnr_energy_ok = _energy_mask_for_times(
            np.asarray(hnr_times, dtype=np.float64),
            frame_times_sec,
            frame_dbfs,
            MIN_SPEECH_FLOOR_DBFS,
        )
        if hnr_energy_ok is not None:
            hnr_arr = np.where(hnr_energy_ok, hnr_arr, np.nan)

    valid_hnr = hnr_arr[np.isfinite(hnr_arr) & (hnr_arr > HNR_MIN_VALID_DB)]
    if len(valid_hnr) > 0:
        hnr_db: Optional[float] = round(float(np.mean(valid_hnr)), 2)
    else:
        hnr_db = None
        unavailable_reasons["hnr"] = f"No valid harmonic frames detected above noise floor ({HNR_MIN_VALID_DB} dB)"

    return {
        "pitch_mean_hz": pitch_mean_hz,
        "pitch_median_hz": pitch_median_hz,
        "pitch_std_hz": pitch_std_hz,
        "pitch_range_hz": pitch_range_hz,
        "pitch_timeline_hz": pitch_timeline_hz,
        "hnr_db": hnr_db,
        "unavailable_reasons": unavailable_reasons,
    }


def _empty_error_payload(
    error_msg: str,
    reason_key: str = "audio",
    audio_signal_quality: str = "silent",
    diagnostics: Optional[Dict[str, Any]] = None,
) -> Dict[str, Any]:
    diag = diagnostics or {
        "has_audio_stream": audio_signal_quality != "no_stream",
        "rms_dbfs": None,
        "peak_dbfs": None,
        "noise_floor_dbfs": None,
        "speech_rms_dbfs": None,
        "snr_db": None,
        "clipping_ratio": None,
        "speech_duration_sec": 0.0,
        "speech_ratio_percent": 0.0,
    }
    return {
        "audio_available": False,
        "audio_signal_quality": audio_signal_quality,
        "audio_signal_diagnostics": diag,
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
        "rms_dbfs": diag.get("rms_dbfs"),
        "peak_dbfs": diag.get("peak_dbfs"),
        "noise_floor_dbfs": diag.get("noise_floor_dbfs"),
        "speech_rms_dbfs": None,
        "snr_db": None,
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
    Gating on audio_signal_quality ensures silent/noise-floor audio never produces
    hallucinated pitch, HNR, or energy scores.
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
            return _empty_error_payload("Audio file contains no samples", audio_signal_quality="silent")

        energy_and_pause = compute_pause_and_energy_metrics(y, sr)
        quality = energy_and_pause["audio_signal_quality"]
        diagnostics = {
            "has_audio_stream": True,
            "rms_dbfs": energy_and_pause["rms_dbfs"],
            "peak_dbfs": energy_and_pause["peak_dbfs"],
            "noise_floor_dbfs": energy_and_pause["noise_floor_dbfs"],
            "speech_rms_dbfs": energy_and_pause["speech_rms_dbfs"],
            "snr_db": energy_and_pause["snr_db"],
            "clipping_ratio": energy_and_pause["clipping_ratio"],
            "speech_duration_sec": energy_and_pause["speech_duration_sec"],
            "speech_ratio_percent": energy_and_pause["speech_ratio_percent"],
        }

        if quality in ("no_stream", "silent", "noise_floor"):
            reason = (
                f"Audio track contains only {quality.replace('_', ' ')} "
                f"({diagnostics['rms_dbfs']} dBFS mean, {diagnostics['peak_dbfs']} dBFS peak); "
                "no usable speech detected."
            )
            payload = _empty_error_payload(
                error_msg=reason,
                reason_key="audio",
                audio_signal_quality=quality,
                diagnostics=diagnostics,
            )
            payload["duration_sec"] = energy_and_pause["duration_sec"]
            payload["unavailable_reasons"]["pitch"] = reason
            payload["unavailable_reasons"]["hnr"] = reason
            payload["unavailable_reasons"]["pauses"] = reason
            payload["gain_note"] = "Digital dBFS depends on microphone gain and automatic gain control (AGC); it is not dB SPL."
            return payload

        total_duration = float(len(y)) / float(sr)

        sound = parselmouth.Sound(audio_path)
        pitch = sound.to_pitch()
        f0_values = pitch.selected_array["frequency"]
        f0_times = pitch.xs()

        harmonicity = sound.to_harmonicity()
        hnr_values = harmonicity.values
        hnr_times = harmonicity.xs()

        voiced_metrics = extract_pitch_and_hnr_metrics(
            f0_times=f0_times,
            f0_values=f0_values,
            hnr_values=hnr_values,
            total_duration_sec=total_duration,
            hnr_times=hnr_times,
            frame_times_sec=energy_and_pause["frame_times_sec"],
            frame_dbfs=energy_and_pause["frame_dbfs"],
        )

        unavailable_reasons: Dict[str, str] = {}
        unavailable_reasons.update(energy_and_pause.get("unavailable_reasons", {}))
        unavailable_reasons.update(voiced_metrics.get("unavailable_reasons", {}))

        pause_ratio_pct = energy_and_pause["pause_ratio_percent"]

        return {
            "audio_available": True,
            "audio_signal_quality": quality,
            "audio_signal_diagnostics": diagnostics,
            "duration_sec": energy_and_pause["duration_sec"],
            "pitch_mean_hz": voiced_metrics["pitch_mean_hz"],
            "pitch_median_hz": voiced_metrics["pitch_median_hz"],
            "pitch_std_hz": voiced_metrics["pitch_std_hz"],
            "pitch_range_hz": voiced_metrics["pitch_range_hz"],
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
            "peak_dbfs": energy_and_pause["peak_dbfs"],
            "noise_floor_dbfs": energy_and_pause["noise_floor_dbfs"],
            "speech_rms_dbfs": energy_and_pause["speech_rms_dbfs"],
            "snr_db": energy_and_pause["snr_db"],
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
