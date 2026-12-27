"""
Experimental Multimodal Consistency Summary for The Future You (v3.0)
Compares normalized acoustic, text-sentiment, and posture signals when at least
two genuinely measured independent signals exist. Differences across modalities
are normal and are reported purely as an experimental, non-diagnostic indicator.
"""

import json
import logging
import math
import sys
from typing import Any, Dict, Optional

import numpy as np

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(levelname)s - %(message)s",
    stream=sys.stderr,
)

OBSERVATION_NOTE = (
    "Experimental, non-diagnostic indicator of cross-modality dispersion. "
    "Differences between voice acoustics, text sentiment, and posture are normal "
    "and do not measure authenticity, deception, or psychological state."
)


def _is_valid_number(value: Any) -> bool:
    return (
        isinstance(value, (int, float))
        and not isinstance(value, bool)
        and math.isfinite(float(value))
    )


def _pick_valid(raw_metrics: dict, *keys: str) -> Optional[float]:
    for key in keys:
        if key in raw_metrics and _is_valid_number(raw_metrics[key]):
            return float(raw_metrics[key])
    return None


def normalize_scores(raw_metrics: Dict[str, Any]) -> Dict[str, float]:
    """
    Normalize ONLY genuinely present, finite, non-boolean signals to [0, 1].
    Missing inputs are omitted rather than filled with defaults.
    Pitch variation is mapped positively as vocal expressiveness — never penalized.
    """
    normalized: Dict[str, float] = {}
    metrics = raw_metrics or {}

    pitch_std = _pick_valid(metrics, "pitch_std_hz", "pitch_var")
    if pitch_std is not None and pitch_std >= 0.0:
        # Expressive pitch range: 0..60 Hz normalized upward (variation is not penalized)
        normalized["pitch_expressiveness"] = round(min(pitch_std / 60.0, 1.0), 4)

    hnr = _pick_valid(metrics, "hnr_db", "hnr_mean")
    if hnr is not None:
        normalized["voice_quality"] = round(min(max(hnr, 0.0) / 30.0, 1.0), 4)

    sentiment = _pick_valid(metrics, "text_sentiment")
    if sentiment is not None:
        normalized["text_sentiment"] = round(min(max(sentiment, 0.0) / 100.0, 1.0), 4)

    posture = _pick_valid(metrics, "posture_index")
    if posture is not None:
        normalized["body_openness"] = round(min(max(posture, 0.0), 1.0), 4)

    return normalized


def _modality_presence(normalized: Dict[str, float]) -> Dict[str, bool]:
    return {
        "vocal": ("pitch_expressiveness" in normalized) or ("voice_quality" in normalized),
        "text": "text_sentiment" in normalized,
        "visual": "body_openness" in normalized,
    }


def analyze_consistency(normalized: Dict[str, float]) -> Dict[str, Any]:
    """
    Compute non-diagnostic cross-signal consistency across normalized [0, 1] metrics.
    Requires at least 2 valid independent signals; otherwise returns None with reason.
    """
    try:
        clean_normalized = {
            k: float(v)
            for k, v in (normalized or {}).items()
            if _is_valid_number(v)
        }
        available_modalities = _modality_presence(clean_normalized)
        active_modality_count = sum(1 for present in available_modalities.values() if present)
        coverage_percent = round((active_modality_count / 3.0) * 100.0, 1)

        if active_modality_count < 2 or len(clean_normalized) < 2:
            return {
                "multimodal_consistency": None,
                "signal_spread": None,
                "signal_variance": None,
                "strongest_signal": None,
                "weakest_signal": None,
                "available_modalities": available_modalities,
                "modality_coverage_percent": coverage_percent,
                "normalized_scores": clean_normalized,
                "experimental": True,
                "unavailable_reason": "At least 2 distinct modalities with valid signals are required for multimodal consistency",
                "observation_note": OBSERVATION_NOTE,
            }

        values = list(clean_normalized.values())
        variance = float(np.var(values))
        spread = float(max(values) - min(values))
        consistency = max(0.0, min(1.0, 1.0 - (math.sqrt(variance) / 0.5)))

        max_key = max(clean_normalized, key=clean_normalized.get)
        min_key = min(clean_normalized, key=clean_normalized.get)

        return {
            "multimodal_consistency": round(consistency, 4),
            "signal_spread": round(spread, 4),
            "signal_variance": round(variance, 4),
            "strongest_signal": max_key,
            "weakest_signal": min_key,
            "available_modalities": available_modalities,
            "modality_coverage_percent": coverage_percent,
            "normalized_scores": {k: round(v, 4) for k, v in clean_normalized.items()},
            "experimental": True,
            "observation_note": OBSERVATION_NOTE,
        }

    except Exception as e:
        logging.error("Error in multimodal consistency calculation: %s", e)
        return {
            "multimodal_consistency": None,
            "signal_spread": None,
            "signal_variance": None,
            "strongest_signal": None,
            "weakest_signal": None,
            "available_modalities": {"vocal": False, "text": False, "visual": False},
            "modality_coverage_percent": 0.0,
            "normalized_scores": {},
            "experimental": True,
            "error": str(e),
            "unavailable_reason": str(e),
            "observation_note": OBSERVATION_NOTE,
        }


def analyze_fusion(raw_metrics: Dict[str, Any]) -> Dict[str, Any]:
    """Full experimental multimodal consistency pipeline."""
    normalized = normalize_scores(raw_metrics)
    return analyze_consistency(normalized)


# Backward-compatible symbol alias so backend/ai_engine/__init__.py continues to import cleanly.
detect_incongruence = analyze_consistency


if __name__ == "__main__":
    sample = {
        "pitch_std_hz": 25.0,
        "hnr_db": 20.0,
        "text_sentiment": 75.0,
        "posture_index": 0.8,
    }
    print(json.dumps(analyze_fusion(sample), indent=2))
